package works.magrathea.git.reqrepo010.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-010 serial fixed-delay reconciliation. */
public final class ScheduledVanillaRepositoryReconciliationSteps {

    private final ScheduledVanillaRepositoryReconciliationHarness harness =
            new ScheduledVanillaRepositoryReconciliationHarness();

    @After("@REQ-REPO-010")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root")
    public void openProductionContext() throws Exception {
        harness.openProductionContext();
    }

    @Given("that catalog retains exactly this contract-version-1 pending VANILLA creation")
    public void requireExactPendingCreation(DataTable retainedFacts) throws Exception {
        harness.requireExactPendingCreation(retainedFacts);
    }

    @Given("the same catalog contains exactly this matching current state")
    public void requireExactMatchingCurrentState(DataTable currentState) throws Exception {
        harness.requireExactMatchingCurrentState(currentState);
    }

    @Given("current Identity and Access state authorizes retained principal {string} for {string} against retained stable parent GroupId {string}")
    public void requireCurrentAuthorization(
            String principalId, String capability, String parentGroupId) {
        harness.requireCurrentAuthorization(principalId, capability, parentGroupId);
    }

    @Given("UUID-addressed hosted storage contains exactly one real compatible JGit repository for RepositoryId {string} at derived directory {string} under that private root, satisfying the established REQ-REPO-005 storage contract")
    public void requireCompatibleHostedRepository(
            String repositoryId, String directoryName) throws Exception {
        harness.requireCompatibleHostedRepository(repositoryId, directoryName);
    }

    @Given("production scheduling is configured through its normal path with one positive finite fixed delay and bounded context-owned timing resources")
    public void requireProductionSchedulingConfiguration() {
        harness.requireProductionSchedulingConfiguration();
    }

    @Given("that same normal production configuration supplies one positive finite maximum cycle duration")
    public void requireProductionMaximumCycleDuration() {
        harness.requireProductionMaximumCycleDuration();
    }

    @Given("a one-shot acceptance-only completion decorator observes and delegates the real collaborators, is armed to fail only after the exact intent load, both current stable-parent authorizations, and real compatible JGit verification but before real SQLite completion, and delegates unchanged thereafter")
    public void requireOneShotCompletionDecorator() {
        harness.requireOneShotCompletionDecorator();
    }

    @Given("an acceptance-only cycle-source observer\\/decorator delegates the real cold source unchanged, never supplies or advances production timing, is armed only to hold cycle {int}'s later empty discovery source beyond that maximum duration, and distinguishes cancellation notification from actual source quiescence")
    public void requireCycleSourceObserver(int heldCycle) {
        harness.requireCycleSourceObserver(heldCycle);
    }

    @When("that context publishes exactly one production ApplicationReadyEvent")
    public void publishProductionReadyEvent() throws Exception {
        harness.publishProductionReadyEvent();
    }

    @Then("Bootstrap starts exactly one outer recurring reconciliation subscription for that context")
    public void requireOneOuterRecurringSubscription() throws Exception {
        harness.requireOneOuterRecurringSubscription();
    }

    @Then("Bootstrap is the sole production subscription boundary, while application reconciliation code neither subscribes nor blocks")
    public void requireBootstrapSubscriptionBoundary() throws Exception {
        harness.requireBootstrapSubscriptionBoundary();
    }

    @Then("without manual reconciler or completion invocation cycle 1 begins immediately by lazily using the existing cold single-candidate reconciliation Mono with 0..1 cardinality")
    public void requireImmediateColdFirstCycle() {
        harness.requireImmediateColdFirstCycle();
    }

    @Then("the production SQLite discovery uses the existing reconciliation index, deterministic ordering, and LIMIT 1 to emit only canonical idempotency key {string}")
    public void requireIndexedSingleKeyDiscovery(String idempotencyKey) throws Exception {
        harness.requireIndexedSingleKeyDiscovery(idempotencyKey);
    }

