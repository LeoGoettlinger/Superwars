package net.samplecraft.superwars.database.provider;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * MySQLProvider — MySQL 8+ (and compatible MariaDB via MySQL protocol).
 *
 * Uses HikariCP connection pool for high performance and thread safety.
 * Supports cross-server data sharing — multiple server instances can connect
 * to the same MySQL database simultaneously.
 *
 * Configuration in database.json:
 * {
 *   "type": "mysql",
 *   "host": "localhost",
 *   "port": 3306,
 *   "database": "superwars",
 *   "username": "superwars_user",
 *   "password": "your_password",
 *   "pool_max_size": 10,
 *   "connection_timeout_ms": 30000,
 *   "ssl_enabled": false
 * }
 *
 * CREATE DATABASE superwars CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
 * CREATE USER 'superwars_user'@'%' IDENTIFIED BY 'your_password';
 * GRANT ALL PRIVILEGES ON superwars.* TO 'superwars_user'@'%';
 * FLUSH PRIVILEGES;
 */
public class MySQLProvider implements DatabaseProvider {

    private HikariDataSource dataSource;
    protected final String driverClass;
    protected final String jdbcProtocol;

    public MySQLProvider() {
        this.driverClass   = "com.mysql.cj.jdbc.Driver";
        this.jdbcProtocol  = "mysql";
    }

    /** Constructor for subclasses (MariaDBProvider). */
    protected MySQLProvider(String driverClass, String jdbcProtocol) {
        this.driverClass  = driverClass;
        this.jdbcProtocol = jdbcProtocol;
    }

    @Override
    public void connect() throws Exception {
        DatabaseConfig cfg = ConfigManager.getDatabase();

        Class.forName(driverClass);

        HikariConfig hikari = new HikariConfig();
        // MySQL 8 defaults to caching_sha2_password. Without TLS the driver
        // must be allowed to retrieve the server's RSA public key to complete
        // authentication; this option is MySQL-specific (not MariaDB Connector/J).
        String publicKeyOption = "mysql".equals(jdbcProtocol) && !cfg.sslEnabled
            ? "&allowPublicKeyRetrieval=true"
            : "";
        hikari.setJdbcUrl(String.format("jdbc:%s://%s:%d/%s?useSSL=%s&serverTimezone=UTC&characterEncoding=utf8%s",
            jdbcProtocol, cfg.host, cfg.port, cfg.database,
            cfg.sslEnabled ? "true" : "false", publicKeyOption));
        hikari.setUsername(cfg.username);
        hikari.setPassword(cfg.password);
        hikari.setDriverClassName(driverClass);

        // Pool settings
        hikari.setMaximumPoolSize(cfg.poolMaxSize);
        hikari.setMinimumIdle(Math.min(2, cfg.poolMaxSize));
        hikari.setConnectionTimeout(cfg.connectionTimeoutMs);
        hikari.setIdleTimeout(600_000);     // 10 minutes
        hikari.setMaxLifetime(1_800_000);   // 30 minutes
        hikari.setKeepaliveTime(60_000);    // 1 minute keepalive

        // Pool name for JMX/logging
        hikari.setPoolName("Superwars-" + getName());

        // Connection test query
        hikari.setConnectionTestQuery("SELECT 1");

        // Performance tuning
        hikari.addDataSourceProperty("cachePrepStmts",          "true");
        hikari.addDataSourceProperty("prepStmtCacheSize",        "250");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit",    "2048");
        hikari.addDataSourceProperty("useServerPrepStmts",       "true");
        hikari.addDataSourceProperty("rewriteBatchedStatements", "true");

        dataSource = new HikariDataSource(hikari);

        // Test connection
        try (Connection test = dataSource.getConnection()) {
            SuperwarsMain.LOGGER.info("[DB] {} connected: {}:{}/{} (pool: {} max)",
                getName(), cfg.host, cfg.port, cfg.database, cfg.poolMaxSize);
        }
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException(getName() + " pool is not initialised.");
        }
        return dataSource.getConnection();
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            SuperwarsMain.LOGGER.info("[DB] {} pool closed.", getName());
        }
    }

    @Override public boolean isReady()              { return dataSource != null && !dataSource.isClosed(); }
    @Override public String  getName()              { return "MySQL"; }
    @Override public boolean isCrossServerCapable() { return true; }
    @Override public String  autoIncrementSyntax()  { return "BIGINT PRIMARY KEY AUTO_INCREMENT"; }
    @Override public SqlDialect getDialect()         { return SqlDialect.MYSQL; }

    /** @return HikariCP pool stats for diagnostics. */
    public String getPoolStats() {
        if (dataSource == null) return "not connected";
        return String.format("active=%d, idle=%d, total=%d, waiting=%d",
            dataSource.getHikariPoolMXBean().getActiveConnections(),
            dataSource.getHikariPoolMXBean().getIdleConnections(),
            dataSource.getHikariPoolMXBean().getTotalConnections(),
            dataSource.getHikariPoolMXBean().getThreadsAwaitingConnection());
    }
}
