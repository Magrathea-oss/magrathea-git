package works.magrathea.git.reqrepo016.acceptance;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/** Cucumber bindings for REQ-REPO-016 intent WAL canonical-route mismatch containment and recovery. */
public final class IntentCanonicalRouteMismatchReconciliationSteps {

    private final IntentCanonicalRouteMismatchReconciliationHarness harness =
            new IntentCanonicalRouteMismatchReconciliationHarness();

    @After("@REQ-REPO-016")
    public void closeResources() throws Exception {
        harness.close();
    }

    @Given("one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root with foreign-key and schema enforcement enabled")
    public void openProductionContext() throws Exception {
        harness.openProductionContext();
    }

    @Given("that catalog contains stable parent GroupId {string} at canonical route {string}")
    public void requireStableParent(String groupId, String route) throws Exception {
        harness.requireStableParent(groupId, route);
    }

    @Given("current Identity and Access state contains exactly this stable-parent creation authority")
    public void requireExactCurrentAuthority(DataTable authority) throws Exception {
        harness.requireExactCurrentAuthority(authority);
    }

    @When("acceptance invokes the production online VANILLA begin operation with exactly these canonical command and allocation facts")
    public void invokeProductionBegin(DataTable facts) throws Exception {
        harness.invokeProductionBegin(facts);
    }

    @Then("that production begin operation commits exactly one contract-version-1 pending creation with canonical route snapshot {string} and the established exact request fingerprint for those facts")
    public void requireBeginCommit(String canonicalRoute) throws Exception {
        harness.requireBeginCommit(canonicalRoute);
    }

    @Then("the real catalog contains exactly this matching recovery plan and no other creation state")
    public void requireMatchingRecoveryPlan(DataTable plan) throws Exception {
        harness.requireMatchingRecoveryPlan(plan);
    }

    @Then("the committed begin state contains no replacement identity or key, legacy or governance row, block marker, retry counter, event, audit record, outbox, queue item, or unrelated mutation")
    public void requireNoExcludedBeginState() throws Exception {
        harness.requireNoExcludedBeginState();
    }

    @When("acceptance prepares exactly one real compatible JGit repository only for retained RepositoryId {string} at UUID-derived directory {string} under that private root")
    public void prepareCompatibleJgit(String repositoryId, String directory) throws Exception {
        harness.prepareCompatibleJgit(repositoryId, directory);
    }

    @Then("that directory is the URL-safe Base64 without padding of the canonical RepositoryId text plus {string} and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD {string} and empty tenant refs and objects, and the private root contains no other hosted entry")
    public void requireHostedShape(String suffix, String head) throws Exception {
        harness.requireHostedShape(suffix, head);
    }

    @Then("acceptance captures quiescent pre-corruption snapshot B0 of every catalog row and value plus complete hosted-tree relative paths, types, lengths, and SHA-256 values")
    public void captureB0() throws Exception {
        harness.captureB0();
    }

    @When("acceptance canonically parses retained RepositoryId {string}, retained repository name {string}, and current parent route {string}, derives the authoritative route {string}, and performs one guarded acceptance-only update of only canonical_route on the exact stable parent group catalog row from the current authoritative parent route to schema-valid {string} while foreign-key and schema enforcement remain enabled")
    public void corruptParentRoute(
            String repositoryId, String repositoryName, String parentRoute,
            String derivedRoute, String corruptRoute) throws Exception {
        harness.corruptParentRoute(repositoryId, repositoryName, parentRoute, derivedRoute, corruptRoute);
    }

    @Then("exactly one parent group catalog row changes, that row's canonical_route is now schema-valid {string}, the creation WAL row and the retained INTENT, RECOVERY_REQUIRED result, revision 1, and SQL NULL blocked reason remain unchanged, SQLite integrity checking succeeds, and foreign-key checking reports no violation")
    public void requireCorruptParentRoute(String corruptRoute) throws Exception {
        harness.requireCorruptParentRoute(corruptRoute);
    }

