package works.magrathea.git.reqrepo012.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-012 current-grant revocation recovery. */
public final class CurrentGrantRevocationReconciliationSteps {

    private final CurrentGrantRevocationReconciliationHarness harness =
            new CurrentGrantRevocationReconciliationHarness();

    @After("@REQ-REPO-012")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root")
    public void openProductionContext() throws Exception {
        harness.openProductionContext();
    }

    @Given("that catalog retains exactly this contract-version-1 pending online VANILLA creation")
    public void requireExactPendingCreation(DataTable facts) throws Exception {
        harness.requireExactPendingCreation(facts);
    }

    @Given("the same catalog contains exactly this matching current state and no other creation state")
    public void requireExactMatchingCurrentState(DataTable state) throws Exception {
        harness.requireExactMatchingCurrentState(state);
    }

    @Given("UUID-addressed hosted storage contains exactly one real compatible JGit repository for RepositoryId {string} at derived directory {string} under that private root")
    public void requireCompatibleHostedRepository(String repositoryId, String directory)
            throws Exception {
        harness.requireCompatibleHostedRepository(repositoryId, directory);
    }

    @Given("that derived directory is the URL-safe Base64 without padding of the RepositoryId UUID text plus {string} and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD {string} and empty tenant refs and objects")
    public void requireExactHostedRepositoryShape(String suffix, String head) throws Exception {
        harness.requireExactHostedRepositoryShape(suffix, head);
    }

    @Given("production reconciliation uses the exact unchanged REQ-REPO-010 default\\/configured-1 single-candidate mode, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources")
    public void requireProductionReconciliationConfiguration() throws Exception {
        harness.requireProductionReconciliationConfiguration();
    }

    @Given("acceptance-only observers delegate the real SQLite, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged while recording bounded calls, signals, quiescence, logical snapshots, catalog main-file bytes, and complete hosted-tree relative paths, types, lengths, and SHA-256 values")
    public void requireDelegatingAcceptanceObservers() {
        harness.requireDelegatingAcceptanceObservers();
    }

    @When("acceptance orchestration commits deletion of only this current Group permission grant before the production ready event")
    public void revokeCurrentGroupGrant(DataTable grant) throws Exception {
        harness.revokeCurrentGroupGrant(grant);
    }

    @Then("the retained principal, stable Group and parent chain, Repository aggregate, reservation, direct Repository grants, creation WAL, hosted repository, credentials, and every unrelated current grant remain unchanged")
    public void requireOnlyGrantRevoked() throws Exception {
        harness.requireOnlyGrantRevoked();
    }

    @Then("current stable-Group authorization has no positive REPOSITORY_CREATE grant for that retained principal and stable parent group_id")
    public void requireCurrentGrantAbsent() throws Exception {
        harness.requireCurrentGrantAbsent();
    }

    @Then("LOCAL-administrator identity, the canonical route, permission_scope, prior capability, direct Repository grants, and legacy tables provide no fallback creation authority")
    public void requireNoPersistedFallbackAuthority() throws Exception {
        harness.requireNoPersistedFallbackAuthority();
    }

    @Then("after the revocation commit and before lifecycle start, acceptance captures the exact post-revocation logical, SQLite main-file, and complete hosted-tree preservation baseline")
    public void capturePostRevocationBaseline() throws Exception {
        harness.capturePostRevocationBaseline();
    }

    @When("that context publishes exactly one production ApplicationReadyEvent")
    public void publishProductionReadyEvent() throws Exception {
        harness.publishProductionReadyEvent();
    }

    @Then("Bootstrap starts exactly one outer recurring reconciliation subscription and no second lifecycle, subscription boundary, timer, or retained candidate")
    public void requireOneOuterSubscription() throws Exception {
        harness.requireOneOuterSubscription();
    }

    @Then("cycle 1 begins immediately through a fresh subscription to the existing cold single-candidate reconciliation Mono with 0..1 candidate and 0..1 result cardinality")
    public void requireImmediateColdCycleOne() {
        harness.requireImmediateColdCycleOne();
    }

    @Then("the production indexed deterministic LIMIT 1 SQLite discovery freshly emits only canonical idempotency key {string}")
    public void requireCycleOneDiscovery(String key) throws Exception {
        harness.requireCycleOneDiscovery(key);
    }

