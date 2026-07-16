package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import works.magrathea.git.namespace.catalog.application.AuthorizedCreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.AuthorizedRepositoryQuery;
import works.magrathea.git.namespace.catalog.application.CommittedRepositoryCreation;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.ProjectionLagStatus;
import works.magrathea.git.namespace.catalog.application.QueryRepositoriesForAuthorizedPrincipalUseCase;
import works.magrathea.git.namespace.catalog.application.RepositoryQueryResult;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class PragmaticCqrsMetadataSteps {

    private final Set<String> createPermissions = new HashSet<>();
    private final Set<String> queryPermissions = new HashSet<>();
    private Path database;
    private SqliteNamespaceCatalogAdapter authority;
    private NamespaceCatalogService catalog;
    private CreateRepositoryForAuthorizedPrincipalUseCase createRepository;
    private QueryRepositoriesForAuthorizedPrincipalUseCase queryRepositories;
    private CommittedRepositoryCreation committedCreation;
    private RepositoryQueryResult queryResult;

    @Before("@REQ-CQRS-001")
    public void startDurableAuthority() throws IOException {
        database = Files.createTempFile("req-cqrs-001-", ".sqlite");
        authority = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        authority.initialize().block();
        catalog = new NamespaceCatalogService(authority, authority);
        createRepository = new CreateRepositoryForAuthorizedPrincipalUseCase(
                (principalId, groupPath, repositoryName) ->
                        createPermissions.contains(permission(principalId, groupPath.canonicalPath())),
                authority);
        queryRepositories = new QueryRepositoriesForAuthorizedPrincipalUseCase(
                (principalId, groupPath) ->
                        queryPermissions.contains(permission(principalId, groupPath.canonicalPath())),
                authority);
    }

    @After("@REQ-CQRS-001")
    public void stopDurableAuthority() throws IOException {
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

    @Given("repository command and query responsibilities use the same durable SQLite metadata database as their authority")
    public void responsibilitiesUseSameDurableAuthority() {
        if (!Files.isRegularFile(database)
                || authority == null
                || createRepository == null
                || queryRepositories == null) {
            throw new AssertionError("Distinct responsibilities do not share a real file-backed SQLite authority");
        }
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

    @When("{string} immediately performs the authorized repository query for {string}")
    public void principalImmediatelyQueriesRepositories(String principalId, String groupPath) {
        queryResult = queryRepositories.execute(
                        new AuthorizedRepositoryQuery(
                                principalId, path(groupPath), committedCreation))
                .block();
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

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    private static String permission(String principalId, String groupPath) {
        return principalId + "\n" + groupPath;
    }
}
