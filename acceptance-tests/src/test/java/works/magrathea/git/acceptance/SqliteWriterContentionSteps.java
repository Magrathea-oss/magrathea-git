package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import works.magrathea.git.governance.application.AuthorizeRepositoryCreationPort;
import works.magrathea.git.namespace.catalog.application.AuthorizedCreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.CommittedRepositoryCreation;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogOperationalException;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

public final class SqliteWriterContentionSteps {

    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 16;
    private static final int CONFIGURED_BUSY_TIMEOUT_MILLISECONDS = 50;

    private Path databaseFile;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter adapter;
    private NamespaceCatalogService catalog;
    private RecordingCommandRepository recordingCommands;
    private CreateRepositoryForAuthorizedPrincipalUseCase createRepository;
    private Connection writerLockConnection;
    private boolean writerLockHeld;
    private MetadataSnapshot baselineSnapshot;
    private MetadataSnapshot finalSnapshot;
    private Signal<CommittedRepositoryCreation> terminalSignal;
    private NamespaceCatalogOperationalException operationalFailure;
    private String attemptedCanonicalPath;

    @After("@REQ-SQLITE-003")
    public void closeDatabaseResources() throws Exception {
        releaseWriterLockIfHeld();
        if (adapter != null) {
            adapter.close();
            adapter = null;
        }
        if (databaseFile != null) {
            Files.deleteIfExists(Path.of(databaseFile + "-wal"));
            Files.deleteIfExists(Path.of(databaseFile + "-shm"));
            Files.deleteIfExists(databaseFile);
        }
    }

    @Given("the production namespace catalog adapter and command use case use a real file-backed SQLite database containing group {string} and baseline repository {string}")
    public void productionCatalogContainsBaselineRepository(String groupPath, String baselineRepository)
            throws Exception {
        databaseFile = Files.createTempFile("req-sqlite-003-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + databaseFile;
        adapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl,
                DATABASE_THREAD_CAP,
                DATABASE_QUEUE_CAP,
                CONFIGURED_BUSY_TIMEOUT_MILLISECONDS);
        adapter.initialize().block();
        catalog = new NamespaceCatalogService(adapter, adapter);
        catalog.createHierarchy(path(groupPath)).block();

        AuthorizedCreateRepositoryCommand setupCommand = command("catalog-setup", baselineRepository);
        CreateRepositoryForAuthorizedPrincipalUseCase setupUseCase =
                new CreateRepositoryForAuthorizedPrincipalUseCase(
                        (principal, group, repository) -> Mono.just(
                                "catalog-setup".equals(principal)
                                        && groupPath.equals(group.canonicalPath())),
                        adapter);
        CommittedRepositoryCreation baseline = setupUseCase.execute(setupCommand).block();

        if (!Files.isRegularFile(databaseFile)
                || baseline == null
                || !baselineRepository.equals(baseline.canonicalPath())) {
            throw new AssertionError("The real SQLite baseline repository was not committed");
        }
        baselineSnapshot = metadataSnapshot();
        assertRepositoryCount(baselineRepository, 1);
    }

    @Given("the adapter has an explicit SQLite busy timeout of {int} milliseconds with no adapter or application retry after that policy is exhausted")
    public void adapterHasExplicitBusyTimeout(int expectedTimeoutMilliseconds) {
        if (expectedTimeoutMilliseconds != CONFIGURED_BUSY_TIMEOUT_MILLISECONDS
                || adapter.busyTimeoutMilliseconds() != expectedTimeoutMilliseconds) {
            throw new AssertionError("The adapter does not expose the scenario's explicit busy timeout");
        }
    }

    @Given("principal {string} is authorized only for the task-named {string} command in {string}")
    public void principalIsAuthorizedOnlyForCreateRepository(
            String principalId, String taskName, String groupPath) {
        if (!"Create Repository".equals(taskName)) {
            throw new AssertionError("Unexpected task name: " + taskName);
        }

        AuthorizeRepositoryCreationPort authorization = (principal, group, repository) ->
                Mono.just(principalId.equals(principal)
                        && groupPath.equals(group.canonicalPath()));
        recordingCommands = new RecordingCommandRepository(adapter);
        createRepository = new CreateRepositoryForAuthorizedPrincipalUseCase(
                authorization, recordingCommands);

        assertTrue(
                Boolean.TRUE.equals(authorization
                        .mayCreate(principalId, path(groupPath), "road-runner")
                        .block()),
                "Alice must be authorized for Create Repository in the configured group");
        assertFalse(
                Boolean.TRUE.equals(authorization
                        .mayCreate("bob", path(groupPath), "road-runner")
                        .block()),
                "Another principal must not be authorized");
        assertFalse(
                Boolean.TRUE.equals(authorization
                        .mayCreate(principalId, path("engineering/other"), "road-runner")
                        .block()),
                "Alice must not be authorized in another group");
    }

