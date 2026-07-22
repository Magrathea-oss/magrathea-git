package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Dedicated Cucumber glue for the admitted stale expected-old receive-pack lifecycle. */
public final class StaleExpectedOldPushSteps {

    private static final ThreadLocal<StaleExpectedOldPushAcceptanceHarness> CURRENT =
            new ThreadLocal<>();

    private StaleExpectedOldPushAcceptanceHarness harness;

    @Before("@REQ-PUSH-005")
    public void prepareStaleExpectedOldEnvironment() throws Exception {
        harness = new StaleExpectedOldPushAcceptanceHarness();
        CURRENT.set(harness);
        CanonicalRepositoryRouteSteps.install(harness::resolveCanonicalRoute);
        CurrentRepositoryPushPermissionSteps.install(harness::grantCurrentRepositoryPermission);
    }

    @After("@REQ-PUSH-005")
    public void closeStaleExpectedOldEnvironment() throws Exception {
        try {
            if (harness != null) {
                harness.close();
            }
        } finally {
            CurrentRepositoryPushPermissionSteps.clear();
            CanonicalRepositoryRouteSteps.clear();
            CURRENT.remove();
        }
    }

    static StaleExpectedOldPushAcceptanceHarness currentHarness() {
        StaleExpectedOldPushAcceptanceHarness current = CURRENT.get();
        if (current == null) {
            throw new IllegalStateException("REQ-PUSH-005 harness is unavailable");
        }
        return current;
    }

    @Given("canonical repository route {string} resolves to stable repository UUID {string}")
    public void canonicalRouteResolvesToStableUuid(String route, String repositoryId) {
        if (harness != null) {
            harness.resolveCanonicalRoute(route, repositoryId);
        } else {
            GovernanceAuthorityQuarantineSteps.currentHarness()
                    .resolveCanonicalRoute(route, repositoryId);
        }
    }

    @Given("real commits {string} and {string} are distinct sibling descendants created independently from commit {string}")
    public void realCommitsAreSiblingDescendants(
            String firstLabel, String secondLabel, String ancestorLabel) {
        harness.createSiblingDescendants(firstLabel, secondLabel, ancestorLabel);
    }

    @Given("commit {string} is ordinarily stored while commit {string} is absent from ordinary target object storage")
    public void ordinaryAndAbsentObjectStorage(String ordinaryLabel, String absentLabel) {
        harness.assertInitialObjectVisibility(ordinaryLabel, absentLabel);
    }

    @Given("the complete initial target-ref snapshot is captured")
    public void completeInitialTargetRefSnapshotIsCaptured() {
        harness.captureInitialRefs();
    }

    @When("{string} sends one update of exact ref {string} from expected old object {string} to incoming real commit {string} through production {string}")
    public void principalSendsOneUpdateThroughProductionAdapter(
            String principal,
            String refName,
            String expectedLabel,
            String proposedLabel,
            String adapterName) {
        harness.startUpdate(principal, refName, expectedLabel, proposedLabel, adapterName);
    }

    @When("the command flush is followed by a real nonempty pack containing commit {string} in a fresh physical per-attempt quarantine")
    public void realPackArrivesInFreshPhysicalQuarantine(String commitLabel) {
        harness.assertPhysicalQuarantine(commitLabel);
    }

    @When("execution freshly revalidates by stable repository UUID {string}'s current {string} permission, repository {string} state, exact binding revision, family, version, and hash, and the profile's source, stored and compiled representations, recomputed semantic-hash integrity, and exact allowance for {string}")
    public void executionFreshlyRevalidatesEverything(
            String principal,
            String permission,
            String writeState,
            String branch) {
        harness.assertFreshRevalidation(principal, permission, writeState, branch);
    }

    @When("execution durably persists the accepted {string} intent before promoting commit {string} or applying the client ref command")
    public void acceptedIntentPrecedesEffects(String status, String proposedLabel) {
        harness.assertPendingIntentPrecedesEffects(status, proposedLabel);
    }

    @When("immediately after that admission and before JGit applies the client command, a test-controlled real JGit expected-old update moves {string} from {string} to {string}")
    public void competingJGitWriterMovesTheRef(
            String refName, String expectedLabel, String competingLabel) {
        harness.moveRefWithCompetingJGitWriter(refName, expectedLabel, competingLabel);
    }

    @Then("JGit's under-lock expected-old recheck records exact command result {string} for the rejected {string} to {string} command")
    public void jGitRecordsLockFailure(
            String result, String expectedLabel, String proposedLabel) {
        harness.assertLockFailure(result, expectedLabel, proposedLabel);
    }

    @Then("the exact standard report status is {string} followed by {string}")
    public void exactStandardReportStatus(String unpackStatus, String commandStatus) {
        harness.assertExactReportStatus(unpackStatus, commandStatus);
    }

    @Then("neither receive-pack response stream exposes any policy diagnostic, profile identity, stable repository UUID, canonical repository route, filesystem path, terminal outcome vocabulary, internal exception text, or stack trace")
    public void responseStreamsAreSanitized() {
        harness.assertSanitizedResponse();
    }

    @Then("post-receive receives an empty successful-command subset while the complete command outcome retains ref {string}, expected object {string}, proposed object {string}, and result {string}")
    public void completeMechanicalOutcomeIsRetained(
            String refName,
            String expectedLabel,
            String proposedLabel,
            String result) {
        harness.assertEmptySuccessSubsetAndCompleteOutcome(
                refName, expectedLabel, proposedLabel, result);
    }

    @Then("no accepted completion is constructed or persisted and no policy-denial audit is created")
    public void noAcceptedCompletionOrPolicyDenial() {
        harness.assertNoAcceptedCompletionOrPolicyDenial();
    }

    @Then("before the in-process adapter returns, separate durable terminal outcome {string} records the attempt ID, ref {string}, expected object {string}, proposed object {string}, observed object {string}, and JGit result {string}")
    public void durableTerminalOutcomePrecedesReturn(
            String outcome,
            String refName,
            String expectedLabel,
            String proposedLabel,
            String observedLabel,
            String result) {
        harness.assertDurableTerminalBeforeReturn(
                outcome, refName, expectedLabel, proposedLabel, observedLabel, result);
    }

    @Then("the final complete target-ref snapshot equals the initial snapshot except for {string} moving from {string} to {string}, with no final ref pointing to {string}")
    public void finalRefsContainOnlyTheCompetingMovement(
            String refName,
            String expectedLabel,
            String competingLabel,
            String proposedLabel) {
        harness.assertFinalRefs(refName, expectedLabel, competingLabel, proposedLabel);
    }

    @Then("commit {string} is ordinarily stored but unreachable from every final ref")
    public void proposedCommitIsOrdinaryButUnreachable(String proposedLabel) {
        harness.assertOrdinaryButUnreachable(proposedLabel);
    }

    @Then("the fresh physical per-attempt quarantine is removed without erasing ordinarily stored commit {string}")
    public void quarantineRemovedWithoutErasingPromotedCommit(String proposedLabel) {
        harness.assertQuarantineRemovedAndPromotedCommitRetained(proposedLabel);
    }

    @Then("after the journal is reopened, the attempt returns known terminal outcome {string} rather than unresolved {string}, has no accepted completion, and rejects any later accepted completion for the same attempt ID")
    public void reopenedJournalExposesTerminalState(
            String terminalOutcome, String unresolvedStatus) {
        harness.assertReopenedTerminalState(terminalOutcome, unresolvedStatus);
    }
}
