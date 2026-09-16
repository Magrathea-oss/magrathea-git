package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Thin Cucumber delegation for REQ-GOV-028. */
public final class LifecycleStartSteps {

    private final LifecycleStartAcceptanceHarness harness = new LifecycleStartAcceptanceHarness();

    @Given("repository {string} is bound to profile hash {string}")
    public void repositoryIsBoundToProfileHash(String repository, String profileHash) {
        harness.preparePublishedBinding(repository, profileHash);
    }

    @Given("typed operation {string} maps one nonempty canonical instance segment {string} to exact prefix {string}")
    public void typedOperationMapsInstanceToPrefix(
            String operation, String instance, String destinationPrefix) {
        harness.selectDeclaration(operation, instance, destinationPrefix);
    }

    @Given("its exact origin ref {string} is at object ID {string}")
    public void exactOriginRefIsAtObjectId(String originRef, String originObjectId) {
        harness.setOrigin(originRef, originObjectId);
    }

    @Given("destination ref {string} is expected to be absent")
    public void destinationRefIsExpectedAbsent(String destinationRef) {
        harness.expectDestinationAbsent(destinationRef);
    }

    @When("authorized principal {string} starts that instance with the repository, operation, binding, profile hash, expected object IDs, idempotency key, and operation fingerprint pinned")
    public void authorizedPrincipalStartsInstance(String principal) {
        harness.execute(principal);
    }

    @Then("execution reauthorizes {string} and re-reads the binding, origin, and destination")
    public void executionReauthorizesAndReloads(String principal) {
        harness.verifyReauthorizationAndReload(principal);
    }

    @Then("a stale origin or present destination denies the complete start")
    public void staleOriginOrPresentDestinationDenies() {
        harness.verifyStaleAndPresentDenials();
    }

    @Then("durable intent precedes an expected-zero compare-and-swap that creates only {string} at the existing origin commit")
    public void intentPrecedesExpectedZero(String destinationRef) {
        harness.verifyIntentBeforeExpectedZero(destinationRef);
    }

    @Then("no commit, tag, other object, or other ref is created or changed")
    public void noOtherGitEffects() {
        harness.verifyNoOtherGitEffects();
    }

    @Then("an immutable lifecycle snapshot records the exact origin ref and object ID with state ACTIVE")
    public void immutableActiveSnapshot() {
        harness.verifyActiveSnapshot();
    }

    @Then("durable completion follows verification of the resulting ref and lifecycle state")
    public void completionFollowsVerification() {
        harness.verifyCompletionAfterVerification();
    }

    @Then("the same key and fingerprint replay the recorded outcome, a conflicting fingerprint is denied, and an open intent returns {string}")
    public void replayConflictAndOpenIntent(String recoveryCode) {
        harness.verifyReplayConflictOpenAndRestart(recoveryCode);
    }

    @Then("this start contract imposes no maximum active-instance count and requires no review check")
    public void noMaximumAndNoReview() {
        harness.verifyNoReviewOrMaximum();
    }

    @Then("it does not claim atomicity between lifecycle records and Git refs")
    public void noCrossStoreAtomicityClaim() {
        harness.verifyNoCrossStoreAtomicityClaim();
    }

    @After("@REQ-GOV-028")
    public void close() {
        harness.close();
    }
}
