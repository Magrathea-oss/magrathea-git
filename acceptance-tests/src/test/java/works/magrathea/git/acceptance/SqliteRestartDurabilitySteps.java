package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorizeRepositoryCreationPort;
import works.magrathea.git.namespace.catalog.application.AuthorizedCreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.AuthorizedRepositoryQuery;
import works.magrathea.git.namespace.catalog.application.AuthorizeRepositoryQueryPort;
import works.magrathea.git.namespace.catalog.application.CommittedRepositoryCreation;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.ProjectionLagStatus;
import works.magrathea.git.namespace.catalog.application.QueryRepositoriesForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.RepositoryListItem;
import works.magrathea.git.namespace.catalog.application.RepositoryQueryResult;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class SqliteRestartDurabilitySteps {

    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 16;

    private Path databaseFile;
    private UUID expectedRepositoryId;
    private String expectedCanonicalPath;

    private SqliteNamespaceCatalogAdapter firstAdapter;
    private NamespaceCatalogService firstCatalog;
    private AuthorizeRepositoryCreationPort firstAuthorization;
    private CreateRepositoryForAuthorizedPrincipalUseCase firstCreateUseCase;
    private AuthorizedCreateRepositoryCommand firstCommand;
    private CommittedRepositoryCreation firstCommittedCreation;

    private SqliteNamespaceCatalogAdapter secondAdapter;
    private AuthorizeRepositoryQueryPort secondAuthorization;
    private QueryRepositoriesForAuthorizedPrincipalUseCase secondQueryUseCase;
    private CommittedRepositoryCreation reconstructedPrecedingCommit;
    private AuthorizedRepositoryQuery secondQuery;
    private RepositoryQueryResult secondQueryResult;

    @After("@REQ-SQLITE-002")
    public void removeTemporaryDatabase() throws IOException {
        if (secondAdapter != null) {
            secondAdapter.close();
            secondAdapter = null;
        }
        if (firstAdapter != null) {
            firstAdapter.close();
            firstAdapter = null;
        }
        if (databaseFile != null) {
            Files.deleteIfExists(databaseFile);
        }
    }

    @Given("a first single-node catalog uses production command application use cases and a production adapter against a newly created file-backed SQLite database")
    public void firstNodeUsesProductionCommandApplicationAndAdapter() throws IOException {
        databaseFile = Files.createTempFile("req-sqlite-002-", ".sqlite");
        firstAdapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl(databaseFile), DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        firstAdapter.initialize().block();
        firstCatalog = new NamespaceCatalogService(firstAdapter, firstAdapter);

        if (!Files.isRegularFile(databaseFile)) {
            throw new AssertionError("The first node did not use a real file-backed SQLite database");
        }
    }

    @Given("the first node's catalog service creates hierarchy {string} as catalog setup before any authorized command")
    public void firstNodeCatalogCreatesHierarchy(String groupPath) {
        if (firstCreateUseCase != null || firstCommand != null || firstCommittedCreation != null) {
            throw new AssertionError("Catalog setup must precede authorization and the command");
        }
        firstCatalog.createHierarchy(path(groupPath)).block();
    }

    @Given("on the first node principal {string} is authorized only for the task-named {string} command in {string}")
    public void firstNodeAuthorizesOnlyTaskNamedRepositoryCreation(
            String principalId, String taskName, String groupPath) {
        if (!"Create Repository".equals(taskName)) {
            throw new AssertionError("Unexpected task name: " + taskName);
        }

        String permittedPrincipal = principalId;
        String permittedGroup = groupPath;
        firstAuthorization = (candidatePrincipal, candidateGroup, candidateRepository) ->
                Mono.just(permittedPrincipal.equals(candidatePrincipal)
                        && permittedGroup.equals(candidateGroup.canonicalPath()));
        firstCreateUseCase = new CreateRepositoryForAuthorizedPrincipalUseCase(
                firstAuthorization, firstAdapter);

        assertTrue(
                Boolean.TRUE.equals(firstAuthorization
                        .mayCreate(principalId, path(groupPath), "road-runner")
                        .block()),
                "The task-named Create Repository command must be authorized");
        assertFalse(
                Boolean.TRUE.equals(firstAuthorization
                        .mayCreate("bob", path(groupPath), "road-runner")
                        .block()),
                "Another principal must not be authorized");
        assertFalse(
                Boolean.TRUE.equals(firstAuthorization
                        .mayCreate(principalId, path("engineering/other"), "road-runner")
                        .block()),
                "Another namespace must not be authorized");
    }

    @When("{string} submits that authorized command to create repository {string}")
    public void principalCreatesRepositoryThroughAuthorizedCommand(
            String principalId, String canonicalPath) {
        int separator = canonicalPath.lastIndexOf('/');
        firstCommand = new AuthorizedCreateRepositoryCommand(
                principalId,
                path(canonicalPath.substring(0, separator)),
                canonicalPath.substring(separator + 1));
        firstCommittedCreation = firstCreateUseCase.execute(firstCommand).block();
    }

    @Then("the committed result records the repository's exact UUID and canonical path {string}")
    public void committedResultRecordsExactIdentity(String canonicalPath) {
        if (firstCommittedCreation == null) {
            throw new AssertionError("The production command use case did not return a committed result");
        }
        if (!canonicalPath.equals(firstCommittedCreation.canonicalPath())) {
            throw new AssertionError("Unexpected committed canonical path: " + firstCommittedCreation);
        }
        expectedRepositoryId = firstCommittedCreation.repositoryId();
        expectedCanonicalPath = firstCommittedCreation.canonicalPath();
        if (expectedRepositoryId == null) {
            throw new AssertionError("The committed repository UUID was absent");
        }
    }

    @When("the first node's adapter and database schedulers are closed and disposed and all of its application and authorization objects are discarded")
    public void closeAndDiscardFirstNode() {
        firstAdapter.close();

        firstCommittedCreation = null;
        firstCommand = null;
        firstCreateUseCase = null;
        firstAuthorization = null;
        firstCatalog = null;
        firstAdapter = null;
        assertFirstNodeReferencesDiscarded();
    }

    @When("a second single-node catalog is independently assembled as a fresh-process simulation with a new production adapter, application query use case, and independently reconstructed query authorization for {string} against the exact same database file")
    public void independentlyAssembleSecondNode(String principalId) {
        assertFirstNodeReferencesDiscarded();
        if (!Files.isRegularFile(databaseFile)) {
            throw new AssertionError("The restart did not retain the exact SQLite database file");
        }

        secondAdapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl(databaseFile), DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        String permittedPrincipal = principalId;
        String permittedGroup = parentPath(expectedCanonicalPath);
        secondAuthorization = (candidatePrincipal, candidateGroup) ->
                permittedPrincipal.equals(candidatePrincipal)
                        && permittedGroup.equals(candidateGroup.canonicalPath());
        secondQueryUseCase = new QueryRepositoriesForAuthorizedPrincipalUseCase(
                secondAuthorization, secondAdapter);

        assertTrue(
                secondAuthorization.mayQuery(principalId, path(permittedGroup)),
                "The independently reconstructed query authorization must permit Alice");
        assertFalse(
                secondAuthorization.mayQuery("bob", path(permittedGroup)),
                "The second-node query authorization must not permit another principal");
    }

    @When("solely because the second node's query contract requires a preceding-commit observation to determine visibility status, that node reconstructs the observation from the expected repository UUID and canonical path retained by the test oracle")
    public void reconstructPrecedingCommitFromValueOracle() {
        reconstructedPrecedingCommit = new CommittedRepositoryCreation(
                expectedRepositoryId, expectedCanonicalPath);
    }

    @When("{string} performs the authorized repository query for {string} through the second node")
    public void principalQueriesThroughSecondNode(String principalId, String groupPath) {
        secondQuery = new AuthorizedRepositoryQuery(
                principalId, path(groupPath), reconstructedPrecedingCommit);
        secondQueryResult = secondQueryUseCase.execute(secondQuery).block();
    }

    @Then("the query includes exactly one repository with the same UUID and canonical path {string} recorded before the restart")
    public void queryIncludesExactlySameRepository(String canonicalPath) {
        if (!canonicalPath.equals(expectedCanonicalPath)) {
            throw new AssertionError("The scenario path differs from the retained path oracle");
        }
        if (secondQueryResult == null || secondQueryResult.repositories().size() != 1) {
            throw new AssertionError("Expected exactly one repository after restart: " + secondQueryResult);
        }

        RepositoryListItem repository = secondQueryResult.repositories().getFirst();
        if (!expectedRepositoryId.equals(repository.repositoryId())
                || !expectedCanonicalPath.equals(repository.canonicalPath())) {
            throw new AssertionError("The repository identity changed across restart: " + repository);
        }
        if (secondQueryResult.projectionLagStatus() != ProjectionLagStatus.NO_PROJECTION_LAG) {
            throw new AssertionError("The same-file query reported projection lag: " + secondQueryResult);
        }
    }

    @Then("no first-node object crosses the restart boundary; only installation-configuration values, the database-file path, and the expected repository UUID and canonical path are retained by the test oracle")
    public void noFirstNodeObjectCrossesRestartBoundary() {
        assertFirstNodeReferencesDiscarded();
        if (databaseFile == null
                || expectedRepositoryId == null
                || expectedCanonicalPath == null) {
            throw new AssertionError("The allowed restart-boundary value oracle is incomplete");
        }
    }

    private void assertFirstNodeReferencesDiscarded() {
        if (firstAdapter != null
                || firstCatalog != null
                || firstAuthorization != null
                || firstCreateUseCase != null
                || firstCommand != null
                || firstCommittedCreation != null) {
            throw new AssertionError("A first-node adapter, service, use-case, authorization, or command object survived");
        }
    }

    private static String jdbcUrl(Path database) {
        return "jdbc:sqlite:" + database;
    }

    private static String parentPath(String canonicalPath) {
        return canonicalPath.substring(0, canonicalPath.lastIndexOf('/'));
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }
}
