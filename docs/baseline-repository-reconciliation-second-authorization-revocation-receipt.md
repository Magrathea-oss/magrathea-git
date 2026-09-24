# Initial requirements baseline — scheduled recovery under second-authorization revocation

- Baseline ID: `BL-REPOSITORY-RECONCILIATION-SECOND-AUTHORIZATION-REVOCATION-v1`
- Candidate requirement: `REQ-REPO-013`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-010`, `REQ-REPO-012`
- Parent authority: ADR-0017
- Starting revision: `0d980d7df105ccd4d1db37618bc59d1d4da2b6a3`
- Starting tree: `8ee3b5864558d5381b8cdf643d08c810c23b9037`
- Recorded: 2026-08-31
- Status: approved bounded validation-only Story BDD scope; second-authorization revocation evidence absent

## Initial user intent and selected increment

After `REQ-REPO-012` received final independent PASS, the remaining ADR-0017 recovery gaps included revocation at the second pre-completion authorization gate, retained-state mismatch, storage incompatibility, corruption and crash handling, residual legacy authority, and packaged/public validation. The user supplied the bounded verbatim instruction:

> procedi next step

This baseline selects the smallest coherent next behavior: one normal scheduled recovery cycle passes its first fresh current stable-parent authorization and completes a real compatible UUID-addressed JGit verification, but an acceptance-only interleaving then commits removal of exactly that current `REPOSITORY_CREATE` grant before production subscribes its separately deferred second authorization. The second query must observe the revocation and deny before SQLite completion. The recovery plan and hosted repository remain intact. After the ordinary delay, acceptance independently restores only the same grant, and the next fresh cycle completes the same key and `RepositoryId` exactly once. A later cycle observes no pending candidate.

This is a validation-only increment. Current production already contains two separately deferred current authorization checks around JGit verification. No production behavior or Maven configuration may be changed merely to manufacture a RED result.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because execution-time authorization interleaving, fail-before-completion ordering, durable recovery preservation, real SQLite/JGit behavior, scheduling, and disclosure safety are security- and resilience-relevant living documentation.

The initial undefined-step dry-run is authoring evidence only. After all steps are bound through production collaborators, an immediate semantic GREEN is valid `ALREADY_IMPLEMENTED` evidence. If the first fully bound run instead exposes a production semantic failure, that result must be preserved and the slice re-admitted before any production edit. No direct hand-written JUnit behavior test, artificial failing assertion, test-only replacement authority, javaspec slice, or training dataset applies.

## Architecture admission

Delegated read-only admission returned `PASS` in wiki analysis `scheduled-recovery-second-authorization-revocation-admission` (SHA-256 `23b032f70b0281a8725c5875e3703e31b6aa0d8a71a096209565c17773adf606`).

- **Identity and Access** owns the current exact `(principal, parent GroupId, REPOSITORY_CREATE)` tuple and its committed deletion/restoration.
- **Namespace Catalog** owns the existing final Repository aggregate, stable identity and lifecycle, creation intent, discovery and completion orchestration.
- **Git Repository Service** owns UUID-addressed hosted readiness. Its compatible verification remains read-only in this slice.
- **Bootstrap** owns the single subscription, actual-terminal fence, ordinary fixed delay, safe cycle outcome and close boundary; it owns no grant or recovery fact.
- Aggregate state and grants remain current-state persistence. The creation row remains the existing WAL/idempotency/exact-result store. Git objects and refs remain Git authority.
- The acceptance interleaving decorator is neither a domain type nor a production hook. It delegates the real JGit publisher, withholds its exact emitted verification until the delegate has completed, commits the one acceptance-owned grant deletion, then re-emits the unchanged verification so production `flatMap` proceeds to its second deferred query.
- No new domain term, aggregate, state, persistence pattern, event, audit store, outbox, queue, table, scheduler, ADR, C4 element, relationship, store or deployment node is authorized.

## Acceptance criteria

### SECOND-AUTH-AC-01 — Start from one exact grant-present recovery plan

A real file-backed SQLite catalog contains one contract-version-1 online VANILLA creation with canonical key, retained principal, stable parent `GroupId`, stable `RepositoryId`, immutable name/route, aggregate `RECOVERY_REQUIRED`, WAL `INTENT` revision 1 with null blocked reason, stable sibling reservation, exact creator READ/PUSH grants, and the exact direct current parent `REPOSITORY_CREATE` grant. One compatible UUID-addressed real bare repository already exists. No legacy or governance state participates. The default/configured-one scheduler path is used.

### SECOND-AUTH-AC-02 — Allow the first fresh authorization

One matching ready event installs the existing sole subscription and starts cycle 1 immediately. A fresh indexed key-only lookup finds the key, completion reloads the exact intent, and the first separately deferred current point query receives only retained principal plus parent `GroupId` and observes the exact grant. It allows before hosted Git. No administrator, route, inherited grant, prior capability, direct Repository grant, legacy state, path or storage fact contributes to authorization.

### SECOND-AUTH-AC-03 — Complete real JGit verification before the interleaving

The existing hosted-readiness adapter verifies the compatible repository by stable `RepositoryId` on its bounded scheduler and emits its exact successful verification without changing any Git object, ref, file or metadata. The acceptance decorator withholds that emitted value until the real delegate signals completion. Snapshot `J1` after delegate completion is identical to admitted snapshot `S0`.

### SECOND-AUTH-AC-04 — Commit one exact deletion before the second query

After JGit delegate completion and before re-emitting its unchanged value, the acceptance decorator commits deletion of only `(retained principal, stable parent GroupId, REPOSITORY_CREATE)` through the real current-grant authority. Snapshot `S1` differs from `J1` only by that absent tuple. Re-emission lets production subscribe its second deferred authorization, whose fresh exact point query observes absence and raises the existing typed denial. Cycle 1 performs zero completion transaction and emits zero READY result.

### SECOND-AUTH-AC-05 — Preserve recovery state after second-gate denial

At denied-cycle quiescence `S2` is identical to `S1`: aggregate remains `RECOVERY_REQUIRED`; WAL remains `INTENT` revision 1 with null blocked reason; stable reservation, direct creator grants, hierarchy and unrelated SQLite state remain exact. Hosted-tree bytes remain identical from `S0` through `S2`. No replacement identity/key, block marker, retry counter, compensating delete, audit, event, outbox, queue, legacy/governance state, Git mutation or other production effect appears. SQLite byte equality is not claimed across the deliberate grant deletion.

### SECOND-AUTH-AC-06 — Report one safe outcome and wait the ordinary delay

The lifecycle contains the non-fatal denial as exactly one sanitized `FAILED_SAFELY` outcome without private identifiers, grant provenance, routes, SQL/JDBC, paths, Git detail, credentials, exception or stack. Only actual cycle terminal releases the quiescence fence; the full ordinary positive fixed delay begins afterward. There is no immediate retry, special denial delay, overlap, second subscription, retry/backoff or persisted failure classification.

### SECOND-AUTH-AC-07 — Restore only the same tuple during the delay

After cycle 1 has terminally quiesced and before the full ordinary delay expires, acceptance independently restores exactly the deleted current tuple. Snapshot `S3` differs from `S2` only by restoration of that tuple and otherwise equals the admitted recovery plan. Production reconciliation performs no grant write and receives no key, candidate, result, timer or recovery authority from acceptance.

### SECOND-AUTH-AC-08 — Complete the same identity on the next fresh cycle

Only after the complete ordinary delay, cycle 2 freshly rediscovers the same key, reloads the same intent, observes the restored tuple on both current authorization queries, performs a second real compatible JGit verification, and commits the existing atomic aggregate-READY/WAL-COMPLETED revision-2 transition. Exactly one post-commit READY result names the original `RepositoryId`. Snapshot `S4` differs from `S3` only by the admitted completion facts. No allocation, begin, reservation, direct-grant, Git mutation, legacy, governance or duplicate effect occurs.

### SECOND-AUTH-AC-09 — Observe empty later and prove exact totals

After another full delay, cycle 3 performs one fresh lookup, observes empty and leaves `S5` identical to `S4`. Context close prevents cycle 4 and disposes the sole subscription/timer. Exact totals are three lookups, two intent loads, four current authorization queries (`allow/deny`, then `allow/allow`), two real JGit verifications, one acceptance deletion, one acceptance restoration, one SQLite completion, one READY result, and outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, with maximum in-flight one. Production application code does not block, subscribe internally or materialize unbounded work.

### SECOND-AUTH-AC-10 — Supply validation-only evidence and ordered review

Before acceptance edits, reactor `test-compile` and focused `REQ-REPO-005/010/012`, `REQ-SQLITE-013`, and current creation-authorization suites must pass. Preserve the initial fully bound semantic result: GREEN establishes validation-only behavior; any semantic RED requires re-admission before production edits. Run focused `REQ-REPO-013`, named recovery regressions, affected and full reactor, and aggregate Cucumber/javaspec coverage. Prove no production/POM change. Synchronize inventory and ARC42/C4, obtain independent pre-promotion PASS, promote only `REQ-REPO-013`, seal the status gate, reconcile documentation, and obtain a final independent same-revision PASS.

## Quality constraints

- Use one deterministic acceptance interleaving, not a timing race or sleep-based guess.
- Withhold the real delegate result; do not claim a gap after the decorated production-visible publisher has completed.
- Delete and restore only the exact stable current tuple through the real authority.
- Preserve two separately deferred production authorization queries and their order around real JGit verification.
- Keep the exact `REQ-REPO-010` default/configured-one lifecycle and `REQ-REPO-012` ACL unchanged.
- Keep SQLite/JGit/filesystem work on existing bounded schedulers; acceptance may coordinate but may not replace those authorities.
- Preserve technical logs without credentials or private paths and keep receipts non-authoritative.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove first-check denial, inherited CREATE, changed principal/parent, inactive principal, fallback authority, repeated toggling, nondeterministic races, or broader policy semantics; any intent/aggregate/reservation/direct-grant/WAL mismatch or corruption; missing/incompatible/mutating JGit, completion conflict, SQLite failure or restoration failure; batch mode, multiple candidates, timeout, cancellation, fatal/saturation, retry/backoff, repeated failure or active-close race; abrupt crash, process/package/container/deployment/HA, public REST/HAL/browser/SSH behavior; residual legacy migration, governance behavior, SLO, broader security, ADR-0017 completion, release or project completion; or a production hook, new store/table/state/event/audit/outbox/queue/block marker/compensation, event sourcing or production Java/Maven change.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
