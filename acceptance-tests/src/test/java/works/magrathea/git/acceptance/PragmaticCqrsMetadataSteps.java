package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.AuthorizedCreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.AuthorizedRepositoryQuery;
import works.magrathea.git.namespace.catalog.application.AuthorizeRepositoryQueryPort;
import works.magrathea.git.namespace.catalog.application.CommittedRepositoryCreation;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.ProjectionLagStatus;
import works.magrathea.git.namespace.catalog.application.QueryRepositoriesForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.RepositoryQueryResult;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

public final class PragmaticCqrsMetadataSteps {

    private final Set<String> createPermissions = new HashSet<>();
    private final Set<String> queryPermissions = new HashSet<>();
    private final List<String> observations = new ArrayList<>();
    private Path database;
    private SqliteNamespaceCatalogAdapter authority;
    private SqliteNamespaceCatalogAdapter queryAuthority;
    private RecordingNamespaceCatalogPort observedAuthority;
    private RecordingNamespaceCatalogQueryPort observedQueryAuthority;
    private NamespaceCatalogService catalog;
    private CreateRepositoryForAuthorizedPrincipalUseCase createRepository;
    private QueryRepositoriesForAuthorizedPrincipalUseCase queryRepositories;
    private CommittedRepositoryCreation committedCreation;
    private RepositoryQueryResult queryResult;
    private MetadataSnapshot beforeQuery;
    private MetadataSnapshot afterQuery;
    private int createAuthorizationChecks;
    private int queryAuthorizationChecks;
    private int queryInvocationsBeforeAuthorizedQuery;
    private int commandInvocationsBeforeAuthorizedQuery;
    private int createAuthorizationChecksBeforeAuthorizedQuery;
    private int queryAuthorizationChecksBeforeAuthorizedQuery;
    private boolean authorizedQueryCompleted;
    private String authorizedQueryPrincipal;
    private String authorizedQueryGroupPath;
    private String requestingPrincipal;
    private String requestedRepository;

    @Before("@REQ-CQRS-001 or @REQ-CQRS-002 or @REQ-CQRS-003")
    public void startDurableAuthority() throws IOException {
        database = Files.createTempFile("req-cqrs-", ".sqlite");
        authority = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        authority.initialize().block();
        observedAuthority = new RecordingNamespaceCatalogPort(authority, observations);
        catalog = new NamespaceCatalogService(authority, authority);
        createRepository = new CreateRepositoryForAuthorizedPrincipalUseCase(
                (principalId, groupPath, repositoryName) -> {
                    createAuthorizationChecks++;
                    observations.add("authorize-create:" + principalId + ":Create Repository:"
                            + groupPath.canonicalPath() + "/" + repositoryName);
                    return Mono.just(createPermissions.contains(
                            permission(principalId, groupPath.canonicalPath())));
                },
                observedAuthority);
        queryRepositories = new QueryRepositoriesForAuthorizedPrincipalUseCase(
                (principalId, groupPath) -> {
                    queryAuthorizationChecks++;
                    observations.add("authorize-query:" + principalId + ":" + groupPath.canonicalPath());
                    return queryPermissions.contains(permission(principalId, groupPath.canonicalPath()));
                },
                observedAuthority);
    }

