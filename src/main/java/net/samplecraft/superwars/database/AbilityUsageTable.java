package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;

import java.sql.*;
import java.util.*;

/**
 * AbilityUsageTable — tracks how often each ability is used per player.
 * Useful for /stats admin to see favourite abilities and playstyle analysis.
 */
public class AbilityUsageTable {

    public static void createTable(Connection conn) throws SQLException {
        boolean sqlite = DatabaseSchema.isSQLite(conn);
        String sql = sqlite ? """
            CREATE TABLE IF NOT EXISTS ability_usage (
                uuid TEXT NOT NULL, ability_id TEXT NOT NULL, uses INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY (uuid, ability_id)
            )
            """ : """
            CREATE TABLE IF NOT EXISTS ability_usage (
                uuid VARCHAR(36) NOT NULL, ability_id VARCHAR(128) NOT NULL, uses INT NOT NULL DEFAULT 1,
                PRIMARY KEY (uuid, ability_id)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;
        try (Statement s = conn.createStatement()) { s.execute(sql); }
        DatabaseSchema.createIndexIfMissing(conn, "idx_au_uuid", "ability_usage", "uuid, uses DESC");
    }

    public static void increment(String uuid, String abilityId) {
        if (!SuperwarsDatabase.isReady()) return;
        SuperwarsDatabase.asyncWrite(() -> {
            String upsert = SuperwarsDatabase.isSQLiteBackend()
                ? "INSERT INTO ability_usage (uuid, ability_id, uses) VALUES (?,?,1) "
                    + "ON CONFLICT(uuid, ability_id) DO UPDATE SET uses = uses + 1"
                : "INSERT INTO ability_usage (uuid, ability_id, uses) VALUES (?,?,1) "
                    + "ON DUPLICATE KEY UPDATE uses = uses + 1";
            try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(upsert)) {
                ps.setString(1, uuid);
                ps.setString(2, abilityId);
                ps.executeUpdate();
            } catch (SQLException e) {
                SuperwarsMain.LOGGER.warn("[DB] ability_usage increment failed: {}", e.getMessage());
            }
        });
    }

    /** Get top N most-used abilities for a player. */
    public static List<Map.Entry<String, Integer>> getTopAbilities(String uuid, int limit) {
        List<Map.Entry<String, Integer>> result = new ArrayList<>();
        if (!SuperwarsDatabase.isReady()) return result;
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(
                "SELECT ability_id, uses FROM ability_usage WHERE uuid=? ORDER BY uses DESC LIMIT ?")) {
            ps.setString(1, uuid);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    result.add(Map.entry(rs.getString("ability_id"), rs.getInt("uses")));
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] ability_usage query failed: {}", e.getMessage());
        }
        return result;
    }

    /** Most used ability across all players (server-wide). */
    public static Map.Entry<String, Long> getMostUsedGlobal() {
        if (!SuperwarsDatabase.isReady()) return null;
        try (Connection conn = SuperwarsDatabase.get();
             Statement s = conn.createStatement();
             ResultSet rs = s.executeQuery(
                 "SELECT ability_id, SUM(uses) AS total FROM ability_usage GROUP BY ability_id ORDER BY total DESC LIMIT 1")) {
            if (rs.next()) return Map.entry(rs.getString("ability_id"), rs.getLong("total"));
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.warn("[DB] global ability query failed: {}", e.getMessage());
        }
        return null;
    }
}
