# Initial requirements baseline — scheduled single-candidate VANILLA reconciliation

- Baseline ID: `BL-REPOSITORY-SCHEDULED-SINGLE-CANDIDATE-RECONCILIATION-v1`
- Candidate requirement: `REQ-REPO-010`
- Parent requirements: `REQ-REPO-008`, `REQ-REPO-009`
- Parent authority: ADR-0017
- Starting revision: `608ec16b2ef70e317248910d66ed5e0f6923c3cc`
- Starting tree: `0c16e1d0743cccceadef72f32e09993dd3435f02`
- Recorded: 2026-08-29
- Status: approved bounded Story BDD scope; scheduled production behavior absent

## Initial user intent and selected increment

After `REQ-REPO-009` received final independent PASS, the remaining recovery gaps were reported as including scheduled/batched reconciliation. The user supplied the bounded verbatim instruction:

> procedi

This baseline selects the smallest coherent next behavior: a production runtime schedule retries the existing cold single-candidate reconciler after an initial cycle fails. Each cycle preserves the existing `Mono` 0..1 cardinality and deterministic `LIMIT 1` discovery. Multi-intent discovery, bounded `Flux` batching, fairness, throughput, and batch policy remain a later requirement rather than being silently combined with scheduling.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because recurring recovery, timing, non-overlap, lifecycle ownership, failure containment, shutdown, real SQLite/JGit collaboration, and evidence hygiene are operational living documentation.

Production scheduling is absent. Before any production edit, a fully bound scenario must produce a meaningful RED by showing that the existing one-shot startup lifecycle stops after the controlled first-cycle failure and never performs the required delayed retry. Missing glue or an unbound step is not production RED. No direct hand-written JUnit behavior test or javaspec dataset is applicable.

## Architecture admission

- **Owning bounded context:** Namespace Catalog.
- **Runtime owner:** Bootstrap owns the sole recurring runtime subscription and its lifecycle. Namespace Catalog application retains the cold one-cycle `VanillaRepositoryStartupReconciler`.
- **Aggregate:** the existing final `Repository`, identified by stable `RepositoryId`; no new domain type or transition is authorized.
- **Persistence:** Repository aggregate, reservation, and grants remain current state; the creation WAL remains a WAL/idempotency/exact-result store; hosted Git remains Git Repository Service authority.
- **Recovery authority:** only durable SQLite and UUID-addressed JGit state. Scheduler memory, timestamps, counters, logs, and receipts are operational evidence, never product recovery state.
- **Reactive cardinality:** every cycle invokes the existing cold `Mono` 0..1 reconciler. Scheduling must not turn candidate discovery into an unbounded or batch `Flux` and must not materialize a candidate collection.
- **Subscription boundary:** application code does not call `subscribe`, `block`, `blockLast`, `Future.get`, or unbounded collection. The Bootstrap runtime lifecycle owns the sole subscription.
- **Scheduling semantics:** fixed delay begins only after the preceding cycle terminates. Cycles never overlap. A cycle failure is contained, safely reported without private detail, and followed by the next delayed cycle.
- **No new architecture decision:** no event sourcing, outbox, queue, recovery table, lease, leader election, distributed lock, compensating delete, replacement identity, or in-memory recovery queue is authorized.

## Acceptance criteria

### SCHED-AC-01 — Start from one exact durable pending creation

A real file-backed SQLite catalog retains exactly one contract-version-1 VANILLA creation with one stable `RepositoryId`, immutable parent/name/kind, aggregate `RECOVERY_REQUIRED`, creation WAL `INTENT` revision 1, stable sibling reservation, exact creator READ/PUSH grants, null block reason, and one compatible UUID-addressed real JGit hosted repository. The production reconciliation index and deterministic query remain authoritative.

### SCHED-AC-02 — Trigger the first cycle only from the production ready lifecycle

One production `ApplicationReadyEvent` starts exactly one Bootstrap-owned recurring reconciliation subscription. The first cycle begins without a manual reconciler or completion invocation and delegates to the existing cold single-candidate reconciler.

### SCHED-AC-03 — Fail the first cycle after real trusted verification

A one-shot acceptance-only decorator raises one controlled failure after the existing completion path reloads the exact intent, performs current stable-parent authorization, verifies the real compatible hosted repository using only `RepositoryId`, and reauthorizes immediately before SQLite completion, but before the real completion port commits. No READY result is emitted. Aggregate and WAL remain `RECOVERY_REQUIRED` and `INTENT` revision 1 with unchanged immutable facts and totals.

### SCHED-AC-04 — Retry after an actual fixed delay without overlap

