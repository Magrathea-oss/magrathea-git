package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Dedicated Cucumber glue for the first governed receive-pack success slice. */
public final class AuthorizedFeaturePushSteps {

    private AuthorizedFeaturePushAcceptanceHarness harness;

    @Before("@REQ-PUSH-001")
    public void prepareGovernedPushEnvironment() throws Exception {
        harness = new AuthorizedFeaturePushAcceptanceHarness();
    }

    @After("@REQ-PUSH-001")
    public void closeGovernedPushEnvironment() throws Exception {
        if (harness != null) {
            harness.close();
        }
    }

    @Given("canonical repository route {string} resolves to stable repository identity {string}")
    public void canonicalRouteResolvesToStableIdentity(String route, String repositoryLabel) {
        harness.resolveCanonicalRoute(route, repositoryLabel);
    }

    @Given("principal {string} currently has repository-scoped {string} for {string}")
    public void principalHasRepositoryScopedPermission(
            String principal, String permission, String repositoryLabel) {
        harness.grantCurrentRepositoryPermission(principal, permission, repositoryLabel);
    }

    @Given("repository {string} is {string} and bound to one exact immutable {string} profile version and semantic hash")
    public void repositoryIsWritableAndExactlyBound(
            String repositoryLabel, String writeState, String profileFamily) {
        harness.createWritableExactlyBoundRepository(repositoryLabel, writeState, profileFamily);
    }

    @Given("that exact profile version and semantic hash explicitly allow branch {string}")
    public void exactProfileExplicitlyAllowsBranch(String branch) {
        harness.requireExactProfileAllows(branch);
    }

    @Given("{string} points to real commit {string}")
    public void refPointsToRealCommit(String refName, String commitLabel) {
        harness.createInitialRef(refName, commitLabel);
    }

    @Given("real commit {string} is a descendant of commit {string}")
    public void realCommitIsDescendant(String descendantLabel, String ancestorLabel) {
        harness.createDescendant(descendantLabel, ancestorLabel);
    }

    @When("{string} proposes a fast-forward of {string} from expected old object {string} to new object {string}")
    public void principalProposesFastForward(
            String principal,
            String refName,
            String oldLabel,
            String newLabel) {
        harness.proposeFastForward(principal, refName, oldLabel, newLabel);
    }

    @When("execution revalidates the current {string} permission, {string} state, and exact bound profile version and semantic hash")
    public void executionRevalidatesCurrentAuthority(
            String permission, String writeState) {
        harness.assertExecutionRevalidated(permission, writeState);
    }

    @Then("the push reports success only after an exact expected-old ref mutation changes {string} from {string} to {string}")
    public void successFollowsExactExpectedOldMutation(
            String refName, String oldLabel, String newLabel) {
        harness.assertSuccessAfterExactMutation(refName, oldLabel, newLabel);
    }

    @Then("the durable accepted audit remains available after its store is reopened")
    public void acceptedAuditSurvivesReopen() {
        harness.assertAcceptedAuditSurvivesReopen();
    }
}
