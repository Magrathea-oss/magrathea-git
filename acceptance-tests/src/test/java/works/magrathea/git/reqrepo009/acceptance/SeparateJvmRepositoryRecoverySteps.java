package works.magrathea.git.reqrepo009.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the graceful sequential separate-JVM REQ-REPO-009 journey. */
public final class SeparateJvmRepositoryRecoverySteps {

    private final SeparateJvmRepositoryRecoveryHarness harness =
            new SeparateJvmRepositoryRecoveryHarness();

    @After("@REQ-REPO-009")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a parent acceptance oracle owns fresh private filesystem identities for the production installation lock, real file-backed SQLite database, and real UUID-addressed JGit hosted-storage root")
    public void ownFreshFilesystemIdentities() throws Exception {
        harness.ownFreshFilesystemIdentities();
    }

    @Given("bounded immutable oracle inputs select the exact contract-version-1 pending creation used by REQ-REPO-008 for RepositoryId {string}")
    public void selectExactOracleInput(String repositoryId) {
        harness.selectExactOracleInput(repositoryId);
    }

    @Given("each child launch obeys this acceptance transport contract")
    public void acceptTransportContract(DataTable contract) {
        harness.acceptTransportContract(contract);
    }

    @Given("each child may emit only bounded sanitized logs and one versioned immutable test evidence record containing its phase, operating-system PID and start evidence, opaque correlation, outcome, and non-sensitive counts or state names")
    public void acceptReceiptContract() {
        harness.acceptReceiptContract();
    }

    @Given("no child output, environment dump, log, evidence record, exception, or report exposes credentials, bearer values, signing or SSH keys, raw private paths, JDBC URLs, SQL, idempotency keys, principal identities, grant provenance, stack traces, command lines, or argument vectors")
    public void acceptSensitiveOutputExclusions() {
        harness.acceptSensitiveOutputExclusions();
    }

    @When("the parent launches child JVM A with that direct argument vector")
    public void launchChildA() throws Exception {
        harness.launchChildA();
    }

    @Then("child A has an operating-system PID distinct from the parent and a recorded start instant")
    public void requireChildAProcessIdentity() {
        harness.requireChildAProcessIdentity();
    }

    @Then("child A starts the production Spring application with LOCAL wiring, acquires the real owner-only installation lock, and opens the fresh SQLite database and hosted-storage root")
    public void requireChildAProductionWiring() {
        harness.requireChildAProductionWiring();
    }

    @When("child A establishes the REQ-REPO-008 pending state through the existing REQ-SQLITE-011 begin and REQ-REPO-005 completion collaborators")
    public void requireChildAEstablishedPendingState() {
        harness.requireChildAEstablishedPendingState();
    }

    @Then("a child-A-only acceptance fault occurs exactly once after current authorization and trusted real-JGit verification and before the real SQLite completion port")
    public void requireChildAExactFault() {
        harness.requireChildAExactFault();
    }

    @Then("child A emits no READY result or onNext signal")
    public void requireChildANoReadyResult() {
        harness.requireChildANoReadyResult();
    }

    @Then("the durable and hosted authorities retain exactly this concise REQ-REPO-008 recovery boundary")
    public void requireChildARecoveryBoundary(DataTable boundary) {
        harness.requireChildARecoveryBoundary(boundary);
    }

    @When("child A closes its production Spring application context normally")
    public void requireChildANormalContextClose() {
        harness.requireChildANormalContextClose();
    }

    @Then("child A releases every context-owned scheduler, adapter, file, SQLite, JGit, and installation-lock resource")
    public void requireChildAResourcesReleased() {
        harness.requireChildAResourcesReleased();
    }

    @Then("child A exits successfully within its bound without forced termination and leaves no descendant process")
    public void requireChildAExitedWithoutDescendants() {
        harness.requireChildAExitedWithoutDescendants();
    }

    @When("the parent independently acquires the same production installation lock after child A has exited")
    public void acquireParentInstallationLock() {
        harness.acquireParentInstallationLock();
    }

    @Then("the parent verifies the exact post-A recovery boundary directly from SQLite and JGit rather than trusting child A's evidence record")
    public void verifyExactPostAState() throws Exception {
        harness.verifyExactPostAState();
    }

    @Then("the parent records a bounded immutable comparison of the compatible hosted repository's directory, refs, objects, and content bytes")
    public void recordHostedComparison() {
        harness.recordHostedComparison();
    }

    @When("the parent releases that installation lock")
    public void releaseParentInstallationLock() {
        harness.releaseParentInstallationLock();
    }