    @Then("the unchanged completion path reloads that exact intent, reauthorizes the retained principal against the current stable parent before Git, passes only RepositoryId {string} for real compatible JGit verification, and reauthorizes again immediately before SQLite completion")
    public void requireUnchangedFirstCompletionPath(String repositoryId) {
        harness.requireUnchangedFirstCompletionPath(repositoryId);
    }

    @Then("the one-shot decorator raises its controlled failure before the real SQLite completion is invoked")
    public void requireControlledFirstFailure() {
        harness.requireControlledFirstFailure();
    }

    @Then("cycle 1 terminates with no completion result, no READY result, and no false successful outcome")
    public void requireFirstCycleFailedSafely() {
        harness.requireFirstCycleFailedSafely();
    }

    @Then("the real catalog still contains exactly the same aggregate, reservation, direct grant pair, and INTENT WAL row at RECOVERY_REQUIRED revision 1 with every immutable fact and count unchanged")
    public void requireRecoveryStateUnchanged() throws Exception {
        harness.requireRecoveryStateUnchanged();
    }

    @When("the complete configured fixed delay has elapsed from the terminal signal of cycle 1")
    public void awaitSecondCycleAfterFixedDelay() throws Exception {
        harness.awaitSecondCycleAfterFixedDelay();
    }

    @Then("cycle 2 starts no earlier than that terminal signal plus the configured delay, with no intervening or overlapping cycle")
    public void requireDelayedNonOverlappingSecondCycle() {
        harness.requireDelayedNonOverlappingSecondCycle();
    }

    @Then("its fresh cold 0..1 reconciliation independently rediscovers only the same canonical key through the existing indexed deterministic LIMIT 1 query and delegates it exactly once")
    public void requireSecondCycleRediscovery() throws Exception {
        harness.requireSecondCycleRediscovery();
    }

    @Then("the unchanged completion path repeats both current stable-parent authorizations and verifies the same compatible real JGit repository using only the same RepositoryId, without provisioning or Git mutation")
    public void requireSecondCompletionPathAndUnchangedGit() throws Exception {
        harness.requireSecondCompletionPathAndUnchangedGit();
    }

    @Then("one short SQLite writer transaction advances only the same aggregate to READY and the same WAL row to COMPLETED with result READY at revision 2")
    public void requireAtomicReadyCompletion() throws Exception {
        harness.requireAtomicReadyCompletion();
    }

    @Then("only after that commit cycle 2 emits exactly one READY result for the same RepositoryId, parent GroupId, RepositoryName, RepositoryKind, and canonical route")
    public void requireOnePostCommitReadyResult() {
        harness.requireOnePostCommitReadyResult();
    }

    @When("another complete configured fixed delay has elapsed from the terminal signal of cycle {int}")
    public void awaitNextCycleAfterFixedDelay(int previousCycle) throws Exception {
        harness.awaitNextCycleAfterFixedDelay(previousCycle);
    }

    @Then("cycle 3 starts no earlier than that terminal signal plus the configured delay and never overlaps cycle 2")
    public void requireDelayedNonOverlappingThirdCycle() {
        harness.requireDelayedNonOverlappingThirdCycle();
    }

    @Then("the same indexed deterministic LIMIT 1 discovery is empty, so cycle 3 completes with zero candidate, zero completion delegation, zero result, and zero mutation")
    public void requireEmptyThirdCycle() throws Exception {
        harness.requireEmptyThirdCycle();
    }

    @Then("cycle {int} starts no earlier than that terminal signal plus the configured delay, is the only cycle in flight, and lazily subscribes to a fresh real cold reconciliation source")
    public void requireDelayedHeldCycleStart(int cycle) {
        harness.requireDelayedHeldCycleStart(cycle);
    }

    @Then("the same indexed deterministic LIMIT {int} discovery is empty, while the acceptance-only observer keeps cycle {int}'s real cold source held and in flight before its terminal signal beyond the configured maximum cycle duration without replacing production timing or collaborators")
    public void requireHeldEmptyDiscovery(int limit, int cycle) throws Exception {
        harness.requireHeldEmptyDiscovery(limit, cycle);
    }

