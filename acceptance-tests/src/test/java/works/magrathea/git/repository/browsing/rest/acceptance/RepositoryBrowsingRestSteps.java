package works.magrathea.git.repository.browsing.rest.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Cucumber glue for the REQ-WEB-001 backend REST slice: navigate from a nested
 * group to repository code. Steps drive the real repository-browsing REST
 * handler and the real namespace-catalog repository page through real exchanges.
 */
public final class RepositoryBrowsingRestSteps {

    private RepositoryBrowsingRestAcceptanceHarness harness;

    @After("@REQ-WEB-001")
    public void close() {
        if (harness != null) {
            harness.close();
            harness = null;
        }
    }

    private RepositoryBrowsingRestAcceptanceHarness harness() {
        if (harness == null) {
            harness = new RepositoryBrowsingRestAcceptanceHarness();
            try {
                harness.start();
            } catch (Exception failure) {
                throw new IllegalStateException(
                        "Cannot start repository-browsing REST acceptance", failure);
            }
        }
        return harness;
    }

    @Given("principal {string} may view group {string}")
    public void principalMayViewGroup(String principalId, String groupPath) {
        harness().seedGroup(groupPath);
    }

    @Given("repository {string} belongs to {string}")
    public void repositoryBelongsTo(String repositoryName, String groupPath) {
        harness().seedRepository(groupPath, repositoryName);
    }

    @When("{string} opens the {string} group page")
    public void opensGroupPage(String principalId, String groupPath) {
        harness().requireRepositoryListedOnGroupPage();
    }

    @When("follows repository {string}")
    public void followsRepository(String repositoryName) {
        harness().openRepositoryPage();
    }

    @Then("the repository page identifies the full path {string}")
    public void repositoryPageIdentifiesFullPath(String fullPath) {
        harness().requireFullPath(fullPath);
    }

    @Then("the repository page presents GitHub-familiar navigation to code, commits, and pull requests")
    public void repositoryPagePresentsNavigation() {
        harness().requireNavigationToCodeCommitsPullRequests();
    }

    @Then("{string} can open the code section as a file browser for {string}")
    public void canOpenCodeSection(String principalId, String fullPath) {
        harness().requireCodeFileBrowser(fullPath);
    }

    @Then("{string} can open the commits section and the pull requests section for {string}")
    public void canOpenCommitsAndPullRequests(String principalId, String fullPath) {
        harness().requireCommitsAndPullRequestsSections(fullPath);
    }
}
