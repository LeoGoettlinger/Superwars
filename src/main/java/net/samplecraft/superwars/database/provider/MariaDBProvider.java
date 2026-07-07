package net.samplecraft.superwars.database.provider;

/**
 * MariaDBProvider — native MariaDB 10.6+ connector.
 *
 * Uses the MariaDB Connector/J driver instead of MySQL Connector/J.
 * Advantages over MySQL driver for MariaDB servers:
 *   ✅ Better performance on MariaDB (native protocol optimisations)
 *   ✅ Supports MariaDB-specific features (Galera cluster, etc.)
 *   ✅ Handles MariaDB version negotiation correctly
 *   ✅ Active development matching MariaDB releases
 *
 * Configuration in database.json:
 * {
 *   "type": "mariadb",
 *   "host": "localhost",
 *   "port": 3306,
 *   "database": "superwars",
 *   "username": "superwars_user",
 *   "password": "your_password",
 *   "pool_max_size": 10,
 *   "ssl_enabled": false
 * }
 *
 * Same SQL schema as MySQL — fully compatible.
 *
 * For Galera Cluster (MariaDB HA):
 *   "host": "node1,node2,node3"   (comma-separated hosts)
 *   The MariaDB driver supports multi-host with automatic failover.
 */
public class MariaDBProvider extends MySQLProvider {

    public MariaDBProvider() {
        super("org.mariadb.jdbc.Driver", "mariadb");
    }

    @Override public String getName()        { return "MariaDB"; }
    @Override public SqlDialect getDialect() { return SqlDialect.MARIADB; }
}
