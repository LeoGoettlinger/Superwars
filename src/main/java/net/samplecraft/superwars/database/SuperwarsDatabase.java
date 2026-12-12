package net.samplecraft.superwars.database;

import net.minecraft.server.MinecraftServer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.DatabaseConfig;
import net.samplecraft.superwars.database.provider.*;
import net.samplecraft.superwars.database.redis.RedisSyncManager;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.*;

/**
 * SuperwarsDatabase — central database gateway.
 *
 * Selects and manages the active DatabaseProvider based on database.json:
 *
 *   "type": "sqlite"   → SQLiteProvider  (local file, single server)
 *   "type": "mysql"    → MySQLProvider   (remote MySQL 8+, multi-server)
 *   "type": "mariadb"  → MariaDBProvider (remote MariaDB 10.6+, multi-server)
 *
 * Redis is managed separately by RedisSyncManager (optional, on top of SQL).
 *
 * ┌──────────────────────────────────────────────────────────────────────┐
 * │  DATABASE SELECTION GUIDE                                           │
 * │                                                                     │
 * │  SQLite  — Single server / singleplayer                            │
 * │    Pros: Zero config, portable, no external dependency              │
 * │    Cons: Cannot share data between multiple servers                 │
 * │                                                                     │
 * │  MySQL   — Multi-server network (BungeeCord/Velocity)              │
 * │    Pros: Shared data, unlimited concurrent connections              │
 * │    Cons: Requires MySQL server installation                         │
 * │                                                                     │
 * │  MariaDB — Multi-server network (recommended over MySQL)           │
 * │    Pros: Better performance, Galera cluster support, open source    │
 * │    Cons: Requires MariaDB server installation                       │
 * │                                                                     │
 * │  + Redis — Real-time sync on top of MySQL/MariaDB                  │
 * │    Pros: <100ms cross-server events, leaderboard caching            │
 * │    Cons: Requires Redis server installation                         │
 * └──────────────────────────────────────────────────────────────────────┘
 */
public class SuperwarsDatabase {

    private static DatabaseProvider provider;
    private static Path defaultDbPath;
    // Do not resolve/load the optional Redis implementation in local/SQLite mode.
    private static boolean redisStarted;

    // Recreated for each integrated-world lifecycle; the Minecraft client JVM
    // stays alive when a singleplayer world is closed.
    private static final RestartableExecutor ASYNC = new RestartableExecutor("SuperwarsDB-Async");
    private static volatile boolean databaseClosing = true;

    // ── Lifecycle ─────────────────────────────────────────────────────────

    public static void init(MinecraftServer server) {
        databaseClosing = false;
        ASYNC.get();
        defaultDbPath = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars.db");

        DatabaseConfig cfg = ConfigManager.getDatabase();

        // Select provider based on config
        provider = switch (cfg.type.toLowerCase().trim()) {
            case "mysql"   -> new MySQLProvider();
            case "mariadb" -> new MariaDBProvider();
            default        -> new SQLiteProvider(defaultDbPath); // "sqlite" or anything else
        };

        // Connect
        try {
            provider.connect();
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[DB] Failed to connect to {} database: {}",
                provider.getName(), e.getMessage());
            SuperwarsMain.LOGGER.error("[DB] Falling back to SQLite...");

            // Fallback to SQLite if remote DB fails. Close the failed remote
            // provider first: it may have created a pool before its connection
            // probe failed, and replacing it would otherwise leak that pool.
            if (!(provider instanceof SQLiteProvider)) {
                try { provider.close(); }
                catch (RuntimeException closeError) {
                    SuperwarsMain.LOGGER.warn("[DB] Could not close failed remote provider: {}", closeError.getMessage());
                }
                provider = new SQLiteProvider(defaultDbPath);
                try {
                    provider.connect();
                    SuperwarsMain.LOGGER.warn("[DB] Using SQLite fallback. Cross-server sync unavailable.");
                } catch (Exception fallbackEx) {
                    SuperwarsMain.LOGGER.error("[DB] FATAL: SQLite fallback also failed! {}", fallbackEx.getMessage());
                    return;
                }
            }
        }

        // Create and verify the complete schema before declaring the database usable.
        Connection schemaConnection = null;
        try {
            schemaConnection = provider.getConnection();
            PlayerStatsTable.createTable(schemaConnection);
            MpTransactionTable.createTable(schemaConnection);
            DuelHistoryTable.createTable(schemaConnection);
            QuestLogTable.createTable(schemaConnection);
            AbilityUsageTable.createTable(schemaConnection);
            ServerEventLogTable.createTable(schemaConnection);
            DatabaseSchema.verifyRequiredColumns(schemaConnection);
            DatabaseSchema.verifyCoreStatements(schemaConnection);
            SuperwarsMain.LOGGER.info("[DB] All six database tables, columns, and SQL smoke checks verified.");
        } catch (Exception e) {
            SuperwarsMain.LOGGER.error("[DB] Database schema initialization failed; disabling database: {}", e.getMessage(), e);
            provider.close();
            provider = null;
            return;
        } finally {
            // SQLiteProvider exposes one shared connection and owns its lifetime.
            if (schemaConnection != null && provider != null && !(provider instanceof SQLiteProvider)) {
                try { schemaConnection.close(); }
                catch (SQLException e) { SuperwarsMain.LOGGER.warn("[DB] Could not return schema connection: {}", e.getMessage()); }
            }
        }

