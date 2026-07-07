package net.samplecraft.superwars.database;

import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.admin.MpTransactionLog;

import java.sql.*;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * MpTransactionTable — persists Magic Point transaction history to SQLite.
 *
 * Schema:
 *   id         INTEGER PRIMARY KEY AUTOINCREMENT
 *   uuid       TEXT     Player UUID
 *   source     TEXT     Source enum name (QUEST, ADMIN_GIVE, etc.)
 *   amount     INTEGER  Delta (positive = gained, negative = spent)
 *   balance    INTEGER  MP balance after transaction
 *   detail     TEXT     Description
 *   timestamp  INTEGER  Unix ms
 *
 * Replaces in-memory MpTransactionLog (which is lost on restart).
 * The in-memory log is kept as a fast cache; this table is the persistent store.
 */
public class MpTransactionTable {

    private static final int MAX_HISTORY_PER_PLAYER = 200;

    public static void createTable(Connection conn) throws SQLException {
        try (Statement s = conn.createStatement()) {
            s.execute("""
                CREATE TABLE IF NOT EXISTS mp_transactions (
                    id        INTEGER PRIMARY KEY AUTOINCREMENT,
                    uuid      TEXT    NOT NULL,
                    source    TEXT    NOT NULL,
                    amount    INTEGER NOT NULL,
                    balance   INTEGER NOT NULL,
                    detail    TEXT    NOT NULL DEFAULT '',
                    timestamp INTEGER NOT NULL
                )
                """);
            s.execute("CREATE INDEX IF NOT EXISTS idx_mp_tx_uuid ON mp_transactions(uuid, timestamp DESC)");
        }
    }

    public static void record(String uuid, MpTransactionLog.Source source, int amount, int balance, String detail) {
        if (!SuperwarsDatabase.isReady()) return;
        // Insert asynchronously — non-critical write
        SuperwarsDatabase.asyncWrite(() -> {
            try (PreparedStatement ps = SuperwarsDatabase.get().prepareStatement(
                    "INSERT INTO mp_transactions (uuid, source, amount, balance, detail, timestamp) VALUES (?,?,?,?,?,?)")) {
                ps.setString(1, uuid);
                ps.setString(2, source.name());
                ps.setInt(3, amount);
                ps.setInt(4, balance);
                ps.setString(5, detail != null ? detail : "");
                ps.setLong(6, System.currentTimeMillis());
                ps.executeUpdate();

                // Prune old rows if over limit
                try (PreparedStatement del = SuperwarsDatabase.get().prepareStatement(
                        "DELETE FROM mp_transactions WHERE uuid=? AND id NOT IN " +
                        "(SELECT id FROM mp_transactions WHERE uuid=? ORDER BY timestamp DESC LIMIT ?)")) {
                    del.setString(1, uuid);
                    del.setString(2, uuid);
                    del.setInt(3, MAX_HISTORY_PER_PLAYER);
                    del.executeUpdate();
                }
            } catch (SQLException e) {
                SuperwarsMain.LOGGER.warn("[DB] mp_transactions insert failed: {}", e.getMessage());
            }
        });
    }

    public static List<String> getHistory(String uuid, int limit) {
        List<String> lines = new ArrayList<>();
        if (!SuperwarsDatabase.isReady()) return lines;
        try (PreparedStatement ps = SuperwarsDatabase.get().prepareStatement(
                "SELECT * FROM mp_transactions WHERE uuid=? ORDER BY timestamp DESC LIMIT ?")) {
            ps.setString(1, uuid);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int amount = rs.getInt("amount");
                    int balance = rs.getInt("balance");
                    String source = rs.getString("source");
                    String detail = rs.getString("detail");
                    long ts = rs.getLong("timestamp");
                    String time = DateTimeFormatter.ofPattern("MM/dd HH:mm")
                        .withZone(ZoneOffset.UTC).format(Instant.ofEpochMilli(ts));
                    String sign = amount >= 0 ? "§a+" : "§c";
                    lines.add(String.format("§7%s §8[%s] %s%d MP §8(→%d)§7 %s",
                        time, source, sign, amount, balance, detail.length() > 20 ? detail.substring(0,20)+"…" : detail));
                }
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] mp_transactions query failed: {}", e.getMessage());
        }
        return lines;
    }
}
