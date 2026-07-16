package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.sqlite.SQLiteConnection;
import org.sqlite.jdbc4.JDBC4PreparedStatement;
import reactor.core.Disposable;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryListItem;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class SqliteReactiveIsolationSteps {

    private static final Duration HANG_GUARD = Duration.ofSeconds(10);
    private static final String REQUIRED_DATABASE_EXECUTOR = "namespace-catalog-sqlite";

    private Path database;
    private String realJdbcUrl;
    private String recordingJdbcUrl;
    private SqliteNamespaceCatalogAdapter adapter;
    private NamespaceCatalogService catalog;
    private RecordingSqliteDriver recordingDriver;
    private Scheduler eventLoop;
    private Disposable querySubscription;
    private String eventLoopName;
    private final AtomicReference<String> querySubscriptionThread = new AtomicReference<>();
    private final AtomicReference<String> heartbeatThread = new AtomicReference<>();
    private final AtomicReference<List<RepositoryListItem>> queryResult = new AtomicReference<>();
    private final AtomicReference<Throwable> queryFailure = new AtomicReference<>();
    private final AtomicBoolean heartbeatCompletedBeforeRelease = new AtomicBoolean();
    private CountDownLatch queryCompleted;
    private CountDownLatch heartbeatCompleted;

    @Given("the production SQLite namespace catalog adapter uses the bounded database executor named {string} with a thread cap of {int} and a queue capacity of {int}")
    public void productionAdapterUsesBoundedDatabaseExecutor(
            String executorName,
            int threadCap,
            int queueCapacity) throws IOException {
        requireEqual(REQUIRED_DATABASE_EXECUTOR, executorName, "database executor name");
        requireEqual(1, threadCap, "database executor thread cap");
        requireEqual(8, queueCapacity, "database executor queue capacity");

        database = Files.createTempFile("req-sqlite-001-", ".sqlite");
        realJdbcUrl = "jdbc:sqlite:" + database;
        try (var schemaAdapter = new SqliteNamespaceCatalogAdapter(realJdbcUrl, threadCap, queueCapacity)) {
            schemaAdapter.initialize().block(HANG_GUARD);
        }

        recordingJdbcUrl = "jdbc:req-sqlite-001:" + UUID.randomUUID();
        adapter = new SqliteNamespaceCatalogAdapter(recordingJdbcUrl, threadCap, queueCapacity);
        catalog = new NamespaceCatalogService(adapter, adapter);
    }

    @Given("a controllable JDBC boundary records connection-open and query operations and pauses connection opening until explicitly released")
    public void controllableJdbcBoundaryRecordsAndPauses() throws SQLException {
        Driver sqliteDriver = DriverManager.getDriver(realJdbcUrl);
        recordingDriver = new RecordingSqliteDriver(recordingJdbcUrl, realJdbcUrl, sqliteDriver);
        DriverManager.registerDriver(recordingDriver);
    }

    @Given("a named single-thread reactive event-loop scheduler {string} is available")
    public void namedSingleThreadEventLoopIsAvailable(String schedulerName) {
        eventLoopName = schedulerName;
        eventLoop = Schedulers.newSingle(schedulerName);
    }

    @When("an application metadata query for group {string} is subscribed from {string}")
    public void applicationMetadataQueryIsSubscribed(String groupPath, String schedulerName) {
        requireEqual(eventLoopName, schedulerName, "query subscription scheduler");
        queryCompleted = new CountDownLatch(1);
        querySubscription = reactor.core.publisher.Flux.defer(() -> {
                    querySubscriptionThread.set(Thread.currentThread().getName());
                    return catalog.listRepositories(path(groupPath));
                })
                .collectList()
                .subscribeOn(eventLoop)
                .subscribe(
                        result -> {
                            queryResult.set(result);
                            queryCompleted.countDown();
                        },
                        failure -> {
                            queryFailure.set(failure);
                            queryCompleted.countDown();
                        });
    }

    @When("the JDBC boundary confirms that connection opening is paused on the designated database-executor thread")
    public void jdbcBoundaryConfirmsPausedConnectionOpening() {
        await(recordingDriver.connectionOpeningPaused(), "JDBC connection opening to pause");
        if (recordingDriver.wasReleased()) {
            throw new AssertionError("JDBC connection opening was released before the explicit release step");
        }
        if (queryCompleted.getCount() == 0) {
            throw new AssertionError("Metadata query completed while JDBC connection opening was held");
        }
        assertOneDesignatedDatabaseWorker(recordingDriver.operations(), REQUIRED_DATABASE_EXECUTOR);
    }

    @When("an independently scheduled heartbeat completes on the same event-loop thread before the JDBC boundary is released")
    public void heartbeatCompletesBeforeJdbcRelease() {
        heartbeatCompleted = new CountDownLatch(1);
        eventLoop.schedule(() -> {
            heartbeatThread.set(Thread.currentThread().getName());
            heartbeatCompletedBeforeRelease.set(!recordingDriver.wasReleased());
            heartbeatCompleted.countDown();
        });

        await(heartbeatCompleted, "event-loop heartbeat");
        if (!heartbeatCompletedBeforeRelease.get()) {
            throw new AssertionError("Heartbeat did not complete before explicit JDBC release");
        }
        if (queryCompleted.getCount() == 0) {
            throw new AssertionError("Held JDBC query completed before explicit JDBC release");
        }
    }

    @When("the JDBC boundary releases the held connection opening")
    public void jdbcBoundaryReleasesConnectionOpening() {
        recordingDriver.releaseConnectionOpening();
    }

    @Then("the application metadata query completes successfully")
    public void applicationMetadataQueryCompletesSuccessfully() {
        await(queryCompleted, "application metadata query");
        if (queryFailure.get() != null) {
            throw new AssertionError("Application metadata query failed", queryFailure.get());
        }
        if (queryResult.get() == null) {
            throw new AssertionError("Application metadata query completed without a result");
        }
    }

    @Then("the query subscription and heartbeat completion were observed on the same {string} thread")
    public void queryAndHeartbeatUseSameEventLoopThread(String schedulerName) {
        requireEqual(eventLoopName, schedulerName, "event-loop scheduler name");
        String subscriptionThread = requireObserved(querySubscriptionThread.get(), "query subscription thread");
        String observedHeartbeatThread = requireObserved(heartbeatThread.get(), "heartbeat thread");
        requireEqual(subscriptionThread, observedHeartbeatThread, "query subscription and heartbeat thread");
        requireThreadPrefix(subscriptionThread, schedulerName, "event-loop thread");
    }

    @Then("every recorded JDBC connection-open and query operation ran only on the one designated {string} database-executor thread")
    public void everyJdbcOperationUsesOneDatabaseWorker(String executorName) {
        List<JdbcOperation> operations = recordingDriver.operations();
        long connectionOpens = operations.stream()
                .filter(operation -> operation.kind() == JdbcOperationKind.CONNECTION_OPEN)
                .count();
        long preparedQueries = operations.stream()
                .filter(operation -> operation.kind() == JdbcOperationKind.PREPARED_QUERY_EXECUTION)
                .count();
        requireEqual(1L, connectionOpens, "recorded connection-open operations");
        requireEqual(1L, preparedQueries, "recorded prepared-statement query executions");
        assertOneDesignatedDatabaseWorker(operations, executorName);
    }

    @Then("no recorded JDBC operation ran on the event-loop thread")
    public void noJdbcOperationUsesEventLoopThread() {
        String subscriptionThread = requireObserved(querySubscriptionThread.get(), "query subscription thread");
        List<JdbcOperation> eventLoopOperations = recordingDriver.operations().stream()
                .filter(operation -> operation.threadName().equals(subscriptionThread)
                        || operation.threadName().startsWith(eventLoopName))
                .toList();
        if (!eventLoopOperations.isEmpty()) {
            throw new AssertionError("JDBC operations ran on the event-loop thread: " + eventLoopOperations);
        }
    }

    @After("@REQ-SQLITE-001")
    public void cleanUp() throws Exception {
        Throwable cleanupFailure = null;
        if (recordingDriver != null) {
            recordingDriver.releaseConnectionOpening();
        }
        if (querySubscription != null) {
            querySubscription.dispose();
        }
        if (adapter != null) {
            adapter.close();
        }
        if (eventLoop != null) {
            eventLoop.dispose();
        }
        if (recordingDriver != null) {
            try {
                DriverManager.deregisterDriver(recordingDriver);
            } catch (SQLException failure) {
                cleanupFailure = failure;
            }
        }
        if (database != null) {
            try {
                Files.deleteIfExists(database);
            } catch (IOException failure) {
                if (cleanupFailure == null) {
                    cleanupFailure = failure;
                } else {
                    cleanupFailure.addSuppressed(failure);
                }
            }
        }
        if (cleanupFailure != null) {
            throw new Exception("REQ-SQLITE-001 cleanup failed", cleanupFailure);
        }
    }

    private static void assertOneDesignatedDatabaseWorker(
            List<JdbcOperation> operations,
            String executorName) {
        if (operations.isEmpty()) {
            throw new AssertionError("No JDBC operations were recorded");
        }
        Set<String> workerThreads = operations.stream()
                .map(JdbcOperation::threadName)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (workerThreads.size() != 1) {
            throw new AssertionError("Expected exactly one database worker but observed " + workerThreads);
        }
        requireThreadPrefix(workerThreads.iterator().next(), executorName, "database executor thread");
    }

    private static void requireThreadPrefix(String threadName, String prefix, String description) {
        if (!threadName.startsWith(prefix)) {
            throw new AssertionError(description + " did not use prefix '" + prefix + "': " + threadName);
        }
    }

    private static String requireObserved(String value, String description) {
        if (value == null) {
            throw new AssertionError(description + " was not observed");
        }
        return value;
    }

    private static void await(CountDownLatch latch, String description) {
        try {
            if (!latch.await(HANG_GUARD.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new AssertionError("Timed out waiting for " + description);
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for " + description, failure);
        }
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private enum JdbcOperationKind {
        CONNECTION_OPEN,
        PREPARED_QUERY_EXECUTION
    }

    private record JdbcOperation(JdbcOperationKind kind, String threadName) {
    }

    private static final class RecordingSqliteDriver implements Driver {

        private final String acceptedUrl;
        private final String sqliteUrl;
        private final Driver sqliteDriver;
        private final CountDownLatch connectionOpeningPaused = new CountDownLatch(1);
        private final CountDownLatch releaseConnectionOpening = new CountDownLatch(1);
        private final AtomicBoolean released = new AtomicBoolean();
        private final CopyOnWriteArrayList<JdbcOperation> operations = new CopyOnWriteArrayList<>();

        private RecordingSqliteDriver(String acceptedUrl, String sqliteUrl, Driver sqliteDriver) {
            this.acceptedUrl = acceptedUrl;
            this.sqliteUrl = sqliteUrl;
            this.sqliteDriver = sqliteDriver;
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            record(JdbcOperationKind.CONNECTION_OPEN);
            connectionOpeningPaused.countDown();
            try {
                if (!releaseConnectionOpening.await(HANG_GUARD.toMillis(), TimeUnit.MILLISECONDS)) {
                    throw new SQLException("Timed out waiting for controlled JDBC connection release");
                }
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new SQLException("Interrupted while holding JDBC connection opening", failure);
            }
            Connection sqliteConnection = sqliteDriver.connect(sqliteUrl, info);
            if (sqliteConnection == null) {
                throw new SQLException("SQLite driver rejected its delegated URL");
            }
            return new RecordingSqliteConnection(sqliteConnection, this);
        }

        @Override
        public boolean acceptsURL(String url) {
            return acceptedUrl.equals(url);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) throws SQLException {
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

        private CountDownLatch connectionOpeningPaused() {
            return connectionOpeningPaused;
        }

        private void releaseConnectionOpening() {
            released.set(true);
            releaseConnectionOpening.countDown();
        }

        private boolean wasReleased() {
            return released.get();
        }

        private void record(JdbcOperationKind kind) {
            operations.add(new JdbcOperation(kind, Thread.currentThread().getName()));
        }

        private List<JdbcOperation> operations() {
            return List.copyOf(operations);
        }
    }

    private static final class RecordingSqliteConnection implements Connection {

        private final Connection delegate;
        private final SQLiteConnection sqliteConnection;
        private final RecordingSqliteDriver recorder;

        private RecordingSqliteConnection(
                Connection delegate,
                RecordingSqliteDriver recorder) throws SQLException {
            if (!(delegate instanceof SQLiteConnection sqlite)) {
                delegate.close();
                throw new SQLException("Delegated connection is not a real SQLite connection");
            }
            this.delegate = delegate;
            this.sqliteConnection = sqlite;
            this.recorder = recorder;
        }

        @Override
        public java.sql.Statement createStatement() throws SQLException {
            return delegate.createStatement();
        }

        @Override
        public PreparedStatement prepareStatement(String sql) throws SQLException {
            return new RecordingSqlitePreparedStatement(sqliteConnection, sql, recorder);
        }

        @Override
        public java.sql.CallableStatement prepareCall(String sql) throws SQLException {
            return delegate.prepareCall(sql);
        }

        @Override
        public String nativeSQL(String sql) throws SQLException {
            return delegate.nativeSQL(sql);
        }

        @Override
        public void setAutoCommit(boolean autoCommit) throws SQLException {
            delegate.setAutoCommit(autoCommit);
        }

        @Override
        public boolean getAutoCommit() throws SQLException {
            return delegate.getAutoCommit();
        }

        @Override
        public void commit() throws SQLException {
            delegate.commit();
        }

        @Override
        public void rollback() throws SQLException {
            delegate.rollback();
        }

        @Override
        public void close() throws SQLException {
            delegate.close();
        }

        @Override
        public boolean isClosed() throws SQLException {
            return delegate.isClosed();
        }

        @Override
        public java.sql.DatabaseMetaData getMetaData() throws SQLException {
            return delegate.getMetaData();
        }

        @Override
        public void setReadOnly(boolean readOnly) throws SQLException {
            delegate.setReadOnly(readOnly);
        }

        @Override
        public boolean isReadOnly() throws SQLException {
            return delegate.isReadOnly();
        }

        @Override
        public void setCatalog(String catalog) throws SQLException {
            delegate.setCatalog(catalog);
        }

        @Override
        public String getCatalog() throws SQLException {
            return delegate.getCatalog();
        }

        @Override
        public void setTransactionIsolation(int level) throws SQLException {
            delegate.setTransactionIsolation(level);
        }

        @Override
        public int getTransactionIsolation() throws SQLException {
            return delegate.getTransactionIsolation();
        }

        @Override
        public java.sql.SQLWarning getWarnings() throws SQLException {
            return delegate.getWarnings();
        }

        @Override
        public void clearWarnings() throws SQLException {
            delegate.clearWarnings();
        }

        @Override
        public java.sql.Statement createStatement(
                int resultSetType,
                int resultSetConcurrency) throws SQLException {
            return delegate.createStatement(resultSetType, resultSetConcurrency);
        }

        @Override
        public PreparedStatement prepareStatement(
                String sql,
                int resultSetType,
                int resultSetConcurrency) throws SQLException {
            return delegate.prepareStatement(sql, resultSetType, resultSetConcurrency);
        }

        @Override
        public java.sql.CallableStatement prepareCall(
                String sql,
                int resultSetType,
                int resultSetConcurrency) throws SQLException {
            return delegate.prepareCall(sql, resultSetType, resultSetConcurrency);
        }

        @Override
        public java.util.Map<String, Class<?>> getTypeMap() throws SQLException {
            return delegate.getTypeMap();
        }

        @Override
        public void setTypeMap(java.util.Map<String, Class<?>> map) throws SQLException {
            delegate.setTypeMap(map);
        }

        @Override
        public void setHoldability(int holdability) throws SQLException {
            delegate.setHoldability(holdability);
        }

        @Override
        public int getHoldability() throws SQLException {
            return delegate.getHoldability();
        }

        @Override
        public java.sql.Savepoint setSavepoint() throws SQLException {
            return delegate.setSavepoint();
        }

        @Override
        public java.sql.Savepoint setSavepoint(String name) throws SQLException {
            return delegate.setSavepoint(name);
        }

        @Override
        public void rollback(java.sql.Savepoint savepoint) throws SQLException {
            delegate.rollback(savepoint);
        }

        @Override
        public void releaseSavepoint(java.sql.Savepoint savepoint) throws SQLException {
            delegate.releaseSavepoint(savepoint);
        }

        @Override
        public java.sql.Statement createStatement(
                int resultSetType,
                int resultSetConcurrency,
                int resultSetHoldability) throws SQLException {
            return delegate.createStatement(resultSetType, resultSetConcurrency, resultSetHoldability);
        }

        @Override
        public PreparedStatement prepareStatement(
                String sql,
                int resultSetType,
                int resultSetConcurrency,
                int resultSetHoldability) throws SQLException {
            return delegate.prepareStatement(sql, resultSetType, resultSetConcurrency, resultSetHoldability);
        }

        @Override
        public java.sql.CallableStatement prepareCall(
                String sql,
                int resultSetType,
                int resultSetConcurrency,
                int resultSetHoldability) throws SQLException {
            return delegate.prepareCall(sql, resultSetType, resultSetConcurrency, resultSetHoldability);
        }

        @Override
        public PreparedStatement prepareStatement(String sql, int autoGeneratedKeys) throws SQLException {
            return delegate.prepareStatement(sql, autoGeneratedKeys);
        }

        @Override
        public PreparedStatement prepareStatement(String sql, int[] columnIndexes) throws SQLException {
            return delegate.prepareStatement(sql, columnIndexes);
        }

        @Override
        public PreparedStatement prepareStatement(String sql, String[] columnNames) throws SQLException {
            return delegate.prepareStatement(sql, columnNames);
        }

        @Override
        public java.sql.Clob createClob() throws SQLException {
            return delegate.createClob();
        }

        @Override
        public java.sql.Blob createBlob() throws SQLException {
            return delegate.createBlob();
        }

        @Override
        public java.sql.NClob createNClob() throws SQLException {
            return delegate.createNClob();
        }

        @Override
        public java.sql.SQLXML createSQLXML() throws SQLException {
            return delegate.createSQLXML();
        }

        @Override
        public boolean isValid(int timeout) throws SQLException {
            return delegate.isValid(timeout);
        }

        @Override
        public void setClientInfo(String name, String value) throws java.sql.SQLClientInfoException {
            delegate.setClientInfo(name, value);
        }

        @Override
        public void setClientInfo(Properties properties) throws java.sql.SQLClientInfoException {
            delegate.setClientInfo(properties);
        }

        @Override
        public String getClientInfo(String name) throws SQLException {
            return delegate.getClientInfo(name);
        }

        @Override
        public Properties getClientInfo() throws SQLException {
            return delegate.getClientInfo();
        }

        @Override
        public java.sql.Array createArrayOf(String typeName, Object[] elements) throws SQLException {
            return delegate.createArrayOf(typeName, elements);
        }

        @Override
        public java.sql.Struct createStruct(String typeName, Object[] attributes) throws SQLException {
            return delegate.createStruct(typeName, attributes);
        }

        @Override
        public void setSchema(String schema) throws SQLException {
            delegate.setSchema(schema);
        }

        @Override
        public String getSchema() throws SQLException {
            return delegate.getSchema();
        }

        @Override
        public void abort(java.util.concurrent.Executor executor) throws SQLException {
            delegate.abort(executor);
        }

        @Override
        public void setNetworkTimeout(java.util.concurrent.Executor executor, int milliseconds)
                throws SQLException {
            delegate.setNetworkTimeout(executor, milliseconds);
        }

        @Override
        public int getNetworkTimeout() throws SQLException {
            return delegate.getNetworkTimeout();
        }

        @Override
        public <T> T unwrap(Class<T> interfaceType) throws SQLException {
            return delegate.unwrap(interfaceType);
        }

        @Override
        public boolean isWrapperFor(Class<?> interfaceType) throws SQLException {
            return delegate.isWrapperFor(interfaceType);
        }
    }

    private static final class RecordingSqlitePreparedStatement extends JDBC4PreparedStatement {

        private final RecordingSqliteDriver recorder;

        private RecordingSqlitePreparedStatement(
                SQLiteConnection connection,
                String sql,
                RecordingSqliteDriver recorder) throws SQLException {
            super(connection, sql);
            this.recorder = recorder;
        }

        @Override
        public ResultSet executeQuery() throws SQLException {
            recorder.record(JdbcOperationKind.PREPARED_QUERY_EXECUTION);
            return super.executeQuery();
        }
    }
}
