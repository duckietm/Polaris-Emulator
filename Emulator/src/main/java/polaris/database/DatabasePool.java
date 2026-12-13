package polaris.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.ConfigurationManager;
import polaris.database.compat.LegacyBridgeDataSource;
import polaris.database.compat.LegacySqlBridge;
import polaris.database.observability.SlowQuerySettings;

class DatabasePool {
    private final Logger log = LoggerFactory.getLogger(DatabasePool.class);

    // Connection settings
    private static final String DB_HOSTNAME_KEY = "db.hostname";
    private static final String DB_PORT_KEY = "db.port";
    private static final String DB_PASSWORD_KEY = "db.password";
    private static final String DB_NAME_KEY = "db.database";
    private static final String DB_USER_KEY = "db.username";
    private static final String DB_PARAMS_KEY = "db.params";

    // Pool sizing
    private static final String DB_POOL_MAX_SIZE = "db.pool.maxsize";
    private static final String DB_POOL_MIN_SIZE = "db.pool.minsize";

    // Pool tuning (all overridable via config.ini; sensible MariaDB defaults apply otherwise)
    private static final String DB_POOL_CONNECTION_TIMEOUT = "db.pool.connection_timeout_ms";
    private static final String DB_POOL_IDLE_TIMEOUT = "db.pool.idle_timeout_ms";
    private static final String DB_POOL_MAX_LIFETIME = "db.pool.max_lifetime_ms";
    private static final String DB_POOL_LEAK_THRESHOLD = "db.pool.leak_detection_ms";
    static final String DB_POOL_TRANSACTION_ISOLATION = "db.pool.transaction_isolation";
    static final String DEFAULT_TRANSACTION_ISOLATION = "TRANSACTION_READ_COMMITTED";
    private static final String DB_POOL_VALIDATION_TIMEOUT = "db.pool.validation_timeout_ms";

    private HikariDataSource database;

    DatabasePool() {}

    public boolean getStoragePooling(ConfigurationManager config, LegacySqlBridge legacySqlBridge) {
        String sslMode = null;
        try {
            HikariConfig databaseConfiguration = new HikariConfig();

            // Pool sizing
            applyPoolSizing(databaseConfiguration, config);

            // Pool timeouts (milliseconds)
            databaseConfiguration.setConnectionTimeout(config.getInt(DB_POOL_CONNECTION_TIMEOUT, 10_000));
            databaseConfiguration.setIdleTimeout(config.getInt(DB_POOL_IDLE_TIMEOUT, 600_000));
            databaseConfiguration.setMaxLifetime(config.getInt(DB_POOL_MAX_LIFETIME, 1_800_000));
            databaseConfiguration.setValidationTimeout(config.getInt(DB_POOL_VALIDATION_TIMEOUT, 5_000));

            // Leak detection: 0 disables it. Default 20s helps locate connections
            // that weren't closed in a try-with-resources block.
            int leakThreshold = config.getInt(DB_POOL_LEAK_THRESHOLD, 20_000);
            if (leakThreshold > 0) {
                databaseConfiguration.setLeakDetectionThreshold(leakThreshold);
            }

            applyTransactionIsolation(databaseConfiguration, config);

            // Use the MariaDB Connector/J native protocol instead of the Oracle MySQL driver.
            String hostname = config.getValue(DB_HOSTNAME_KEY, "localhost");
            String params = config.getValue(DB_PARAMS_KEY);
            databaseConfiguration.setJdbcUrl("jdbc:mariadb://"
                    + hostname + ":"
                    + config.getValue(DB_PORT_KEY, "3306") + "/"
                    + config.getValue(DB_NAME_KEY)
                    + params);
            databaseConfiguration.setUsername(config.getValue(DB_USER_KEY));
            databaseConfiguration.setPassword(config.getValue(DB_PASSWORD_KEY));

            // Prepared-statement caching. Without these, Hikari's cache is off entirely
            // and every prepareStatement() call re-parses on the server side.
            databaseConfiguration.addDataSourceProperty("cachePrepStmts", "true");
            databaseConfiguration.addDataSourceProperty("prepStmtCacheSize", "500");
            databaseConfiguration.addDataSourceProperty("useServerPrepStmts", "true");

            // Cut per-connection round-trips. The MySQL driver options that used to sit here
            // (rewriteBatchedStatements, prepStmtCacheSqlLimit, cacheServerConfiguration,
            // cacheResultSetMetadata, elideSetAutoCommits, maintainTimeStats) are unknown to
            // MariaDB Connector/J 3.x, which ignored them; batches go through its own useBulkStmts.
            databaseConfiguration.addDataSourceProperty("useLocalSessionState", "true");

            // Fail fast instead of pinning a pooled connection (and its worker
            // thread) indefinitely on a stalled/slow MariaDB. HikariCP's
            // connectionTimeout only bounds the pool *borrow*; these bound the
            // actual socket/connect round-trip. Overridable via db.params.
            databaseConfiguration.addDataSourceProperty("socketTimeout", "30000");
            databaseConfiguration.addDataSourceProperty("connectTimeout", "10000");
            databaseConfiguration.addDataSourceProperty("tcpKeepAlive", "true");

            // Connector/J 4 turns TLS on by default; db.ssl.mode decides it instead (see DatabaseTlsMode).
            String tlsSetting = config.getValue(DatabaseTlsMode.KEY, DatabaseTlsMode.AUTO);
            if (!DatabaseTlsMode.isKnown(tlsSetting)) {
                log.warn("Unknown {} '{}'; using {}", DatabaseTlsMode.KEY, tlsSetting, DatabaseTlsMode.AUTO);
            }
            sslMode = DatabaseTlsMode.resolve(tlsSetting, hostname, params);
            if (sslMode != null) {
                databaseConfiguration.addDataSourceProperty("sslMode", sslMode);
            }

            databaseConfiguration.setPoolName("PolarisHikariPool");

            log.info("INITIALIZING DATABASE SERVER: " + config.getValue(DB_HOSTNAME_KEY));
            log.info("ON PORT: " + config.getValue(DB_PORT_KEY));
            log.info("HABBO DATABASE: " + config.getValue(DB_NAME_KEY));
            log.info("USING DRIVER: MariaDB Connector/J");
            log.info("DATABASE TLS: {}", sslMode == null ? "set by db.params" : sslMode);

            SlowQuerySettings slowQuerySettings = SlowQuerySettings.from(config);
            this.database = new LegacyBridgeDataSource(databaseConfiguration, legacySqlBridge, slowQuerySettings);
            log.info(
                    "SLOW QUERY LOGGING: {} (threshold={} ms, max_sql_length={})",
                    slowQuerySettings.enabled() ? "enabled" : "disabled",
                    slowQuerySettings.thresholdMs(),
                    slowQuerySettings.maxSqlLength());
        } catch (Exception e) {
            log.error("Error initializing database connection pool: {}", e.getMessage());
            if (DatabaseTlsMode.VERIFY_FULL.equals(sslMode)) {
                log.error(
                        "The database is not on this machine, so the connection requires TLS with a valid certificate."
                                + " Set {}=disable in config.ini to connect without TLS.",
                        DatabaseTlsMode.KEY);
            }
            return false;
        }
        return true;
    }

