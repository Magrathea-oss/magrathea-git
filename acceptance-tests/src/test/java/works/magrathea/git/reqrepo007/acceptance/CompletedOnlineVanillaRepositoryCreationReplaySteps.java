package works.magrathea.git.reqrepo007.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-007 completed online VANILLA creation replay. */
public final class CompletedOnlineVanillaRepositoryCreationReplaySteps {

    private final CompletedOnlineVanillaRepositoryCreationReplayHarness harness =
            new CompletedOnlineVanillaRepositoryCreationReplayHarness();

    @After("@REQ-REPO-007")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a real file-backed SQLite catalog retains stable parent GroupId {string} at canonical route {string}")
    public void catalogRetainsStableParent(String parentGroupId, String canonicalRoute)
            throws Exception {
        harness.createCatalog(parentGroupId, canonicalRoute);
    }

    @Given("REQ-REPO-005 has committed exactly one contract-version-1 online VANILLA creation WAL row at COMPLETED and READY revision 2 with these retained request and result facts")
    public void reqRepo005CommittedCompletedReadyResult(DataTable facts) throws Exception {
        harness.completeWithRealProductionFlow(facts);
    }

    @Given("the same catalog contains exactly this matching completed creation state")
    public void catalogContainsMatchingCompletedState(DataTable state) throws Exception {
        harness.requireMatchingCompletedState(state);
    }

    @Given("current Identity and Access state authorizes principal {string} for {string} against that stable parent GroupId")
    public void currentIdentityAndAccessAuthorizes(
            String principalId, String capability) {
        harness.requireCurrentAuthorization(principalId, capability);
    }

    @Given("after REQ-REPO-005 completed, current direct Repository grants for principal {string} and RepositoryId {string} independently changed from the completion-time pair {string} and {string} to exactly one retained {string} grant, with {string} revoked")
    public void currentRepositoryGrantsChanged(
            String principalId,
            String repositoryId,
            String completionRead,
            String completionPush,
            String retainedRead,
            String revokedPush) throws Exception {
        harness.revokePushGrant(
                principalId,
                repositoryId,
                completionRead,
                completionPush,
                retainedRead,
                revokedPush);
    }

    @Given("the real UUID-addressed hosted repository verified by REQ-REPO-005 remains at derived directory {string} under the configured hosted-storage root")
    public void hostedRepositoryRemains(String derivedDirectory) throws Exception {
        harness.requireRealHostedRepository(derivedDirectory);
    }

    @Given("the original production creation-process and application objects and their request-fingerprint and SQLite adapter instances are discarded")
    public void originalCreationObjectsAreDiscarded() {
        harness.discardOriginalCreationObjects();
    }

    @Given("fresh production creation-process, request-fingerprint, and SQLite adapter instances are reconstructed against the same SQLite database file")
    public void freshCreationObjectsAreReconstructed() throws Exception {
        harness.reconstructFreshCreationObjects();
    }

    @When("online VANILLA creation is invoked again with exactly these unchanged canonical command facts")
    public void onlineCreationIsInvokedAgain(DataTable command) throws Exception {
        harness.replayCompletedResult(command);
    }

    @Then("the current principal is reauthorized for {string} against current stable parent GroupId {string} before the replay decision")
    public void currentPrincipalIsReauthorizedBeforeReplay(
            String capability, String parentGroupId) {
        harness.requireAuthorizationBeforeReplay(capability, parentGroupId);
    }

    @Then("the fresh versioned request-fingerprint adapter recomputes the exact contract-version-1 fingerprint {string} from those unchanged canonical facts")
    public void freshFingerprintIsRecomputed(String fingerprint) {
        harness.requireFreshFingerprint(fingerprint);
    }

    @Then("one coherent read-only SQLite snapshot validates all of this completed state together")
    public void oneReadOnlySnapshotValidatesCompletedState(DataTable evidence)
            throws Exception {
        harness.requireOneReadOnlyCompletedSnapshot(evidence);
    }

    @Then("the replay neither reads nor compares current direct Repository grants in that snapshot as creation-WAL facts or other immutable completed evidence")
    public void replayDoesNotReadCurrentRepositoryGrants() {
        harness.requireNoCurrentGrantRead();
    }

    @Then("only after every match exactly one result is emitted with these values, identical to the retained completed result except for its replay outcome")
    public void oneReplayedReadyResultIsEmitted(DataTable expected) {
        harness.requireOneReplayedReadyResult(expected);
    }

    @Then("after that result the current direct Repository grants remain unchanged: principal {string} still has exactly one grant for RepositoryId {string}, {string}, and no {string} grant")
    public void currentRepositoryGrantsRemainUnchanged(
            String principalId,
            String repositoryId,
            String retainedPermission,
            String absentPermission) throws Exception {
        harness.requireCurrentGrantsUnchanged(
                principalId, repositoryId, retainedPermission, absentPermission);
    }

    @Then("the replay performs or invokes zero of every repeated effect below")
    public void replayPerformsNoRepeatedEffect(DataTable effects) throws Exception {
        harness.requireZeroRepeatedEffects(effects);
    }

    @Then("all durable logical state retains exactly its pre-invocation values and counts after the result is emitted")
    public void allDurableLogicalStateIsUnchanged() throws Exception {
        harness.requireAllDurableLogicalStateUnchanged();
    }

    @Then("endpoint cutover, restart validation, and reconciliation remain later requirements and are not exercised or inferred by this replay")
    public void laterRequirementsRemainExcluded() {
        harness.requireLaterRequirementsExcluded();
    }
}