The failure terminates only that cycle. The production schedule remains live and starts the next cycle no earlier than the configured positive fixed delay after the first terminal signal. At most one cycle is in flight; no fixed-rate overlap, concurrent completion, recursive call, busy loop, or immediate retry occurs.

The acceptance environment may supply a short positive test delay, but it must exercise the same production scheduling mechanism and configuration path. Wall-clock values are test evidence only and are never persisted as recovery authority.

### SCHED-AC-05 — Complete through the unchanged one-candidate path

The delayed cycle re-discovers only the same canonical key through the existing indexed deterministic `LIMIT 1` query and delegates once to the existing completion use case. It repeats both current authorizations, verifies the same compatible hosted repository without provisioning or Git mutation, and atomically advances only the same aggregate to `READY` and the same WAL row to `COMPLETED`/`READY` revision 2 before exactly one READY result.

### SCHED-AC-06 — Preserve one-candidate-per-cycle cardinality

Every production cycle observes zero or one candidate and zero or one completion result. No cycle discovers, buffers, or processes multiple keys. A later delayed cycle observes empty discovery and completes without mutation, demonstrating that the recurring schedule remains live without manufacturing a batch or duplicate effect.

### SCHED-AC-07 — Preserve exact totals and authority boundaries

Across failed, successful, and empty cycles there remains exactly one Repository aggregate, one stable reservation, the same direct READ/PUSH grant pair, one creation WAL row, and one UUID-addressed hosted repository. There is exactly one committed recovery result and zero second allocation, begin transaction, reservation insert, grant write, WAL insert, Git provisioning/mutation, governance query/write, legacy write, event, outbox, queue, or compensating effect.

### SCHED-AC-08 — Stop cleanly with the application context

Closing the production application context disposes the recurring subscription and its bounded scheduler resources. No new cycle begins after close, an active cycle is not reported as successful after cancellation, and no scheduler thread, SQLite/JGit handle, lock, or descendant process remains. Cleanup-induced termination cannot count as successful scheduled evidence.

### SCHED-AC-09 — Preserve safe observability

Operational logs may identify only the stable capability and cycle outcome class. They expose no idempotency key, principal, parent, repository identity, name, route, grant provenance, raw path, JDBC URL, SQL, credential, bearer, key material, exception stack, or scheduler internals. Acceptance timing/counter receipts are bounded, sanitized, and never consumed by production recovery.

### SCHED-AC-10 — Supply current evidence and independent review

Before implementation, reactor `test-compile` and the focused `REQ-REPO-005/008/009` plus `REQ-SQLITE-011/012` semantic baseline must pass. Preserve the fully bound meaningful scheduled-retry RED before production edits and before any later clean command. After GREEN, run focused, related, affected-reactor, full-reactor, and coverage-impact verification; synchronize Gherkin inventory and ARC42/C4 status; then obtain independent pre-promotion and final same-revision requirements-quality PASS results.

## Quality constraints

- Use Java 21 APIs and idioms where they naturally clarify the runtime lifecycle.
- Use an explicit positive finite fixed delay; do not busy-poll.
- Bound scheduler threads, queued work, cycle duration, acceptance waits, and emitted evidence.
- Preserve natural `Mono` 0..1 cardinality for each cycle.
- Keep JDBC, JGit, filesystem, and completion work behind existing bounded schedulers.
- Bootstrap is the only production subscription boundary.
- The acceptance fault may observe and delegate real collaborators but must not replace SQLite, JGit, authorization, discovery, completion, or scheduling behavior.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove:

- multiple-candidate discovery or processing within one cycle;
- bounded or unbounded batch `Flux`, page/cursor protocol, fairness, throughput, starvation prevention, per-tenant ordering, leases, leader election, or multi-node scheduling;
- more than one application instance or scheduler owner;
- abrupt crash, forced kill, power loss, corrupt shutdown, host reboot, filesystem failure, or crash consistency;
- packaged application, container/orchestrator restart, supported deployment, live socket, public endpoint, browser, or release behavior;
- detailed authorization-denial, retained-state mismatch, corrupt/blocked row, incompatible-storage, scheduler rejection/saturation, cancellation-race, repeated-failure/backoff, dead-letter, operator retry, alerting, or recovery-SLO matrices;
- changed-principal/parent semantics, new security behavior, legacy cutover/removal, route-keyed inherited-grant migration, rename, move, delete, or kind conversion;
- a new domain event, event store, transactional outbox, durable recovery queue, or distributed transaction;
- completion of ADR-0017 or the v0.1 release.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
