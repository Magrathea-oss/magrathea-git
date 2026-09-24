# Initial requirements baseline — single startup reconciliation of an online VANILLA creation

- Baseline ID: `BL-REPOSITORY-STARTUP-RECONCILIATION-v1`
- Candidate requirement: `REQ-REPO-008`
- Parent authorities: ADR-0017 and `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Starting revision: `7d6b98b7bac1469103eafe981f586c1e21bbaad7`
- Starting tree: `954769786edfe6ffafbcc792838edea2c8e6b4f7`
- Recorded: 2026-08-29
- Status: approved bounded Story BDD scope; production startup reconciliation absent

## Initial user intent and approved scope

After completion of `REQ-WEB-003` V9, the proposed next slice was:

> Recovery e riconciliazione della creazione VANILLA: errore dopo l’ammissione, riavvio, ripresa dello stesso piano e dello stesso RepositoryId, READY solo dopo verifica di Git storage e grant, replay senza effetti duplicati, e mismatch o corruzione fail-closed.

The user approved that direction with the bounded verbatim instruction:

> procedi

This baseline narrows the approved direction to one coherent first behavior: after a controlled completion failure, a fresh production-wired application context automatically discovers and completes one exact pending creation. Scheduled retry, multi-intent batching, negative recovery matrices, and a separate JVM/process restart remain later behaviors.

## Behavior classification

This is **Story BDD with Cucumber**. It documents operational recovery, persistence, authorization, real Git collaboration, reactive orchestration, and application lifecycle behavior. No new pure-domain behavior is required; existing `Repository` transition behavior remains the domain authority. Direct hand-written JUnit behavior tests and javaspec dataset capture are not applicable.

## Architecture admission

- **Owning bounded context:** Namespace Catalog.
- **Aggregate identity:** the retained stable `RepositoryId`; the idempotency key identifies the creation operation, not the aggregate.
- **Immutable aggregate facts:** parent `GroupId`, exact `RepositoryName`, and `RepositoryKind.VANILLA`.
- **Lifecycle:** `RECOVERY_REQUIRED -> READY` only; WAL `INTENT` revision 1 -> `COMPLETED/READY` revision 2.
- **Consistency boundaries:** the begin and completion SQLite transactions remain short and separate from Git work.
- **Identity and Access ACL:** supplies current `CREATE_REPOSITORY` authorization against the retained stable parent before Git work and again before completion.
- **Git Repository Service ACL:** receives only `RepositoryId` and returns trusted closed readiness facts.
- **Persistence:** aggregate, reservation, and grants are current state; `vanilla_repository_creation_wal` is a WAL/idempotency/exact-result store, not an event store or outbox.
- **Reactive cardinality:** pending discovery is bounded `0..1` and remains a cold `Mono`; a bounded `Flux` requires a later multi-intent contract.
- **Runtime boundary:** Bootstrap owns lifecycle triggering. Application services must not call `subscribe`, `block`, `blockLast`, `Future.get`, or collect an unbounded stream.

## Acceptance criteria

### REC-AC-01 — Preserve the admitted recovery state after completion failure

A real file-backed begin transaction commits one exact `RECOVERY_REQUIRED` Repository aggregate, stable sibling reservation, creator `REPOSITORY_READ` and `REPOSITORY_PUSH` grants, and contract-version-1 WAL `INTENT` at revision 1. Real UUID-addressed Git provisioning and verification succeeds, then a controlled failure occurs before the SQLite completion transaction. No `READY` result is emitted and the committed SQLite state remains exactly unchanged.

### REC-AC-02 — Reconstruct the runtime from durable authorities

The first application context and all of its application, port, adapter, scheduler, and lifecycle instances are closed and discarded. A fresh production-wired application context opens the same SQLite database and hosted-storage directory. No first-context object, cached result, in-memory queue, route, or filesystem path acts as recovery authority.

This proves startup-triggered recovery after application-context reconstruction. It does **not** prove a separate JVM/process restart, packaged deployment restart, crash recovery, or live-socket behavior.

### REC-AC-03 — Discover at most one exact pending operation

The production startup lifecycle adapter triggers the application reconciler automatically. A specialized query port returns a cold `Mono` containing zero or one immutable candidate with only the canonical idempotency key. Its SQLite adapter selects one exact contract-version-1 `VANILLA` row whose WAL is `INTENT`, result is `RECOVERY_REQUIRED`, revision is 1, and blocked reason is absent, using deterministic order and `LIMIT 1` through the existing reconciliation index.

Manual test invocation of the reconciler is insufficient evidence for automatic startup behavior.

### REC-AC-04 — Reuse the existing exact completion protocol

For the discovered key, reconciliation delegates to the existing online completion use case rather than re-entering begin or creating a second recovery policy. That completion reloads the exact intent, reauthorizes the retained principal for current `CREATE_REPOSITORY` against the retained stable parent immediately before Git collaboration, provisions or verifies only the retained `RepositoryId`, and reauthorizes again immediately before SQLite completion.

### REC-AC-05 — Complete the same identity exactly once

The fresh runtime verifies the already present compatible UUID-addressed bare repository and commits exactly one aggregate transition to `READY` plus WAL `COMPLETED/READY` revision 2. It emits one post-commit completion result for the same RepositoryId, parent GroupId, exact name, kind, and canonical route.

### REC-AC-06 — Produce no duplicate or legacy effect

Across failure and recovery there remains exactly one aggregate, one stable reservation, the exact creator grant pair, one WAL row, and one derived hosted-repository directory. Recovery performs no RepositoryId allocation, begin transaction, duplicate grant/reservation/WAL/Git effect, governance query/write, `catalog_repository` write, route-keyed `namespace_sibling_reservation` write, or `vanilla_repository_provisioning` write.

### REC-AC-07 — Preserve fail-closed boundaries

Absence of a pending candidate completes empty without mutation. Any authorization denial, intent mismatch, aggregate/reservation/grant mismatch, incompatible storage, or completion failure terminates without a false `READY` result. Detailed negative matrices and public error mapping are deferred, not inferred.

### REC-AC-08 — Supply current executable evidence

Before production edits, `test-compile` and the narrow current creation/completion suites must pass, and the fully bound new scenario must produce a meaningful RED because production startup reconciliation is absent. GREEN requires the focused scenario, affected creation/SQLite/replay regressions, and the affected Maven reactor. ARC42 and the derived requirements inventory must then be reconciled, followed by an independent requirements-quality PASS at the exact final revision.

## Quality constraints

- Use Java 21 only where it clarifies the approved application shape; do not introduce ornamental domain syntax.
- Use real file-backed SQLite and real UUID-addressed JGit storage in acceptance evidence.
- Preserve explicit bounded schedulers for JDBC, JGit, filesystem, and lifecycle work; never block a WebFlux event loop.
- Preserve natural reactive cardinality and one runtime-boundary subscription.
- Never expose raw filesystem paths, SQL, credentials, idempotency keys, principal IDs, or authorization provenance through public artifacts or errors.
- Preserve all validated `REQ-SQLITE-011/012`, `REQ-REPO-005/007`, `REQ-WEB-022`, REST, SSH, governance, and browser behavior.
- No event sourcing, transactional outbox, compensating delete, replacement identity, silent retry with a new key, or in-memory production recovery queue.
- Story-driven work sets `datasetRecordingRequested: false` and `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize:

- scheduled reconciliation or polling;
- multiple-intent batching, throughput, fairness, backoff, dead-letter, or operator retry policy;
- a separate JVM/process, packaged application, container, live-socket, or public deployment restart claim;
- REST/HAL problem mapping or browser behavior;
- changed-principal or changed-parent variants;
- corruption, mismatch, blocked-row, or incompatible-storage scenario matrices beyond preserving fail-closed behavior;
- new authentication, authorization, membership, role, visibility, or security semantics;
- legacy admission, governed admission, route-keyed inherited-grant migration, or removal of compatibility reads;
- repository rename, move, delete, kind conversion, smart HTTP, or broader forge capability work;
- any v0.1 release or production-readiness claim.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