    @When("cycle {int} reaches the configured production maximum cycle duration while that real cold source remains held")
    public void awaitCycleDeadline(int cycle) throws Exception {
        harness.awaitCycleDeadline(cycle);
    }

    @Then("exactly one sanitized operational outcome reports code {string} and class {string} for cycle {int}, with no completion result, READY result, or false successful outcome")
    public void requireDeadlineOutcome(String code, String outcomeClass, int cycle) {
        harness.requireDeadlineOutcome(code, outcomeClass, cycle);
    }

    @Then("cancellation notification is evidence only, is not treated as source quiescence, does not end cycle {int}'s in-flight exclusion, and does not start the fixed-delay clock")
    public void requireCancellationIsNotQuiescence(int cycle) {
        harness.requireCancellationIsNotQuiescence(cycle);
    }

    @When("bounded acceptance observation continues for longer than one complete configured fixed delay while cycle {int}'s source remains held and in flight")
    public void observeHeldCycleBeyondDelay(int cycle) throws Exception {
        harness.observeHeldCycleBeyondDelay(cycle);
    }

    @Then("cycle {int} does not start, no cycle overlaps cycle {int}, and no second deadline outcome is emitted")
    public void requireNoSuccessorWhileHeld(int successorCycle, int heldCycle) {
        harness.requireNoSuccessorWhileHeld(successorCycle, heldCycle);
    }

    @When("the acceptance-only observer releases cycle {int}'s real cold source")
    public void releaseHeldCycle(int cycle) {
        harness.releaseHeldCycle(cycle);
    }

    @Then("that real cold source actually quiesces independently of its earlier cancellation notification, with zero candidate, completion delegation, result, READY outcome, or durable mutation, and only that quiescence boundary ends cycle {int} for recurrence timing")
    public void requireActualSourceQuiescence(int cycle) throws Exception {
        harness.requireActualSourceQuiescence(cycle);
    }

    @When("one complete configured fixed delay has elapsed from cycle {int}'s actual source-quiescence boundary")
    public void awaitCycleAfterActualQuiescence(int cycle) throws Exception {
        harness.awaitCycleAfterActualQuiescence(cycle);
    }

    @Then("cycle {int} starts no earlier than that boundary plus the configured delay, is the only cycle in flight, and lazily subscribes to a fresh cold 0..1 reconciliation")
    public void requirePostQuiescenceCycleStart(int cycle) {
        harness.requirePostQuiescenceCycleStart(cycle);
    }

    @Then("the same indexed deterministic LIMIT {int} discovery is empty, so cycle {int} completes with zero candidate, zero completion delegation, zero result, zero mutation, and zero deadline outcome")
    public void requireLaterEmptyCycle(int limit, int cycle) throws Exception {
        harness.requireLaterEmptyCycle(limit, cycle);
    }

    @Then("bounded sanitized acceptance evidence records exactly these per-cycle observations")
    public void requireExactPerCycleEvidence(DataTable observations) {
        harness.requireExactPerCycleEvidence(observations);
    }

    @Then("after cycle {int} the real authorities and observed recovery effects have exactly these totals")
    public void requireExactFinalTotals(int finalCycle, DataTable totals) throws Exception {
        harness.requireExactFinalTotals(finalCycle, totals);
    }

    @Then("scheduled reconciliation performs exactly zero RepositoryId allocation, online creation-begin operation, reservation insert, grant write, WAL insert, Git provisioning or mutation, governance query or write, legacy write, domain event, outbox, durable queue, or compensating effect")
    public void requireNoRepeatedOrExcludedEffects() throws Exception {
        harness.requireNoRepeatedOrExcludedEffects();
    }

    @Then("every cycle observes at most one candidate and at most one result and uses no fixed-rate tick, overlap, recursion, immediate retry, retry-backoff, busy loop, candidate collection, or bounded or unbounded batch Flux")
    public void requireSerialSingleCandidateCycles() throws Exception {
        harness.requireSerialSingleCandidateCycles();
    }