    @Then("the online completion path reloads the exact revision-1 INTENT once and performs its first fresh current query using only retained principal ID {string}, stable parent group_id {string}, and permission REPOSITORY_CREATE")
    public void requireCycleOneIntentAndQuery(String principal, String group) throws Exception {
        harness.requireCycleOneIntentAndQuery(principal, group);
    }

    @Then("that query emits no positive grant, so the existing typed authorization denial occurs before any second authorization, JGit provisioning or readiness verification, or SQLite completion transaction")
    public void requireTypedDenialBeforeEffects() throws Exception {
        harness.requireTypedDenialBeforeEffects();
    }

    @Then("cycle 1 records exactly one lookup subscription, candidate, completion delegation, intent load, and current stable-parent authorization query, with zero second authorization, JGit invocation, completion invocation, result, or READY outcome")
    public void requireCycleOneCounters() {
        harness.requireCycleOneCounters();
    }

    @Then("cycle 1's real cold source actually terminates with onError, closes its quiescence fence, and causes the lifecycle to report exactly one operational outcome with class FAILED_SAFELY")
    public void requireCycleOneSafeTerminal() {
        harness.requireCycleOneSafeTerminal();
    }

    @Then("that FAILED_SAFELY output identifies only the stable reconciliation capability and outcome class and exposes no key, ID, principal, parent, name, route, permission or grant provenance, path, JDBC or SQL detail, Git detail, credential, exception text, stack trace, source detail, or scheduler internal")
    public void requireSafeFailedOutput() {
        harness.requireSafeFailedOutput();
    }

    @Then("at post-denial quiescence before grant restoration, the post-revocation and post-denial logical snapshots are identical for every retained authority")
    public void requirePostDenialLogicalPreservation(DataTable retained) throws Exception {
        harness.requirePostDenialLogicalPreservation(retained);
    }

    @Then("the catalog main-file bytes and the complete hosted-repository relative-path, type, length, and SHA-256 tree are byte-identical to that post-revocation preservation baseline")
    public void requirePostDenialBytePreservation() throws Exception {
        harness.requirePostDenialBytePreservation();
    }

    @Then("denial creates no block marker, denial record, retry counter, replacement key or RepositoryId, aggregate or reservation change, grant change, WAL change, Git ref or object change, filesystem artifact, audit record, event, outbox, queue item, legacy row, governance row, or compensating effect")
    public void requireNoDenialSideEffect() throws Exception {
        harness.requireNoDenialSideEffect();
    }

    @Then("only cycle 1's actual terminal and quiescence boundary starts the complete ordinary PT3S delay, with no immediate retry, retry-backoff, special denial delay, overlap, or scheduler-held recovery authority")
    public void requireOrdinaryDelayAfterCycleOne() throws Exception {
        harness.requireOrdinaryDelayAfterCycleOne();
    }

    @When("acceptance orchestration independently restores only the same committed current Group permission grant after cycle 1 quiesces and while that ordinary delay is pending")
    public void restoreCurrentGroupGrant() throws Exception {
        harness.restoreCurrentGroupGrant();
    }

    @Then("the restoration commit changes no retained creation fact, supplies no candidate, key, result, or production recovery authority, and neither resets nor shortens the pending delay")
    public void requireRestorationOnly() throws Exception {
        harness.requireRestorationOnly();
    }

    @When("the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary")
    public void awaitCycleTwo() throws Exception {
        harness.awaitCycleTwo();
    }

    @Then("cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold 0..1 reconciliation source")
    public void requireDelayedCycleTwo() {
        harness.requireDelayedCycleTwo();
    }

    @Then("a fresh indexed deterministic LIMIT 1 SQLite lookup rediscovers the same canonical key rather than using retained candidate or scheduler memory")
    public void requireCycleTwoRediscovery() {
        harness.requireCycleTwoRediscovery();
    }

    @Then("the completion path reloads the same revision-1 INTENT and performs two fresh positive current REPOSITORY_CREATE queries for the same retained principal and stable parent group_id, first before JGit and again immediately before SQLite completion")
    public void requireCycleTwoCurrentAuthorization() {
        harness.requireCycleTwoCurrentAuthorization();
    }

    @Then("only original RepositoryId {string} crosses the Namespace-owned Git anti-corruption boundary")
    public void requireStableGitIdentity(String repositoryId) {
        harness.requireStableGitIdentity(repositoryId);
    }

    @Then("the real JGit adapter verifies that same compatible UUID-addressed repository without provisioning, ref mutation, object mutation, content mutation, or a second hosted directory")
    public void requireRealJGitVerification() throws Exception {
        harness.requireRealJGitVerification();
    }

