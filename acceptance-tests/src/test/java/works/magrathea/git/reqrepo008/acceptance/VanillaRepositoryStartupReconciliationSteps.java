package works.magrathea.git.reqrepo008.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-008 startup reconciliation. */
public final class VanillaRepositoryStartupReconciliationSteps {

    private final VanillaRepositoryStartupReconciliationHarness harness =
            new VanillaRepositoryStartupReconciliationHarness();

    @After("@REQ-REPO-008")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("a first fully production-wired application context opens a fresh real file-backed SQLite database and an initially empty real hosted-storage root")
    public void openFirstProductionContext() throws Exception {
        harness.openFirstProductionContext();
    }

    @Given("through that context REQ-SQLITE-011 has committed exactly this online VANILLA begin state at revision 1")
    public void commitExactBeginState(DataTable state) throws Exception {
        harness.commitExactBeginState(state);
    }

    @Given("current Identity and Access state authorizes retained principal {string} for {string} against retained stable parent GroupId {string}")
    public void authorizeRetainedPrincipal(
            String principalId, String capability, String parentGroupId) {
        harness.requireCurrentAuthorization(principalId, capability, parentGroupId);
    }

    @Given("a controlled acceptance fault is armed only after trusted hosted-Git verification returns and before any SQLite completion transaction begins")
    public void armControlledFault() {
        harness.armControlledFault();
    }

    @When("the first context delegates canonical idempotency key {string} to the existing REQ-REPO-005 online completion path")
    public void delegateFirstCompletion(String idempotencyKey) {
        harness.delegateFirstCompletion(idempotencyKey);
    }

    @Then("the retained principal is reauthorized for current {string} against the retained stable parent immediately before Git collaboration")
    public void requireFirstAuthorizationBeforeGit(String capability) {
        harness.requireFirstAuthorizationBeforeGit(capability);
    }

    @Then("the Namespace-owned Git anti-corruption layer passes only retained RepositoryId {string} to the real JGit adapter")
    public void requireFirstUuidOnlyGitBoundary(String repositoryId) {
        harness.requireFirstUuidOnlyGitBoundary(repositoryId);
    }

    @Then("that adapter provisions and verifies the exact compatible UUID-addressed repository at derived directory {string} under the configured hosted-storage root according to the established REQ-REPO-005 contract")
    public void requireFirstCompatibleHostedRepository(String directoryName) throws Exception {
        harness.requireFirstCompatibleHostedRepository(directoryName);
    }

    @Then("the controlled fault terminates completion after that verification and before the completion transaction")
    public void requireControlledFaultBoundary() {
        harness.requireControlledFaultBoundary();
    }

    @Then("no READY result or onNext signal is emitted")
    public void requireNoFirstReadySignal() {
        harness.requireNoFirstReadySignal();
    }

    @Then("the real SQLite database retains exactly the preceding aggregate, reservation, grant pair, and INTENT WAL values and counts, with no READY aggregate or COMPLETED WAL state")
    public void requireRecoveryStateRetained() throws Exception {
        harness.requireRecoveryStateRetained();
    }

    @When("the first fully production-wired application context is closed")
    public void closeFirstProductionContext() throws Exception {
        harness.closeFirstProductionContext();
    }

    @Then("every application, port, adapter, scheduler, and lifecycle instance owned by that first context is discarded")
    public void requireFirstContextDiscarded() {
        harness.requireFirstContextDiscarded();
    }

    @When("a fresh fully production-wired application context opens the same SQLite database file and the same hosted-storage root")
    public void openFreshProductionContext() throws Exception {
        harness.openFreshProductionContext();
    }

    @Then("no first-context object, cached result, in-memory queue, route, or raw filesystem path acts as recovery authority")
    public void requireOnlyDurableRecoveryAuthority() {
        harness.requireOnlyDurableRecoveryAuthority();
    }

    @Then("the production Bootstrap startup lifecycle automatically triggers one cold Namespace Catalog reconciler and owns its sole runtime subscription")
    public void requireAutomaticStartupLifecycle() throws Exception {
        harness.requireAutomaticStartupLifecycle();
    }

    @Then("application code neither subscribes nor blocks, and the reconciliation chain preserves 0..1 `Mono` cardinality")
    public void requireColdMonoApplicationChain() throws Exception {
        harness.requireColdMonoApplicationChain();
    }

    @Then("the production SQLite discovery adapter uses the existing reconciliation index, deterministic ordering, and LIMIT 1 to return at most one immutable candidate")
    public void requireBoundedIndexedDiscovery() throws Exception {
        harness.requireBoundedIndexedDiscovery();
    }

