package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * database.json — Database backend selection and connection configuration.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  QUICK START GUIDE
 * ════════════════════════════════════════════════════════════════════════
 *
 *  SINGLE SERVER / SINGLEPLAYER (default):
 *    { "type": "sqlite" }
 *    → Uses world/data/superwars.db, zero setup required.
 *
 *  MULTI-SERVER NETWORK with MySQL:
 *    { "type": "mysql", "host": "your-db-host", "port": 3306,
 *      "database": "superwars", "username": "sw_user", "password": "pw" }
 *    → All servers share one database. Data syncs automatically.
 *
 *  MULTI-SERVER NETWORK with MariaDB (recommended):
 *    { "type": "mariadb", "host": "your-db-host", "port": 3306,
 *      "database": "superwars", "username": "sw_user", "password": "pw" }
 *
 *  + REAL-TIME SYNC with Redis (on top of MySQL/MariaDB):
 *    { "type": "mariadb", ...,
 *      "redis_enabled": true, "redis_host": "your-redis-host" }
 *    → Events (MP updates, duels, Quirk changes) sync in <100ms across all servers.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  DATABASE TYPE COMPARISON
 * ════════════════════════════════════════════════════════════════════════
 *
 *  Type      │ Multi-server │ Setup        │ Best for
 *  ──────────┼──────────────┼──────────────┼─────────────────────────────
 *  sqlite    │ ❌ No        │ Zero         │ Singleplayer, single server
 *  mysql     │ ✅ Yes       │ MySQL server │ BungeeCord/Velocity networks
 *  mariadb   │ ✅ Yes       │ MariaDB srv  │ Networks (better than MySQL)
 *  + redis   │ ✅ Sync      │ Redis server │ Real-time events (optional add-on)
 *
 * ════════════════════════════════════════════════════════════════════════
 */
public class DatabaseConfig {

    // ════════════════════════════════════════════════════════════════════
    //  BACKEND SELECTION
    // ════════════════════════════════════════════════════════════════════

    /**
     * Database type. One of: "sqlite", "mysql", "mariadb"
     * Default: "sqlite"
     */
    @SerializedName("type")
    public String type = "sqlite";

    // ════════════════════════════════════════════════════════════════════
    //  SQLite OPTIONS (only used when type = "sqlite")
    // ════════════════════════════════════════════════════════════════════

    /**
     * Custom SQLite file path. Leave blank for default:
     *   <world_folder>/data/superwars.db
     *
     * Use absolute path to share between instances (not recommended for SQLite —
     * use MySQL/MariaDB for multi-server sharing instead).
     */
    @SerializedName("sqlite_path")
    public String sqlitePath = "";

    /**
     * SQLite journal mode. WAL recommended for servers.
     * Options: WAL, DELETE, MEMORY
     */
    @SerializedName("journal_mode")
    public String journalMode = "WAL";

    /**
     * SQLite synchronous mode.
     * Options: FULL (safest), NORMAL (recommended), OFF (fastest but risky)
     */
    @SerializedName("synchronous_mode")
    public String synchronousMode = "NORMAL";

    /** SQLite page cache size in KB. Default: 4000 (~4 MB). */
    @SerializedName("cache_size_kb")
    public int cacheSizeKb = 4000;

    // ════════════════════════════════════════════════════════════════════
    //  MySQL / MariaDB OPTIONS (used when type = "mysql" or "mariadb")
    // ════════════════════════════════════════════════════════════════════

    /**
     * Database server hostname or IP.
     * For MariaDB Galera Cluster, use comma-separated: "node1,node2,node3"
     */
    @SerializedName("host")
    public String host = "localhost";

    /** Database server port. MySQL default: 3306. MariaDB default: 3306. */
    @SerializedName("port")
    public int port = 3306;

    /** Database name. Must be created beforehand. Default: "superwars". */
    @SerializedName("database")
    public String database = "superwars";

    /** Database user. Should have full access to the superwars database. */
    @SerializedName("username")
    public String username = "superwars_user";

    /** Database password. Never commit this to version control! */
    @SerializedName("password")
    public String password = "change_me";

    /**
     * Enable SSL/TLS for database connection.
     * Set true for production servers with a valid SSL certificate.
     */
    @SerializedName("ssl_enabled")
    public boolean sslEnabled = false;

    // ── HikariCP Connection Pool ──────────────────────────────────────────

    /**
     * Maximum number of connections in the HikariCP pool.
     * Rule of thumb: (server_cores * 2) + disk_spindle_count
     * Default: 10. Range: 2–50.
     */
    @SerializedName("pool_max_size")
    public int poolMaxSize = 10;

    /**
     * Maximum milliseconds to wait for a connection from the pool.
     * If exceeded, an exception is thrown. Default: 30000 (30s).
     */
    @SerializedName("connection_timeout_ms")
    public int connectionTimeoutMs = 30000;

    /**
     * How long (ms) a connection can be idle in the pool before being closed.
     * Default: 600000 (10 minutes).
     */
    @SerializedName("idle_timeout_ms")
    public int idleTimeoutMs = 600000;

