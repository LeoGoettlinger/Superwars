package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;

import java.sql.*;
import java.util.*;

/**
 * PlayerStatsTable — the core player statistics table.
 *
 * Schema (SQLite):
 * ┌─────────────────────────────────────────────────────────┐
 * │ player_stats                                            │
 * ├─────────────┬──────────┬─────────────────────────────── │
 * │ uuid        │ TEXT PK  │ Player UUID (canonical form)   │
 * │ username    │ TEXT     │ Last known username             │
 * │ first_seen  │ INTEGER  │ Unix timestamp (ms)             │
 * │ last_seen   │ INTEGER  │ Unix timestamp (ms)             │
 * │ playtime_s  │ INTEGER  │ Total playtime in seconds       │
 * │─────────────┼──────────┼─────────────────────────────── │
 * │ quirk_id    │ TEXT     │ Current Quirk ID                │
 * │ quirk_level │ INTEGER  │ Current Quirk Level (1-10)      │
 * │ magic_points│ INTEGER  │ Current MP                      │
 * │─────────────┼──────────┼─────────────────────────────── │
 * │ quests_done │ INTEGER  │ Total quests completed           │
 * │ streak_best │ INTEGER  │ Best daily streak ever          │
 * │ mp_earned   │ INTEGER  │ Total MP ever earned            │
 * │ mp_spent    │ INTEGER  │ Total MP ever spent             │
 * │─────────────┼──────────┼─────────────────────────────── │
 * │ ability_uses│ INTEGER  │ Total ability activations       │
 * │ kills       │ INTEGER  │ Total mob kills via Quirk       │
 * │ boss_kills  │ INTEGER  │ Elder Guardian + Warden kills   │
 * │ total_dmg   │ REAL     │ Total Quirk damage dealt (♥)   │
 * │ peak_dmg    │ REAL     │ Highest single Quirk hit (♥)   │
 * │─────────────┼──────────┼─────────────────────────────── │
 * │ duel_wins   │ INTEGER  │ Total duel wins                 │
 * │ duel_losses │ INTEGER  │ Total duel losses               │
 * │ duel_draws  │ INTEGER  │ Total duel draws                │
 * │ duel_elo    │ INTEGER  │ Current ELO rating              │
 * │ duel_streak │ INTEGER  │ Current win streak              │
 * │ duel_best   │ INTEGER  │ Best win streak                 │
 * │─────────────┼──────────┼─────────────────────────────── │
 * │ domains_used│ INTEGER  │ Domain Expansion activations    │
 * │ quirk_assigns│INTEGER  │ Times Quirk has been reassigned │
 * │ mana_max    │ REAL     │ Current max Mana                │
 * │ mana_pool   │ INTEGER  │ Pool upgrade level              │
 * │ ua_unlocked │ INTEGER  │ Universal Abilities unlocked    │
 * └─────────────┴──────────┴─────────────────────────────── │
 */
public class PlayerStatsTable {

    // SQL identifiers cannot be parameterized, so every dynamic column must
    // be selected from a strict allowlist (including client-originated requests).
    private static final Set<String> INCREMENT_COLUMNS = Set.of(
        "playtime_s", "ability_uses", "kills", "boss_kills", "total_dmg", "quests_done",
        "mp_earned", "mp_spent", "domains_used", "quirk_assigns");
    private static final Set<String> PEAK_COLUMNS = Set.of("peak_dmg");
    private static final Set<String> RANK_COLUMNS = Set.of(
        "magic_points", "duel_elo", "kills", "quests_done", "total_dmg", "ability_uses");
    private static final Set<String> LEADERBOARD_COLUMNS = Set.of(
        "magic_points", "duel_elo", "kills", "quests_done", "total_dmg", "playtime_s", "ability_uses");

    static boolean isIncrementColumnAllowed(String column) {
        return column != null && INCREMENT_COLUMNS.contains(column);
    }

