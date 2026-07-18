package works.magrathea.git.repository.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;

public final class RepositoryCreationSteps {

    private final RepositoryCreationAcceptanceHarness harness =
            new RepositoryCreationAcceptanceHarness();

    @Before("@REQ-REPO-001")
    public void prepareProductionJourney() throws IOException {
        harness.start();
    }

    @After("@REQ-REPO-001")
    public void closeProductionJourney() throws IOException {
        harness.stop();
    }

    @Given("the group {string} exists")
    public void groupExists(String canonicalPath) {
        harness.createGroup(canonicalPath);
    }

    @Given("principal {string} may create repositories in {string}")
    public void principalMayCreateRepositories(String principalId, String canonicalGroupPath) {
        harness.authorizeRepositoryCreation(principalId, canonicalGroupPath);
    }

    @Given("{string} has deliberately selected an exact governance profile family, version, and semantic hash")
    public void principalSelectedExactInstalledProfile(String principalId) {
        harness.selectExactInstalledProfile(principalId);
    }

    @When("{string} creates the repository {string}")
    public void principalCreatesRepository(String principalId, String repositoryName) {
        harness.createRepository(principalId, repositoryName);
    }

    @Then("repository {string} is available in the catalogue")
    public void repositoryIsAvailableInCatalogue(String canonicalPath) {
        harness.requireCatalogRepository(canonicalPath);
    }

    @Then("its SSH clone location uses the fixed transport username {string}")
    public void sshCloneLocationUsesFixedUsername(String username) {
        harness.requireFixedTransportUsername(username);
    }

    @Then("the repository remains non-writable until its selected profile bootstrap is verified")
    public void repositoryRemainsNonWritableUntilBootstrap() {
        harness.requirePendingBootstrapState();
    }
}
