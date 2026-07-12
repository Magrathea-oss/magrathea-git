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
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryCreationResult;
import works.magrathea.git.namespace.catalog.application.RepositoryListItem;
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
        requireEqual(expectedPath, creationResult.canonicalPath(), "command result canonical path");
    }

    @Then("it is listed in the {string} group")
    public void repositoryIsListedInGroup(String groupPath) {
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