    @When("only then the parent launches child JVM B with a direct ProcessBuilder argument vector")
    public void launchChildB() throws Exception {
        harness.launchChildB();
    }

    @Then("child B has a different operating-system PID, a later start instant, and no lifetime overlap with child A")
    public void requireChildBSeparateProcessIdentity() {
        harness.requireChildBSeparateProcessIdentity();
    }

    @Then("child B opens the same installation-lock, SQLite-database, and hosted-storage filesystem identities used by child A")
    public void requireChildBSameFilesystemConfiguration() throws Exception {
        harness.requireChildBSameFilesystemConfiguration();
    }

    @Then("from child A into child B only the parent-supplied installation paths and bounded immutable oracle inputs are reused; no product object, Spring context, bean, adapter, scheduler, subscription, cached result, queue, fault state, or child-A evidence record is passed to B or acts as recovery authority")
    public void requireNoProductStatePassedToB() {
        harness.requireNoProductStatePassedToB();
    }

    @Then("child B uses production Spring and LOCAL wiring without the acceptance fault, a data initializer, or any explicit reconciler or completion invocation")
    public void requireChildBProductionOnlyInputs() {
        harness.requireChildBProductionOnlyInputs();
    }

    @When("child B reaches the production ApplicationReadyEvent lifecycle")
    public void requireChildBApplicationReadyLifecycle() {
        harness.requireChildBApplicationReadyLifecycle();
    }

    @Then("that lifecycle alone owns the sole runtime subscription and recovers the exact candidate through the established REQ-REPO-008 discovery and completion contract")
    public void requireChildBLifecycleRecovery() {
        harness.requireChildBLifecycleRecovery();
    }

    @Then("the existing completion path changes the same RepositoryId from RECOVERY_REQUIRED to READY and its same WAL row from INTENT revision 1 to COMPLETED with result READY at revision 2")
    public void requireChildBExactCompletion() {
        harness.requireChildBExactCompletion();
    }

    @Then("exactly one READY result is observed only after that completion commit")
    public void requireChildBOnePostCommitReadyResult() {
        harness.requireChildBOnePostCommitReadyResult();
    }

    @When("child B closes its production Spring application context normally")
    public void requireChildBNormalContextClose() {
        harness.requireChildBNormalContextClose();
    }

    @Then("child B releases every context-owned scheduler, adapter, file, SQLite, JGit, and installation-lock resource")
    public void requireChildBResourcesReleased() {
        harness.requireChildBResourcesReleased();
    }

    @Then("child B exits successfully within its bound without forced termination and leaves no descendant process")
    public void requireChildBExitedWithoutDescendants() {
        harness.requireChildBExitedWithoutDescendants();
    }

    @When("the parent opens the released durable authorities independently without using either child evidence record as product evidence")
    public void openFinalAuthoritiesIndependently() throws Exception {
        harness.openFinalAuthoritiesIndependently();
    }

    @Then("it verifies exactly this final state")
    public void requireExactFinalState(DataTable state) {
        harness.requireExactFinalState(state);
    }

    @Then("the final hosted repository has the same refs, objects, and content bytes recorded after child A, with no second provisioning or Git mutation")
    public void requireHostedRepositoryUnchanged() {
        harness.requireHostedRepositoryUnchanged();
    }

    @Then("there is no duplicate Repository aggregate, reservation, grant, creation WAL, hosted directory, or recovery effect")
    public void requireNoDuplicateRecoveryEffect() {
        harness.requireNoDuplicateRecoveryEffect();
    }

    @Then("the parent finds no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row created or changed and no legacy or governance durable effect")
    public void requireNoLegacyOrGovernanceEffect() {
        harness.requireNoLegacyOrGovernanceEffect();
    }

    @Then("this scenario proves only a graceful sequential separate-JVM\\/process restart of the existing REQ-REPO-008 production capability on the acceptance classpath")
    public void requireAcceptanceClasspathClaimOnly() {
        harness.requireAcceptanceClasspathClaimOnly();
    }

    @Then("abrupt crash, forced kill, power loss, corrupt shutdown, host reboot, and filesystem-failure behavior are not exercised or inferred")
    public void requireCrashBehaviorExcluded() {
        harness.requireCrashBehaviorExcluded();
    }

    @Then("packaged application, container, deployment, live-socket, scheduled or batched reconciliation, polling, multi-intent, detailed negative matrices, security changes, legacy cutover, and release behavior are not exercised or inferred")
    public void requireRemainingScopeExcluded() {
        harness.requireRemainingScopeExcluded();
    }
}
