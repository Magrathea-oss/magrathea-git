# Initial requirements baseline — bounded serial VANILLA reconciliation batch

- Baseline ID: `BL-REPOSITORY-BOUNDED-BATCH-RECONCILIATION-v1`
- Candidate requirement: `REQ-REPO-011`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-008`, `REQ-REPO-010`
- Parent authority: ADR-0017
- Starting revision: `38c79c22fe2d1bb428129c50a1f650f05a07024b`
- Starting tree: `45ab3cdd738f602ff5a21e351277194ef1e08469`
- Recorded: 2026-08-30
- Status: approved bounded Story BDD scope; bounded multi-intent processing absent

## Initial user intent and selected increment

After `REQ-REPO-010` received final independent PASS, the remaining ADR-0017 recovery gaps were reported as including bounded batch and multi-intent reconciliation. The user supplied the bounded verbatim instruction:

> procedi

This baseline selects the smallest coherent next behavior: when explicitly configured for bounded batch mode, one existing Bootstrap-owned scheduled reconciliation cycle processes a finite number of pending online VANILLA creation intents sequentially. Three exact pending creations and a configured maximum of two prove the boundary. The first cycle completes the first deterministic candidate, encounters one controlled failure on the second candidate after real authorization and JGit verification but before SQLite completion, and stops without reaching the third. After the ordinary completion-relative fixed delay, a fresh cycle retries and completes the failed second candidate, then completes the third. A later cycle observes empty discovery.

The accepted `REQ-REPO-010` single-candidate mode remains unchanged and remains the default. This slice does not replace or widen its `Mono` 0..1 per-cycle claim. The runtime selects one mode once for one application context and still owns exactly one outer subscription.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because bounded multi-intent recovery, deterministic order, sequential backpressure, failure containment, scheduled continuation, real SQLite/JGit/authorization collaboration, lifecycle ownership, and evidence hygiene are operational living documentation.

Bounded batch processing is absent. Before production edits, a fully bound scenario must produce a meaningful RED showing that explicit batch size two still processes only the existing one candidate per scheduled cycle and therefore does not reach the required second-candidate failure in cycle 1 or the required retry-plus-third-candidate sequence in cycle 2. Missing glue, undefined steps, test-only source replacement, or an oracle-only assertion is not production RED. No direct hand-written JUnit behavior test or javaspec dataset is applicable.

## Architecture admission assumptions to verify

- **Owning bounded context:** Namespace Catalog owns candidate discovery and sequential completion orchestration. Bootstrap owns only ready-event start, mode selection from immutable configuration, the one outer subscription, cycle deadline/fence, fixed delay, and shutdown.
- **Aggregate:** the existing final `Repository`, identified by stable `RepositoryId`; no new domain type, invariant, state transition, or aggregate boundary is authorized.
- **Persistence:** Repository aggregate, reservation, and grants remain current state. The creation WAL remains a WAL/idempotency/exact-result store. Hosted Git remains Git Repository Service authority. No new table or persistence pattern is authorized.
- **Recovery authority:** only durable SQLite and UUID-addressed JGit state. Batch position, ordinal, counters, scheduler memory, timestamps, logs, and receipts are not recovery authority.
- **Reactive cardinality:** one key lookup remains a cold `Mono` 0..1. Bounded batch orchestration naturally exposes a finite `Flux` 0..N of completion results and must preserve one-at-a-time demand. It must not collect candidate keys or results, prefetch a later key, or materialize an unbounded stream.
- **Subscription boundary:** application code does not call `subscribe`, `block`, `blockLast`, `Future.get`, or unbounded collection. Bootstrap remains the sole production subscription boundary.
- **Compatibility:** configured maximum one takes the unchanged `REQ-REPO-010` single-candidate path rather than silently relabeling a batch `Flux` of size one. Batch mode requires an explicitly configured maximum greater than one.
- **Scheduling semantics:** one batch is one scheduled cycle. The existing positive finite maximum cycle duration and actual-source-quiescence fence bound the whole batch. The ordinary fixed delay starts only after the batch source actually terminates; cycles never overlap.
- **No new architecture decision:** no event sourcing, outbox, queue, cursor store, claim/lease, leader election, distributed lock, compensating delete, replacement identity, or in-memory recovery queue is authorized.

## Acceptance criteria

### BATCH-AC-01 — Start from three exact durable pending creations

A real file-backed SQLite catalog retains exactly three distinct contract-version-1 online VANILLA creations. Each has its own canonical key, retained principal, stable parent, `RepositoryId`, immutable name and route snapshot, aggregate `RECOVERY_REQUIRED`, creation WAL `INTENT` revision 1, stable sibling reservation, exact direct READ/PUSH grant pair, null blocked reason, and compatible UUID-addressed real JGit repository. Insertion order differs from deterministic `repository_id, idempotency_key` order. No legacy or governance state participates.

### BATCH-AC-02 — Select one explicit bounded mode without a second lifecycle

Normal production configuration supplies maximum candidates per cycle equal to two through the same immutable schedule configuration path. Production admits only values 1 through 32; one remains the default and exact single-candidate mode. One matching `ApplicationReadyEvent` installs exactly one Bootstrap-owned outer subscription, one cycle deadline/fence, and one fixed-delay recurrence. No second lifecycle, timer, tick stream, or subscription is installed.

### BATCH-AC-03 — Discover lazily and complete sequentially

Cycle 1 begins immediately. It discovers only the first deterministic key through the existing indexed, key-only, cold `Mono` 0..1 query and completes it through the unchanged `REQ-REPO-005` path. Only after its post-commit READY result terminates may the cycle subscribe to a fresh lookup for the second key. At most one discovery/completion is in flight; no list query, collection, prefetch, parallel `flatMap`, fan-out, or concurrent Git/SQLite work is allowed.

### BATCH-AC-04 — Stop the batch on the first non-fatal candidate failure

A one-shot acceptance-only decorator targets only the second deterministic candidate's first attempt and delegates every real collaborator. It fails after intent reload, both current stable-parent authorizations, and compatible UUID-only real JGit verification but before real SQLite completion. The first candidate remains durably READY. The second remains `RECOVERY_REQUIRED` with WAL `INTENT` revision 1. Cycle 1 terminates as a sanitized safe failure, emits no false READY for the second candidate, does not discover or delegate the third candidate, and does not roll back or disguise the first candidate's committed result.

### BATCH-AC-05 — Continue only after ordinary delay and fresh durable discovery

No immediate retry occurs. Only after cycle 1's actual source termination plus the complete configured fixed delay may cycle 2 start. It performs a fresh deterministic lookup, rediscovers the same second key from SQLite rather than scheduler memory, and completes it through the unchanged path. It then performs a fresh lookup and completes the third key. The maximum of two ends cycle 2 without a third lookup or another candidate, and no cycle overlaps.

### BATCH-AC-06 — Preserve bounded Flux cardinality and backpressure

The batch application process emits zero through the configured maximum READY results as a finite `Flux`. It requests and processes one candidate at a time, stops on empty discovery, failure, cancellation, fatal termination, or the configured maximum, and retains no key/result after termination. Batch size is not a transaction: preceding committed candidates remain authoritative when a later candidate fails. The finite ceiling is 32; zero, negative, greater-than-32, absent-invalid, or overflowed values fail configuration before readiness.

### BATCH-AC-07 — Stop early on empty and remain scheduled

After another complete fixed delay, cycle 3 starts, performs one fresh deterministic lookup, observes no pending candidate, emits no result, and completes without mutation. It does not perform the remaining number of allowed empty lookups merely to fill the configured maximum. The recurring lifecycle remains waiting for the next ordinary delay until context close.

### BATCH-AC-08 — Preserve exact per-key effects and global totals

Across all cycles, each of the three aggregates, reservations, grant pairs, WAL rows, and hosted repositories retains its original stable identity and immutable facts. Final state contains exactly three READY aggregates and three COMPLETED/READY revision-2 WAL rows, exactly six direct grants, three reservations, three unchanged hosted repositories, and exactly three committed/emitted READY results. The first and third keys have one completion attempt each; the controlled second key has exactly two attempts, with real authorization and JGit verification on both. There is zero duplicate allocation, begin transaction, reservation/grant/WAL insert, Git provisioning/mutation, legacy/governance write, event, outbox, queue, compensating effect, or fourth candidate effect.

### BATCH-AC-09 — Preserve lifecycle, deadline, and observability boundaries

The existing positive finite whole-cycle deadline and cached actual-quiescence fence apply to the bounded batch source; deadline cancellation is not source quiescence and cannot permit overlap. The focused batch scenario may complete within the deadline; detailed batch-timeout and non-cooperative-worker matrices remain separate. Context close while waiting cancels the next cycle and disposes the sole outer subscription and timing resources. Operational logs expose only stable batch outcome classes, never keys, IDs, principals, parents, names, routes, grant provenance, paths, JDBC/SQL, credentials, exceptions, candidate counts, or scheduler internals. Test timing and counters remain bounded evidence only.

### BATCH-AC-10 — Supply current evidence and independent review

Before production implementation, reactor `test-compile` and the narrow `REQ-REPO-005/008/009/010` plus `REQ-SQLITE-011/012` semantic baseline must pass. Preserve the fully bound meaningful batch RED before production edits and before any later clean command. After GREEN, run focused `REQ-REPO-011`, combined recovery regressions, affected reactor, full reactor, and aggregate coverage for Cucumber and javaspec. Preserve clean-checkout reproducibility, synchronize inventory and ARC42/C4, obtain an independent pre-promotion PASS, promote only `REQ-REPO-011`, reconcile documentation, and obtain a final independent same-revision PASS.

## Quality constraints

- Use Java 21 APIs and idioms where they naturally clarify immutable configuration and bounded orchestration.
- Preserve the exact default and configured-one `REQ-REPO-010` single-candidate path.
- Use an explicit integer maximum in the closed interval 1 through 32; acceptance uses two.
- Use natural `Flux` 0..N only inside bounded batch orchestration; preserve cold `Mono` 0..1 discovery per candidate.
- Enforce one-at-a-time completion, no candidate/result collection, no parallelism, no speculative lookup, and no work beyond the maximum.
- Fail fast for the current cycle on the first non-fatal candidate error; use ordinary scheduled rediscovery, not `retry`, retry-backoff, skip, dead-letter, or cursor advancement.
- Keep JDBC, JGit, filesystem, authorization, and completion work behind existing bounded schedulers and ACLs.
- Keep Bootstrap as the only production subscription boundary and as no repository-state authority.
- Preserve the existing whole-cycle deadline and actual-source-quiescence fence.
- The acceptance fault and observers may observe/delegate real collaborators but must not replace SQLite, JGit, authorization, discovery, completion, timing, or production configuration.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove:

- bulk/list candidate discovery, candidate pages, persisted cursors/checkpoints, prefetch, parallel completion, per-tenant queues, weighted fairness, starvation prevention, throughput or latency targets;
- batch atomicity, rollback of an earlier completed candidate, skip-on-error, dead-letter, operator retry, adaptive retry/backoff/jitter, attempt budgets, or a durable failed-candidate classification;
- more than three pending candidates in semantic evidence or suitability of the ceiling 32 under production load;
- detailed batch deadline, cancellation, active-close, driver/JGit/filesystem non-cooperation, scheduler rejection/saturation, repeated-timeout, repeated-failure, fatal-error, or irreversible-close-race matrices;
- multiple application instances, multi-node scheduling, leader election, leases, distributed locks, or HA;
- abrupt crash, forced kill, power loss, corrupt shutdown, host reboot, filesystem failure, backup/restore, or crash consistency;
- packaged application, container/orchestrator, supported deployment, public REST/HAL, browser, live socket, or release behavior;
- authorization-denial, retained-state mismatch, blocked/corrupt row, incompatible storage, changed principal/parent, or broader negative matrices;
- new security behavior, residual legacy cutover/removal, route-keyed inherited-grant migration, rename/move/delete/kind conversion, or governed repository recovery;
- a new domain event, event store, audit store, transactional outbox, durable recovery queue, or distributed transaction;
- completion of ADR-0017 or the v0.1 release.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