    /**
     * Several transactions read rows plainly and then lock them (FOR UPDATE). MariaDB 11.6 and later, with snapshot
     * isolation on by default, refuses such a locking read under REPEATABLE READ, so the pool runs at READ
     * COMMITTED. "default" keeps whatever the database server is set to.
     */
    static void applyTransactionIsolation(HikariConfig databaseConfiguration, ConfigurationManager config) {
        String level = config.getValue(DB_POOL_TRANSACTION_ISOLATION, DEFAULT_TRANSACTION_ISOLATION);
        level = level == null ? "" : level.trim().toUpperCase(java.util.Locale.ROOT);
        if (level.isEmpty() || "DEFAULT".equals(level)) {
            return;
        }
        if (!level.startsWith("TRANSACTION_")) {
            level = "TRANSACTION_" + level;
        }
        if (!java.util.Set.of(
                        "TRANSACTION_READ_UNCOMMITTED",
                        "TRANSACTION_READ_COMMITTED",
                        "TRANSACTION_REPEATABLE_READ",
                        "TRANSACTION_SERIALIZABLE")
                .contains(level)) {
            LoggerFactory.getLogger(DatabasePool.class)
                    .warn(
                            "Unknown {} '{}'; using {}",
                            DB_POOL_TRANSACTION_ISOLATION,
                            level,
                            DEFAULT_TRANSACTION_ISOLATION);
            level = DEFAULT_TRANSACTION_ISOLATION;
        }
        databaseConfiguration.setTransactionIsolation(level);
    }

    static void applyPoolSizing(HikariConfig databaseConfiguration, ConfigurationManager config) {
        databaseConfiguration.setMaximumPoolSize(config.getInt(DB_POOL_MAX_SIZE, 50));
        databaseConfiguration.setMinimumIdle(config.getInt(DB_POOL_MIN_SIZE, 10));
    }

    public HikariDataSource getDatabase() {
        if (database == null) {
            throw new IllegalStateException("Database connection pool is not initialized.");
        }
        return database;
    }
}
