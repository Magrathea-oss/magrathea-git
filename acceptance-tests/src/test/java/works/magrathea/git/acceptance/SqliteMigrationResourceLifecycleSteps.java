package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import works.magrathea.git.namespace.catalog.infrastructure
        .NamespaceCatalogMigrationCollisionException;
import works.magrathea.git.namespace.catalog.infrastructure
        .SqliteNamespaceCatalogAdapter;

/**
 * REQ-SQLITE-004: resource-lifecycle regression fixture for the fail-closed
 * legacy migration-collision path.
 *
 * <p>A legacy SQLite catalog that already holds a cross-type sibling collision
 * (a child-group slug and a repository name sharing one parent scope) makes the
 * namespace-catalog migration backfill fail closed with the typed
 * {@link NamespaceCatalogMigrationCollisionException} while {@code schemaReady}
 * stays false. Every retry re-opens a fresh JDBC connection and re-runs the DDL;
 * that connection must be released deterministically even on the runtime
 * collision path so no connection leaks accumulate. This fixture drives the real
 * adapter through a recording JDBC driver that counts opened and closed
 * connections and asserts the balance stays at zero across retries.</p>
 */
public final class SqliteMigrationResourceLifecycleSteps {

    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final int RETRY_COUNT = 3;

    private Path databaseFile;
    private String realJdbcUrl;
    private String recordingJdbcUrl;
    private SqliteNamespaceCatalogAdapter adapter;
    private CountingSqliteDriver countingDriver;
    private int collisionErrorCount;

    @After("@REQ-SQLITE-004")
    public void closeDatabaseResources() throws Exception {
        Throwable cleanupFailure = null;
        if (adapter != null) {
            adapter.close();
            adapter = null;
        }
        if (countingDriver != null) {
            try {
                DriverManager.deregisterDriver(countingDriver);
            } catch (SQLException failure) {
                cleanupFailure = failure;
            }
            countingDriver = null;
        }
        if (databaseFile != null) {
            for (String suffix : new String[] {"-wal", "-shm", ""}) {
                try {
                    Files.deleteIfExists(Path.of(databaseFile + suffix));
                } catch (IOException failure) {
                    if (cleanupFailure == null) {
                        cleanupFailure = failure;
                    } else {
                        cleanupFailure.addSuppressed(failure);
                    }
                }
            }
        }
        if (cleanupFailure != null) {
            throw new Exception("REQ-SQLITE-004 cleanup failed", cleanupFailure);
        }
    }

    @Given("a legacy SQLite catalog already holds a cross-type sibling collision under one parent scope before the namespace-catalog migration backfill")
    public void legacyCatalogHoldsCrossTypeSiblingCollision() throws Exception {
        databaseFile = Files.createTempFile("req-sqlite-004-", ".sqlite");
        realJdbcUrl = "jdbc:sqlite:" + databaseFile;
        seedLegacyCollision();
    }

