package works.magrathea.git.reqsqlite011.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-SQLITE-011 online VANILLA begin and exact replay. */
public final class SqliteOnlineVanillaCreationSteps {

    private final SqliteOnlineVanillaCreationHarness harness =
            new SqliteOnlineVanillaCreationHarness();

    @After("@REQ-SQLITE-011")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real migrated file-backed SQLite catalog contains stable parent GroupId {string} at current canonical route {string}")
    public void migratedCatalogContainsStableParent(String parentGroupId, String route)
            throws Exception {
        harness.createMigratedCatalog(parentGroupId, route);
    }

    @Given("canonical local-administrator principal UUID {string} is currently authorized for {string} against that non-null stable parent GroupId")
    public void principalIsCurrentlyAuthorized(String principalId, String capability) {
        harness.authorizePrincipal(principalId, capability);
    }

    @Given("the online VANILLA Repository creation command has exactly these canonical facts")
    public void commandHasCanonicalFacts(DataTable facts) {
        harness.defineCommand(facts);
    }

    @Given("no target row exists initially in any durable state below")
    public void noTargetRowExists(DataTable states) throws Exception {
        harness.requireNoInitialTargetRows(states);
    }

    @When("that command begins online VANILLA Repository creation")
    public void beginOnlineVanillaCreation() {
        harness.begin();
    }

    @Then("the exact principal is reauthorized for {string} against the current non-null stable parent GroupId before the writer transaction")
    public void principalIsReauthorizedBeforeWriter(String capability) {
        harness.requireFirstAuthorization(capability);
    }

    @Then("the server's versioned request-fingerprint port deterministically computes one value with lowercase prefix {string} followed by exactly 64 lowercase hexadecimal digits from only these canonical contract facts")
    public void fingerprintIsComputedFromCanonicalFacts(String prefix, DataTable facts) {
        harness.requireFirstFingerprint(prefix, facts);
    }

    @Then("contract version {int} canonical bytes are exactly this {int}-byte compact UTF-8 JSON in the fixed member order shown, with no byte-order mark, whitespace, newline, or type metadata")
    public void canonicalBytesAreExact(
            int contractVersion, int expectedByteLength, String canonicalJson) {
        harness.requireCanonicalBytes(contractVersion, expectedByteLength, canonicalJson);
    }

    @Then("SHA-256 over exactly those {int} bytes is {string}")
    public void sha256OverCanonicalBytesIsExact(int expectedByteLength, String expectedDigest) {
        harness.requireCanonicalDigest(expectedByteLength, expectedDigest);
    }

    @Then("the production process manager obtains the fingerprint only through the specialized request-fingerprint port whose adapter emits those bytes with a maintained Jackson Core JsonGenerator")
    public void processManagerDelegatesToJacksonCoreFingerprintPort() {
        harness.requireJacksonCorePortDelegation();
    }

    @Then("that adapter uses neither ObjectOutputStream nor Serializable, emits no type metadata, and uses no manual byte framing, raw JSON literals, or structured-string concatenation")
    public void adapterUsesNoRejectedEncodingMechanism() {
        harness.requireNoRejectedEncodingMechanism();
    }

    @Then("the fingerprint input excludes every value below")
    public void fingerprintExcludesValues(DataTable excludedValues) {
        harness.requireFingerprintExclusions(excludedValues);
    }

    @Then("one SQLite writer transaction allocates exactly one canonical RepositoryId and atomically commits this exact current state")
    public void writerTransactionCommitsCurrentState(DataTable state) throws Exception {
        harness.requireAtomicCurrentState(state);
    }

    @Then("that same transaction commits exactly one vanilla_repository_creation_wal row")
    public void sameTransactionCommitsWal(DataTable wal) throws Exception {
        harness.requireWal(wal);
    }

    @Then("only after that transaction commits exactly one recovery result is emitted")
    public void recoveryResultIsEmittedAfterCommit(DataTable result) {
        harness.requireStartedResult(result);
    }

    @Given("the first process-manager and request-fingerprint adapter instances are discarded")
    public void firstApplicationInstancesAreDiscarded() {
        harness.discardFirstApplicationInstances();
    }

    @Given("fresh process-manager and request-fingerprint adapter instances are reconstructed against the same SQLite file")
    public void freshApplicationInstancesAreReconstructed() {
        harness.reconstructApplicationInstances();
    }

    @When("the exact same command is invoked a second time with the same canonical idempotency key and every request fact unchanged")
    public void invokeExactCommandAgain() {
        harness.replay();
    }

    @Then("the exact principal is reauthorized again for {string} against the current non-null stable parent GroupId")
    public void principalIsReauthorizedAgain(String capability) {
        harness.requireSecondAuthorization(capability);
    }

    @Then("the fresh versioned request-fingerprint port recomputes exactly the same {int}-byte canonical UTF-8 vector and exact digest {string}")
    public void freshFingerprintRecomputesExactVector(
            int expectedByteLength, String expectedDigest) {
        harness.requireFreshFingerprintVector(expectedByteLength, expectedDigest);
    }

    @Then("one SQLite snapshot validates the exact aggregate, stable reservation, two creator grants, and WAL contract version, fingerprint, request facts, route, result state, and revision")
    public void oneSnapshotValidatesExactState() {
        harness.requireOneReplaySnapshot();
    }

    @Then("exactly one result with outcome {string} is emitted whose recovery-result fields are identical to the {string} result")
    public void exactReplayResultIsEmitted(String replayed, String started) {
        harness.requireReplayedResult(replayed, started);
    }

    @Then("the second invocation performs zero inserts, updates, or deletes and leaves exactly these record counts without duplicates")
    public void replayPerformsZeroDml(DataTable counts) throws Exception {
        harness.requireZeroReplayDml(counts);
    }

    @Then("across both invocations no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row is written")
    public void noLegacyProvisioningOrGovernanceRowsAreWritten() throws Exception {
        harness.requireNoForbiddenWrites();
    }

    @Then("across both invocations no SSH-key, hosted-Git, or readiness boundary is invoked, and READY is neither inferred nor persisted")
    public void noExternalOrReadinessBoundaryIsInvoked() throws Exception {
        harness.requireNoExternalOrReadinessBoundary();
    }
}
