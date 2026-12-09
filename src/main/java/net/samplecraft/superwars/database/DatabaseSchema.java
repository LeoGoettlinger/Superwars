package net.samplecraft.superwars.database;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Cross-dialect helpers for schema creation and startup validation. */
public final class DatabaseSchema {
    private static final Map<String, Set<String>> REQUIRED_COLUMNS = Map.of(
        "player_stats", Set.of("uuid", "username", "first_seen", "last_seen", "playtime_s", "quirk_id",
            "quirk_level", "magic_points", "quests_done", "streak_best", "mp_earned", "mp_spent",
            "ability_uses", "kills", "boss_kills", "total_dmg", "peak_dmg", "duel_wins", "duel_losses",
            "duel_draws", "duel_elo", "duel_streak", "duel_best", "domains_used", "quirk_assigns",
            "mana_max", "mana_pool_lv", "ua_unlocked"),
        "mp_transactions", Set.of("id", "uuid", "source", "amount", "balance", "detail", "timestamp"),
        "duel_history", Set.of("id", "winner_uuid", "winner_name", "loser_uuid", "loser_name", "is_draw",
            "duration_s", "winner_mp", "loser_mp", "winner_elo_delta", "loser_elo_delta", "peak_dmg", "timestamp"),
        "quest_log", Set.of("id", "uuid", "quest_id", "quest_name", "mp_reward", "is_weekly", "timestamp"),
        "ability_usage", Set.of("uuid", "ability_id", "uses"),
        "server_event_log", Set.of("id", "event_type", "started_by", "duration_m", "start_ts", "end_ts")
    );

    private DatabaseSchema() {}

    public static boolean isSQLite(Connection connection) throws SQLException {
        return connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("sqlite");
    }

