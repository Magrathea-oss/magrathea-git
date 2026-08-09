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
import java.util.List;
import java.util.Map;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryCreationResult;
import works.magrathea.git.namespace.catalog.application.RepositoryListItem;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class NamespaceCatalogSteps {

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private NamespaceCatalogService catalog;
    private RepositoryCreationResult creationResult;

    @Before("@REQ-NS-001")
    public void startCatalog() throws IOException {
        database = Files.createTempFile("req-ns-001-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        adapter.initialize().block();
        catalog = new NamespaceCatalogService(adapter, adapter);
    }

    @After("@REQ-NS-001")
    public void stopCatalog() throws IOException {
        if (adapter != null) {
            adapter.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    @Given("the group {string} contains the subgroup {string}")
    @Given("the subgroup {string} contains the subgroup {string}")
    public void groupContainsSubgroup(String parentPath, String subgroup) {
        catalog.createHierarchy(path(parentPath + "/" + subgroup)).block();
    }

    @When("an authorized collaborator creates the repository {string} in {string}")
    public void authorizedCollaboratorCreatesRepository(String repositoryName, String groupPath) {
        creationResult = catalog.createForAuthorizedCollaborator(
                        new CreateRepositoryCommand(path(groupPath), repositoryName))
                .block();
    }

    @Then("the repository has the canonical path {string}")
    public void repositoryHasCanonicalPath(String expectedPath) {
        if (SharedScenarioContext.repositoryResponse != null) {
            // REQ-WEB-023: the repository REST detail response carries canonicalPath.
            requireEqual(expectedPath,
                    SharedScenarioContext.repositoryResponse.get("canonicalPath"),
                    "repository REST canonical path");
            return;
        }
        requireEqual(expectedPath, creationResult.canonicalPath(), "command result canonical path");
    }

    @Then("it is listed in the {string} group")
    public void repositoryIsListedInGroup(String groupPath) {
        if (SharedScenarioContext.repositoryResponse != null) {
            // REQ-WEB-023: assert the created repository is listed in the REST
            // listing of the parent subgroup through the real RouterFunction route.
            NamespaceCatalogRestAcceptanceHarness harness =
                    SharedScenarioContext.namespaceCatalogRestHarness;
            GroupId parentId =
                    SharedScenarioContext.repositorySeededGroupIds == null
                            ? null
                            : SharedScenarioContext.repositorySeededGroupIds.get(groupPath);
            if (harness == null || parentId == null) {
                throw new AssertionError(
                        "REQ-WEB-023 requires the REST harness and seeded subgroup '"
                                + groupPath + "'");
            }
            NamespaceCatalogRestAcceptanceHarness.ExchangeResult listing =
                    harness.listRepositories(parentId.value().toString());
            listing.requireStatus(200);
            listing.requireMediaType("application/hal+json");
            Map<String, Object> body = listing.checkedJson();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> repos =
                    (List<Map<String, Object>>) body.get("repositories");
            boolean present = repos.stream().anyMatch(r ->
                    "key-service".equals(r.get("name"))
                            && "engineering/platform/security/key-service"
                                    .equals(r.get("canonicalPath")));
            if (!present) {
                throw new AssertionError(
                        "Created repository was absent from the REST listing: " + repos);
            }
            return;
        }
        List<RepositoryListItem> listed = catalog.listRepositories(path(groupPath)).collectList().block();
        boolean present = listed.stream().anyMatch(item ->
                item.repositoryId().equals(creationResult.repositoryId())
                        && item.canonicalPath().equals(creationResult.canonicalPath()));
        if (!present) {
            throw new AssertionError("Created repository was absent from query projection: " + listed);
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
}
