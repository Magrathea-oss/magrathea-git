package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber glue for the single repository-first REQ-WEB-003 scenario. */
public final class ReqWeb003RepositoryFirstSteps {

    private final ReqWeb003RepositoryFirstAcceptanceHarness harness =
            new ReqWeb003RepositoryFirstAcceptanceHarness();

    @After("@REQ-WEB-003")
    public void closeHarness() throws Exception {
        harness.close();
    }

    @Given("principal {string} may view group {string}")
    public void principalMayViewGroup(String principal, String groupPath) {
        harness.seedViewableGroup(principal, groupPath);
    }

    @Given("repository {string} belongs to {string}")
    public void repositoryBelongsTo(String repository, String groupPath) {
        harness.seedRepositoryBelongingToGroup(repository, groupPath);
    }

    @Given(
            "the deployed service makes its file tree, commit history, and pull request {string}"
                    + " available to {string}")
    public void deployedServiceMakesRepositoryFactsAvailable(
            String pullRequestId, String principal) {
        harness.assertDeployedServiceFacts(pullRequestId, principal);
    }

    @Given("repository {string} has a project description and a README")
    public void repositoryHasProjectDescriptionAndReadme(String repository) {
        harness.assertProjectDescriptionAndReadmeSeeded(repository);
    }

    @When("{string} opens the {string} group page in a browser")
    public void opensGroupPageInBrowser(String principal, String groupPath) {
        harness.openGroupPageInBrowser(principal, groupPath);
    }

    @Then("its existing repositories are the primary route into collaboration")
    public void repositoriesArePrimaryRoute() {
        harness.assertRepositoriesArePrimaryRoute();
    }

    @Then(
            "repository creation is a secondary option that is labelled {string}"
                    + " and non-interactive when unavailable")
    public void repositoryCreationIsSecondary(String plannedLabel) {
        harness.assertRepositoryCreationIsSecondary(plannedLabel);
    }

    @When(
            "{string} follows repository {string} at a {int} by {int} pixel browser viewport")
    public void followsRepositoryAtViewport(
            String principal, String repository, int width, int height) {
        harness.followRepositoryAtViewport(principal, repository, width, height);
    }

    @Then("a compact repository header identifies the canonical path {string}")
    public void compactHeaderIdentifiesCanonicalPath(String canonicalPath) {
        harness.assertCompactCanonicalRepositoryHeader(canonicalPath);
    }

    @Then(
            "the {string}, {string}, and {string} sections appear directly below"
                    + " the repository header")
    public void repositorySectionsAppearDirectlyBelowHeader(
            String code, String commits, String pullRequests) {
        requireEquals("Code", code, "code section label");
        requireEquals("Commits", commits, "commits section label");
        requireEquals("Pull requests", pullRequests, "pull-requests section label");
        harness.assertPrimaryRepositoryNavigation();
    }

    @Then(
            "before scrolling, the code section shows the actual file tree and latest commit content"
                    + " from {string}")
    public void actualTreeAndLatestCommitAppearAboveFold(String repository) {
        harness.assertActualTreeAndLatestCommitAboveFold(repository);
    }

    @Then(
            "the file tree and commit content come from the deployed service rather than catalog,"
                    + " dashboard, or placeholder content")
    public void repositoryContentComesFromDeployedService() {
        harness.assertRepositoryContentComesFromDeployedService();
    }

    @Then("available repository actions appear with the content they affect")
    public void actionsAreContextual() {
        harness.assertContextualActionsAndNoAdvertisedNavigationCard();
    }

    @Then(
            "no separate generic {string} card competes with the repository content")
    public void noGenericAdvertisedNavigationCard(String cardTitle) {
        requireEquals("Advertised navigation", cardTitle, "forbidden generic card title");
        harness.assertContextualActionsAndNoAdvertisedNavigationCard();
    }

    @Then("the project description and README appear after the file list")
    public void projectDescriptionAndReadmeFollowFileList() {
        harness.assertProjectDescriptionAndReadmeFollowFileList();
    }

    @When(
            "{string} moves from code to a commit detail and then to pull request {string}"
                    + " through the pull requests section")
    public void movesThroughCommitAndPullRequest(
            String principal, String pullRequestId) {
        harness.moveFromCodeThroughCommitAndPullRequest(principal, pullRequestId);
    }

    @Then("the canonical repository path and current section remain clear at every destination")
    public void contextRemainsClear() {
        harness.assertRepositoryContextAtEveryDestination();
    }

    @Then("{string} can return to the code section without losing repository context")
    public void canReturnToCode(String principal) {
        harness.returnToCodeWithoutLosingContext(principal);
    }

    @When(
            "{string} follows the same journey using only a keyboard and at a narrow browser viewport")
    public void followsJourneyWithKeyboardAtNarrowViewport(String principal) {
        harness.followJourneyWithKeyboardAtNarrowViewport(principal);
    }

    @Then("every available action is keyboard operable and has a visible focus indicator")
    public void actionsAreKeyboardOperable() {
        harness.assertKeyboardOperableWithVisibleFocus();
    }

    @Then(
            "the repository header, section navigation, contextual actions, and content adapt without"
                    + " hiding the canonical path or current section")
    public void narrowLayoutPreservesContext() {
        harness.assertNarrowLayoutPreservesRepositoryContext();
    }

    @Then(
            "every capability unavailable from the deployed service is either absent or visibly"
                    + " labelled {string} and non-interactive")
    public void unavailableCapabilitiesAreTruthful(String plannedLabel) {
        harness.assertUnavailableCapabilitiesTruthful(plannedLabel);
    }

    @Then(
            "the experience retains the original Magrathea Git product name, visual template,"
                    + " components, assets, and copy")
    public void retainsOriginalMagratheaPresentation() {
        harness.assertOriginalMagratheaPresentation();
    }

    @Then(
            "Magrathea-owned navigation, components, assets, and copy contain no GitHub, Octocat,"
                    + " Invertocat, or other vendor name, logo, mascot, product lockup, or mark")
    public void magratheaOwnedPresentationHasNoVendorMarks() {
        harness.assertNoVendorMarks();
    }

    @Then("the experience neither claims nor implies vendor affiliation, endorsement, or sponsorship")
    public void noVendorAffiliationClaim() {
        harness.assertNoVendorAffiliationClaim();
    }

    @Then("every non-Magrathea asset has approved provenance and permission for its use")
    public void everyAssetHasApprovedProvenance() {
        harness.assertAssetProvenance();
    }

    private static void requireEquals(String expected, String actual, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + " expected '" + expected
                    + "' but was '" + actual + "'");
        }
    }
}