    @Given("an independent database connection has acquired and holds the SQLite writer lock until explicitly released")
    public void independentConnectionHoldsWriterLock() throws SQLException {
        writerLockConnection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = writerLockConnection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 0");
            statement.execute("BEGIN IMMEDIATE");
        }
        writerLockHeld = true;
    }

    @When("{string} submits the production authorized command to create repository {string} while the writer lock remains held")
    public void principalSubmitsCreateWhileWriterLockIsHeld(
            String principalId, String canonicalPath) {
        if (!writerLockHeld) {
            throw new AssertionError("The independent writer lock was not held");
        }
        attemptedCanonicalPath = canonicalPath;
        terminalSignal = createRepository.execute(command(principalId, canonicalPath))
                .materialize()
                .block();
    }

    @Then("the command terminates after the configured contention policy is exhausted without returning a committed-success result")
    public void commandTerminatesWithoutCommittedSuccess() {
        if (terminalSignal == null || !terminalSignal.isOnError() || terminalSignal.hasValue()) {
            throw new AssertionError("The contended command did not terminate with an error signal");
        }
        if (recordingCommands.createRepositoryInvocations != 1) {
            throw new AssertionError("The application or adapter retried after SQLite exhausted its busy policy");
        }
    }

    @Then("its terminal signal carries a stable typed operational outcome with sanitized operation identifier {string}, contention category {string}, and configured busy timeout {int} milliseconds")
    public void terminalSignalCarriesTypedOperationalOutcome(
            String operation, String category, int timeoutMilliseconds) {
        Throwable failure = terminalSignal.getThrowable();
        if (!(failure instanceof NamespaceCatalogOperationalException typedFailure)) {
            throw new AssertionError("Expected a typed Namespace Catalog operational failure", failure);
        }
        operationalFailure = typedFailure;

        if (!operation.equals(operationalFailure.operation())
                || !category.equals(operationalFailure.category().name())
                || timeoutMilliseconds != operationalFailure.configuredBusyTimeoutMilliseconds()) {
            throw new AssertionError("Unexpected stable contention outcome fields");
        }
        if (!(operationalFailure.getCause() instanceof SQLException)) {
            throw new AssertionError("The original SQLite SQLException was not preserved as the cause");
        }
    }

    @Then("the operational outcome contains neither SQL text nor the database file path")
    public void operationalOutcomeIsSanitized() {
        String publicOutcome = String.join(
                "|",
                operationalFailure.operation(),
                operationalFailure.category().name(),
                Integer.toString(operationalFailure.configuredBusyTimeoutMilliseconds()),
                operationalFailure.getMessage());
        String lowerCaseOutcome = publicOutcome.toLowerCase(java.util.Locale.ROOT);
        assertFalse(publicOutcome.contains(databaseFile.toString()), "Database path leaked");
        assertFalse(publicOutcome.contains(jdbcUrl), "JDBC URL leaked");
        assertFalse(lowerCaseOutcome.contains("insert into"), "SQL statement leaked");
        assertFalse(lowerCaseOutcome.contains("catalog_repository"), "SQL table name leaked");
        assertFalse(lowerCaseOutcome.contains("repository_id"), "SQL column name leaked");
    }

    @When("the independent connection releases the writer lock and a fresh direct-authority metadata snapshot is read")
    public void releaseWriterLockAndReadFreshSnapshot() throws Exception {
        releaseWriterLockIfHeld();
        finalSnapshot = metadataSnapshot();
    }

    @Then("repository {string} is absent and the complete metadata snapshot is identical to the baseline")
    public void attemptedRepositoryIsAbsentAndSnapshotIsUnchanged(String canonicalPath)
            throws SQLException {
        if (!canonicalPath.equals(attemptedCanonicalPath)) {
            throw new AssertionError("The asserted repository differs from the attempted repository");
        }
        assertRepositoryCount(canonicalPath, 0);
        if (baselineSnapshot == null || !baselineSnapshot.equals(finalSnapshot)) {
            throw new AssertionError("SQLite metadata changed during the failed transaction");
        }
    }

    @Then("the attempted transaction was rolled back without any partial repository or associated metadata row")
    public void attemptedTransactionWasFullyRolledBack() throws SQLException {
        assertRepositoryCount(attemptedCanonicalPath, 0);
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM repository_governance_metadata metadata
                        LEFT JOIN catalog_repository repository
                          ON repository.repository_id = metadata.repository_id
                        WHERE repository.repository_id IS NULL
                        """);
                ResultSet result = statement.executeQuery()) {
            if (!result.next() || result.getInt(1) != 0) {
                throw new AssertionError("A partial associated metadata row survived rollback");
            }
        }
    }

    private void releaseWriterLockIfHeld() throws SQLException {
        if (writerLockConnection == null) {
            return;
        }
        try {
            if (writerLockHeld) {
                try (Statement statement = writerLockConnection.createStatement()) {
                    statement.execute("ROLLBACK");
                }
                writerLockHeld = false;
            }
        } finally {
            writerLockConnection.close();
            writerLockConnection = null;
        }
    }

    private MetadataSnapshot metadataSnapshot() throws SQLException {
        List<String> values = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            for (TableDefinition table : userTables(connection)) {
                values.add("table:" + table.name());
                values.add("schema:" + table.schema());
                List<String> columns = tableColumns(connection, table.name());
                values.add("columns:" + String.join(",", columns));
                String order = columns.stream()
                        .map(SqliteWriterContentionSteps::quoteIdentifier)
                        .reduce((left, right) -> left + ", " + right)
                        .orElseThrow();
                String query = "SELECT * FROM " + quoteIdentifier(table.name()) + " ORDER BY " + order;
                try (Statement statement = connection.createStatement();
                        ResultSet rows = statement.executeQuery(query)) {
                    int rowNumber = 0;
                    while (rows.next()) {
                        values.add("row:" + rowNumber++);
                        for (int column = 1; column <= columns.size(); column++) {
                            byte[] bytes = rows.getBytes(column);
                            values.add(columns.get(column - 1) + ":"
                                    + rows.getMetaData().getColumnTypeName(column) + ":"
                                    + (bytes == null ? "null" : Base64.getEncoder().encodeToString(bytes)));
                        }
                    }
                }
            }
        }
        return new MetadataSnapshot(List.copyOf(values));
    }

    private static List<TableDefinition> userTables(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name, sql
                FROM sqlite_schema
                WHERE type = 'table' AND name NOT LIKE 'sqlite_%'
                ORDER BY name
                """);
                ResultSet results = statement.executeQuery()) {
            List<TableDefinition> tables = new ArrayList<>();
            while (results.next()) {
                tables.add(new TableDefinition(results.getString(1), results.getString(2)));
            }
            return List.copyOf(tables);
        }
    }

    private static List<String> tableColumns(Connection connection, String table) throws SQLException {
        String escapedTable = table.replace("'", "''");
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("PRAGMA table_info('" + escapedTable + "')")) {
            List<String> columns = new ArrayList<>();
            while (results.next()) {
                columns.add(results.getString("name"));
            }
            return List.copyOf(columns);
        }
    }

    private void assertRepositoryCount(String canonicalPath, int expectedCount) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT COUNT(*) FROM catalog_repository WHERE canonical_path = ?")) {
            statement.setString(1, canonicalPath);
            try (ResultSet result = statement.executeQuery()) {
                int actualCount = result.next() ? result.getInt(1) : -1;
                if (actualCount != expectedCount) {
                    throw new AssertionError("Unexpected direct-authority repository count");
                }
            }
        }
    }

    private static AuthorizedCreateRepositoryCommand command(
            String principalId, String canonicalPath) {
        int separator = canonicalPath.lastIndexOf('/');
        return new AuthorizedCreateRepositoryCommand(
                principalId,
                path(canonicalPath.substring(0, separator)),
                canonicalPath.substring(separator + 1));
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    private static String quoteIdentifier(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private record TableDefinition(String name, String schema) {
    }

    private record MetadataSnapshot(List<String> values) {
    }

    private static final class RecordingCommandRepository implements NamespaceCatalogCommandRepository {

        private final NamespaceCatalogCommandRepository delegate;
        private int createRepositoryInvocations;

        private RecordingCommandRepository(NamespaceCatalogCommandRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Mono<Void> createGroup(GroupRow group) {
            return delegate.createGroup(group);
        }

        @Override
        public Mono<RepositoryRow> createRepository(RepositoryRow repository) {
            return Mono.defer(() -> {
                createRepositoryInvocations++;
                return delegate.createRepository(repository);
            });
        }

        @Override
        public Mono<Void> saveCurrentGroupPermissionGrant(GroupPermissionGrantRow grant) {
            return delegate.saveCurrentGroupPermissionGrant(grant);
        }

        @Override
        public Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
                RepositoryRow repository,
                GovernedRepositoryMetadataRow governanceMetadata) {
            return delegate.createGovernedRepositoryPending(repository, governanceMetadata);
        }
    }
}
