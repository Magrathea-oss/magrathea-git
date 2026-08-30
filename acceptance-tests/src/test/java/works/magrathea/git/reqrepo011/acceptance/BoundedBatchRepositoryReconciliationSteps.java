package works.magrathea.git.reqrepo011.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for the REQ-REPO-011 bounded serial reconciliation batch. */
public final class BoundedBatchRepositoryReconciliationSteps {

    private final BoundedBatchRepositoryReconciliationHarness harness =
            new BoundedBatchRepositoryReconciliationHarness();

    @After("@REQ-REPO-011")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("production configuration admits {string} only as an integer in the closed interval 1 through 32 before readiness")
    public void inspectConfigurationAdmission(String propertyName) {
        harness.inspectConfigurationAdmission(propertyName);
    }

    @Given("these exact normal-path configuration cases select one immutable mode for the application context")
    public void inspectConfigurationModes(DataTable cases) {
        harness.inspectConfigurationModes(cases);
    }

    @Given("the exercised production context uses the supplied maximum 2, fixed delay PT3S, maximum cycle duration PT30S, bounded context-owned timing resources, a private real file-backed SQLite catalog, and a private real hosted-storage root")
    public void openProductionContext() throws Exception {
        harness.openProductionContext();
    }

    @Given("the real catalog retains exactly these three distinct contract-version-1 online VANILLA creations, inserted in order C, A, B while the existing SQL order by RepositoryId then canonical idempotency key is A, B, C")
    public void requireExactPendingCreations(DataTable candidates) throws Exception {
        harness.requireExactPendingCreations(candidates);
    }

    @Given("those retained creations have these exact distinct immutable facts")
    public void requireImmutableFacts(DataTable facts) throws Exception {
        harness.requireImmutableFacts(facts);
    }

    @Given("each candidate has exactly this matching current SQLite state with no other creation state")
    public void requireMatchingCurrentState(DataTable state) throws Exception {
        harness.requireMatchingCurrentState(state);
    }

    @Given("current Identity and Access state authorizes each retained principal for CREATE_REPOSITORY against that candidate's retained stable parent GroupId")
    public void requireCurrentAuthorization() {
        harness.requireCurrentAuthorization();
    }

    @Given("hosted storage contains exactly these three already-compatible UUID-addressed real JGit repositories and no other hosted repository")
    public void requireCompatibleHostedRepositories(DataTable repositories) throws Exception {
        harness.requireCompatibleHostedRepositories(repositories);
    }

    @Given("each derived directory is the URL-safe Base64 without padding of its RepositoryId UUID text plus {string} and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD {string} and empty tenant refs and objects")
    public void requireHostedRepositoryShapes(String suffix, String head) throws Exception {
        harness.requireHostedRepositoryShapes(suffix, head);
    }

    @Given("a one-shot acceptance-only decorator targets only candidate B's first completion attempt, observes and delegates every real intent load, authorization, and UUID-only JGit verification, then fails before invoking real SQLite completion and delegates unchanged thereafter")
    public void requireOneShotFaultDecorator() {
        harness.requireOneShotFaultDecorator();
    }

    @Given("acceptance-only observers record subscriptions, demand, signals, actual source termination, fixed-delay boundaries, and excluded effects while delegating the real cold sources unchanged and never supplying production timing or recovery authority")
    public void requireDelegatingObservers() {
        harness.requireDelegatingObservers();
    }

    @When("the context publishes exactly one production ApplicationReadyEvent")
    public void publishReadyEvent() throws Exception {
        harness.publishReadyEvent();
    }

    @Then("Bootstrap starts exactly one outer recurring reconciliation subscription and no second lifecycle, timer, tick stream, or production subscription boundary")
    public void requireOneOuterSubscription() throws Exception {
        harness.requireOneOuterSubscription();
    }

