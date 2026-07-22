package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Shared Cucumber glue for protected-main production protocol policy denials. */
public final class ProtectedMainQuarantinedPushSteps {

    private ProtectedMainQuarantinedPushAcceptanceHarness harness;

    @Before("@REQ-PUSH-003 or @REQ-PUSH-004")
    public void prepareProtectedMainPushEnvironment() throws Exception {
        harness = new ProtectedMainQuarantinedPushAcceptanceHarness();
        CanonicalRepositoryRouteSteps.install(harness::resolveCanonicalRoute);
        CurrentRepositoryPushPermissionSteps.install(harness::grantCurrentRepositoryPermission);
    }

    @After("@REQ-PUSH-003 or @REQ-PUSH-004")
    public void closeProtectedMainPushEnvironment() throws Exception {
        try {
            if (harness != null) {
                harness.close();
            }
        } finally {
            CurrentRepositoryPushPermissionSteps.clear();
            CanonicalRepositoryRouteSteps.clear();
        }
    }

    @Given("repository {string} is {string} under scenario-private binding revision {string} to exact immutable profile {string} version {string} with semantic hash {string}")
    public void repositoryIsWritableUnderScenarioPrivateBinding(
            String repositoryLabel,
            String writeState,
            String revision,
            String family,
            String version,
            String semanticHash) {
        if (harness != null) {
            harness.createWritableExactlyBoundRepository(
                    repositoryLabel, writeState, revision, family, version, semanticHash);
        } else {
            StaleExpectedOldPushSteps.currentHarness().createWritableExactlyBoundRepository(
                    repositoryLabel, writeState, revision, family, version, semanticHash);
        }
    }

    @Given("symbolic {string} targets {string} only as default-branch fixture context")
    public void symbolicHeadTargetsMainOnlyAsFixtureContext(
            String symbolicRef, String targetRef) {
        harness.assertSymbolicDefaultBranchContext(symbolicRef, targetRef);
    }

    @Given("exact ref {string} points to real commit {string}")
    public void exactRefPointsToRealCommit(String refName, String commitLabel) {
        if (harness != null) {
            harness.assertExactInitialRef(refName, commitLabel);
        } else if (GovernanceAuthorityQuarantineSteps.hasCurrentHarness()) {
            GovernanceAuthorityQuarantineSteps.currentHarness()
                    .createInitialRef(refName, commitLabel);
        } else {
            StaleExpectedOldPushSteps.currentHarness().assertExactInitialRef(refName, commitLabel);
        }
    }

    @Given("real commit {string} is a descendant of commit {string} and is absent from ordinary target object storage")
    public void realDescendantIsAbsentFromOrdinaryStorage(
            String descendantLabel, String ancestorLabel) {
        harness.createIncomingDescendant(descendantLabel, ancestorLabel);
    }

    @When("{string} sends one fast-forward of {string} from expected old object {string} to incoming real commit {string} through the production receive-pack protocol adapter")
    public void principalSendsOneFastForwardThroughProductionAdapter(
            String principal,
            String refName,
            String oldLabel,
            String newLabel) {
        harness.startFastForward(principal, refName, oldLabel, newLabel);
    }

    @When("incoming commit {string} arrives only in a fresh physical per-attempt quarantine")
    public void incomingCommitArrivesOnlyInFreshPhysicalQuarantine(String commitLabel) {
        harness.assertIncomingCommitIsPhysicallyQuarantined(commitLabel);
    }

    @When("execution freshly revalidates by stable repository UUID {string}'s current {string} permission, repository {string} state, exact binding revision, family, version, and hash, and the profile's source, stored and compiled representations, and recomputed semantic-hash integrity")
    public void executionFreshlyRevalidatesExactCurrentAuthority(
            String principal, String permission, String writeState) {
        harness.executeAndAssertFreshRevalidation(principal, permission, writeState);
    }

    @Then("exact policy evaluation for {string} returns decision {string}, diagnostic code {string}, and message {string}")
    public void exactPolicyEvaluationReturnsDenial(
            String refName, String decision, String code, String message) {
        harness.assertExactPolicyDenial(refName, decision, code, message);
    }

    @Then("an exact command-level denial audit records repository {string}, principal {string}, ref {string}, objects {string} and {string}, binding revision {string}, the profile family, version, and hash, decision {string}, and diagnostic code {string}")
    public void exactCommandLevelDenialAuditIsRecorded(
            String repositoryLabel,
            String principal,
            String refName,
            String oldLabel,
            String newLabel,
            String revision,
            String decision,
            String code) {
        harness.assertExactDenialAudit(
                repositoryLabel, principal, refName, oldLabel, newLabel, revision, decision, code);
    }

    @Then("that denial audit commits durably before receive-pack reports generic rejection {string}")
    public void denialAuditCommitsBeforeGenericRejection(String rejection) {
        harness.assertAuditCommittedBeforeGenericRejection(rejection);
    }

    @Then("the receive-pack response exposes no policy diagnostic, profile identity, stable repository UUID, canonical repository route, or filesystem path")
    public void receivePackResponseIsSanitized() {
        harness.assertSanitizedProtocolResponse();
    }

    @Then("no accepted push intent is created, no incoming object is promoted, no post-receive completion is invoked, and no ref is mutated")
    public void noAcceptancePromotionCompletionOrMutationOccurs() {
        harness.assertNoAcceptancePromotionCompletionOrMutation();
    }

