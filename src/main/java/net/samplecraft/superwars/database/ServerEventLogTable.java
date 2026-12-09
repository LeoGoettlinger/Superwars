package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;

import java.sql.*;

/** ServerEventLogTable — logs server events (double MP, etc.) to the database. */
public class ServerEventLogTable {

    public static void createTable(Connection conn) throws SQLException {
        String sql = DatabaseSchema.isSQLite(conn) ? """
            CREATE TABLE IF NOT EXISTS server_event_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT, event_type TEXT NOT NULL,
                started_by TEXT NOT NULL, duration_m INTEGER NOT NULL,
                start_ts INTEGER NOT NULL, end_ts INTEGER NOT NULL DEFAULT 0
            )
            """ : """
            CREATE TABLE IF NOT EXISTS server_event_log (
                id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, event_type VARCHAR(64) NOT NULL,
                started_by VARCHAR(128) NOT NULL, duration_m INT NOT NULL,
                start_ts BIGINT NOT NULL, end_ts BIGINT NOT NULL DEFAULT 0
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
            """;
        try (Statement s = conn.createStatement()) { s.execute(sql); }
    }

    public static void logStart(String eventType, String startedBy, int durationMinutes) {
        if (!SuperwarsDatabase.isReady()) return;
        SuperwarsDatabase.asyncWrite(() -> {
            try (Connection conn = SuperwarsDatabase.get();
             PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO server_event_log (event_type, started_by, duration_m, start_ts) VALUES (?,?,?,?)")) {
                ps.setString(1, eventType);
                ps.setString(2, startedBy);
                ps.setInt(3, durationMinutes);
                ps.setLong(4, System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException e) {
                SuperwarsMain.LOGGER.warn("[DB] server_event_log insert failed: {}", e.getMessage());
            }
        });
    }
}