    @Then("deadline expiration neither starts a successor nor becomes retry or retry-backoff; recurrence resumes only after actual source quiescence and the ordinary complete fixed delay")
    public void requireDeadlineRecurrenceBoundary() {
        harness.requireDeadlineRecurrenceBoundary();
    }

    @Then("the bounded timing resources execute no SQLite, JGit, or filesystem blocking work, and timing, counters, logs, and evidence records are never persisted or consumed as recovery authority")
    public void requireTimingResourceIsolation() throws Exception {
        harness.requireTimingResourceIsolation();
    }

    @Then("operational logs identify only the stable reconciliation capability and cycle outcome class, emit the cycle {int} DEADLINE_EXCEEDED timed-out-draining outcome exactly once, and expose no idempotency key, principal, parent, repository identity, name, route, grant provenance, raw path, JDBC URL, SQL, credential, bearer, key material, exception stack, source internals, or scheduler internals")
    public void requireSafeOperationalLogs(int deadlineCycle) {
        harness.requireSafeOperationalLogs(deadlineCycle);
    }

    @When("the production application context closes while the recurring lifecycle is waiting after cycle {int}")
    public void closeContextWhileWaiting(int completedCycle) throws Exception {
        harness.closeContextWhileWaiting(completedCycle);
    }

    @Then("the pending future cycle {int} is cancelled and the outer subscription and bounded timing resources are disposed")
    public void requirePendingCycleAndResourcesDisposed(int pendingCycle) {
        harness.requirePendingCycleAndResourcesDisposed(pendingCycle);
    }

    @Then("a bounded observation lasting longer than the configured delay sees no cycle {int} or later cycle, and cleanup-induced termination cannot count as successful scheduled evidence")
    public void requireNoCycleAfterClose(int firstForbiddenCycle) throws Exception {
        harness.requireNoCycleAfterClose(firstForbiddenCycle);
    }

    @Then("context shutdown leaves no scheduler thread, SQLite or JGit handle, lock, or descendant process")
    public void requireNoLeakedRuntimeResource() throws Exception {
        harness.requireNoLeakedRuntimeResource();
    }

    @Then("the `@not-implemented` status cannot advance until current pinned test compilation and the focused REQ-REPO-005\\/008\\/009 plus REQ-SQLITE-011\\/012 baseline pass, the fully bound meaningful scheduled-retry RED remains preserved, a separate fully bound meaningful deadline\\/draining no-overlap RED is demonstrated before deadline production correction, focused and reactor semantic and coverage evidence is current, Gherkin and ARC42\\/C4 are synchronized, and independent pre-promotion and final same-revision reviews pass")
    public void requireStatusPreconditionRemainsHonest() throws Exception {
        harness.requireStatusPreconditionRemainsHonest();
    }

    @Then("this source refinement, parser and inventory validation, and Cucumber dry-run are requirement evidence only and cannot count as that deadline RED or upgrade status")
    public void requireRefinementEvidenceIsNotDeadlineEvidence() {
        harness.requireRefinementEvidenceIsNotDeadlineEvidence();
    }

    @Then("the finite deadline is failure containment only, not retry, retry-backoff, hard termination, or a recovery SLO, and does not prove physical termination of non-cooperative JDBC, JGit, filesystem, or driver work")
    public void requireFiniteDeadlineScope() throws Exception {
        harness.requireFiniteDeadlineScope();
    }

    @Then("batching or multi-intent processing, physical termination of non-cooperative work, active-close races, detailed timeout, driver, scheduler-saturation, or repeated-timeout matrices, detailed authorization, mismatch, corruption, storage, or repeated-failure negatives, abrupt crash or kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged application, container or orchestrator, supported deployment, security changes, legacy cutover, and release behavior are not exercised or inferred")
    public void requireExcludedScopeNotInferred() {
        harness.requireExcludedScopeNotInferred();
    }
}