    @Then("cycle 1 begins immediately through one finite cold batch Flux that emits from zero through two post-commit READY results")
    public void requireFirstBatchCycle() throws Exception {
        harness.requireFirstBatchCycle();
    }

    @Then("every candidate lookup is a fresh key-only cold Mono with 0..1 cardinality using the existing reconciliation index, the deterministic SQL order above, and LIMIT 1")
    public void requireColdIndexedLookup() throws Exception {
        harness.requireColdIndexedLookup();
    }

    @Then("the batch requests and completes one lookup and one candidate at a time, with no list or result collection, key or result retention, prefetch, fan-out, parallel flatMap, flatMapSequential eager subscription, concurrent Git or SQLite work, or work beyond maximum 2")
    public void requireSerialBoundedDemand() throws Exception {
        harness.requireSerialBoundedDemand();
    }

    @Then("one positive finite deadline and one actual-source-quiescence fence enclose the whole batch rather than each candidate, and no cycle may overlap another")
    public void requireWholeBatchFence() throws Exception {
        harness.requireWholeBatchFence();
    }

    @Then("cycle 1 observes this exact signal and collaboration order")
    public void requireFirstCycleOrder(DataTable observations) {
        harness.requireFirstCycleOrder(observations);
    }

    @Then("cycle 1's finite batch Flux actually terminates with onError after forwarding A's truthful READY result, and the whole-cycle operational outcome is exactly FAILED_SAFELY rather than successful, empty, delayed-error, or READY")
    public void requireFirstCycleFailedSafely() {
        harness.requireFirstCycleFailedSafely();
    }

    @Then("the batch is non-atomic: A remains durably READY with its WAL COMPLETED and READY at revision 2, while B and C remain unchanged at RECOVERY_REQUIRED with INTENT and RECOVERY_REQUIRED at revision 1")
    public void requireNonAtomicFirstCycleState() throws Exception {
        harness.requireNonAtomicFirstCycleState();
    }

    @Then("cycle 1 emits no READY result for B, never generates or subscribes a lookup for C, performs no rollback or compensation for A, and starts no immediate retry")
    public void requireFirstCycleStop() throws Exception {
        harness.requireFirstCycleStop();
    }

    @When("cycle 1's actual batch-source onError has closed the whole-batch quiescence fence and the complete PT3S ordinary fixed delay has elapsed")
    public void awaitSecondCycle() throws Exception {
        harness.awaitSecondCycle();
    }

    @Then("cycle 2 starts no earlier than that actual terminal boundary plus the full delay, with no intervening or overlapping cycle")
    public void requireDelayedSecondCycle() {
        harness.requireDelayedSecondCycle();
    }

    @Then("cycle 2 observes this exact fresh serial order")
    public void requireSecondCycleOrder(DataTable observations) throws Exception {
        harness.requireSecondCycleOrder(observations);
    }

    @When("cycle 2's actual batch-source onComplete has closed the whole-batch quiescence fence and another complete PT3S ordinary fixed delay has elapsed")
    public void awaitThirdCycle() throws Exception {
        harness.awaitThirdCycle();
    }

    @Then("cycle 3 starts no earlier than that actual terminal boundary plus the full delay and subscribes exactly one fresh SQLite-backed lookup Mono")
    public void requireDelayedThirdCycle() {
        harness.requireDelayedThirdCycle();
    }

    @Then("that lookup is empty and signals onComplete without onNext, so cycle 3 stops early with zero completion attempt, zero result, zero mutation, no second empty lookup, and outcome EMPTY")
    public void requireEmptyThirdCycle() throws Exception {
        harness.requireEmptyThirdCycle();
    }

    @When("the production application context closes while the recurring lifecycle is waiting after cycle 3's actual terminal boundary")
    public void closeContextWhileWaiting() throws Exception {
        harness.closeContextWhileWaiting();
    }