        // Connect Redis (if enabled and SQL backend is multi-server capable)
        if (cfg.redisEnabled && provider.isCrossServerCapable()) {
            redisStarted = true;
            RedisSyncManager.connect();
            registerRedisHandlers();
        } else if (cfg.redisEnabled && !provider.isCrossServerCapable()) {
            SuperwarsMain.LOGGER.warn("[DB] Redis is enabled but {} doesn't support cross-server sync." +
                " Redis requires MySQL or MariaDB. Redis will be disabled.", provider.getName());
        }

        // Log startup stats
        if (ConfigManager.getDatabase().logStatsOnStartup) {
            logStartupStats();
        }

        // Schedule WAL checkpoint (SQLite only)
        if (provider instanceof SQLiteProvider) {
            ASYNC.get().scheduleAtFixedRate(() -> {
                try (Connection conn = get(); Statement s = conn.createStatement()) {
                    s.execute("PRAGMA wal_checkpoint(PASSIVE)");
                } catch (SQLException ignored) {}
            }, 5, 5, java.util.concurrent.TimeUnit.MINUTES);
        }

        boolean redisReady = redisStarted && RedisSyncManager.isReady();
        SuperwarsMain.LOGGER.info("[DB] {} database ready. Cross-server: {}. Redis sync: {}.",
            provider.getName(),
            provider.isCrossServerCapable() ? "YES" : "NO",
            redisReady ? "YES" : "NO");
    }

    private static void registerRedisHandlers() {
        // When another server updates a player's MP → invalidate local cache
        RedisSyncManager.registerHandler(RedisSyncManager.CHAN_STATS_INVALIDATE, msg -> {
            // msg = playerUuid
            try {
                RedisSyncManager.cacheDelete("stats:" + msg);
            } catch (Exception ignored) {}
        });

        // Cross-server announcements → broadcast to local server chat
        RedisSyncManager.registerHandler(RedisSyncManager.CHAN_SERVER_ANNOUNCE, msg -> {
            // Run on main server thread
            net.samplecraft.superwars.SuperwarsMain.LOGGER.info("[Redis Announce] {}", msg);
        });
    }

    public static void close() {
        synchronized (SuperwarsDatabase.class) {
            databaseClosing = true;
            ASYNC.shutdownAndAwait();
        }
        if (redisStarted) {
            RedisSyncManager.close();
            redisStarted = false;
        }
        if (provider != null) provider.close();
        provider = null;
        defaultDbPath = null;
    }

    // ── Connection access ─────────────────────────────────────────────────

    /**
     * Get a Connection from the active provider.
     * ALWAYS use try-with-resources — this returns a live connection or
     * a pool-borrowed connection depending on the backend.
     */
    public static Connection get() {
        if (provider == null || !provider.isReady()) {
            throw new IllegalStateException("[DB] Database not initialised or not ready!");
        }
        try {
            return provider.getConnection();
        } catch (SQLException e) {
            throw new RuntimeException("[DB] Failed to get connection: " + e.getMessage(), e);
        }
    }

    /** Execute a write asynchronously (fire-and-forget for low-priority writes). */
    public static void asyncWrite(Runnable task) {
        synchronized (SuperwarsDatabase.class) {
            if (databaseClosing) return;
            ASYNC.get().submit(() -> {
                try { task.run(); }
                catch (Exception e) {
                    SuperwarsMain.LOGGER.error("[DB] Async write failed: {}", e.getMessage());
                }
            });
        }
    }

    public static boolean isReady()                { return provider != null && provider.isReady(); }
    public static boolean isSQLiteBackend()         { return provider == null || provider.getDialect() == DatabaseProvider.SqlDialect.SQLITE; }
    public static boolean isRedisReady()            { return redisStarted && RedisSyncManager.isReady(); }
    public static DatabaseProvider getProvider()   { return provider; }
    public static Path getDefaultDbPath()          { return defaultDbPath; }

    // ── Startup diagnostics ────────────────────────────────────────────────

    private static void logStartupStats() {
        try (Connection conn = get();
             var stmt = conn.createStatement()) {
            var rs = stmt.executeQuery("SELECT COUNT(*) FROM player_stats");
            if (rs.next()) {
                SuperwarsMain.LOGGER.info("[DB] player_stats: {} rows", rs.getInt(1));
            }
        } catch (Exception e) {
            SuperwarsMain.LOGGER.warn("[DB] Could not read startup stats: {}", e.getMessage());
        }
    }

    /** For /superwars tps — show DB pool status. */
    public static String getStatusString() {
        if (!isReady()) return "§cNot connected";
        String base = "§a" + provider.getName();
        if (provider instanceof MySQLProvider mp) {
            base += " §8(" + mp.getPoolStats() + ")";
        }
        if (isRedisReady()) base += " §b+ Redis";
        return base;
    }
}
