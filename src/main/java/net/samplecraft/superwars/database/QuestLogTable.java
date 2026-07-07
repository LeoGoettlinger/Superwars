package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;

import java.sql.*;

/** QuestLogTable — logs every quest completion to the database. */
public class QuestLogTable {

    public static void createTable(Connection conn) throws SQLException {
        try (Statement s = conn.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS quest_log (
                    id        INTEGER PRIMARY KEY AUTOINCREMENT,
                    uuid      TEXT    NOT NULL,
                    quest_id  TEXT    NOT NULL,
                    quest_name TEXT   NOT NULL,
                    mp_reward INTEGER NOT NULL,
                    is_weekly INTEGER NOT NULL DEFAULT 0,
                    timestamp INTEGER NOT NULL
                )
                """);
            s.execute("CREATE INDEX IF NOT EXISTS idx_ql_uuid ON quest_log(uuid, timestamp DESC)");
        }
    }

    public static void record(String uuid, String questId, String questName, int mpReward, boolean isWeekly) {
        if (!SuperwarsDatabase.isReady()) return;
        SuperwarsDatabase.asyncWrite(() -> {
            try (PreparedStatement ps = SuperwarsDatabase.get().prepareStatement(
                    "INSERT INTO quest_log (uuid, quest_id, quest_name, mp_reward, is_weekly, timestamp) VALUES (?,?,?,?,?,?)")) {
                ps.setString(1, uuid);
                ps.setString(2, questId);
                ps.setString(3, questName);
                ps.setInt(4, mpReward);
                ps.setInt(5, isWeekly ? 1 : 0);
                ps.setLong(6, System.currentTimeMillis());
                ps.executeUpdate();
            } catch (SQLException e) {
                SuperwarsMain.LOGGER.warn("[DB] quest_log insert failed: {}", e.getMessage());
            }
        });
    }
}