    /**
     * Maximum lifetime of a connection in the pool before being recycled.
     * Should be less than the database's wait_timeout setting.
     * Default: 1800000 (30 minutes).
     */
    @SerializedName("max_lifetime_ms")
    public int maxLifetimeMs = 1800000;

    // ════════════════════════════════════════════════════════════════════
    //  REDIS OPTIONS (real-time cross-server sync, optional)
    // ════════════════════════════════════════════════════════════════════

    /**
     * Enable Redis for real-time cross-server synchronisation.
     *
     * REQUIRES: MySQL or MariaDB as the primary database type.
     *           Redis alone cannot store all mod data (it's key-value only).
     *
     * What Redis provides:
     *   • MP updates sync across servers in <100ms (not 60s)
     *   • Duel events visible on all servers instantly
     *   • Quirk changes broadcast to all servers
     *   • Leaderboard caching (reduces DB load by 90%)
     *
     * Default: false (only enable if you have a Redis server AND MySQL/MariaDB)
     */
    @SerializedName("redis_enabled")
    public boolean redisEnabled = false;

    /** Redis server hostname. Default: "localhost". */
    @SerializedName("redis_host")
    public String redisHost = "localhost";

    /** Redis server port. Default: 6379. */
    @SerializedName("redis_port")
    public int redisPort = 6379;

    /**
     * Redis AUTH password. Leave blank if Redis has no password set.
     * Set password in redis.conf: requirepass your_password
     */
    @SerializedName("redis_password")
    public String redisPassword = "";

    /**
     * Redis database index (0–15). Use different indexes for different
     * server networks sharing the same Redis instance. Default: 0.
     */
    @SerializedName("redis_database")
    public int redisDatabase = 0;

    /** Enable SSL/TLS for Redis connection. Default: false. */
    @SerializedName("redis_ssl")
    public boolean redisSsl = false;

    /** Maximum Redis connection pool size. Default: 8. */
    @SerializedName("redis_pool_size")
    public int redisPoolSize = 8;

    /** Redis connection timeout in ms. Default: 5000. */
    @SerializedName("redis_timeout_ms")
    public int redisTimeoutMs = 5000;

    // ── Redis cache TTLs ──────────────────────────────────────────────────

    /**
     * How many seconds to cache the MP leaderboard in Redis.
     * Higher = less DB queries, slightly stale data. Default: 30.
     */
    @SerializedName("cache_leaderboard_seconds")
    public int cacheLeaderboardSeconds = 30;

    /**
     * How many seconds to cache individual player stats in Redis.
     * Default: 60 seconds.
     */
    @SerializedName("cache_player_stats_seconds")
    public int cachePlayerStatsSeconds = 60;

    // ════════════════════════════════════════════════════════════════════
    //  WRITE BEHAVIOUR (all backends)
    // ════════════════════════════════════════════════════════════════════

    /**
     * How often (ticks) dirty stats are flushed to the database.
     * Lower = more I/O. Higher = more data risk on crash.
     * Default: 1200 (60 seconds). Range: 200–12000.
     */
    @SerializedName("flush_interval_ticks")
    public int flushIntervalTicks = 1200;

    /**
     * Whether to write non-critical data asynchronously.
     * true = background thread (recommended). false = blocks server tick.
     */
    @SerializedName("async_writes")
    public boolean asyncWrites = true;

    // ════════════════════════════════════════════════════════════════════
    //  BACKUP (SQLite only — MySQL/MariaDB should use DB-level backups)
    // ════════════════════════════════════════════════════════════════════

    /**
     * Enable automatic SQLite backup. Ignored for MySQL/MariaDB.
     * Backups saved to: <world>/data/superwars_backups/
     */
    @SerializedName("auto_backup_enabled")
    public boolean autoBackupEnabled = true;

    /** Backup interval in real hours. Default: 24 (daily). */
    @SerializedName("backup_interval_hours")
    public int backupIntervalHours = 24;

    /** Maximum backup files to keep (older ones deleted). Default: 7. */
    @SerializedName("max_backups_to_keep")
    public int maxBackupsToKeep = 7;

    // ════════════════════════════════════════════════════════════════════
    //  RETENTION
    // ════════════════════════════════════════════════════════════════════

    /** Max MP transaction records per player. Default: 200. */
    @SerializedName("max_mp_transactions_per_player")
    public int maxMpTransactionsPerPlayer = 200;

    /** Max duel history entries per player. Default: 50. */
    @SerializedName("max_duel_history_per_player")
    public int maxDuelHistoryPerPlayer = 50;

    /** Days of quest log to retain. 0 = keep forever. Default: 30. */
    @SerializedName("quest_log_retention_days")
    public int questLogRetentionDays = 30;

    // ════════════════════════════════════════════════════════════════════
    //  DIAGNOSTICS
    // ════════════════════════════════════════════════════════════════════

    /** Log queries slower than this many ms. 0 = disabled. Default: 100. */
    @SerializedName("slow_query_log_ms")
    public int slowQueryLogMs = 100;

    /** Print table row counts to log on startup. Default: true. */
    @SerializedName("log_stats_on_startup")
    public boolean logStatsOnStartup = true;

    // Legacy field (kept for backward compat — maps to sqlite_path)
    @SerializedName("custom_db_path")
    public String customDbPath = "";
}