    @Then("no repository, reservation, or grant row changes, no other group or catalog row or value changes, and schema-valid {string} is deliberately the admitted parent-route drift rather than a WAL canonical_route, repository-name, storage-address, or route-derivation change")
    public void requireCorruptionIntegrity(String corruptRoute) throws Exception {
        harness.requireCorruptionIntegrity(corruptRoute);
    }

    @Then("quiescent corrupt snapshot C0 differs logically from B0 only by that parent group canonical_route substitution, without claiming SQLite file-byte equality across the deliberate commit, while its complete hosted tree is identical to B0")
    public void requireC0OnlyParentRouteDelta() throws Exception {
        harness.requireC0OnlyParentRouteDelta();
    }

    @Then("this is one admitted parent-route drift rather than a WAL field, repository-name, storage-address, or route-derivation change, and the aggregate, creation WAL, reservation, direct Repository grants, hierarchy, current stable-parent authorization, hosted repository, and every unrelated fact remain exact")
    public void requireOnlyAdmittedMismatch() throws Exception {
        harness.requireOnlyAdmittedMismatch();
    }

    @Then("production reconciliation uses the exact unchanged REQ-REPO-010 default\\/configured-one single-candidate path, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources")
    public void requireProductionReconciliationConfiguration() throws Exception {
        harness.requireProductionReconciliationConfiguration();
    }

    @Then("acceptance-only observers delegate the real SQLite discovery, intent, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged, publish complete detail before every count or latch release, and separately record the guarded fixture writes")
    public void requireDelegatingObservers() {
        harness.requireDelegatingObservers();
    }

    @When("that context publishes exactly one production ApplicationReadyEvent")
    public void publishProductionReadyEvent() throws Exception {
        harness.publishProductionReadyEvent();
    }

    @Then("Bootstrap installs exactly one outer recurring reconciliation subscription, and cycle 1 starts immediately through a fresh subscription to the existing cold Mono with 0..1 candidate and 0..1 result cardinality")
    public void requireOneOuterAndImmediateCycleOne() throws Exception {
        harness.requireOneOuterAndImmediateCycleOne();
    }

    @Then("cycle 1's fresh indexed deterministic LIMIT 1 SQLite lookup emits only canonical key {string}")
    public void requireCycleOneDiscovery(String key) throws Exception {
        harness.requireCycleOneDiscovery(key);
    }

    @Then("the online completion path freshly loads the exact retained revision-1 INTENT once rather than using fixture, observer, or scheduler memory")
    public void requireCycleOneIntent() throws Exception {
        harness.requireCycleOneIntent();
    }

    @Then("its first current point authorization queries only principal {string}, stable parent GroupId {string}, and REPOSITORY_CREATE and returns ALLOW")
    public void requireCycleOneFirstAuthorization(String principal, String group)
            throws Exception {
        harness.requireCycleOneFirstAuthorization(principal, group);
    }

    @Then("the real JGit adapter receives only retained RepositoryId {string}, performs one bounded compatible read-only verification, closes its resources, and changes no Git object, ref, file, content, size, or metadata")
    public void requireCycleOneJgit(String repositoryId) throws Exception {
        harness.requireCycleOneJgit(repositoryId);
    }

    @Then("immediately before completion a distinct fresh current point authorization queries that same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple and also returns ALLOW")
    public void requireCycleOneSecondAuthorization() throws Exception {
        harness.requireCycleOneSecondAuthorization();
    }

    @Then("cycle 1 subscribes exactly once to the real SQLite completion publisher")
    public void requireCycleOneCompletionSubscription() throws Exception {
        harness.requireCycleOneCompletionSubscription();
    }

    @Then("inside its short writer transaction unchanged production, before any DML, reloads and exactly matches the supplied and retained INTENT, the retained RECOVERY_REQUIRED Repository aggregate, and the exact stable reservation")
    public void requireCompletionReloadsExactIntentAggregateAndReservation()
            throws Exception {
        harness.requireCompletionReloadsExactIntentAggregateAndReservation();
    }

