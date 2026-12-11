package net.samplecraft.superwars.database.redis;

import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.DatabaseConfig;
import redis.clients.jedis.*;
import redis.clients.jedis.exceptions.JedisException;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * RedisSyncManager — real-time cross-server synchronisation via Redis Pub/Sub.
 *
 * ┌─────────────────────────────────────────────────────────────────────┐
 * │  REDIS ROLE IN SUPERWARS                                            │
 * │                                                                     │
 * │  Redis is NOT used as the primary data store. That is MySQL/MariaDB.│
 * │                                                                     │
 * │  Redis provides TWO services:                                       │
 * │                                                                     │
 * │  1. REAL-TIME PUB/SUB — instant cross-server events                │
 * │     Server A earns MP → publishes to Redis → Server B receives     │
 * │     Server A starts duel → Server B knows immediately              │
 * │     Server A changes Quirk → Server B's leaderboard updates         │
 * │                                                                     │
 * │  2. CACHE — frequently read data cached in Redis for fast access   │
 * │     Top 10 MP leaderboard cached for 30s (avoids DB query each tick)│
 * │     Player online status cached with expiry                         │
 * │                                                                     │
 * │  WITHOUT REDIS (MySQL only): Data syncs on next DB poll (60s delay)│
 * │  WITH REDIS (MySQL + Redis): Data syncs in <100ms across servers    │
 * └─────────────────────────────────────────────────────────────────────┘
 *
 * Configuration in database.json:
 * {
 *   "redis_enabled": true,
 *   "redis_host": "localhost",
 *   "redis_port": 6379,
 *   "redis_password": "",         ← empty = no auth
 *   "redis_database": 0,          ← Redis DB index (0-15)
 *   "redis_ssl": false,
 *   "redis_pool_size": 8,
 *   "redis_timeout_ms": 5000,
 *   "cache_leaderboard_seconds": 30,
 *   "cache_player_status_seconds": 60
 * }
 *
 * Redis channels used:
 *   superwars:mp_update          — player MP changed
 *   superwars:quirk_update       — player Quirk changed
 *   superwars:duel_event         — duel started/ended
 *   superwars:quest_complete     — quest completed
 *   superwars:stats_invalidate   — stats cache invalidated for a player
 *   superwars:server_announce    — cross-server announcement
 */
public class RedisSyncManager {

    // ── Connection ────────────────────────────────────────────────────────

    private static JedisPool jedisPool;
    private static JedisPubSub subscriber;
    private static Thread subscriberThread;
    private static volatile boolean ready = false;
    private static final java.util.concurrent.atomic.AtomicLong CONNECTION_GENERATION =
        new java.util.concurrent.atomic.AtomicLong();

    // Channel names
    public static final String CHAN_MP_UPDATE       = "superwars:mp_update";
    public static final String CHAN_QUIRK_UPDATE    = "superwars:quirk_update";
    public static final String CHAN_DUEL_EVENT      = "superwars:duel_event";
    public static final String CHAN_QUEST_COMPLETE  = "superwars:quest_complete";
    public static final String CHAN_STATS_INVALIDATE= "superwars:stats_invalidate";
    public static final String CHAN_SERVER_ANNOUNCE = "superwars:server_announce";
    public static final String CHAN_PARTY_UPDATE    = "superwars:party_update";

    // Registered message handlers
    private static final ConcurrentHashMap<String, Consumer<String>> HANDLERS
        = new ConcurrentHashMap<>();

    // ── Lifecycle ─────────────────────────────────────────────────────────

    public static void connect() {
        close(); // Make repeated integrated-world starts idempotent in the client JVM.
        DatabaseConfig cfg = ConfigManager.getDatabase();
        if (!cfg.redisEnabled) {
            SuperwarsMain.LOGGER.info("[Redis] Redis sync is disabled in database.json.");
            return;
        }

        try {
            JedisPoolConfig poolConfig = new JedisPoolConfig();
            poolConfig.setMaxTotal(cfg.redisPoolSize);
            poolConfig.setMinIdle(1);
            poolConfig.setMaxIdle(cfg.redisPoolSize / 2);
            poolConfig.setTestOnBorrow(true);
            poolConfig.setTestWhileIdle(true);

            String password = cfg.redisPassword == null || cfg.redisPassword.isBlank()
                ? null : cfg.redisPassword;
            // Always configure database and TLS on the pool itself. Selecting a
            // Redis DB only on the one-off health-check connection does not apply
            // to later borrowed resources (subscriber, cache, or publish calls).
            jedisPool = new JedisPool(poolConfig,
                cfg.redisHost, cfg.redisPort, cfg.redisTimeoutMs,
                password, cfg.redisDatabase, cfg.redisSsl);

            // Test connection
            try (Jedis jedis = jedisPool.getResource()) {
                jedis.ping();
                jedis.select(cfg.redisDatabase);
            }

            // Start subscriber thread
            startSubscriber(CONNECTION_GENERATION.get());
            ready = true;
            SuperwarsMain.LOGGER.info("[Redis] Connected to {}:{} (db {})",
                cfg.redisHost, cfg.redisPort, cfg.redisDatabase);

        } catch (JedisException e) {
            SuperwarsMain.LOGGER.error("[Redis] Connection failed: {}. " +
                "Cross-server sync disabled. Check redis_host/port/password in database.json.",
                e.getMessage());
            ready = false;
        }
    }

