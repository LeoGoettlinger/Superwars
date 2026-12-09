package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;

import java.sql.*;
import java.util.*;

/**
 * DuelHistoryTable — full duel-by-duel record.
 *
 * Schema:
 *   id             INTEGER PK AUTOINCREMENT
 *   winner_uuid    TEXT
 *   winner_name    TEXT
 *   loser_uuid     TEXT
 *   loser_name     TEXT
 *   is_draw        INTEGER  (0 or 1)
 *   duration_s     INTEGER  Duration in seconds
 *   winner_mp      INTEGER  MP awarded to winner
 *   loser_mp       INTEGER  MP awarded to loser
 *   winner_elo_delta INTEGER ELO change for winner
 *   loser_elo_delta  INTEGER ELO change for loser
 *   peak_dmg       REAL     Highest single hit in the duel
 *   timestamp      INTEGER  Unix ms
 */
public class DuelHistoryTable {

    public static void createTable(Connection conn) throws SQLException {
        boolean sqlite = DatabaseSchema.isSQLite(conn);
        String sql = sqlite ? """
            CREATE TABLE IF NOT EXISTS duel_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT, winner_uuid TEXT NOT NULL, winner_name TEXT NOT NULL,
                loser_uuid TEXT NOT NULL, loser_name TEXT NOT NULL, is_draw INTEGER NOT NULL DEFAULT 0,
                duration_s INTEGER NOT NULL DEFAULT 0, winner_mp INTEGER NOT NULL DEFAULT 0,
                loser_mp INTEGER NOT NULL DEFAULT 0, winner_elo_delta INTEGER NOT NULL DEFAULT 0,
                loser_elo_delta INTEGER NOT NULL DEFAULT 0, peak_dmg REAL NOT NULL DEFAULT 0,
                timestamp INTEGER NOT NULL
            )
            """ : """
            CREATE TABLE IF NOT EXISTS duel_history (
                id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, winner_uuid VARCHAR(36) NOT NULL,
                winner_name VARCHAR(64) NOT NULL, loser_uuid VARCHAR(36) NOT NULL,
                loser_name VARCHAR(64) NOT NULL, is_draw INT NOT NULL DEFAULT 0,
                duration_s INT NOT NULL DEFAULT 0, winner_mp INT NOT NULL DEFAULT 0,
                loser_mp INT NOT NULL DEFAULT 0, winner_elo_delta INT NOT NULL DEFAULT 0,
                loser_elo_delta INT NOT NULL DEFAULT 0, peak_dmg DOUBLE NOT NULL DEFAULT 0,
                timestamp BIGINT NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;
        try (Statement s = conn.createStatement()) { s.execute(sql); }
        DatabaseSchema.createIndexIfMissing(conn, "idx_duel_winner", "duel_history", "winner_uuid, timestamp DESC");
        DatabaseSchema.createIndexIfMissing(conn, "idx_duel_loser", "duel_history", "loser_uuid, timestamp DESC");
    }

    public static void record(String winnerUuid, String winnerName,
                               String loserUuid,  String loserName,
                               boolean isDraw, int durationS,
                               int winnerMp, int loserMp,
                               int winnerEloDelta, int loserEloDelta,
                               double peakDmg) {
        if (!SuperwarsDatabase.isReady()) return;
        SuperwarsDatabase.asyncWrite(() -> {
            try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO duel_history
                    (winner_uuid, winner_name, loser_uuid, loser_name, is_draw, duration_s,
                     winner_mp, loser_mp, winner_elo_delta, loser_elo_delta, peak_dmg, timestamp)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                    """)) {
                ps.setString(1, winnerUuid);
                ps.setString(2, winnerName);
                ps.setString(3, loserUuid);
                ps.setString(4, loserName);
                ps.setInt(5,    isDraw ? 1 : 0);
                ps.setInt(6,    durationS);
                ps.setInt(7,    winnerMp);
                ps.setInt(8,    loserMp);
                ps.setInt(9,    winnerEloDelta);
                ps.setInt(10,   loserEloDelta);
                ps.setDouble(11, peakDmg);
                ps.setLong(12,  System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException e) {
                SuperwarsMain.LOGGER.warn("[DB] duel_history insert failed: {}", e.getMessage());
            }
        });
    }

    /** Get recent duels involving a specific player (wins and losses). */
    public static List<Map<String, Object>> getRecentDuels(String uuid, int limit) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (!SuperwarsDatabase.isReady()) return result;
        try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement("""
                SELECT * FROM duel_history
                WHERE winner_uuid=? OR loser_uuid=?
                ORDER BY timestamp DESC LIMIT ?
                """)) {
            ps.setString(1, uuid);
            ps.setString(2, uuid);
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    boolean won = uuid.equals(rs.getString("winner_uuid"));
                    boolean draw = rs.getInt("is_draw") == 1;
                    row.put("result",     draw ? "DRAW" : (won ? "WIN" : "LOSS"));
                    row.put("opponent",   won ? rs.getString("loser_name") : rs.getString("winner_name"));
                    row.put("duration_s", rs.getInt("duration_s"));
                    row.put("mp_change",  won ? rs.getInt("winner_mp") : rs.getInt("loser_mp"));
                    row.put("elo_delta",  won ? rs.getInt("winner_elo_delta") : rs.getInt("loser_elo_delta"));
                    row.put("peak_dmg",   rs.getDouble("peak_dmg"));
                    row.put("timestamp",  rs.getLong("timestamp"));
                    result.add(row);
                }
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] duel_history query failed: {}", e.getMessage());
        }
        return result;
    }
}
