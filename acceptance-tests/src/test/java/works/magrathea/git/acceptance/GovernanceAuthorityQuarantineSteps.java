package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Focused Cucumber glue for the representative pinned-authority quarantine slice. */
public final class GovernanceAuthorityQuarantineSteps {

    private static final ThreadLocal<GovernanceAuthorityQuarantineAcceptanceHarness> CURRENT =
            new ThreadLocal<>();

    private GovernanceAuthorityQuarantineAcceptanceHarness harness;

    @Before("@REQ-GOV-020")
    public void prepareGovernanceIntegrityEnvironment() throws Exception {
        harness = new GovernanceAuthorityQuarantineAcceptanceHarness();
        CURRENT.set(harness);
        CurrentRepositoryPushPermissionSteps.install(harness::grantPermission);
    }

    @After("@REQ-GOV-020")
    public void closeGovernanceIntegrityEnvironment() throws Exception {
        try {
            if (harness != null) harness.close();
        } finally {
            CurrentRepositoryPushPermissionSteps.clear();
            CURRENT.remove();
        }
    }

    static boolean hasCurrentHarness() {
        return CURRENT.get() != null;
    }

    static GovernanceAuthorityQuarantineAcceptanceHarness currentHarness() {
        GovernanceAuthorityQuarantineAcceptanceHarness current = CURRENT.get();
        if (current == null) throw new IllegalStateException("REQ-GOV-020 harness is unavailable");
        return current;
    }

    @Given("that repository is {string} under binding revision {string} to exact immutable profile {string} version {string} and its semantic hash")
    public void repositoryIsWritableAndExactlyBound(
            String writeState, String revision, String family, String version) {
        harness.createWritableBinding(writeState, revision, family, version);
    }

    @Given("that exact bound profile explicitly allows fast-forwards of {string}")
    public void boundProfileAllowsFastForwards(String refName) {
        harness.assertExactProfileAllows(refName.substring("refs/heads/".length()));
    }

    @Given("real commit {string} descends from {string}, real commit {string} descends from {string}, and neither incoming commit is ordinarily stored")
    public void realIncomingCommitsFormChain(
            String first, String parent, String second, String firstAgain) {
        harness.createIncomingCommits();
        harness.assertRealAncestryAndOrdinaryAbsence();
    }

    @Given("the existing private Governance Git authority is intact and no governance-integrity fence is active for the repository")
    public void intactAuthorityHasNoFence() {
        harness.assertIntactAuthorityAndNoFence();
    }

    @Given("an alternate immutable profile, a moving {string} profile, a stale allowing projection and cache, and platform invariants alone would each allow the same branch update")
    public void allowingFallbackFixturesExist(String movingName) {
        harness.createAllowingFallbackFixtures();
    }

    @When("{string} sends the positive-control fast-forward of {string} from {string} to incoming real commit {string} through that production boundary")
    public void sendPositiveControl(String principal, String ref, String oldLabel, String newLabel) {
        harness.sendPositiveControl(principal, ref, oldLabel, newLabel);
    }

    @When("commit {string} is ingested only into a fresh physical per-attempt quarantine")
    public void positivePackUsesPhysicalQuarantine(String label) {
        harness.assertPhysicalQuarantineObserved(1);
    }

    @When("execution freshly confirms current permission and writability, checks the inactive repository fence before authority, and verifies one pinned existing Governance Git commit")
    public void positiveExecutionUsesFreshPinnedAuthority() {
        harness.assertFreshChecksAndPinnedRead();
    }

    @Then("the positive-control update creates accepted intent, promotes {string}, changes only {string} from {string} to {string}, and records accepted completion")
    public void positiveControlCompletes(
            String promoted, String ref, String oldLabel, String newLabel) {
        harness.assertPositiveControlEffects();
    }

    @Then("its physical per-attempt quarantine is removed")
    public void positiveQuarantineIsRemoved() {
        harness.assertQuarantineCleanup();
    }

    @Given("^raw Governance Git is changed to one new existing commit where (.*)$")
    public void corruptRawGovernanceGitText(String integrityFailure) {
        // Stage/code are supplied by the corresponding Then step; corruption itself is selected here.
        harness.corruptAuthority(integrityFailure, stageFor(integrityFailure), codeFor(integrityFailure));
    }

    @Given("the current permission, {string} state, allowing fallback fixtures, and otherwise-valid {string} to {string} fast-forward all still hold")
    public void currentAuthorityAndFallbacksStillHold(
            String writeState, String oldLabel, String newLabel) {
        harness.assertCurrentFixturesStillHold();
    }

    @Given("the complete hosted ref snapshot and complete ordinary hosted object snapshot are captured after the positive control")
    public void captureCompletePostPositiveSnapshots() {
        harness.capturePostPositiveSnapshots();
    }

    @When("{string} sends the subsequent fast-forward of {string} from {string} to incoming real commit {string} through the same production boundary")
    public void sendCorruptAttempt(String principal, String ref, String oldLabel, String newLabel) {
        harness.sendCorruptAttempt(principal);
    }

    @When("commit {string} is physically present only in a fresh per-attempt quarantine and remains absent from ordinary hosted object storage")
    public void corruptAttemptPackIsQuarantined(String label) {
        harness.assertPhysicalQuarantineObserved(2);
    }

    @When("execution freshly confirms current permission and writability and checks the inactive repository fence before reading authority")
    public void corruptExecutionChecksFenceFirst() {
        harness.assertFreshChecksAndPinnedRead();
    }

    @When("the authority read resolves its ref once, pins that one existing commit, reads every binding, source, and manifest from it, and creates no missing store, ref, commit, tree, or object")
    public void authorityReadIsPinnedAndNonProvisioning() {
        harness.assertStrictAuthorityContract();
    }