    private static void startSubscriber(long generation) {
        JedisPool pool = jedisPool;
        subscriber = new JedisPubSub() {
            @Override
            public void onMessage(String channel, String message) {
                if (!ready || generation != CONNECTION_GENERATION.get()) return;
                Consumer<String> handler = HANDLERS.get(channel);
                if (handler != null) {
                    try { handler.accept(message); }
                    catch (Exception e) {
                        SuperwarsMain.LOGGER.warn("[Redis] Handler error on {}: {}", channel, e.getMessage());
                    }
                }
            }

            @Override
            public void onSubscribe(String channel, int subscribedChannels) {
                SuperwarsMain.LOGGER.debug("[Redis] Subscribed to channel: {}", channel);
            }
        };

        JedisPubSub activeSubscriber = subscriber;
        subscriberThread = new Thread(() -> {
            try (Jedis jedis = pool.getResource()) {
                jedis.subscribe(activeSubscriber,
                    CHAN_MP_UPDATE, CHAN_QUIRK_UPDATE, CHAN_DUEL_EVENT,
                    CHAN_QUEST_COMPLETE, CHAN_STATS_INVALIDATE,
                    CHAN_SERVER_ANNOUNCE, CHAN_PARTY_UPDATE);
            } catch (JedisException e) {
                if (ready) { // Only log if we didn't intentionally close
                    SuperwarsMain.LOGGER.warn("[Redis] Subscriber disconnected: {}", e.getMessage());
                }
            }
        }, "SuperwarsRedis-Subscriber");
        subscriberThread.setDaemon(true);
        subscriberThread.start();
    }

    public static void close() {
        ready = false;
        CONNECTION_GENERATION.incrementAndGet();
        JedisPubSub activeSubscriber = subscriber;
        Thread activeThread = subscriberThread;
        JedisPool activePool = jedisPool;

        if (activeSubscriber != null && activeSubscriber.isSubscribed()) {
            try { activeSubscriber.unsubscribe(); } catch (Exception ignored) {}
        }
        if (activeThread != null && activeThread != Thread.currentThread()) {
            activeThread.interrupt();
            try { activeThread.join(2_000); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        if (activePool != null && !activePool.isClosed()) {
            activePool.close();
            SuperwarsMain.LOGGER.info("[Redis] Connection pool closed.");
        }
        if (activeThread != null && activeThread.isAlive()) activeThread.interrupt();
        subscriber = null;
        subscriberThread = null;
        jedisPool = null;
        HANDLERS.clear();
    }

    // ── Publish helpers ───────────────────────────────────────────────────

    /** Publish a message to a Redis channel. Returns true if published. */
    public static boolean publish(String channel, String message) {
        if (!ready) return false;
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.publish(channel, message);
            return true;
        } catch (JedisException e) {
            SuperwarsMain.LOGGER.warn("[Redis] Publish failed on {}: {}", channel, e.getMessage());
            return false;
        }
    }

    // ── Typed event publishers ────────────────────────────────────────────

    /** Notify all servers that a player's MP changed. */
    public static void publishMpUpdate(UUID playerUuid, String playerName, int newMp) {
        publish(CHAN_MP_UPDATE, playerUuid + ":" + playerName + ":" + newMp);
    }

    /** Notify all servers that a player's Quirk changed. */
    public static void publishQuirkUpdate(UUID playerUuid, String quirkId, int level) {
        publish(CHAN_QUIRK_UPDATE, playerUuid + ":" + quirkId + ":" + level);
    }

    /** Notify all servers of a duel event. */
    public static void publishDuelEvent(String type, String p1Name, String p2Name, String result) {
        publish(CHAN_DUEL_EVENT, type + ":" + p1Name + ":" + p2Name + ":" + result);
    }

    /** Notify all servers of a quest completion. */
    public static void publishQuestComplete(UUID playerUuid, String questId, int mpReward) {
        publish(CHAN_QUEST_COMPLETE, playerUuid + ":" + questId + ":" + mpReward);
    }

    /** Tell all servers to invalidate cached stats for a player. */
    public static void publishStatsInvalidate(UUID playerUuid) {
        publish(CHAN_STATS_INVALIDATE, playerUuid.toString());
    }

    /** Broadcast an announcement to all servers. */
    public static void publishAnnouncement(String message) {
        publish(CHAN_SERVER_ANNOUNCE, message);
    }

    // ── Cache helpers ─────────────────────────────────────────────────────

    /** Cache a value in Redis with an expiry (seconds). */
    public static void cacheSet(String key, String value, int ttlSeconds) {
        if (!ready) return;
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.setex("superwars:" + key, ttlSeconds, value);
        } catch (JedisException e) {
            SuperwarsMain.LOGGER.warn("[Redis] Cache set failed for {}: {}", key, e.getMessage());
        }
    }

    /** Get a cached value. Returns null if not present or expired. */
    public static String cacheGet(String key) {
        if (!ready) return null;
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.get("superwars:" + key);
        } catch (JedisException e) {
            SuperwarsMain.LOGGER.warn("[Redis] Cache get failed for {}: {}", key, e.getMessage());
            return null;
        }
    }

    /** Invalidate a cached key. */
    public static void cacheDelete(String key) {
        if (!ready) return;
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.del("superwars:" + key);
        } catch (JedisException ignored) {}
    }

    // ── Handler registration ──────────────────────────────────────────────

    /** Register a handler for messages on a specific channel. */
    public static void registerHandler(String channel, Consumer<String> handler) {
        HANDLERS.put(channel, handler);
    }

    // ── Status ────────────────────────────────────────────────────────────

    public static boolean isReady()          { return ready; }
    public static boolean isEnabled()        { return ConfigManager.getDatabase().redisEnabled; }
}