    @Then("the pending cycle 4 is cancelled, the sole outer subscription and bounded timing resources are disposed, and a bounded observation beyond PT3S sees no cycle 4 or later cycle")
    public void requireNoFourthCycle() throws Exception {
        harness.requireNoFourthCycle();
    }

    @Then("bounded acceptance evidence records exactly these cycle observations")
    public void requireCycleEvidence(DataTable observations) {
        harness.requireCycleEvidence(observations);
    }

    @Then("bounded acceptance evidence records exactly these global totals")
    public void requireGlobalTotals(DataTable totals) {
        harness.requireGlobalTotals(totals);
    }

    @Then("after cycle 3 the real SQLite and hosted-Git authorities contain exactly these totals and no duplicate identity")
    public void requireFinalAuthorities(DataTable authorities) throws Exception {
        harness.requireFinalAuthorities(authorities);
    }

    @Then("reconciliation performs exactly zero new RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, grant write, WAL insert, Git provisioning or mutation, legacy write, governance query or write, domain event, outbox, durable queue, compensating effect, or fourth-candidate effect")
    public void requireNoExcludedEffects() throws Exception {
        harness.requireNoExcludedEffects();
    }

    @Then("the whole-batch deadline and actual-quiescence fence remain failure containment only; no deadline fires here, and timing, ordinals, counters, logs, receipts, and scheduler memory never become discovery or recovery authority")
    public void requireEvidenceNotAuthority() throws Exception {
        harness.requireEvidenceNotAuthority();
    }

    @Then("operational output emits only the stable outcome classes FAILED_SAFELY, COMPLETED, and EMPTY and exposes no candidate count, batch maximum, key, ID, principal, parent, name, route, grant provenance, path, JDBC or SQL detail, credential, exception text or stack, source detail, or scheduler internal")
    public void requireSanitizedLogs() {
        harness.requireSanitizedLogs();
    }

    @Then("the `@not-implemented` status cannot advance until current pinned test compilation and the relevant REQ-REPO-005\\/008\\/009\\/010 plus REQ-SQLITE-011\\/012 runners pass, a fully bound meaningful REQ-REPO-011 batch RED is preserved before production edits, focused and combined recovery, affected-reactor, full-reactor, and aggregate coverage evidence is current, inventory and ARC42\\/C4 are synchronized, and independent pre-promotion and final same-revision reviews pass")
    public void requireStatusGate() throws Exception {
        harness.requireStatusGate();
    }

    @Then("REQ-REPO-011 is promoted only after the pinned fully bound RED, focused and combined recovery, affected and full reactor, aggregate coverage, and independent pre-promotion evidence pass, while completion remains withheld until inventory and ARC42\\/C4 are synchronized and a final same-revision review passes")
    public void requirePromotedStatusGate() throws Exception {
        harness.requireStatusGate();
    }

    @Then("this source authoring, parser and inventory validation, and Cucumber dry-run are requirement evidence only, cannot count as the meaningful production RED, and cannot upgrade status")
    public void requireMeaningfulRuntimeEvidence() {
        harness.requireMeaningfulRuntimeEvidence();
    }

    @Then("batch atomicity or rollback, skip-on-error, dead letter, fairness or starvation prevention, throughput or latency targets, production-load suitability of 32, more than three pending candidates, detailed timeout, cancellation, non-cooperation, saturation, repeated-failure, authorization, mismatch, corruption, or storage matrices are not exercised or inferred")
    public void requireFocusedExclusions() {
        harness.requireFocusedExclusions();
    }

    @Then("abrupt crash or kill, power loss, corrupt shutdown, filesystem or backup recovery, multiple application instances, multi-node scheduling, leader election, leases, distributed locks, packaged application, container or orchestrator, supported deployment, public REST or HAL, browser, live socket, security changes, legacy cutover, ADR-0017 completion, release, or recovery SLO behavior are not exercised or inferred")
    public void requireBroadExclusions() {
        harness.requireBroadExclusions();
    }
}