    /** Create a regular index once on both SQLite and MySQL/MariaDB. */
    public static void createIndexIfMissing(Connection connection, String index, String table, String columns)
            throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet indexes = metadata.getIndexInfo(connection.getCatalog(), null, table, false, false)) {
            while (indexes.next()) {
                String existing = indexes.getString("INDEX_NAME");
                if (existing != null && existing.equalsIgnoreCase(index)) return;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE INDEX " + index + " ON " + table + " (" + columns + ")");
        } catch (SQLException exception) {
            // Another server may have created the same index after the metadata check.
            String state = exception.getSQLState();
            if ("42S11".equals(state) || exception.getErrorCode() == 1061) return;
            throw exception;
        }
    }

    /** Execute representative dialect-specific writes inside a rolled-back transaction. */
    public static void verifyCoreStatements(Connection connection) throws SQLException {
        boolean sqlite = isSQLite(connection);
        boolean autoCommit = connection.getAutoCommit();
        String uuid = java.util.UUID.randomUUID().toString();
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?)")) {
                insert.setString(1, uuid); insert.setString(2, "schema_probe");
                insert.setLong(3, 1L); insert.setLong(4, 1L); insert.executeUpdate();
            }
            String upsert = sqlite
                ? "INSERT INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?) "
                    + "ON CONFLICT(uuid) DO UPDATE SET username=excluded.username"
                : "INSERT INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?) "
                    + "ON DUPLICATE KEY UPDATE username=VALUES(username)";
            try (PreparedStatement update = connection.prepareStatement(upsert)) {
                update.setString(1, uuid); update.setString(2, "schema_probe_updated");
                update.setLong(3, 1L); update.setLong(4, 2L); update.executeUpdate();
            }
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT username FROM player_stats WHERE uuid=?")) {
                query.setString(1, uuid);
                try (ResultSet row = query.executeQuery()) {
                    if (!row.next() || !"schema_probe_updated".equals(row.getString(1))) {
                        throw new SQLException("Player stats upsert did not update the probe row");
                    }
                }
            }
            try (PreparedStatement rank = connection.prepareStatement(
                    "SELECT COUNT(*)+1 AS player_rank FROM player_stats WHERE magic_points > "
                        + "(SELECT magic_points FROM player_stats WHERE uuid=?)")) {
                rank.setString(1, uuid);
                try (ResultSet row = rank.executeQuery()) {
                    if (!row.next() || row.getInt("player_rank") < 1) {
                        throw new SQLException("Player rank query check failed");
                    }
                }
            }
            String peak = sqlite ? "MAX(peak_dmg, ?)" : "GREATEST(peak_dmg, ?)";
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE player_stats SET peak_dmg=" + peak + " WHERE uuid=?")) {
                update.setDouble(1, 3.5); update.setString(2, uuid); update.executeUpdate();
            }
            String ignore = sqlite
                ? "INSERT OR IGNORE INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?)"
                : "INSERT IGNORE INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?,?,?,?)";
            try (PreparedStatement insert = connection.prepareStatement(ignore)) {
                insert.setString(1, uuid); insert.setString(2, "must_not_replace");
                insert.setLong(3, 1L); insert.setLong(4, 3L); insert.executeUpdate();
            }

            String abilityUpsert = sqlite
                ? "INSERT INTO ability_usage (uuid, ability_id, uses) VALUES (?, ?, 1) "
                    + "ON CONFLICT(uuid, ability_id) DO UPDATE SET uses=uses+1"
                : "INSERT INTO ability_usage (uuid, ability_id, uses) VALUES (?, ?, 1) "
                    + "ON DUPLICATE KEY UPDATE uses=uses+1";
            try (PreparedStatement ability = connection.prepareStatement(abilityUpsert)) {
                ability.setString(1, uuid); ability.setString(2, "schema_probe"); ability.executeUpdate();
                ability.executeUpdate();
            }
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT uses FROM ability_usage WHERE uuid=? AND ability_id=?")) {
                query.setString(1, uuid); query.setString(2, "schema_probe");
                try (ResultSet row = query.executeQuery()) {
                    if (!row.next() || row.getInt(1) != 2) throw new SQLException("Ability upsert check failed");
                }
            }

            try (PreparedStatement transaction = connection.prepareStatement(
                    "INSERT INTO mp_transactions (uuid, source, amount, balance, detail, timestamp) VALUES (?,?,?,?,?,?)")) {
                for (int i = 1; i <= 2; i++) {
                    transaction.setString(1, uuid); transaction.setString(2, "CI");
                    transaction.setInt(3, i); transaction.setInt(4, i);
                    transaction.setString(5, "schema probe"); transaction.setLong(6, i);
                    transaction.executeUpdate();
                }
            }
            String prune = sqlite
                ? "DELETE FROM mp_transactions WHERE uuid=? AND id NOT IN "
                    + "(SELECT id FROM mp_transactions WHERE uuid=? ORDER BY timestamp DESC LIMIT ?)"
                : "DELETE FROM mp_transactions WHERE uuid=? AND id NOT IN "
                    + "(SELECT id FROM (SELECT id FROM mp_transactions WHERE uuid=? "
                    + "ORDER BY timestamp DESC LIMIT ?) recent_transactions)";
            try (PreparedStatement delete = connection.prepareStatement(prune)) {
                delete.setString(1, uuid); delete.setString(2, uuid); delete.setInt(3, 1); delete.executeUpdate();
            }
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT COUNT(*) FROM mp_transactions WHERE uuid=?")) {
                query.setString(1, uuid);
                try (ResultSet row = query.executeQuery()) {
                    if (!row.next() || row.getInt(1) != 1) throw new SQLException("MP history pruning check failed");
                }
            }

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO duel_history "
                    + "(winner_uuid,winner_name,loser_uuid,loser_name,timestamp) VALUES ('probe','probe','probe','probe',1)");
                statement.executeUpdate("INSERT INTO quest_log "
                    + "(uuid,quest_id,quest_name,mp_reward,timestamp) VALUES ('probe','probe','probe',1,1)");
                statement.executeUpdate("INSERT INTO server_event_log "
                    + "(event_type,started_by,duration_m,start_ts) VALUES ('probe','probe',1,1)");
            }
        } finally {
            try { connection.rollback(); }
            finally { connection.setAutoCommit(autoCommit); }
        }
    }

    /** Fail startup schema initialization if any expected table/column is absent. */
    public static void verifyRequiredColumns(Connection connection) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        for (Map.Entry<String, Set<String>> expected : REQUIRED_COLUMNS.entrySet()) {
            Set<String> actual = new java.util.HashSet<>();
            try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null, expected.getKey(), "%")) {
                while (columns.next()) actual.add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
            // Some JDBC drivers treat table-name patterns as case-sensitive.
            if (actual.isEmpty()) {
                try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null,
                        expected.getKey().toUpperCase(Locale.ROOT), "%")) {
                    while (columns.next()) actual.add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
                }
            }
            Set<String> missing = new java.util.HashSet<>(expected.getValue());
            missing.removeAll(actual);
            if (!missing.isEmpty()) {
                throw new SQLException("Database schema table '" + expected.getKey()
                    + "' is missing required columns: " + missing);
            }
        }
    }
}