    @Then("the transaction re-derives the canonical route from the current authoritative parent group route {string} plus repository name {string} and compares it with the persisted WAL canonical_route {string} and observes the schema-valid mismatch")
    public void requireCompletionObservedCorruptRoute(String driftedParentRoute, String repositoryName, String walRoute)
            throws Exception {
        harness.requireCompletionObservedCorruptRoute(driftedParentRoute, repositoryName, walRoute);
    }

    @Then("that exact mismatch terminates with typed OnlineVanillaRepositoryCompletionIntegrityException reason COMPLETION_EVIDENCE_MISMATCH, while acceptance independently proves the one parent-route drift and never treats that generic reason as field provenance")
    public void requireTypedMismatchFailure() throws Exception {
        harness.requireTypedMismatchFailure();
    }

    @Then("the first completion transaction rolls back before aggregate or creation-WAL completion, commits no durable change, and emits zero completion or READY result")
    public void requireRollbackNoResult() throws Exception {
        harness.requireRollbackNoResult();
    }

    @Then("quiescent post-failure snapshot F1 retains exactly this corrupt recovery plan")
    public void requireF1RetainedPlan(DataTable retained) throws Exception {
        harness.requireF1RetainedPlan(retained);
    }

    @Then("F1 is logically identical to C0, its SQLite main-file bytes equal C0 after quiescence, and its complete hosted-tree relative paths, types, lengths, and SHA-256 values equal B0 and C0")
    public void requireF1EqualsC0AndHosted() throws Exception {
        harness.requireF1EqualsC0AndHosted();
    }

    @Then("cycle 1 creates no replacement identity or key, compensating delete, automatic route repair, block marker, retry counter, denial or audit record, event, outbox, queue item, legacy or governance row, Git mutation, or other production effect")
    public void requireNoCycleOneSideEffects() throws Exception {
        harness.requireNoCycleOneSideEffects();
    }

    @Then("only after cycle 1's real cold source terminates with onError and reaches actual quiescence does the lifecycle emit exactly one sanitized FAILED_SAFELY outcome")
    public void requireFailedSafeTerminal() {
        harness.requireFailedSafeTerminal();
    }

    @Then("all lifecycle operational output and logs, including FAILED_SAFELY and the later READY and EMPTY outcomes, disclose no idempotency key, principal, parent GroupId, RepositoryId, repository name, route, WAL canonical_route, raw path, SQL or JDBC detail, Git detail, credential, exception, reason, stack trace, source detail, or scheduler internal")
    public void requireSanitizedOutcomes() {
        harness.requireSanitizedOutcomes();
    }

    @Then("that actual terminal and quiescence boundary starts the complete ordinary positive PT3S fixed delay, with no immediate retry, mismatch-specific delay, overlap, second subscription, retry or backoff, or persisted failure classification")
    public void requireFullDelayStartsAfterTerminal() throws Exception {
        harness.requireFullDelayStartsAfterTerminal();
    }

    @When("after cycle 1 has actually quiesced and before that full ordinary delay expires acceptance independently proves the authoritative derived route {string}, and performs one guarded acceptance-only update of only canonical_route on the exact stable parent group catalog row from schema-valid {string} back to {string} while foreign-key and schema enforcement remain enabled")
    public void repairParentRoute(String derivedRoute, String corruptRoute, String restoredRoute)
            throws Exception {
        harness.repairParentRoute(derivedRoute, corruptRoute, restoredRoute);
    }

    @Then("exactly one parent group catalog row changes, the parent group canonical_route is restored to {string}, enforcement remains enabled, integrity checks pass, and quiescent repaired snapshot R1 differs logically from F1 only by restoration of that parent route while every hosted-tree byte remains identical")
    public void requireRepairOnlyDeltaAndIntegrity(String restoredRoute) throws Exception {
        harness.requireRepairOnlyDeltaAndIntegrity(restoredRoute);
    }

