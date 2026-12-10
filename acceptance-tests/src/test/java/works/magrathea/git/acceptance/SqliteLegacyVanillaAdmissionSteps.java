package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for exact legacy VANILLA Repository admission and replay. */
public final class SqliteLegacyVanillaAdmissionSteps {

    private final SqliteLegacyVanillaAdmissionHarness harness =
            new SqliteLegacyVanillaAdmissionHarness();

    @After("@REQ-SQLITE-009 or @REQ-SQLITE-015")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("the legacy parent mapping has the defect {string}")
    public void introduceParentDefect(String defect) throws Exception {
        harness.introduceParentDefect(defect);
    }

    @When("vanilla admission is requested for the legacy repository")
    public void requestParentAdmission() {
        harness.requestParentAdmission();
    }

    @Then("admission rejects the requested RepositoryId with LEGACY_VANILLA_EVIDENCE_INVALID")
    public void requireInvalidParentEvidence() {
        harness.requireInvalidParentEvidence();
    }

    @Then("the failed transaction preserves the source rows and writes no repository or sibling reservation")
    public void requireNoRejectedAdmissionWrites() throws Exception {
        harness.requireNoRejectedAdmissionWrites();
    }

    @When("the exact parent mapping is restored and vanilla admission is retried")
    public void restoreParentAndRetry() throws Exception {
        harness.restoreParentAndRetry();
    }

    @Then("the repository is admitted in recovery state under the original stable parent")
    public void requireRecoveredAdmission() {
        harness.requireAdmittedResult("ADMITTED");
    }

    @Given("a real migrated file-backed SQLite catalog contains exactly this canonical legacy catalog_repository row whose canonical_path is exactly group_path\\/name")
    public void catalogContainsCanonicalLegacyRepository(DataTable row) throws Exception {
        harness.createCanonicalLegacyRepository(row);
    }

    @Given("that parent route maps to exactly one stable GroupId and has exactly one coherent route-keyed sibling reservation")
    public void parentRouteMapsToStableGroupAndReservation(DataTable row) throws Exception {
        harness.mapStableParentAndReserveRoute(row);
    }

    @Given("no child Group or other Repository claims that parent route and exact name")
    public void noCompetingChildOrRepositoryClaim() throws Exception {
        harness.requireNoCompetingChildOrRepositoryClaim();
    }

    @Given("exactly this one vanilla_repository_provisioning row agrees with the legacy RepositoryId and canonical path, with an exact nonblank principal_id and a 64-character lowercase-hex key_fingerprint")
    public void exactVanillaProvisioningExists(DataTable row) throws Exception {
        harness.addExactVanillaProvisioning(row);
    }

    @Given("no repository_governance_metadata, namespace_repository_catalog, or namespace_stable_sibling_reservation row exists for that RepositoryId and parent\\/name")
    public void noGovernanceOrAdmissionStateExists() throws Exception {
        harness.requireNoGovernanceOrAdmissionState();
    }

    @When("legacy Repository admission is requested by stable RepositoryId {string}")
    public void requestLegacyRepositoryAdmission(String repositoryId) {
        harness.requestAdmission(repositoryId);
    }

    @Then("all admission evidence is validated from exactly one SQLite snapshot")
    public void allEvidenceUsesOneSnapshot() {
        harness.requireOneSnapshotValidation();
    }

    @Then("one Repository is constructed through the approved domain admission path with exactly these aggregate facts")
    public void approvedDomainPathConstructsExactRepository(DataTable facts) {
        harness.requireConstructedAggregate(facts);
    }

    @Then("one SQLite transaction atomically commits that authoritative namespace_repository_catalog row plus exactly this stable-ID sibling reservation")
    public void oneTransactionCommitsAuthoritativeState(DataTable reservation)
            throws Exception {
        harness.requireAtomicCommit(reservation);
    }

    @Then("exactly one result with outcome {string} and those aggregate facts is emitted only after that transaction commits")
    public void onePostCommitAdmittedResult(String outcome) {
        harness.requireAdmittedResult(outcome);
    }

    @Then("the namespace_group, namespace_group_catalog, catalog_repository, namespace_sibling_reservation, vanilla_repository_provisioning, and repository_governance_metadata rows remain unchanged from the validated source snapshot")
    public void sourceRowsRemainUnchanged() throws Exception {
        harness.requireSourceRowsUnchanged();
    }

    @Then("admission inspects no permission-grant, SSH-key, or Git state")
    public void admissionInspectsNoForbiddenState() throws Exception {
        harness.requireNoForbiddenInspection();
    }

    @Then("no readiness verification is requested and READY is neither inferred nor persisted")
    public void noReadinessOrReadyState() throws Exception {
        harness.requireNoReadinessOrReadyState();
    }

    @When("the exact same admission is requested again by that stable RepositoryId")
    public void requestExactAdmissionAgain() {
        harness.requestAdmissionAgain();
    }

    @Then("exactly one result with outcome {string} is emitted with aggregate facts identical to the {string} result")
    public void oneReplayedResultMatchesAdmitted(String replayed, String admitted) {
        if (!"ADMITTED".equals(admitted)) {
            throw new AssertionError("The replay comparison must target the ADMITTED result");
        }
        harness.requireReplayedResult(replayed);
    }

    @Then("the second invocation performs zero inserts, updates, or deletes and leaves exactly one authoritative row and one stable-ID sibling reservation")
    public void replayPerformsZeroDml() throws Exception {
        harness.requireZeroReplayDml();
    }

    @Then("every source-evidence row remains identical to the snapshot validated by the first invocation")
    public void firstSourceSnapshotRemainsExact() throws Exception {
        harness.requireFirstSourceSnapshotStillExact();
    }
}
