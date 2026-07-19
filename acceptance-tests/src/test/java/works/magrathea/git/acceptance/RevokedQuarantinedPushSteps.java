package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Dedicated Cucumber glue for execution-time push-permission revocation. */
public final class RevokedQuarantinedPushSteps {

    private RevokedQuarantinedPushAcceptanceHarness harness;

    @Before("@REQ-PUSH-002")
    public void prepareRevokedPushEnvironment() throws Exception {
        harness = new RevokedQuarantinedPushAcceptanceHarness();
        CanonicalRepositoryRouteSteps.install(harness::resolveCanonicalRoute);
    }

    @After("@REQ-PUSH-002")
    public void closeRevokedPushEnvironment() throws Exception {
        try {
            if (harness != null) {
                harness.close();
            }
        } finally {
            CanonicalRepositoryRouteSteps.clear();
        }
    }

    @Given("receive-pack service admission for principal {string} occurred while {string} had repository-scoped {string} for {string}")
    public void receivePackServiceAdmissionOccurredWithPermission(
            String principal,
            String permissionPrincipal,
            String permission,
            String repositoryLabel) {
        harness.admitReceivePackService(
                principal, permissionPrincipal, permission, repositoryLabel);
    }

    @Given("a real update proposes changing {string} from object {string} to incoming real commit {string}")
    public void realUpdateProposesIncomingCommit(
            String refName, String oldLabel, String newLabel) {
        harness.prepareRealUpdate(refName, oldLabel, newLabel);
    }

    @Given("before execution {string} points to object {string} and incoming commit {string} is not ordinarily visible in the target repository")
    public void targetStatePrecedesExecution(
            String refName, String oldLabel, String incomingLabel) {
        harness.assertInitialTargetState(refName, oldLabel, incomingLabel);
    }

    @Given("receive-pack holds every incoming object only in a per-attempt quarantine")
    public void receivePackHoldsIncomingObjectsOnlyInQuarantine() {
        harness.startAndAssertQuarantinedPack();
    }

    @Given("{string} has that repository-scoped permission revoked before the proposed real update executes")
    public void repositoryPermissionIsRevokedBeforeExecution(String principal) {
        harness.revokePermissionBeforeExecution(principal);
    }

    @When("execution performs a fresh query for {string}'s current {string} permission on {string}")
    public void executionQueriesCurrentPermission(
            String principal, String permission, String repositoryLabel) {
        harness.executeFreshPermissionQuery(principal, permission, repositoryLabel);
    }

    @Then("the fresh query finds that current permission absent")
    public void freshQueryFindsPermissionAbsent() {
        harness.assertFreshPermissionAbsent();
    }

    @Then("execution denies the proposed update")
    public void executionDeniesUpdate() {
        harness.assertUpdateDenied();
    }

    @Then("no accepted push intent is created")
    public void noAcceptedPushIntentIsCreated() {
        harness.assertNoAcceptedIntent();
    }

    @Then("no incoming object is promoted")
    public void noIncomingObjectIsPromoted() {
        harness.assertNoIncomingObjectPromoted();
    }

    @Then("no ref is mutated")
    public void noRefIsMutated() {
        harness.assertNoRefMutation();
    }

    @Then("the per-attempt quarantine is removed")
    public void quarantineIsRemoved() {
        harness.assertQuarantineRemoved();
    }

    @Then("{string} remains exactly at object {string} and ordinary target-object visibility remains exactly unchanged")
    public void targetStateRemainsExactlyUnchanged(String refName, String oldLabel) {
        harness.assertTargetStateExactlyUnchanged(refName, oldLabel);
    }

    @Then("after the audit store is reopened, a durable sanitized push audit with outcome {string} remains available")
    public void durableSanitizedDenialSurvivesReopen(String outcome) {
        harness.assertDurableSanitizedDenialAfterReopen(outcome);
    }
}