    @Given("the production namespace catalog adapter is pointed at that legacy catalog through a recording JDBC boundary that counts opened and closed connections")
    public void adapterPointedThroughRecordingJdbcBoundary() throws SQLException {
        Driver sqliteDriver = DriverManager.getDriver(realJdbcUrl);
        recordingJdbcUrl = "jdbc:req-sqlite-004:" + UUID.randomUUID();
        countingDriver = new CountingSqliteDriver(recordingJdbcUrl, realJdbcUrl, sqliteDriver);
        DriverManager.registerDriver(countingDriver);
        adapter = new SqliteNamespaceCatalogAdapter(
                recordingJdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
    }

    @When("a request that must apply the migration schema against the persistent collision is issued")
    public void issueMigrationSchemaRequest() {
        attemptMigrationRequest();
    }

    @Then("it raises the typed migration-collision error and releases the JDBC connection it opened")
    public void firstAttemptRaisesTypedErrorAndReleasesConnection() {
        requireEqual(1, collisionErrorCount, "typed migration-collision errors on the first request");
        requireConnectionBalance("after the first request");
    }

    @When("the same request is repeated several times against the persistent collision")
    public void repeatMigrationRequest() {
        int expectedErrors = collisionErrorCount + RETRY_COUNT;
        for (int attempt = 0; attempt < RETRY_COUNT; attempt++) {
            attemptMigrationRequest();
        }
        requireEqual(expectedErrors, collisionErrorCount,
                "typed migration-collision errors across retries");
    }

    @Then("every repeated attempt raises the typed migration-collision error and no leaked connection accumulates")
    public void everyRetryRaisesTypedErrorAndNoLeakAccumulates() {
        requireConnectionBalance("after the repeated retries");
        int released = countingDriver.closedCount();
        if (released < RETRY_COUNT + 1) {
            throw new AssertionError(
                    "Not every request released its opened connection "
                            + "(released=" + released + ", requests=" + (RETRY_COUNT + 1) + ")");
        }
    }

    private void attemptMigrationRequest() {
        try {
            adapter.initialize().block();
            throw new AssertionError(
                    "Migration schema application did not fail closed on the legacy collision");
        } catch (NamespaceCatalogMigrationCollisionException expected) {
            collisionErrorCount++;
        }
    }

    private void requireConnectionBalance(String when) {
        int opened = countingDriver.openedCount();
        int closed = countingDriver.closedCount();
        if (opened != closed) {
            throw new AssertionError(
                    "JDBC connections leaked " + when
                            + ": opened=" + opened + ", closed=" + closed);
        }
    }

    private void seedLegacyCollision() throws SQLException {
        // A pre-upgrade catalog already holds a cross-type sibling collision: a
        // subgroup slug "platform" under /engineering and a repository name
        // "platform" under the same parent scope /engineering. The tables below
        // mirror the production schema so applySchema's CREATE TABLE IF NOT
        // EXISTS leaves them untouched and the fail-closed guard sees the rows.
        try (Connection connection = DriverManager.getConnection(realJdbcUrl)) {
            try (java.sql.Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE namespace_group (
                            path TEXT PRIMARY KEY,
                            parent_path TEXT REFERENCES namespace_group(path)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE catalog_repository (
                            repository_id TEXT PRIMARY KEY,
                            group_path TEXT NOT NULL REFERENCES namespace_group(path),
                            name TEXT NOT NULL,
                            canonical_path TEXT NOT NULL UNIQUE,
                            UNIQUE (group_path, name)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE namespace_group_catalog (
                            group_id TEXT PRIMARY KEY,
                            slug TEXT NOT NULL,
                            scope TEXT NOT NULL,
                            parent_group_id TEXT,
                            canonical_route TEXT NOT NULL,
                            UNIQUE (scope, slug)
                        )
                        """);
                statement.execute("INSERT INTO namespace_group(path, parent_path) "
                        + "VALUES ('/engineering', NULL)");
                statement.execute("INSERT INTO namespace_group(path, parent_path) "
                        + "VALUES ('/engineering/platform', '/engineering')");
                statement.execute("INSERT INTO namespace_group_catalog("
                        + "group_id, slug, scope, parent_group_id, canonical_route) "
                        + "VALUES ('00000000-0000-0000-0000-000000000001', 'platform', "
                        + "'parent-scope', '00000000-0000-0000-0000-000000000000', "
                        + "'/engineering/platform')");
                statement.execute("INSERT INTO catalog_repository("
                        + "repository_id, group_path, name, canonical_path) "
                        + "VALUES ('00000000-0000-0000-0000-000000000002', "
                        + "'/engineering', 'platform', '/engineering/platform')");
            }
        }
    }

    private static void requireEqual(int expected, int actual, String description) {
        if (expected != actual) {
            throw new AssertionError(description + ": expected <" + expected
                    + "> but was <" + actual + ">");
        }
    }

    /**
     * A JDBC {@link Driver} that accepts a private URL prefix and delegates to
     * the real SQLite driver while counting every {@code connect()} as an open
     * and every wrapped {@link Connection#close()} as a close. The balance
     * (opened - closed) is the deterministic leaked-connection measure.
     */
    private static final class CountingSqliteDriver implements Driver {

        private final String acceptedUrl;
        private final String sqliteUrl;
        private final Driver sqliteDriver;
        private final AtomicInteger openedConnections = new AtomicInteger();
        private final AtomicInteger closedConnections = new AtomicInteger();

        private CountingSqliteDriver(String acceptedUrl, String sqliteUrl, Driver sqliteDriver) {
            this.acceptedUrl = acceptedUrl;
            this.sqliteUrl = sqliteUrl;
            this.sqliteDriver = sqliteDriver;
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            openedConnections.incrementAndGet();
            Connection delegate = sqliteDriver.connect(sqliteUrl, info);
            if (delegate == null) {
                throw new SQLException("SQLite driver rejected its delegated URL");
            }
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (proxy, method, arguments) -> {
                        if ("close".equals(method.getName()) && arguments == null) {
                            closedConnections.incrementAndGet();
                        }
                        return method.invoke(delegate, arguments);
                    });
        }

        @Override
        public boolean acceptsURL(String url) {
            return acceptedUrl.equals(url);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
                throws SQLException {
            return sqliteDriver.getPropertyInfo(sqliteUrl, info);
        }

        @Override
        public int getMajorVersion() {
            return sqliteDriver.getMajorVersion();
        }

        @Override
        public int getMinorVersion() {
            return sqliteDriver.getMinorVersion();
        }

        @Override
        public boolean jdbcCompliant() {
            return sqliteDriver.jdbcCompliant();
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            return sqliteDriver.getParentLogger();
        }

        private int openedCount() {
            return openedConnections.get();
        }

        private int closedCount() {
            return closedConnections.get();
        }
    }
}