    @Then("production reconciliation performs zero parent-route writes and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance")
    public void requireProductionNoRepairAuthority() throws Exception {
        harness.requireProductionNoRepairAuthority();
    }

    @When("the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary")
    public void awaitCycleTwo() throws Exception {
        harness.awaitCycleTwo();
    }

    @Then("cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold single-candidate Mono")
    public void requireDelayedCycleTwo() {
        harness.requireDelayedCycleTwo();
    }

    @Then("one fresh indexed LIMIT 1 lookup rediscovers only the original key and completion freshly reloads the same retained revision-1 INTENT")
    public void requireCycleTwoRediscoveryAndIntent() {
        harness.requireCycleTwoRediscoveryAndIntent();
    }

    @Then("cycle 2 performs two distinct fresh current point queries for the same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple, and both return ALLOW")
    public void requireCycleTwoAuthorization() {
        harness.requireCycleTwoAuthorization();
    }

    @Then("the real JGit adapter performs its second compatible read-only verification using only original RepositoryId {string} and changes no hosted path, ref, object, content, size, or metadata")
    public void requireCycleTwoJgit(String repositoryId) throws Exception {
        harness.requireCycleTwoJgit(repositoryId);
    }

    @Then("cycle 2 subscribes exactly once to the same real SQLite completion publisher, whose short transaction reloads the same exact intent, aggregate, and reservation and now matches the canonical route {string} derivable from the restored authoritative parent group route {string} plus the repository name {string}")
    public void requireCycleTwoCompletionAndMatch(String canonicalRoute, String restoredParentRoute, String repositoryName)
            throws Exception {
        harness.requireCycleTwoCompletionAndMatch(canonicalRoute, restoredParentRoute, repositoryName);
    }

    @Then("that transaction atomically commits only these same-identity transitions")
    public void requireCycleTwoTransitions(DataTable transitions) throws Exception {
        harness.requireCycleTwoTransitions(transitions);
    }

    @Then("no completion result is emitted before commit, and only after commit exactly one READY result names original RepositoryId {string} while the lifecycle emits one sanitized READY outcome")
    public void requirePostCommitReady(String repositoryId) {
        harness.requirePostCommitReady(repositoryId);
    }

    @Then("quiescent snapshot C2 differs logically from R1 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the exact restored parent route, reservation, grants, unrelated catalog values, and complete hosted tree remain unchanged")
    public void requireC2CompletionDelta() throws Exception {
        harness.requireC2CompletionDelta();
    }

    @When("another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary")
    public void awaitCycleThree() throws Exception {
        harness.awaitCycleThree();
    }

    @Then("cycle 3 freshly subscribes, performs one indexed LIMIT 1 lookup, observes empty, and emits one sanitized EMPTY outcome with zero candidate, intent load, authorization, JGit verification, completion subscription, result, or mutation")
    public void requireCycleThreeEmpty() {
        harness.requireCycleThreeEmpty();
    }

    @Then("quiescent snapshot E3 is logically and SQLite-main-file byte-identical to C2 and its complete hosted tree remains identical to B0")
    public void requireE3EqualsC2() throws Exception {
        harness.requireE3EqualsC2();
    }

    @When("the production application context closes during the following ordinary delay")
    public void closeContextDuringDelay() throws Exception {
        harness.closeContextDuringDelay();
    }

    @Then("pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle")
    public void requireCycleFourPrevented() throws Exception {
        harness.requireCycleFourPrevented();
    }

    @Then("bounded acceptance evidence records exactly these totals and order, with scheduled production counters starting after fixture setup and complete observer details published before release")
    public void requireExactTotals(DataTable totals) {
        harness.requireExactTotals(totals);
    }

