package net.samplecraft.superwars.database.provider;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * DatabaseProvider — abstraction interface over all SQL database backends.
 *
 * Implementations:
 *   SQLiteProvider   — local file, zero config, single-server
 *   MySQLProvider    — remote MySQL 8+ server, multi-server capable
 *   MariaDBProvider  — remote MariaDB 10.6+ server, multi-server capable
 *
 * All providers expose the same Connection-based JDBC API, so all table
 * code (PlayerStatsTable, DuelHistoryTable, etc.) works unchanged regardless
 * of which backend is active.
 *
 * Redis is a separate layer on top of SQL — see RedisSyncManager.
 */
public interface DatabaseProvider {

    /**
     * Initialise the connection (create pool, open file, etc.).
     * Called once on server start.
     *
     * @throws Exception if the connection cannot be established
     */
    void connect() throws Exception;

    /**
     * Get a JDBC Connection from this provider.
     * For SQLite: returns the single shared connection.
     * For MySQL/MariaDB: borrows a connection from HikariCP pool.
     * Caller is responsible for closing it (use try-with-resources).
     */
    Connection getConnection() throws SQLException;

    /**
     * Close the provider cleanly (flush WAL, return pool connections, etc.).
     * Called on server stop.
     */
    void close();

    /**
     * @return true if the provider is ready to accept queries
     */
    boolean isReady();

    /**
     * @return human-readable name for logging ("SQLite", "MySQL", "MariaDB")
     */
    String getName();

    /**
     * @return true if this provider supports cross-server data sharing.
     * SQLite returns false; MySQL/MariaDB return true.
     */
    default boolean isCrossServerCapable() { return false; }

    /**
     * Execute a DDL/setup statement that may differ between backends.
     * SQLite uses INTEGER PRIMARY KEY AUTOINCREMENT;
     * MySQL/MariaDB use AUTO_INCREMENT.
     *
     * @return the correct AUTO_INCREMENT syntax for this backend
     */
    default String autoIncrementSyntax() { return "INTEGER PRIMARY KEY AUTOINCREMENT"; }

    /**
     * @return SQL dialect marker for backend-specific queries
     */
    default SqlDialect getDialect() { return SqlDialect.SQLITE; }

    enum SqlDialect { SQLITE, MYSQL, MARIADB }
}
