package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Thin Cucumber delegation for REQ-GOV-029. */
public final class LifecycleAbandonSteps {

    private final LifecycleAbandonAcceptanceHarness harness =
            new LifecycleAbandonAcceptanceHarness();

    @Given("active feature lifecycle {string} identifies source ref {string} at object ID {string}")
    public void activeFeatureLifecycleIdentifiesSource(
            String instance, String sourceRef, String sourceObjectId) {
        harness.establishActiveFeature(instance, sourceRef, sourceObjectId);
    }

    @Given("its profile enables the separate typed abandonment operation with fixed disposition DELETE")
    public void profileEnablesTypedAbandonment() {
        harness.verifyProfileDeclaration();
    }

    @Given("the request pins that lifecycle record, source ref and object ID, binding and profile hash, idempotency key, and operation fingerprint")
    public void requestPinsExactFacts() {
        harness.pinRequestAndPrepareDenialFixtures();
    }

    @When("authorized principal {string} abandons the lifecycle")
    public void authorizedPrincipalAbandonsLifecycle(String principal) {
        harness.execute(principal);
    }

    @Then("execution reauthorizes {string}, re-reads every pinned fact, and records durable intent before Git execution")
    public void executionReloadsAndPersistsIntent(String principal) {
        harness.verifyReloadsIntentAndDenials(principal);
    }

    @Then("only {string} is atomically deleted from its expected object ID")
    public void onlySourceIsDeleted(String sourceRef) {
        harness.verifyOnlySourceDeleted(sourceRef);
    }

    @Then("production, development, and tag refs remain unchanged")
    public void protectedRefsRemainUnchanged() {
        harness.verifyProtectedRefsUnchanged();
    }

    @Then("the lifecycle is marked ABANDONED and audited distinctly from FINISHED only after the deletion is verified")
    public void lifecycleIsAbandonedAndAudited() {
        harness.verifyAbandonedAndDistinctAudit();
    }

    @Then("abandonment requires no ancestry, approval, or check beyond authorization for abandonment")
    public void abandonmentHasNoExtraPrecondition() {
        harness.verifyNoExtraPreconditions();
    }

    @Then("the same key and fingerprint replay the result, a conflicting fingerprint is denied, and an open intent returns {string}")
    public void replayConflictOpenAndRestart(String recoveryCode) {
        harness.verifyReplayConflictOpenAndRestart(recoveryCode);
    }

    @Then("pull-request disposition remains a separate Code Review decision")
    public void pullRequestDispositionIsSeparate() {
        harness.verifySeparatePullRequestDecision();
    }

    @Then("deleting the ref does not erase commits; ordinary unreachable-object retention and garbage collection still apply")
    public void deletingRefRetainsCommit() {
        harness.verifyRetainedCommit();
    }

    @After("@REQ-GOV-029")
    public void close() {
        harness.close();
    }
}