    static boolean isPeakColumnAllowed(String column) {
        return column != null && PEAK_COLUMNS.contains(column);
    }

    static boolean isRankColumnAllowed(String column) {
        return column != null && RANK_COLUMNS.contains(column);
    }

    static boolean isLeaderboardColumnAllowed(String column) {
        return column != null && LEADERBOARD_COLUMNS.contains(column);
    }

    static int safeLeaderboardLimit(int limit) {
        return limit <= 0 ? 0 : Math.min(limit, 100);
    }

    // ── Table creation ────────────────────────────────────────────────────

    public static void createTable(Connection conn) throws SQLException {
        boolean sqlite = DatabaseSchema.isSQLite(conn);
        String sql = sqlite ? """
            CREATE TABLE IF NOT EXISTS player_stats (
                uuid TEXT PRIMARY KEY, username TEXT NOT NULL DEFAULT '',
                first_seen INTEGER NOT NULL DEFAULT 0, last_seen INTEGER NOT NULL DEFAULT 0,
                playtime_s INTEGER NOT NULL DEFAULT 0, quirk_id TEXT NOT NULL DEFAULT '',
                quirk_level INTEGER NOT NULL DEFAULT 1, magic_points INTEGER NOT NULL DEFAULT 0,
                quests_done INTEGER NOT NULL DEFAULT 0, streak_best INTEGER NOT NULL DEFAULT 0,
                mp_earned INTEGER NOT NULL DEFAULT 0, mp_spent INTEGER NOT NULL DEFAULT 0,
                ability_uses INTEGER NOT NULL DEFAULT 0, kills INTEGER NOT NULL DEFAULT 0,
                boss_kills INTEGER NOT NULL DEFAULT 0, total_dmg REAL NOT NULL DEFAULT 0,
                peak_dmg REAL NOT NULL DEFAULT 0, duel_wins INTEGER NOT NULL DEFAULT 0,
                duel_losses INTEGER NOT NULL DEFAULT 0, duel_draws INTEGER NOT NULL DEFAULT 0,
                duel_elo INTEGER NOT NULL DEFAULT 1000, duel_streak INTEGER NOT NULL DEFAULT 0,
                duel_best INTEGER NOT NULL DEFAULT 0, domains_used INTEGER NOT NULL DEFAULT 0,
                quirk_assigns INTEGER NOT NULL DEFAULT 0, mana_max REAL NOT NULL DEFAULT 100,
                mana_pool_lv INTEGER NOT NULL DEFAULT 0, ua_unlocked INTEGER NOT NULL DEFAULT 0
            )
            """ : """
            CREATE TABLE IF NOT EXISTS player_stats (
                uuid VARCHAR(36) PRIMARY KEY, username VARCHAR(64) NOT NULL DEFAULT '',
                first_seen BIGINT NOT NULL DEFAULT 0, last_seen BIGINT NOT NULL DEFAULT 0,
                playtime_s BIGINT NOT NULL DEFAULT 0, quirk_id VARCHAR(128) NOT NULL DEFAULT '',
                quirk_level INT NOT NULL DEFAULT 1, magic_points INT NOT NULL DEFAULT 0,
                quests_done INT NOT NULL DEFAULT 0, streak_best INT NOT NULL DEFAULT 0,
                mp_earned INT NOT NULL DEFAULT 0, mp_spent INT NOT NULL DEFAULT 0,
                ability_uses INT NOT NULL DEFAULT 0, kills INT NOT NULL DEFAULT 0,
                boss_kills INT NOT NULL DEFAULT 0, total_dmg DOUBLE NOT NULL DEFAULT 0,
                peak_dmg DOUBLE NOT NULL DEFAULT 0, duel_wins INT NOT NULL DEFAULT 0,
                duel_losses INT NOT NULL DEFAULT 0, duel_draws INT NOT NULL DEFAULT 0,
                duel_elo INT NOT NULL DEFAULT 1000, duel_streak INT NOT NULL DEFAULT 0,
                duel_best INT NOT NULL DEFAULT 0, domains_used INT NOT NULL DEFAULT 0,
                quirk_assigns INT NOT NULL DEFAULT 0, mana_max DOUBLE NOT NULL DEFAULT 100,
                mana_pool_lv INT NOT NULL DEFAULT 0, ua_unlocked INT NOT NULL DEFAULT 0
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;
        try (Statement s = conn.createStatement()) {
            s.execute(sql);
        }
        DatabaseSchema.createIndexIfMissing(conn, "idx_mp", "player_stats", "magic_points DESC");
        DatabaseSchema.createIndexIfMissing(conn, "idx_elo", "player_stats", "duel_elo DESC");
        DatabaseSchema.createIndexIfMissing(conn, "idx_kills", "player_stats", "kills DESC");
        DatabaseSchema.createIndexIfMissing(conn, "idx_quests", "player_stats", "quests_done DESC");
    }

    // ── Upsert (insert or update) ─────────────────────────────────────────

    /**
     * Write a complete PlayerStatsRow to the database.
     * Uses INSERT OR REPLACE for atomic upsert.
     */
    public static void upsert(PlayerStatsRow row) {
        if (!SuperwarsDatabase.isReady()) return;
        String updateClause = SuperwarsDatabase.isSQLiteBackend() ? """
            ON CONFLICT(uuid) DO UPDATE SET
                username=excluded.username, last_seen=excluded.last_seen,
                playtime_s=excluded.playtime_s, quirk_id=excluded.quirk_id,
                quirk_level=excluded.quirk_level, magic_points=excluded.magic_points,
                quests_done=excluded.quests_done, streak_best=excluded.streak_best,
                mp_earned=excluded.mp_earned, mp_spent=excluded.mp_spent,
                ability_uses=excluded.ability_uses, kills=excluded.kills,
                boss_kills=excluded.boss_kills, total_dmg=excluded.total_dmg,
                peak_dmg=excluded.peak_dmg, duel_wins=excluded.duel_wins,
                duel_losses=excluded.duel_losses, duel_draws=excluded.duel_draws,
                duel_elo=excluded.duel_elo, duel_streak=excluded.duel_streak,
                duel_best=excluded.duel_best, domains_used=excluded.domains_used,
                quirk_assigns=excluded.quirk_assigns, mana_max=excluded.mana_max,
                mana_pool_lv=excluded.mana_pool_lv, ua_unlocked=excluded.ua_unlocked
            """ : """
            ON DUPLICATE KEY UPDATE
                username=VALUES(username), last_seen=VALUES(last_seen),
                playtime_s=VALUES(playtime_s), quirk_id=VALUES(quirk_id),
                quirk_level=VALUES(quirk_level), magic_points=VALUES(magic_points),
                quests_done=VALUES(quests_done), streak_best=VALUES(streak_best),
                mp_earned=VALUES(mp_earned), mp_spent=VALUES(mp_spent),
                ability_uses=VALUES(ability_uses), kills=VALUES(kills),
                boss_kills=VALUES(boss_kills), total_dmg=VALUES(total_dmg),
                peak_dmg=VALUES(peak_dmg), duel_wins=VALUES(duel_wins),
                duel_losses=VALUES(duel_losses), duel_draws=VALUES(duel_draws),
                duel_elo=VALUES(duel_elo), duel_streak=VALUES(duel_streak),
                duel_best=VALUES(duel_best), domains_used=VALUES(domains_used),
                quirk_assigns=VALUES(quirk_assigns), mana_max=VALUES(mana_max),
                mana_pool_lv=VALUES(mana_pool_lv), ua_unlocked=VALUES(ua_unlocked)
            """;
        String sql = """
            INSERT INTO player_stats (
                uuid, username, first_seen, last_seen, playtime_s,
                quirk_id, quirk_level, magic_points,
                quests_done, streak_best, mp_earned, mp_spent,
                ability_uses, kills, boss_kills, total_dmg, peak_dmg,
                duel_wins, duel_losses, duel_draws, duel_elo, duel_streak, duel_best,
                domains_used, quirk_assigns, mana_max, mana_pool_lv, ua_unlocked
            ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """ + updateClause;
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1,  row.uuid);
            ps.setString(2,  row.username);
            ps.setLong(3,    row.firstSeen);
            ps.setLong(4,    row.lastSeen);
            ps.setLong(5,    row.playtimeSeconds);
            ps.setString(6,  row.quirkId);
            ps.setInt(7,     row.quirkLevel);
            ps.setInt(8,     row.magicPoints);
            ps.setInt(9,     row.questsDone);
            ps.setInt(10,    row.streakBest);
            ps.setInt(11,    row.mpEarned);
            ps.setInt(12,    row.mpSpent);
            ps.setInt(13,    row.abilityUses);
            ps.setInt(14,    row.kills);
            ps.setInt(15,    row.bossKills);
            ps.setDouble(16, row.totalDmg);
            ps.setDouble(17, row.peakDmg);
            ps.setInt(18,    row.duelWins);
            ps.setInt(19,    row.duelLosses);
            ps.setInt(20,    row.duelDraws);
            ps.setInt(21,    row.duelElo);
            ps.setInt(22,    row.duelStreak);
            ps.setInt(23,    row.duelBest);
            ps.setInt(24,    row.domainsUsed);
            ps.setInt(25,    row.quirkAssigns);
            ps.setDouble(26, row.manaMax);
            ps.setInt(27,    row.manaPoolLevel);
            ps.setInt(28,    row.uaUnlocked);
            ps.executeUpdate();
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] Failed to upsert player stats for {}: {}", row.uuid, e.getMessage());
        }
    }

    // ── Increment helpers (atomic SQL increments) ─────────────────────────

    public static boolean increment(String uuid, String column, long amount) {
        if (!isIncrementColumnAllowed(column)) {
            SuperwarsMain.LOGGER.warn("[DB] Rejected increment for unsupported player stats column: {}", column);
            return false;
        }
        if (amount == 0) return true;
        if (!SuperwarsDatabase.isReady()) return false;
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(
                "UPDATE player_stats SET " + column + " = " + column + " + ? WHERE uuid = ?")) {
            ps.setLong(1, amount);
            ps.setString(2, uuid);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] Increment failed on {} for {}: {}", column, uuid, e.getMessage());
            return false;
        }
    }

    public static boolean updatePeak(String uuid, String column, double newValue) {
        if (!isPeakColumnAllowed(column)) {
            SuperwarsMain.LOGGER.warn("[DB] Rejected peak update for unsupported player stats column: {}", column);
            return false;
        }
        if (!Double.isFinite(newValue) || newValue < 0) return false;
        if (!SuperwarsDatabase.isReady()) return false;
        String maxExpression = SuperwarsDatabase.isSQLiteBackend()
            ? "MAX(" + column + ", ?)"
            : "GREATEST(" + column + ", ?)";
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(
                "UPDATE player_stats SET " + column + " = " + maxExpression + " WHERE uuid = ?")) {
            ps.setDouble(1, newValue);
            ps.setString(2, uuid);
            if (ps.executeUpdate() > 0) return true;
            try (PreparedStatement exists = conn.prepareStatement(
                    "SELECT 1 FROM player_stats WHERE uuid = ?")) {
                exists.setString(1, uuid);
                try (ResultSet result = exists.executeQuery()) {
                    return result.next();
                }
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] Peak update failed on {} for {}: {}", column, uuid, e.getMessage());
            return false;
        }
    }

    // ── Read ──────────────────────────────────────────────────────────────

    public static Optional<PlayerStatsRow> get(String uuid) {
        if (!SuperwarsDatabase.isReady()) return Optional.empty();
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM player_stats WHERE uuid = ?")) {
            ps.setString(1, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(PlayerStatsRow.fromResultSet(rs));
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] Failed to read player stats for {}: {}", uuid, e.getMessage());
        }
        return Optional.empty();
    }

    // ── Leaderboard queries ───────────────────────────────────────────────

    public static List<PlayerStatsRow> getTopBy(String column, int limit) {
        List<PlayerStatsRow> result = new ArrayList<>();
        int safeLimit = safeLeaderboardLimit(limit);
        if (!isLeaderboardColumnAllowed(column) || safeLimit == 0) return result;
        if (!SuperwarsDatabase.isReady()) return result;
        String sql = "SELECT * FROM player_stats ORDER BY " + column + " DESC LIMIT ?";
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(PlayerStatsRow.fromResultSet(rs));
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] Leaderboard query failed for {}: {}", column, e.getMessage());
        }
        return result;
    }

    /** Get rank of a player by a column (1-based). */
    public static int getRank(String uuid, String column) {
        if (!isRankColumnAllowed(column)) return -1;
        if (!SuperwarsDatabase.isReady()) return -1;
        String sql = "SELECT COUNT(*)+1 AS player_rank FROM player_stats WHERE " + column + " > " +
            "(SELECT " + column + " FROM player_stats WHERE uuid=?)";
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("player_rank");
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] Rank query failed: {}", e.getMessage());
        }
        return -1;
    }

    /** Count of total players in the database. */
    public static int getTotalPlayers() {
        if (!SuperwarsDatabase.isReady()) return 0;
        try (Connection conn = SuperwarsDatabase.get();
             Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM player_stats")) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] Total players query failed: {}", e.getMessage());
        }
        return 0;
    }

    /** Server-wide aggregate totals for admin stats. */
    public static Map<String, Object> getAggregates() {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!SuperwarsDatabase.isReady()) return result;
        String sql = """
            SELECT
                COUNT(*) AS total_players,
                SUM(quests_done) AS total_quests,
                SUM(mp_earned) AS total_mp_earned,
                SUM(ability_uses) AS total_ability_uses,
                SUM(kills) AS total_kills,
                SUM(boss_kills) AS total_boss_kills,
                SUM(duel_wins+duel_losses+duel_draws) AS total_duels,
                SUM(domains_used) AS total_domains,
                MAX(peak_dmg) AS server_peak_dmg,
                MAX(duel_elo) AS server_peak_elo,
                AVG(duel_elo) AS avg_elo
            FROM player_stats
            """;
        try (Connection conn = SuperwarsDatabase.get();
             Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery(sql)) {
            if (rs.next()) {
                result.put("total_players",   rs.getInt("total_players"));
                result.put("total_quests",    rs.getLong("total_quests"));
                result.put("total_mp_earned", rs.getLong("total_mp_earned"));
                result.put("total_abilities", rs.getLong("total_ability_uses"));
                result.put("total_kills",     rs.getLong("total_kills"));
                result.put("total_boss_kills",rs.getLong("total_boss_kills"));
                result.put("total_duels",     rs.getLong("total_duels"));
                result.put("total_domains",   rs.getLong("total_domains"));
                result.put("server_peak_dmg", rs.getDouble("server_peak_dmg"));
                result.put("server_peak_elo", rs.getInt("server_peak_elo"));
                result.put("avg_elo",         (int)rs.getDouble("avg_elo"));
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] Aggregate query failed: {}", e.getMessage());
        }
        return result;
    }

    // ── Ensure player row exists ──────────────────────────────────────────

    public static void ensureExists(String uuid, String username) {
        if (!SuperwarsDatabase.isReady()) return;
        String insert = SuperwarsDatabase.isSQLiteBackend()
            ? "INSERT OR IGNORE INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?)"
            : "INSERT IGNORE INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?)";
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(insert)) {
            long now = System.currentTimeMillis();
            ps.setString(1, uuid);
            ps.setString(2, username);
            ps.setLong(3, now);
            ps.setLong(4, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] ensureExists failed for {}: {}", uuid, e.getMessage());
        }
    }
}
