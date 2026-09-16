package works.magrathea.git.reqrepo013.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-013 second-authorization revocation recovery. */
public final class SecondAuthorizationRevocationReconciliationSteps {

    private final SecondAuthorizationRevocationReconciliationHarness harness =
            new SecondAuthorizationRevocationReconciliationHarness();

    @After("@REQ-REPO-013")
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

    @Given("production reconciliation uses the exact unchanged REQ-REPO-010 default\\/configured-one single-candidate mode, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources")
    public void requireProductionReconciliationConfiguration() throws Exception {
        harness.requireProductionReconciliationConfiguration();
    }

    @Given("a one-shot acceptance interleaving decorator wraps only the hosted-readiness collaboration, delegates the real JGit publisher, withholds its exact emitted verification until the delegate completes and the admitted grant deletion commits, and delegates unchanged thereafter")
    public void requireOneShotAcceptanceInterleavingDecorator() {
        harness.requireOneShotAcceptanceInterleavingDecorator();
    }

    @Given("acceptance-only observation delegates every other real SQLite, current-authorization, completion, cold-source, timing, and lifecycle collaborator unchanged and records only bounded calls, signals, actual quiescence, logical snapshots, SQLite main-file bytes, and complete hosted-tree relative paths, types, lengths, and SHA-256 values")
    public void requireDelegatingAcceptanceObservers() {
        harness.requireDelegatingAcceptanceObservers();
    }