    @Then("after cycle 3 the original aggregate is READY, the original WAL is COMPLETED with READY at revision 2 with canonical_route {string}, the exact reservation and creator direct grant pair remain restored, current stable-parent authority remains exact, the parent group canonical route is restored to {string}, and the hosted tree equals B0")
    public void requireFinalState(String walRoute, String restoredParentRoute) throws Exception {
        harness.requireFinalState(walRoute, restoredParentRoute);
    }

    @Then("apart from the admitted acceptance-only corruption and inverse repair and the intended atomic completion, reconciliation performs zero RepositoryId allocation, begin operation, aggregate, reservation, grant, or creation-WAL insert, Git provisioning or mutation, legacy or governance effect, event, audit write, outbox, queue, compensation, or duplicate completion")
    public void requireNoExcludedEffects() throws Exception {
        harness.requireNoExcludedEffects();
    }

    @Then("every cycle preserves Mono 0..1 cardinality and maximum in-flight one without fixed-rate ticks, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization")
    public void requireReactiveCardinality() throws Exception {
        harness.requireReactiveCardinality();
    }

    @Then("Bootstrap remains the sole production subscription boundary, timing resources perform no SQLite, current-authorization, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers")
    public void requireBlockingIsolation() throws Exception {
        harness.requireBlockingIsolation();
    }

    @Then("the validation-only `@not-implemented` status may advance only through these ordered preconditions")
    public void requireStatusPreconditions(DataTable preconditions) throws Exception {
        harness.requireStatusPreconditions(preconditions);
    }

    @Then("this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-016 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status")
    public void requireAuthoringIsNotSemanticEvidence() throws Exception {
        harness.requireAuthoringIsNotSemanticEvidence();
    }

    @Then("REQ-REPO-005 remains the lower-level exact completion-integrity purpose; this requirement reuses it without duplicating it and documents only scheduled containment, terminal-relative delay, externally repaired parent-route drift rediscovery, and same-key same-RepositoryId completion")
    public void requireReqRepo005PurposeRemainsDistinct() throws Exception {
        harness.requireReqRepo005PurposeRemainsDistinct();
    }

    @Then("this one admitted parent-route drift excludes interpretation as a WAL canonical_route, repository-name, storage-address, or route-derivation change and excludes every second mismatch; any missing or duplicate row; every parent, name, kind, RepositoryId, intent, aggregate, reservation, direct-grant, creation-WAL, storage-address, repository-shape, ref, object, or completion-CAS mismatch or corruption")
    public void requireSingleMismatchBoundary() throws Exception {
        harness.requireSingleMismatchBoundary();
    }

    @Then("authorization denial or fallback, incompatible, absent, mutating, or failed Git storage, unavailable or failed SQLite storage, corruption-update or repair-CAS zero-row, multi-row, contention, rollback, or failure variants, repeated mismatch, production repair, compensation, new persistent failure state, and replacement recovery authority are not exercised or inferred")
    public void requireFailureVariantsExcluded() throws Exception {
        harness.requireFailureVariantsExcluded();
    }

    @Then("batch mode, multiple candidates, timeout, cancellation, fatal or saturation behavior, retry or backoff, load or capacity, active-close race, abrupt crash, kill, power loss, corrupt shutdown, backup or restore, process, package, container, deployment, multi-node, HA, public REST, HAL, browser, SSH, residual legacy migration, governance behavior, SLO, broader security, ADR-0017 completion, release, and project completion are not exercised or inferred")
    public void requireBroaderScopeExcluded() {
        harness.requireBroaderScopeExcluded();
    }

    @Then("no production change beyond the approved re-derivation guard in SqliteOnlineVanillaRepositoryCompletionTransaction delegating to the domain rule RepositoryRoute.forRepositoryName and the begin-transaction delegation to that same domain rule — no hook, repair routine, authorization change, other Java or Maven change, schema or configuration change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, aggregate event store, or distributed transaction — is authorized by this requirement")
    public void requireNoUnauthorizedProductionHook() throws Exception {
        harness.requireNoUnauthorizedProductionHook();
    }
}