    @After("@REQ-CQRS-001 or @REQ-CQRS-002 or @REQ-CQRS-003")
    public void stopDurableAuthority() throws IOException {
        if (queryAuthority != null) {
            queryAuthority.close();
        }
        if (authority != null) {
            authority.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    @Given("the group {string} exists")
    public void groupExists(String groupPath) {
        catalog.createHierarchy(path(groupPath)).block();
    }

    @Given("principal {string} may create repositories in {string}")
    public void principalMayCreateRepositories(String principalId, String groupPath) {
        createPermissions.add(permission(principalId, groupPath));
    }

    @Given("principal {string} may query repositories in {string}")
    public void principalMayQueryRepositories(String principalId, String groupPath) {
        queryPermissions.add(permission(principalId, groupPath));
    }

    @Given("principal {string} may perform the task {string} in {string}")
    public void principalMayPerformTask(String principalId, String taskName, String groupPath) {
        if (!"Create Repository".equals(taskName)) {
            throw new AssertionError("Unexpected repository task: " + taskName);
        }
        createPermissions.add(permission(principalId, groupPath));
    }

    @Given("repository command and query responsibilities use the same durable SQLite metadata database as their authority")
    public void responsibilitiesUseSameDurableAuthority() {
        if (!Files.isRegularFile(database)
                || authority == null
                || createRepository == null
                || queryRepositories == null) {
            throw new AssertionError("Distinct responsibilities do not share a real file-backed SQLite authority");
        }
    }

    @Given("the authorized Phase {int} command responsibility has committed repository {string} to one file-backed SQLite metadata database")
    public void authorizedPhaseCommandCommittedRepository(int phase, String canonicalPath) {
        assertPhaseOne(phase);
        requestingPrincipal = "alice";
        requestedRepository = canonicalPath;
        int separator = canonicalPath.lastIndexOf('/');
        committedCreation = createRepository.execute(new AuthorizedCreateRepositoryCommand(
                        requestingPrincipal,
                        path(canonicalPath.substring(0, separator)),
                        canonicalPath.substring(separator + 1)))
                .block();

        assertEquals(1, createAuthorizationChecks, "Create Repository authorization checks");
        assertEquals(1, observedAuthority.createRepositoryInvocations, "Create Repository command invocations");
        assertEquals(1, observedAuthority.committedCreateTransactions, "committed Create Repository transactions");
        assertOrdered(
                "authorize-create:" + requestingPrincipal + ":Create Repository:" + canonicalPath,
                "command-create:" + canonicalPath,
                "command-commit:" + canonicalPath);
        if (committedCreation == null || !canonicalPath.equals(committedCreation.canonicalPath())) {
            throw new AssertionError("The authorized Create Repository command did not commit the requested repository");
        }
    }

    @Given("the Phase {int} query responsibility uses that same database file as its authority")
    public void phaseQueryUsesSameDatabaseFile(int phase) {
        assertPhaseOne(phase);
        queryAuthority = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        observedQueryAuthority = new RecordingNamespaceCatalogQueryPort(queryAuthority, observations);
        AuthorizeRepositoryQueryPort authorization = (principalId, groupPath) -> {
            queryAuthorizationChecks++;
            observations.add("authorize-query:" + principalId + ":" + groupPath.canonicalPath());
            return queryPermissions.contains(permission(principalId, groupPath.canonicalPath()));
        };
        queryRepositories = new QueryRepositoriesForAuthorizedPrincipalUseCase(
                authorization,
                observedQueryAuthority);
    }

    @Given("no messaging service, projection checkpoint store, or projection worker is available")
    public void projectionInfrastructureIsUnavailable() {
        if (queryAuthority == null
                || queryAuthority == authority
                || observedQueryAuthority == null
                || queryRepositories == null) {
            throw new AssertionError(
                    "Phase 1 query must be wired only to authorization and a separately opened same-file SQLite query repository");
        }
    }

    @When("{string} performs the authorized repository query for {string}")
    public void principalPerformsAuthorizedRepositoryQuery(String principalId, String groupPath) {
        createAuthorizationChecksBeforeAuthorizedQuery = createAuthorizationChecks;
        commandInvocationsBeforeAuthorizedQuery = observedAuthority.commandInvocations;
        queryAuthorizationChecksBeforeAuthorizedQuery = queryAuthorizationChecks;
        queryInvocationsBeforeAuthorizedQuery = observedQueryAuthority.repositoryQueryInvocations;
        authorizedQueryPrincipal = principalId;
        authorizedQueryGroupPath = groupPath;
        if (!queryPermissions.contains(permission(principalId, groupPath))
                || createPermissions.contains(permission(principalId, groupPath))) {
            throw new AssertionError("Query authorization must be independent from command authorization");
        }

        queryResult = queryRepositories.execute(
                        new AuthorizedRepositoryQuery(principalId, path(groupPath), committedCreation))
                .block();
        authorizedQueryCompleted = queryResult != null;
    }

    @Then("the query succeeds and includes repository {string}")
    public void successfulQueryIncludesRepository(String canonicalPath) {
        if (queryResult == null || queryResult.repositories().stream()
                .noneMatch(repository -> canonicalPath.equals(repository.canonicalPath()))) {
            throw new AssertionError("Authorized query did not retrieve the committed repository: " + queryResult);
        }
    }

    @Then("it completes without publishing a message, opening a message subscription, reading or writing a projection checkpoint, starting a projection worker, polling for projection progress, or waiting for projection lag")
    public void queryCompletesWithoutProjectionInfrastructure() {
        if (!authorizedQueryCompleted) {
            throw new AssertionError("The directly wired Phase 1 query did not complete successfully");
        }
        assertEquals(
                queryAuthorizationChecksBeforeAuthorizedQuery + 1,
                queryAuthorizationChecks,
                "query authorization checks");
        assertEquals(
                queryInvocationsBeforeAuthorizedQuery + 1,
                observedQueryAuthority.repositoryQueryInvocations,
                "one-shot separate query-side SQLite repository invocations");
        assertEquals(
                createAuthorizationChecksBeforeAuthorizedQuery,
                createAuthorizationChecks,
                "create authorization checks during query");
        assertEquals(
                commandInvocationsBeforeAuthorizedQuery,
                observedAuthority.commandInvocations,
                "command invocations during query");
        assertOrdered(
                "authorize-query:" + authorizedQueryPrincipal + ":" + authorizedQueryGroupPath,
                "query-repositories:" + authorizedQueryGroupPath);
    }

    @When("{string} submits the Create Repository command for {string}")
    public void principalSubmitsCreateRepositoryCommand(String principalId, String canonicalPath) {
        int separator = canonicalPath.lastIndexOf('/');
        String groupPath = canonicalPath.substring(0, separator);
        String repositoryName = canonicalPath.substring(separator + 1);
        committedCreation = createRepository.execute(
                        new AuthorizedCreateRepositoryCommand(
                                principalId, path(groupPath), repositoryName))
                .block();
    }

    @When("the authorized command transaction commits successfully")
    public void authorizedCommandTransactionCommitsSuccessfully() {
        if (committedCreation == null) {
            throw new AssertionError("The create command did not report a committed transaction");
        }
    }

    @When("{string} submits a state-changing request to create repository {string}")
    public void principalSubmitsStateChangingRequest(String principalId, String canonicalPath) {
        requestingPrincipal = principalId;
        requestedRepository = canonicalPath;
        int separator = canonicalPath.lastIndexOf('/');
        committedCreation = createRepository.execute(new AuthorizedCreateRepositoryCommand(
                        principalId,
                        path(canonicalPath.substring(0, separator)),
                        canonicalPath.substring(separator + 1)))
                .block();
        observations.add("application-success:" + canonicalPath);
    }

    @Then("the state change is committed only by the authorized task-named {string} command transaction")
    public void stateChangeUsesAuthorizedTaskNamedCommandTransaction(String taskName) {
        if (!"Create Repository".equals(taskName)) {
            throw new AssertionError("Unexpected command task name: " + taskName);
        }
        assertEquals(1, createAuthorizationChecks, "create authorization checks");
        assertEquals(1, observedAuthority.createRepositoryInvocations, "Create Repository command invocations");
        assertEquals(1, observedAuthority.committedCreateTransactions, "committed Create Repository transactions");
        assertOrdered(
                "authorize-create:" + requestingPrincipal + ":Create Repository:" + requestedRepository,
                "command-create:" + requestedRepository,
                "command-commit:" + requestedRepository,
                "application-success:" + requestedRepository);
    }

    @Then("that transaction creates exactly repository {string}")
    public void transactionCreatesExactlyRepository(String canonicalPath) throws SQLException {
        if (committedCreation == null || !canonicalPath.equals(committedCreation.canonicalPath())) {
            throw new AssertionError("Committed creation did not identify only the requested repository");
        }
        if (!observedAuthority.createdCanonicalPaths.equals(List.of(canonicalPath))) {
            throw new AssertionError("Unexpected command mutations: " + observedAuthority.createdCanonicalPaths);
        }
        List<String> storedPaths = repositoryPaths();
        if (!storedPaths.equals(List.of(canonicalPath))) {
            throw new AssertionError("SQLite authority contains unexpected repositories: " + storedPaths);
        }
    }

    @When("{string} immediately performs the authorized repository query for {string}")
    public void principalImmediatelyQueriesRepositories(String principalId, String groupPath) {
        queryResult = queryRepositories.execute(
                        new AuthorizedRepositoryQuery(
                                principalId, path(groupPath), committedCreation))
                .block();
    }

    @When("{string} performs the read-authorized repository query for {string}")
    public void principalPerformsReadAuthorizedQuery(String principalId, String groupPath) throws Exception {
        int commandInvocationsBefore = observedAuthority.commandInvocations;
        int committedTransactionsBefore = observedAuthority.committedCreateTransactions;
        int createAuthorizationChecksBefore = createAuthorizationChecks;
        int queryAuthorizationChecksBefore = queryAuthorizationChecks;
        int queryInvocationsBefore = observedAuthority.repositoryQueryInvocations;
        if (!queryPermissions.contains(permission(principalId, groupPath))
                || createPermissions.contains(permission(principalId, groupPath))) {
            throw new AssertionError("Query authorization must be independent from command authorization");
        }
        beforeQuery = metadataSnapshot();

        queryResult = queryRepositories.execute(
                        new AuthorizedRepositoryQuery(principalId, path(groupPath), committedCreation))
                .block();
        afterQuery = metadataSnapshot();

        assertEquals(queryAuthorizationChecksBefore + 1, queryAuthorizationChecks, "query authorization checks");
        assertEquals(queryInvocationsBefore + 1, observedAuthority.repositoryQueryInvocations, "query port invocations");
        assertEquals(createAuthorizationChecksBefore, createAuthorizationChecks, "create authorization checks during query");
        assertEquals(commandInvocationsBefore, observedAuthority.commandInvocations, "command port invocations during query");
        assertEquals(
                committedTransactionsBefore,
                observedAuthority.committedCreateTransactions,
                "command transactions during query");
        assertOrdered(
                "authorize-query:" + principalId + ":" + groupPath,
                "query-repositories:" + groupPath);
    }

    @Then("the query result includes repository {string}")
    public void queryResultIncludesRepository(String canonicalPath) {
        boolean included = queryResult.repositories().stream()
                .anyMatch(item -> item.canonicalPath().equals(canonicalPath));
        if (!included) {
            throw new AssertionError("Committed repository was absent from the immediate query: " + queryResult);
        }
    }

    @Then("the result reports no projection lag between that command commit and the query")
    public void resultReportsNoProjectionLag() {
        if (queryResult.projectionLagStatus() != ProjectionLagStatus.NO_PROJECTION_LAG) {
            throw new AssertionError("Immediate query reported projection lag: " + queryResult);
        }
    }

    @Then("the complete repository metadata state is identical before and after the query, with nothing created, changed, or deleted")
    public void completeMetadataStateIsIdentical() {
        if (beforeQuery == null || afterQuery == null) {
            throw new AssertionError("Canonical metadata snapshots were not captured around the query");
        }
        if (!beforeQuery.values().equals(afterQuery.values())) {
            throw new AssertionError("Repository metadata values changed during the query");
        }
        if (!Arrays.equals(beforeQuery.canonicalBytes(), afterQuery.canonicalBytes())) {
            throw new AssertionError("Canonical repository metadata bytes changed during the query");
        }
    }

    private List<String> repositoryPaths() throws SQLException {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT canonical_path FROM catalog_repository ORDER BY canonical_path");
                ResultSet results = statement.executeQuery()) {
            List<String> paths = new ArrayList<>();
            while (results.next()) {
                paths.add(results.getString(1));
            }
            return List.copyOf(paths);
        }
    }

    private MetadataSnapshot metadataSnapshot() throws SQLException, IOException {
        List<String> values = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
            List<String> tables = userTables(connection);
            for (String table : tables) {
                List<String> columns = tableColumns(connection, table);
                values.add("table:" + table);
                values.add("columns:" + String.join(",", columns));
                String order = columns.stream()
                        .map(PragmaticCqrsMetadataSteps::quoteIdentifier)
                        .reduce((left, right) -> left + ", " + right)
                        .orElseThrow();
                String sql = "SELECT * FROM " + quoteIdentifier(table) + " ORDER BY " + order;
                try (Statement statement = connection.createStatement();
                        ResultSet rows = statement.executeQuery(sql)) {
                    int rowNumber = 0;
                    while (rows.next()) {
                        values.add("row:" + rowNumber++);
                        for (int column = 1; column <= columns.size(); column++) {
                            byte[] bytes = rows.getBytes(column);
                            String encoded = bytes == null
                                    ? "null"
                                    : Base64.getEncoder().encodeToString(bytes);
                            values.add(columns.get(column - 1) + ":"
                                    + rows.getMetaData().getColumnTypeName(column) + ":" + encoded);
                        }
                    }
                }
            }
        }

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream canonical = new DataOutputStream(bytes)) {
            for (String value : values) {
                byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
                canonical.writeInt(encoded.length);
                canonical.write(encoded);
            }
        }
        return new MetadataSnapshot(bytes.toByteArray(), List.copyOf(values));
    }

    private static List<String> userTables(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name
                FROM sqlite_schema
                WHERE type = 'table' AND name NOT LIKE 'sqlite_%'
                ORDER BY name
                """);
                ResultSet results = statement.executeQuery()) {
            List<String> tables = new ArrayList<>();
            while (results.next()) {
                tables.add(results.getString(1));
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

    private void assertOrdered(String... expectedEvents) {
        int priorIndex = -1;
        for (String expectedEvent : expectedEvents) {
            int index = observations.indexOf(expectedEvent);
            if (index <= priorIndex) {
                throw new AssertionError("Expected ordered observation '" + expectedEvent + "' in " + observations);
            }
            priorIndex = index;
        }
    }

    private static void assertEquals(int expected, int actual, String description) {
        if (expected != actual) {
            throw new AssertionError(description + ": expected " + expected + " but was " + actual);
        }
    }

    private static String quoteIdentifier(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private static void assertPhaseOne(int phase) {
        if (phase != 1) {
            throw new AssertionError("Unexpected CQRS phase: " + phase);
        }
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    private static String permission(String principalId, String groupPath) {
        return principalId + "\n" + groupPath;
    }

    private record MetadataSnapshot(byte[] canonicalBytes, List<String> values) {
    }

    private static final class RecordingNamespaceCatalogQueryPort implements NamespaceCatalogQueryRepository {

        private final NamespaceCatalogQueryRepository queries;
        private final List<String> observations;
        private int repositoryQueryInvocations;

        private RecordingNamespaceCatalogQueryPort(
                NamespaceCatalogQueryRepository queries,
                List<String> observations) {
            this.queries = queries;
            this.observations = observations;
        }

        @Override
        public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath) {
            return Flux.defer(() -> {
                repositoryQueryInvocations++;
                observations.add("query-repositories:" + groupPath.canonicalPath());
                return queries.findRepositoriesIn(groupPath);
            });
        }

        @Override
        public Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath) {
            return Mono.defer(() -> queries.findRepositoryByCanonicalPath(canonicalPath));
        }

        @Override
        public Mono<RepositoryRow> findRepositoryById(java.util.UUID repositoryId) {
            return Mono.defer(() -> queries.findRepositoryById(repositoryId));
        }

        @Override
        public Mono<NamespacePath> findCurrentPermissionScope(
                String principalId,
                UUID repositoryId,
                RepositoryPermission permission) {
            return Mono.defer(() -> queries.findCurrentPermissionScope(
                    principalId, repositoryId, permission));
        }

        @Override
        public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
            return Mono.defer(() -> queries.findGovernanceByCanonicalPath(canonicalPath));
        }
    }

    private static final class RecordingNamespaceCatalogPort
            implements NamespaceCatalogCommandRepository, NamespaceCatalogQueryRepository {

        private final NamespaceCatalogCommandRepository commands;
        private final NamespaceCatalogQueryRepository queries;
        private final List<String> observations;
        private final List<String> createdCanonicalPaths = new ArrayList<>();
        private int commandInvocations;
        private int createRepositoryInvocations;
        private int committedCreateTransactions;
        private int repositoryQueryInvocations;

        private RecordingNamespaceCatalogPort(
                SqliteNamespaceCatalogAdapter authority,
                List<String> observations) {
            this.commands = authority;
            this.queries = authority;
            this.observations = observations;
        }

        @Override
        public Mono<Void> createGroup(GroupRow group) {
            return Mono.defer(() -> {
                commandInvocations++;
                return commands.createGroup(group);
            });
        }

        @Override
        public Mono<RepositoryRow> createRepository(RepositoryRow repository) {
            return Mono.defer(() -> {
                commandInvocations++;
                createRepositoryInvocations++;
                String canonicalPath = repository.canonicalPath().canonicalPath();
                createdCanonicalPaths.add(canonicalPath);
                observations.add("command-create:" + canonicalPath);
                return commands.createRepository(repository).doOnSuccess(created -> {
                    committedCreateTransactions++;
                    observations.add("command-commit:" + canonicalPath);
                });
            });
        }

        @Override
        public Mono<Void> saveCurrentGroupPermissionGrant(GroupPermissionGrantRow grant) {
            return Mono.defer(() -> commands.saveCurrentGroupPermissionGrant(grant));
        }

        @Override
        public Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
                RepositoryRow repository,
                GovernedRepositoryMetadataRow governanceMetadata) {
            return Mono.defer(() -> {
                commandInvocations++;
                return commands.createGovernedRepositoryPending(repository, governanceMetadata);
            });
        }

        @Override
        public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath) {
            return Flux.defer(() -> {
                repositoryQueryInvocations++;
                observations.add("query-repositories:" + groupPath.canonicalPath());
                return queries.findRepositoriesIn(groupPath);
            });
        }

        @Override
        public Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath) {
            return Mono.defer(() -> queries.findRepositoryByCanonicalPath(canonicalPath));
        }

        @Override
        public Mono<RepositoryRow> findRepositoryById(java.util.UUID repositoryId) {
            return Mono.defer(() -> queries.findRepositoryById(repositoryId));
        }

        @Override
        public Mono<NamespacePath> findCurrentPermissionScope(
                String principalId,
                UUID repositoryId,
                RepositoryPermission permission) {
            return Mono.defer(() -> queries.findCurrentPermissionScope(
                    principalId, repositoryId, permission));
        }

        @Override
        public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
            return Mono.defer(() -> queries.findGovernanceByCanonicalPath(canonicalPath));
        }
    }
}