    @Then("for this state that 0..1 `Mono` emits exactly one candidate containing only canonical idempotency key {string}, selected by this exact contract")
    public void requireExactCandidate(String idempotencyKey, DataTable contract) {
        harness.requireExactCandidate(idempotencyKey, contract);
    }

    @Then("the candidate exposes no principal, parent, route, grant provenance, raw filesystem path, SQL detail, or duplicate retained-intent snapshot")
    public void requireKeyOnlyCandidate() {
        harness.requireKeyOnlyCandidate();
    }

    @When("the startup reconciler delegates that discovered key exactly once to the existing REQ-REPO-005 online completion path")
    public void requireOneCompletionDelegation() {
        harness.requireOneCompletionDelegation();
    }

    @Then("that completion path reloads and matches the same retained intent, aggregate, reservation, and grant pair under the established REQ-SQLITE-011 and REQ-REPO-005 contracts")
    public void requireReloadedRetainedState() {
        harness.requireReloadedRetainedState();
    }

    @Then("it reauthorizes retained principal {string} for current {string} against retained stable parent GroupId {string} immediately before Git collaboration")
    public void requireFreshAuthorizationBeforeGit(
            String principalId, String capability, String parentGroupId) {
        harness.requireFreshAuthorizationBeforeGit(principalId, capability, parentGroupId);
    }

    @Then("only retained RepositoryId {string} crosses the UUID-only Git boundary")
    public void requireFreshUuidOnlyGitBoundary(String repositoryId) {
        harness.requireFreshUuidOnlyGitBoundary(repositoryId);
    }

    @Then("the real JGit adapter verifies the same already present compatible repository without provisioning a second directory or changing its refs or objects")
    public void requireExistingGitUnchanged() throws Exception {
        harness.requireExistingGitUnchanged();
    }

    @Then("the completion path reauthorizes the same retained principal again for current {string} against the same retained stable parent immediately before SQLite completion")
    public void requireFreshAuthorizationBeforeCompletion(String capability) {
        harness.requireFreshAuthorizationBeforeCompletion(capability);
    }

    @Then("one short SQLite writer transaction atomically commits only these changes to the same durable identities")
    public void requireAtomicReadyCommit(DataTable changes) throws Exception {
        harness.requireAtomicReadyCommit(changes);
    }

    @Then("no completion result is emitted before that transaction commits")
    public void requireNoPreCommitResult() {
        harness.requireNoPreCommitResult();
    }

    @Then("only after commit exactly one result with outcome {string} is emitted for the same RepositoryId, parent GroupId, exact RepositoryName, RepositoryKind, and canonical route {string}")
    public void requireOneExactReadyResult(String outcome, String canonicalRoute) {
        harness.requireOneExactReadyResult(outcome, canonicalRoute);
    }

    @Then("across the failed first completion and startup reconciliation the durable and hosted authorities contain exactly these totals")
    public void requireExactTotals(DataTable totals) throws Exception {
        harness.requireExactTotals(totals);
    }

    @Then("startup reconciliation performs zero RepositoryId allocation, begin transaction, reservation insert, grant write, WAL insert, second Git provisioning or Git mutation, governance query or write, and legacy write")
    public void requireNoDuplicateEffects() throws Exception {
        harness.requireNoDuplicateEffects();
    }

    @Then("no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row is created or changed")
    public void requireNoExcludedPersistenceChange() throws Exception {
        harness.requireNoExcludedPersistenceChange();
    }

    @Then("within this startup boundary empty discovery completes the 0..1 Mono without mutation, and the controlled post-Git completion failure terminates without a false READY result")
    public void requireEmptyAndFailClosedBoundaries() throws Exception {
        harness.requireEmptyAndFailClosedBoundaries();
    }

    @Then("detailed empty-discovery, authorization-denial, retained-intent mismatch, aggregate mismatch, reservation mismatch, grant mismatch, hosted-storage mismatch, blocked or corrupt row, incompatible-storage, and completion-failure matrices remain later requirements")
    public void requireNegativeMatricesExcluded() {
        harness.requireNegativeMatricesExcluded();
    }

    @Then("this scenario proves application-context reconstruction only, not a separate JVM, process, packaged application, container, crash, or deployment restart")
    public void requireContextReconstructionClaimOnly() {
        harness.requireContextReconstructionClaimOnly();
    }

    @Then("scheduled or multi-intent reconciliation, polling, batching, backoff, public REST or HAL, browser behavior, live-socket validation, changed-principal or changed-parent variants, new security semantics, and release claims are not exercised or inferred")
    public void requireRemainingScopeExcluded() {
        harness.requireRemainingScopeExcluded();
    }
}
