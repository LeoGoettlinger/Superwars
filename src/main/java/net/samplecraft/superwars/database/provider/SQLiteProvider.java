package net.samplecraft.superwars.database.provider;

import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.DatabaseConfig;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;

/**
 * SQLiteProvider — local file-based SQLite database.
 *
 * Characteristics:
 *   ✅ Zero setup — no external server needed
 *   ✅ Single file, portable, easy backup
 *   ✅ Works in singleplayer and single-server multiplayer
 *   ❌ Cannot be shared across multiple servers
 *   ❌ No concurrent writes from multiple processes
 *
 * Configuration in database.json:
 *   "type": "sqlite"
 *   "sqlite_path": ""          ← empty = world/data/superwars.db (default)
 *   "sqlite_path": "/abs/path" ← custom absolute path
 */
public class SQLiteProvider implements DatabaseProvider {

    private Connection connection;
    private Connection sharedHandle;
    private Path dbPath;

    public SQLiteProvider(Path defaultPath) {
        DatabaseConfig cfg = ConfigManager.getDatabase();
        this.dbPath = (cfg.sqlitePath != null && !cfg.sqlitePath.isBlank())
            ? Path.of(cfg.sqlitePath)
            : defaultPath;
    }

    @Override
    public void connect() throws Exception {
        Files.createDirectories(dbPath.getParent());
        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath.toAbsolutePath());
        // Hand callers a close-shielded view: closing a borrowed SQLite handle must
        // not close the one shared connection owned by this provider.
        sharedHandle = (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(), new Class<?>[] { Connection.class },
            (proxy, method, args) -> {
                if (method.getName().equals("close") && method.getParameterCount() == 0) return null;
                try { return method.invoke(connection, args); }
                catch (InvocationTargetException e) { throw e.getCause(); }
            });

        DatabaseConfig cfg = ConfigManager.getDatabase();
        try (Statement s = connection.createStatement()) {
            s.execute("PRAGMA journal_mode=" + cfg.journalMode);
            s.execute("PRAGMA synchronous=" + cfg.synchronousMode);
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("PRAGMA cache_size=-" + cfg.cacheSizeKb);
        }
        SuperwarsMain.LOGGER.info("[DB] SQLite connected: {}", dbPath);
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new SQLException("SQLite connection is not open.");
        }
        return sharedHandle;
    }

    @Override
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                try (Statement s = connection.createStatement()) {
                    s.execute("PRAGMA wal_checkpoint(FULL)");
                }
                connection.close();
                SuperwarsMain.LOGGER.info("[DB] SQLite closed cleanly.");
            }
        } catch (SQLException e) {
            SuperwarsMain.LOGGER.error("[DB] SQLite close error: {}", e.getMessage());
        }
    }

    @Override public boolean isReady() {
        try { return connection != null && !connection.isClosed(); }
        catch (SQLException e) { return false; }
    }

    @Override public String getName()                    { return "SQLite"; }
    @Override public boolean isCrossServerCapable()      { return false; }
    @Override public String autoIncrementSyntax()        { return "INTEGER PRIMARY KEY AUTOINCREMENT"; }
    @Override public SqlDialect getDialect()             { return SqlDialect.SQLITE; }

    public Path getDbPath() { return dbPath; }
}