    @When("verification requires every binding to decode and round-trip canonically at its sole repository and revision location for the requested UUID")
    public void verificationRequiresCanonicalBindings() {
        harness.assertStrictAuthorityContract();
    }

    @When("verification requires positive unique revisions contiguous from {string} and exactly one record at the greatest logical revision")
    public void verificationRequiresContiguousUniqueRevisions(String firstRevision) {
        harness.assertStrictAuthorityContract();
    }

    @When("verification reads the exact bound source and canonical manifest from the pinned commit and requires their location, family, version, storage schema, and compiler identities to be compatible and equal")
    public void verificationRequiresExactCompatibleProfile() {
        harness.assertStrictAuthorityContract();
    }

    @When("verification strictly recompiles the source through the public compiler and requires source identity and every normalized semantic field to equal the manifest with no missing, additional, or changed field")
    public void verificationStrictlyRecompilesSource() {
        harness.assertStrictAuthorityContract();
    }

    @When("verification recomputes the semantic hash and requires identity and hash agreement among the binding, manifest, strict compilation, and compiled policy snapshot")
    public void verificationRecomputesSemanticHash() {
        harness.assertStrictAuthorityContract();
    }

    @Then("authority verification fails at stage {string} with stable operator code {string}")
    public void authorityVerificationFailsTyped(String stage, String operatorCode) {
        harness.assertTypedFailure(stage, operatorCode);
    }

    @Then("one SQLite transaction atomically activates the repository-scoped {string} overlay and persists bounded typed operator evidence before tenant output")
    public void quarantineTransactionCommits(String state) {
        harness.assertDurableFenceAndEvidence();
    }

    @Then("that evidence contains only a server-controlled attempt ID, repository UUID, operator code, verification stage, pinned Governance Git commit object ID, and occurrence timing")
    public void evidenceIsBounded() {
        harness.assertDurableFenceAndEvidence();
    }

    @Then("receive-pack reports only {string}")
    public void receivePackReportsOnlyGenericRejection(String rejection) {
        harness.assertGenericDenialAndNoFallback();
    }

    @Then("no projection, cache, alternate profile, moving {string} profile, or platform-only invariant is used as authority or fallback")
    public void noFallbackIsUsed(String movingName) {
        harness.assertGenericDenialAndNoFallback();
    }

    @Then("the failed attempt creates no accepted intent or completion and no ordinary policy-denial audit")
    public void noAcceptedOrPolicyAuditEffects() {
        harness.assertNoAuditOrMutationEffects();
    }

    @Then("neither receive-pack response stream exposes the operator code, authority bytes or layout, profile details, filesystem paths, internal exception text, or stack traces")
    public void responseStreamsDoNotLeakIntegrityDetails() {
        harness.assertNoIntegrityLeakage();
    }

    @Then("the complete hosted ref and ordinary hosted object snapshots remain exactly unchanged with the ref at {string} and {string} not promoted")
    public void hostedStateRemainsUnchanged(String currentLabel, String absentLabel) {
        harness.assertPostPositiveState();
    }

    @Then("the failed attempt's physical per-attempt quarantine is removed")
    public void corruptAttemptQuarantineIsRemoved() {
        harness.assertQuarantineCleanup();
    }

    @When("the SQLite quarantine store and authority adapter are closed and reopened against the same stores")
    public void reopenDurableStores() {
        harness.reopenIntegrityAndAuthorityStores();
    }

    @When("raw Governance Git is repaired to the original verified authority without separately authorized reverification or clearance")
    public void repairRawAuthorityWithoutClearance() {
        harness.repairRawAuthorityWithoutClearance();
    }

    @When("{string} repeats the otherwise-valid {string} to {string} fast-forward while current permission and writability still hold")
    public void repeatAfterRepair(String principal, String oldLabel, String newLabel) {
        harness.repeatAfterRepair(principal);
    }

    @Then("the durable {string} fence denies the repeat before another authority read, accepted intent, object promotion, accepted completion, ordinary policy denial, or hosted ref mutation")
    public void durableFenceDeniesRepeat(String state) {
        harness.assertRepeatFenceDenial();
    }

    @Then("the repeat reports only {string}")
    public void repeatReportsGenericRejection(String rejection) {
        harness.assertRepeatFenceDenial();
    }

    @Then("the repeat attempt's physical per-attempt quarantine is removed")
    public void repeatQuarantineIsRemoved() {
        harness.assertQuarantineCleanup();
    }

    private static String stageFor(String failure) {
        if (failure.startsWith("the exact bound source tree entry references")) return "PROFILE_SOURCE_READ";
        if (failure.startsWith("changed source policy semantics")) return "PROFILE_SEMANTIC_VERIFICATION";
        if (failure.startsWith("the exact canonical manifest declares")) return "PROFILE_STORAGE_COMPATIBILITY";
        if (failure.startsWith("two conflicting binding records")) return "BINDING_HEAD_SELECTION";
        throw new AssertionError("Unknown integrity failure " + failure);
    }

    private static String codeFor(String failure) {
        return switch (stageFor(failure)) {
            case "PROFILE_SOURCE_READ" -> "GOV-AUTHORITY-MISSING-OBJECT";
            case "PROFILE_SEMANTIC_VERIFICATION" -> "GOV-AUTHORITY-SEMANTIC-HASH-MISMATCH";
            case "PROFILE_STORAGE_COMPATIBILITY" -> "GOV-AUTHORITY-STORAGE-FORMAT-UNSUPPORTED";
            case "BINDING_HEAD_SELECTION" -> "GOV-AUTHORITY-BINDING-HEAD-AMBIGUOUS";
            default -> throw new AssertionError("Unknown integrity failure " + failure);
        };
    }
}