    @Then("after the second positive authorization one real short SQLite transaction atomically commits only these changes")
    public void requireAtomicCompletion(DataTable changes) throws Exception {
        harness.requireAtomicCompletion(changes);
    }

    @Then("no completion result is emitted before that commit, and only after commit exactly one READY result is emitted for the original RepositoryId, parent GroupId, RepositoryName, RepositoryKind, and canonical route")
    public void requirePostCommitReadyResult() {
        harness.requirePostCommitReadyResult();
    }

    @When("another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary")
    public void awaitCycleThree() throws Exception {
        harness.awaitCycleThree();
    }

    @Then("cycle 3 freshly subscribes, its indexed LIMIT 1 lookup is empty, and it completes with zero candidate, delegation, result, READY outcome, or mutation and one bounded EMPTY outcome")
    public void requireEmptyCycleThree() throws Exception {
        harness.requireEmptyCycleThree();
    }

    @When("the production application context closes during the following ordinary delay")
    public void closeContextDuringDelay() throws Exception {
        harness.closeContextDuringDelay();
    }

    @Then("the pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle")
    public void requireCycleFourPrevented() throws Exception {
        harness.requireCycleFourPrevented();
    }

    @Then("bounded acceptance evidence records exactly these per-cycle and global totals")
    public void requireExactTotals(DataTable totals) {
        harness.requireExactTotals(totals);
    }

    @Then("after cycle 3 the same aggregate is READY, the same WAL is COMPLETED with READY at revision 2, the same current stable-parent grant is restored, and every identity, immutable fact, reservation, direct Repository grant, unrelated current grant, and hosted-tree byte remains exact")
    public void requireFinalAuthorityState() throws Exception {
        harness.requireFinalAuthorityState();
    }

    @Then("scheduled reconciliation performs zero RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, direct Repository or current Group grant write, creation-WAL insert, Git provisioning or mutation, legacy or governance effect, domain event, audit write, outbox, durable queue, compensation, or duplicate completion")
    public void requireNoDuplicateOrExcludedEffect() throws Exception {
        harness.requireNoDuplicateOrExcludedEffect();
    }

    @Then("every cycle remains one cold Mono with 0..1 candidate and 0..1 result, maximum in-flight reconciliation one, and no fixed-rate tick, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization")
    public void requireReactiveBoundaries() throws Exception {
        harness.requireReactiveBoundaries();
    }

    @Then("Bootstrap remains the sole subscription boundary, timing resources perform no SQLite, JGit, filesystem, or current-grant blocking work, and all such blocking work remains behind the existing bounded schedulers")
    public void requireBlockingIsolation() throws Exception {
        harness.requireBlockingIsolation();
    }

    @Then("COMPLETED and EMPTY output is as bounded and non-disclosing as FAILED_SAFELY, while timing, counters, observations, logs, and evidence records never become product discovery, authorization, or recovery authority")
    public void requireAllOutputBounded() throws Exception {
        harness.requireAllOutputBounded();
    }

    @Then("the `@not-implemented` status may advance only through these ordered preconditions")
    public void requireStatusPreconditions(DataTable preconditions) throws Exception {
        harness.requireStatusPreconditions(preconditions);
    }

    @Then("this source authoring, official parser and inventory validation, and bounded Cucumber dry-run are requirement evidence only, remain intentionally undefined or skipped without glue, cannot count as the meaningful production RED, and cannot upgrade status")
    public void requireAuthoringIsNotRuntimeEvidence() {
        harness.requireAuthoringIsNotRuntimeEvidence();
    }

    @Then("denial at the second authorization, revocation during JGit verification, inherited-grant variants, changed principal or parent, inactive principal, repeated denial, retained-intent, aggregate, reservation, or direct-grant mismatch, blocked or corrupt rows, and incompatible or failed SQLite or Git storage are not exercised or inferred")
    public void requireNegativeMatrixExcluded() {
        harness.requireNegativeMatrixExcluded();
    }

    @Then("batch mode, timeout, cancellation, fatal or scheduler-saturation behavior, abrupt crash or process behavior, filesystem or backup recovery, packaged application, public REST or HAL, browser, live socket, supported deployment, broader security behavior, recovery SLO, ADR-0017 completion, and release behavior are not exercised or inferred")
    public void requireBroaderScopeExcluded() {
        harness.requireBroaderScopeExcluded();
    }
}
