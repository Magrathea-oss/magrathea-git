package works.magrathea.git.repository.browsing.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

public final class RepositoryBrowsingSteps {

    private final RepositoryBrowsingAcceptanceHarness harness =
            new RepositoryBrowsingAcceptanceHarness();

    @After("@REQ-REPO-002 or @REQ-REPO-003")
    public void closeProductionJourney() {
        harness.close();
    }

    @Given("the catalogue resolves {string} to its stable repository identity")
    public void catalogueResolvesCanonicalRoute(String canonicalRoute) {
        harness.resolveCanonicalRoute(canonicalRoute);
    }

    @Given("current {string} permission allows principal {string} for that repository identity")
    public void currentPermissionAllowsPrincipal(String permission, String principalId) {
        harness.allowCurrentRead(permission, principalId);
    }

    @Given("Git symbolic {string} points to {string} at commit {string}")
    public void symbolicHeadPointsTo(String head, String exactRef, String commitLabel) {
        harness.symbolicHeadPointsTo(head, exactRef, commitLabel);
    }

    @Given("root file {string} at commit {string} contains {string}")
    public void rootFileAtCommitContains(String path, String commitLabel, String content) {
        harness.rootFileContains(path, commitLabel, content);
    }

    @When("{string} browses the root tree of {string}")
    public void principalBrowsesRoot(String principalId, String canonicalRoute) {
        harness.browseRoot(principalId, canonicalRoute);
    }

    @When("{string} moves from commit {string} to commit {string} before the README is opened")
    public void refMovesBeforeReadmeOpen(
            String exactRef, String oldCommitLabel, String newCommitLabel) {
        harness.moveRef(exactRef, oldCommitLabel, newCommitLabel);
    }

    @When("{string} opens root file {string} from that browse")
    public void principalOpensRootFile(String principalId, String path) {
        harness.openRootFileFromBrowse(principalId, path);
    }

    @Then("each read is authorized with principal {string}, the stable repository identity, and current {string} before hosted Git is accessed")
    public void eachReadIsAuthorizedBeforeGit(String principalId, String permission) {
        harness.requireEachReadAuthorizedBeforeStorage(principalId, permission);
    }

    @Then("the tree and README results both identify commit {string}")
    public void treeAndReadmeIdentifyCommit(String commitLabel) {
        harness.requireTreeAndFileAtCommit(commitLabel);
    }

    @Then("the tree contains the exact root entry {string}")
    public void treeContainsExactEntry(String path) {
        harness.requireTreeEntry(path);
    }

    @Then("the opened README contains {string} rather than {string}")
    public void openedReadmeUsesCapturedCommit(String expected, String rejected) {
        harness.requireOpenedContent(expected, rejected);
    }

    @Then("the tree result is bounded and states whether it is complete or truncated")
    public void treeIsBoundedAndCompletenessAware() {
        harness.requireTreeBoundedWithExplicitCompleteness();
    }

    @Then("neither browsing read changes a repository ref")
    public void browsingReadsDoNotChangeRefs() {
        harness.requireBrowsingRefsUnchanged();
    }

    @Given("exact ref {string} points to merge commit {string}")
    public void exactRefPointsToMerge(String exactRef, String commitLabel) {
        harness.exactRefPointsToMerge(exactRef, commitLabel);
    }

    @Given("commit {string} has parent {string}")
    public void commitHasParent(String commitLabel, String parentLabel) {
        harness.commitHasParent(commitLabel, parentLabel);
    }

    @Given("merge commit {string} has parents {string} and {string}")
    public void mergeHasParents(String commitLabel, String firstParent, String secondParent) {
        harness.mergeHasParents(commitLabel, firstParent, secondParent);
    }

    @Given("unrelated commit {string} is not reachable from commit {string}")
    public void unrelatedCommitIsNotReachable(String commitLabel, String reachableFromLabel) {
        harness.unrelatedCommit(commitLabel, reachableFromLabel);
    }

    @When("{string} requests bounded commit history from exact ref {string}")
    public void principalBrowsesHistory(String principalId, String exactRef) {
        harness.browseHistory(principalId, exactRef);
    }

    @Then("the read is authorized with principal {string}, the stable repository identity, and current {string} before hosted Git is accessed")
    public void historyReadIsAuthorizedBeforeGit(String principalId, String permission) {
        harness.requireHistoryAuthorizedBeforeStorage(principalId, permission);
    }

    @Then("the result is anchored to captured tip commit {string}")
    public void historyIsAnchoredToCapturedTip(String commitLabel) {
        harness.requireCapturedHistoryTip(commitLabel);
    }

    @Then("the result contains commits {string}, {string}, {string}, and {string} exactly once each")
    public void resultContainsCommitsExactlyOnce(
            String first, String second, String third, String fourth) {
        harness.requireCommitsExactlyOnce(String.join(",", first, second, third, fourth));
    }

    @Then("merged side-history commit {string} is included")
    public void mergedSideHistoryIsIncluded(String commitLabel) {
        harness.requireSideHistory(commitLabel);
    }

    @Then("unrelated commit {string} is excluded")
    public void unrelatedCommitIsExcluded(String commitLabel) {
        harness.requireCommitExcluded(commitLabel);
    }

    @Then("the result does not exceed its configured bound and states whether it is complete or truncated")
    public void historyIsBoundedAndCompletenessAware() {
        harness.requireHistoryBoundedWithExplicitCompleteness();
    }

    @Then("all repository refs and their targets are unchanged by the history read")
    public void historyReadDoesNotChangeRefs() {
        harness.requireHistoryRefsUnchanged();
    }
}