    @Given("after every setup commit and before lifecycle start acceptance captures quiescent snapshot S0 with that exact grant-present logical state, its SQLite main-file bytes, and its complete hosted tree")
    public void captureAdmittedSnapshotS0() throws Exception {
        harness.captureAdmittedSnapshotS0();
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

    @Then("the online completion path reloads that exact revision-1 INTENT once and subscribes its first fresh current point query using only retained principal ID {string}, stable parent group_id {string}, and permission REPOSITORY_CREATE")
    public void requireCycleOneIntentAndFirstQuery(String principal, String group)
            throws Exception {
        harness.requireCycleOneIntentAndFirstQuery(principal, group);
    }

    @Then("that first query observes the exact current tuple and allows before any hosted-readiness collaboration")
    public void requireFirstQueryAllowsBeforeJgit() {
        harness.requireFirstQueryAllowsBeforeJgit();
    }

    @Then("the underlying real JGit delegate receives only RepositoryId {string}, performs one bounded compatible read-only verification, emits its exact successful verification to the decorator, releases its JGit resources, and signals onComplete without provisioning or changing any Git object, ref, file, or metadata")
    public void requireUnderlyingRealJgitDelegate(String repositoryId) throws Exception {
        harness.requireUnderlyingRealJgitDelegate(repositoryId);
    }

    @Then("the decorator records the delegate onNext and onComplete separately while withholding that value from its production-visible publisher, so it has not re-emitted the verification and production has not yet subscribed the second current query")
    public void requireDecoratorWithholdsVerification() {
        harness.requireDecoratorWithholdsVerification();
    }

    @Then("quiescent snapshot J1 after the underlying delegate completion is logically and SQLite-main-file byte-identical to S0, and its complete hosted tree is identical to S0")
    public void requireJ1EqualsS0() {
        harness.requireJ1EqualsS0();
    }

    @When("after J1 and before any decorated re-emission the acceptance interleaving decorator commits exactly one deletion through the real current-grant authority and captures quiescent snapshot S1")
    public void commitDeletionAfterJ1(DataTable grant) throws Exception {
        harness.commitDeletionAfterJ1(grant);
    }

    @Then("S1 differs logically from J1 only by absence of that one tuple, while every aggregate, reservation, direct Repository grant, creation-WAL fact, Group hierarchy value, and unrelated SQLite value remains exact")
    public void requireS1DiffersOnlyByDeletion() throws Exception {
        harness.requireS1DiffersOnlyByDeletion();
    }

    @Then("only after the deletion commit and S1 capture the decorator re-emits the delegate's unchanged verification exactly once without constructing or editing it, causing production to subscribe its separately deferred second current point query")
    public void requireUnchangedReemissionBeforeSecondQuery() throws Exception {
        harness.requireUnchangedReemissionBeforeSecondQuery();
    }

    @Then("that distinct fresh second query uses only the same exact tuple, observes its committed absence, and raises the existing typed authorization denial")
    public void requireFreshSecondQueryDenies() throws Exception {
        harness.requireFreshSecondQueryDenies();
    }

    @Then("cycle 1 subscribes to zero SQLite completion publisher, performs zero completion transaction, and emits zero completion result or READY result")
    public void requireNoCycleOneCompletion() {
        harness.requireNoCycleOneCompletion();
    }

    @Then("cycle 1's real cold source actually terminates with onError and reaches quiescence before the lifecycle reports exactly one sanitized FAILED_SAFELY outcome")
    public void requireCycleOneSafeTerminal() {
        harness.requireCycleOneSafeTerminal();
    }

    @Then("that FAILED_SAFELY output identifies only the stable reconciliation capability and outcome class and exposes no key, ID, principal, parent, name, route, permission or grant provenance, path, JDBC or SQL detail, Git detail, credential, exception text, stack trace, source detail, or scheduler internal")
    public void requireSafeFailedOutput() {
        harness.requireSafeFailedOutput();
    }

    @Then("quiescent post-denial snapshot S2 is logically and SQLite-main-file byte-identical to S1")
    public void captureAndRequireS2EqualsS1() throws Exception {
        harness.captureAndRequireS2EqualsS1();
    }

    @Then("S1 and S2 retain exactly this deliberate-deletion state")
    public void requireS1AndS2RetainedState(DataTable retained) throws Exception {
        harness.requireS1AndS2RetainedState(retained);
    }

    @Then("the complete hosted-tree relative paths, types, lengths, and SHA-256 values are identical at S0, J1, S1, and S2")
    public void requireAllHostedSnapshotsExact() throws Exception {
        harness.requireAllHostedSnapshotsExact();
    }

    @Then("denial creates no replacement key or RepositoryId, block marker, denial record, retry counter, aggregate or reservation change, direct grant or WAL change, Git or filesystem change, audit record, event, outbox, queue item, legacy row, governance row, or compensating effect")
    public void requireNoDenialSideEffect() throws Exception {
        harness.requireNoDenialSideEffect();
    }

    @Then("only cycle 1's actual terminal and quiescence boundary starts the complete ordinary PT3S delay, with no immediate retry, retry-backoff, special denial delay, overlap, or scheduler-held recovery authority")
    public void requireOrdinaryDelayAfterCycleOne() throws Exception {
        harness.requireOrdinaryDelayAfterCycleOne();
    }

    @When("after cycle 1 has actually quiesced and before that full delay expires acceptance independently commits exactly one restoration of the same tuple through the real current-grant authority and captures quiescent logical snapshot S3")
    public void restoreCurrentGroupGrantAndCaptureS3() throws Exception {
        harness.restoreCurrentGroupGrantAndCaptureS3();
    }

    @Then("S3 differs from S2 only by restoration of that tuple and logically equals the admitted S0 recovery plan, without claiming SQLite physical-byte equality after delete and reinsert")
    public void requireS3DiffersOnlyByRestoration() throws Exception {
        harness.requireS3DiffersOnlyByRestoration();
    }

    @Then("restoration supplies production no candidate, key, intent, result, timer, or recovery authority, and neither resets nor shortens the pending delay")
    public void requireRestorationSuppliesNoRecoveryAuthority() {
        harness.requireRestorationSuppliesNoRecoveryAuthority();
    }

    @When("the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary")
    public void awaitCycleTwo() throws Exception {
        harness.awaitCycleTwo();
    }

    @Then("cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold 0..1 reconciliation source")
    public void requireDelayedCycleTwo() {
        harness.requireDelayedCycleTwo();
    }

    @Then("a fresh indexed deterministic LIMIT 1 SQLite lookup rediscovers only the original canonical key, and the completion path reloads the same revision-1 INTENT rather than using decorator or scheduler memory")
    public void requireCycleTwoRediscoveryAndIntent() {
        harness.requireCycleTwoRediscoveryAndIntent();
    }

    @Then("cycle 2 performs two distinct fresh current point queries for the same exact tuple, first before JGit and again immediately before SQLite completion, and each query observes the independently restored grant and allows")
    public void requireCycleTwoCurrentAuthorization() {
        harness.requireCycleTwoCurrentAuthorization();
    }

    @Then("the now-unarmed decorator delegates unchanged while the real JGit adapter performs a second compatible read-only verification using only original RepositoryId {string}, without provisioning or changing any hosted path, ref, object, content, or metadata")
    public void requireUnarmedDecoratorAndSecondJgit(String repositoryId) throws Exception {
        harness.requireUnarmedDecoratorAndSecondJgit(repositoryId);
    }

    @Then("after the second positive authorization one real short SQLite transaction atomically commits only these changes")
    public void requireAtomicCompletion(DataTable changes) throws Exception {
        harness.requireAtomicCompletion(changes);
    }

    @Then("no completion result is emitted before that commit, and only after commit exactly one READY result names the original RepositoryId while the lifecycle reports one bounded READY outcome without private detail")
    public void requirePostCommitReadyResult() {
        harness.requirePostCommitReadyResult();
    }

    @Then("quiescent snapshot S4 differs logically from S3 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the restored grant, every other SQLite value, and the complete hosted tree remain exact")
    public void captureAndRequireS4CompletionDelta() throws Exception {
        harness.captureAndRequireS4CompletionDelta();
    }

    @When("another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary")
    public void awaitCycleThree() throws Exception {
        harness.awaitCycleThree();
    }

    @Then("cycle 3 freshly subscribes, its indexed LIMIT 1 lookup is empty, and it completes with zero candidate, delegation, intent load, current query, JGit verification, completion, result, READY outcome, or mutation and one bounded EMPTY outcome")
    public void requireEmptyCycleThree() {
        harness.requireEmptyCycleThree();
    }

    @Then("quiescent snapshot S5 is logically and SQLite-main-file byte-identical to S4, and its complete hosted tree remains identical to S0")
    public void requireS5EqualsS4() throws Exception {
        harness.requireS5EqualsS4();
    }

    @When("the production application context closes during the following ordinary delay")
    public void closeContextDuringDelay() throws Exception {
        harness.closeContextDuringDelay();
    }

    @Then("the pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle")
    public void requireCycleFourPrevented() throws Exception {
        harness.requireCycleFourPrevented();
    }

    @Then("bounded acceptance evidence records exactly these totals and order")
    public void requireExactTotals(DataTable totals) {
        harness.requireExactTotals(totals);
    }

    @Then("after cycle 3 the same aggregate is READY, the same WAL is COMPLETED with result READY at revision 2, the same current stable-parent grant is restored, and every identity, immutable fact, reservation, direct Repository grant, unrelated current grant, and hosted-tree byte remains exact")
    public void requireFinalAuthorityState() throws Exception {
        harness.requireFinalAuthorityState();
    }

    @Then("apart from the admitted acceptance-only delete and restore and the intended completion transition, reconciliation performs zero RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, direct Repository or current Group grant write, creation-WAL insert, Git provisioning or mutation, legacy or governance effect, domain event, audit write, outbox, durable queue, compensation, or duplicate completion")
    public void requireNoDuplicateOrExcludedEffect() throws Exception {
        harness.requireNoDuplicateOrExcludedEffect();
    }

    @Then("every cycle remains one cold Mono with 0..1 candidate and 0..1 result, maximum in-flight reconciliation one, and no fixed-rate tick, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization")
    public void requireReactiveBoundaries() throws Exception {
        harness.requireReactiveBoundaries();
    }

    @Then("Bootstrap remains the sole production subscription boundary, timing resources execute no SQLite, current-grant, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers")
    public void requireBlockingIsolation() throws Exception {
        harness.requireBlockingIsolation();
    }

    @Then("the acceptance interleaving uses reactive composition and one bounded acceptance-only blocking scheduler rather than an internal subscribe, block, sleep, timing race, fake verification, or replacement authority")
    public void requireReactiveAcceptanceDecorator() throws Exception {
        harness.requireReactiveAcceptanceDecorator();
    }

    @Then("operational outcome output for READY and EMPTY is as bounded and non-disclosing as FAILED_SAFELY, while timing, counters, snapshots, observations, logs, and evidence records never become product discovery, authorization, or recovery authority")
    public void requireAllOutputBounded() throws Exception {
        harness.requireAllOutputBounded();
    }

    @Then("the `@not-implemented` status may advance only through these ordered preconditions")
    public void requireStatusPreconditions(DataTable preconditions) throws Exception {
        harness.requireStatusPreconditions(preconditions);
    }

    @Then("this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-013 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status")
    public void requireAuthoringIsNotRuntimeEvidence() {
        harness.requireAuthoringIsNotRuntimeEvidence();
    }

    @Then("first-authorization denial or revocation before JGit remains the distinct REQ-REPO-012 purpose; inherited creation, changed principal or parent, inactive principal, fallback authority, repeated grant toggling or denial, and broader policy semantics are not exercised or inferred")
    public void requireFirstAuthorizationBoundaryExcluded() {
        harness.requireFirstAuthorizationBoundaryExcluded();
    }

    @Then("any intent, aggregate, reservation, direct-grant, WAL, identity, key, or RepositoryId mismatch or corruption, missing or duplicate row, incompatible or mutating hosted storage, JGit or SQLite failure, completion conflict, and deletion or restoration failure are not exercised or inferred")
    public void requireMismatchAndFailureMatrixExcluded() throws Exception {
        harness.requireMismatchAndFailureMatrixExcluded();
    }

    @Then("batch mode, multiple candidates, timeout, cancellation, fatal or saturation behavior, retry or backoff, repeated failure, active-close race, load, capacity, recovery SLO, abrupt crash or process behavior, filesystem or backup recovery, packaged application, public REST or HAL, browser, SSH, live socket, container, deployment, multi-node ownership, lease, leader election, HA, residual legacy migration, governance behavior, ADR-0017 completion, release, and project completion are not exercised or inferred")
    public void requireBroaderScopeExcluded() {
        harness.requireBroaderScopeExcluded();
    }

    @Then("no production hook, observer, grant mutation, domain change, Java or Maven change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, or distributed transaction is authorized by this requirement")
    public void requireNoUnauthorizedProductionHook() throws Exception {
        harness.requireNoUnauthorizedProductionHook();
    }
}
