package works.magrathea.git.reqsqlite012.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the REQ-SQLITE-012 same-key request-conflict matrix. */
public final class SqliteOnlineVanillaCreationConflictSteps {

    private final SqliteOnlineVanillaCreationConflictHarness harness =
            new SqliteOnlineVanillaCreationConflictHarness();

    @After("@REQ-SQLITE-012")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real migrated file-backed SQLite catalog contains these current stable parents")
    public void catalogContainsCurrentStableParents(DataTable parents) {
        harness.defineStableParents(parents);
    }

    @Given("REQ-SQLITE-011 has fully committed one online VANILLA creation INTENT and its recovery result for exactly these retained command facts")
    public void reqSqlite011HasCommittedRetainedFacts(DataTable facts) throws Exception {
        harness.createIndependentCommittedBaselines(facts);
    }

    @Given("that committed baseline has one allocated Repository aggregate in RECOVERY_REQUIRED, its stable sibling reservation, exactly its two creator READ and PUSH grants, and one INTENT WAL exact-result row")
    public void baselineHasExactCommittedState() throws Exception {
        harness.requireExactCommittedBaselineState();
    }

    @Given("its committed recovery result retains that allocated RepositoryId and canonical route {string}")
    public void baselineRetainsRecoveryResult(String canonicalRoute) {
        harness.requireRetainedRecoveryResult(canonicalRoute);
    }

    @Given("each same-key command below is evaluated independently against a fresh copy of that fully committed baseline using fresh process-manager and request-fingerprint adapter instances")
    public void defineIndependentChangedCommands(DataTable commands) {
        harness.defineIndependentChangedCommands(commands);
    }

    @Given("each command changes exactly its named canonical fact while retaining every other command fact")
    public void eachCommandChangesExactlyItsNamedFact() {
        harness.requireExactlyOneNamedFactChanges();
    }

    @Given("current authorization explicitly allows {string} for each supplied principal against its supplied non-null stable parent GroupId")
    public void currentAuthorizationExplicitlyAllowsEachCommand(String capability)
            throws Exception {
        harness.installFreshAuthorizedApplicationInstances(capability);
    }

    @Given("each fresh copy's database-file bytes and logical aggregate, reservation, two-grant, and WAL state are captured before invocation")
    public void captureEachFreshCopyBeforeInvocation() throws Exception {
        harness.capturePreInvocationState();
    }

    @When("each changed command invokes online VANILLA Repository creation")
    public void invokeEachChangedCommand() throws Exception {
        harness.invokeChangedCommands();
    }

    @Then("each supplied principal is reauthorized for {string} against its supplied stable parent GroupId before the idempotency comparison")
    public void eachPrincipalIsReauthorizedBeforeComparison(String capability) {
        harness.requireAuthorizationBeforeComparison(capability);
    }

    @Then("for each command the fresh versioned request-fingerprint port uses the contract-version-1 Jackson Core JsonGenerator codec to recompute a valid fingerprint with lowercase prefix {string} followed by exactly 64 lowercase hexadecimal digits")
    public void eachFreshPortUsesJacksonCoreCodec(String prefix) {
        harness.requireFreshJacksonCoreFingerprints(prefix);
    }

    @Then("every recomputed fingerprint differs from retained fingerprint {string}")
    public void eachFingerprintDiffersFromRetained(String retainedFingerprint) {
        harness.requireFingerprintsDiffer(retainedFingerprint);
    }

    @Then("each invocation terminates with exact OnlineVanillaRepositoryCreationIntegrityException reason {string} and idempotency key {string}")
    public void eachInvocationTerminatesWithExactTypedConflict(
            String reason, String idempotencyKey) {
        harness.requireExactTypedConflicts(reason, idempotencyKey);
    }

    @Then("each invocation emits zero recovery results and zero onNext signals before termination")
    public void eachInvocationEmitsNoResult() {
        harness.requireZeroResultsAndOnNextSignals();
    }

    @Then("the RepositoryId allocator is invoked zero times for every changed command")
    public void allocatorIsNeverInvoked() {
        harness.requireZeroChangedCommandAllocations();
    }

    @Then("each invocation performs zero inserts, updates, or deletes and makes zero downstream external calls")
    public void eachInvocationPerformsNoDmlOrDownstreamCalls() {
        harness.requireZeroDmlAndDownstreamCalls();
    }

    @Then("only the required current-authorization decision, local canonical fingerprint computation, and read-only SQLite idempotency comparison occur")
    public void onlyRequiredLocalOperationsOccur() {
        harness.requireOnlyAuthorizedReadOnlyComparisonPath();
    }

    @Then("each exception message is exactly {string} and contains no idempotency key, principal ID, parent GroupId, RepositoryName, fingerprint, canonical route, RepositoryId, SQL text, or database path")
    public void eachExceptionIsExactlySanitized(String expectedMessage) {
        harness.requireSanitizedExceptionMessages(expectedMessage);
    }

    @Then("after each termination the database file is byte-for-byte identical to that fresh copy's pre-invocation snapshot")
    public void eachDatabaseFileIsByteIdentical() {
        harness.requireByteIdenticalDatabaseFiles();
    }

    @Then("the original Repository aggregate, stable sibling reservation, two creator grants, and INTENT WAL row retain exactly their pre-invocation logical values and counts")
    public void originalLogicalStateIsUnchanged() throws Exception {
        harness.requireLogicalStateUnchanged();
    }

    @Then("no invocation follows a fallback path or generates, substitutes, or retries with a new idempotency key")
    public void noInvocationUsesFallbackOrAnotherKey() {
        harness.requireNoFallbackOrReplacementKey();
    }
}