    @Then("the physical per-attempt quarantine is removed")
    public void physicalPerAttemptQuarantineIsRemoved() {
        harness.assertQuarantineRemoved();
    }

    @Then("exact ref {string} remains at real commit {string} and commit {string} remains absent from ordinary target object storage")
    public void exactRefAndOrdinaryObjectStorageRemainUnchanged(
            String refName, String oldLabel, String incomingLabel) {
        harness.assertExactTargetStateUnchanged(refName, oldLabel, incomingLabel);
    }

    @Then("after the audit store is reopened, that exact command-level denial audit remains available")
    public void exactCommandLevelDenialAuditSurvivesReopen() {
        harness.assertDenialAuditSurvivesReopen();
    }

    @Given("real commit {string} is divergent from commit {string} and absent from ordinary target object storage")
    public void realCommitIsDivergentAndAbsentFromOrdinaryStorage(
            String divergentLabel, String existingLabel) {
        harness.createIncomingDivergent(divergentLabel, existingLabel);
    }

    @Given("the new object is the exact all-zero SHA-1 absence sentinel")
    public void newObjectIsExactAllZeroAbsenceSentinel() {
        harness.useExactAllZeroAbsenceSentinel();
    }

    @Given("the complete target-ref snapshot and complete ordinary target object-file snapshot are captured before the attempt")
    public void completeTargetSnapshotsAreCaptured() {
        harness.captureCompleteTargetSnapshots();
    }

    @When("^\\\"([^\\\"]*)\\\" sends one (non-fast-forward force update|deletion) of exact ref \\\"([^\\\"]*)\\\" from expected old object \\\"([^\\\"]*)\\\" to new object \\\"([^\\\"]*)\\\" through production \\\"([^\\\"]*)\\\"$")
    public void principalSendsOneChangeThroughProductionAdapter(
            String principal,
            String change,
            String refName,
            String oldLabel,
            String newObject,
            String adapterName) {
        harness.startProtectedMainChange(
                principal, change, refName, oldLabel, newObject, adapterName);
    }

    @When("the command flush is followed by a real nonempty pack containing commit {string}")
    public void commandFlushIsFollowedByRealNonemptyPack(String commitLabel) {
        harness.assertCommandFlushThenRealPack(commitLabel);
    }

    @When("the command flush is followed immediately by EOF with no pack bytes")
    public void commandFlushIsFollowedImmediatelyByEof() {
        harness.assertCommandFlushThenImmediateEof();
    }

    @When("incoming commit {string} exists physically only in the fresh per-attempt quarantine and remains absent from ordinary target object storage")
    public void incomingCommitExistsPhysicallyOnlyInQuarantine(String commitLabel) {
        harness.assertDivergentCommitPhysicallyQuarantined(commitLabel);
    }

    @When("the fresh physical per-attempt quarantine can read commit {string} through the target-object alternate but contains no received loose-object, pack, or pack-index files")
    public void deletionQuarantineUsesOnlyTargetAlternate(String commitLabel) {
        harness.assertDeletionQuarantineUsesOnlyTargetAlternate(commitLabel);
    }

    @Then("the existing durable {string} records repository {string}, principal {string}, ref {string}, old object {string}, new object {string}, binding revision {string}, the profile family, version, and hash, decision {string}, and diagnostic code {string}")
    public void existingDurableRawReceivePackDenialAuditIsRecorded(
            String auditType,
            String repositoryLabel,
            String principal,
            String refName,
            String oldLabel,
            String newObject,
            String revision,
            String decision,
            String code) {
        harness.assertExistingRawDenialAudit(
                auditType,
                repositoryLabel,
                principal,
                refName,
                oldLabel,
                newObject,
                revision,
                decision,
                code);
    }

    @Then("that denial audit preserves {string} verbatim as {string}")
    public void denialAuditPreservesNewObjectVerbatim(String newObject, String fieldName) {
        harness.assertAuditPreservesNewObjectVerbatim(newObject, fieldName);
    }

    @Then("neither receive-pack response stream exposes any policy diagnostic, profile identity, stable repository UUID, canonical repository route, or filesystem path")
    public void neitherReceivePackResponseStreamDisclosesSensitiveDetails() {
        harness.assertSanitizedProtocolResponse();
    }

    @Then("no accepted push intent is created, no object is promoted, no post-receive completion is invoked, and no ref is mutated")
    public void noAcceptancePromotionCompletionOrRefMutationOccurs() {
        harness.assertNoAcceptancePromotionCompletionOrMutationForCurrentChange();
    }

    @Then("the complete target-ref snapshot and complete ordinary target object-file snapshot remain exactly unchanged, with exact ref {string} still at real commit {string}")
    public void completeTargetSnapshotsRemainExactlyUnchanged(
            String refName, String commitLabel) {
        harness.assertCompleteTargetSnapshotsUnchanged(refName, commitLabel);
    }

    @Then("the fresh physical per-attempt quarantine is removed")
    public void freshPhysicalPerAttemptQuarantineIsRemoved() {
        if (harness != null) {
            harness.assertQuarantineRemoved();
        } else {
            StaleExpectedOldPushSteps.currentHarness()
                    .assertQuarantineRemovedAndPromotedCommitRetained("B");
        }
    }

    @Then("after the audit store is reopened, that exact {string} remains available")
    public void exactRawReceivePackDenialAuditSurvivesReopen(String auditType) {
        harness.assertRawDenialAuditSurvivesReopen(auditType);
    }
}
