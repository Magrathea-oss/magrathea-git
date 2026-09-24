# Initial requirements baseline — scheduled recovery under current grant revocation

- Baseline ID: `BL-REPOSITORY-RECONCILIATION-CURRENT-GRANT-REVOCATION-v1`
- Candidate requirement: `REQ-REPO-012`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-008`, `REQ-REPO-010`, `REQ-SQLITE-013`
- Parent authority: ADR-0017
- Starting revision: `8c7d4167d112e194346c7ba783ef37d6717ae80d`
- Starting tree: `ba8c9f5c695b5a4e22b9da89b5f05f3f1c8624bd`
- Recorded: 2026-08-31
- Status: approved bounded Story BDD scope; scheduled-recovery current-grant revocation behavior absent

## Initial user intent and selected increment

After `REQ-SQLITE-013` received final independent PASS, the remaining ADR-0017 gaps included detailed recovery-negative behavior, residual legacy authority, crash and corruption handling, packaged/public cutover, and release validation. The user supplied the bounded verbatim instruction:

> procedi next step

This baseline selects the smallest coherent next behavior: an existing scheduled single-candidate reconciliation cycle must fail safely when the retained principal's current `REPOSITORY_CREATE` grant on the stable parent has been committed-revoked. The denied cycle must rediscover the durable key, reload the exact intent and current authorization, stop before hosted Git or completion work, retain the exact recovery state, and use the ordinary fixed delay rather than an immediate retry. If acceptance orchestration independently restores only the same current grant during that delay, the next fresh cycle must rediscover the same key and complete the same `RepositoryId` exactly once through the existing path. A later cycle observes no pending candidate.

This slice corrects only current stable-parent authorization used by online VANILLA begin/completion and scheduled recovery. It does not introduce a new permission model, administrator exception, route-based grant, durable denial state, recovery retry policy, or broader negative matrix.

## Behavior classification and RED trajectory

This is **Story BDD with Cucumber** because execution-time authorization revocation, fail-before-Git ordering, durable recovery preservation, scheduled continuation, real SQLite/JGit collaboration, and safe operational disclosure are security- and resilience-relevant living documentation.

Before production edits, all steps must be fully bound against the production Spring/SQLite/JGit graph. The meaningful RED must demonstrate the current production defect: LOCAL administrator identity still supplies `CREATE_REPOSITORY` even after the stable-parent current grant is removed, so the first scheduled cycle reaches hosted Git and/or READY instead of failing safely before those effects. Undefined glue, a test-only authorization replacement, an oracle-only assertion, or a direct hand-written JUnit behavior test is not the required RED. No javaspec dataset applies.

## Architecture admission

The delegated read-only admission returned `PASS` and is recorded in the wiki analysis `scheduled-recovery-current-grant-revocation-admission` (SHA-256 `fe94aafc61bf3b400780e74e9db464c9903803cafdd359d9050a4014daad689d`).

- **Identity and Access authority:** owns the current positive `(principal, GroupId, REPOSITORY_CREATE)` grant. LOCAL administrator designation, a route, a previous capability, and prior authorization do not substitute for that current grant at this recovery boundary.
- **Namespace Catalog authority:** owns the existing final `Repository` aggregate, stable `RepositoryId`, parent `GroupId`, immutable name/kind, `RECOVERY_REQUIRED`/`READY` lifecycle, creation process manager, and reconciliation orchestration.
- **Git Repository Service authority:** owns the compatible UUID-addressed bare repository. It must not be invoked after current authorization denial.
- **Bootstrap authority:** owns the single subscription, whole-cycle deadline/quiescence fence, ordinary fixed delay, and shutdown only. It owns no candidate or recovery state.
- **Persistence classification:** Repository/reservation/grants remain current state; the creation record remains a WAL/idempotency/exact-result store; hosted objects/refs remain Git authority. Authorization denial adds no persisted fact.
- **ACL direction:** Namespace Catalog consumes a current stable-`GroupId` creation decision from Identity and Access. No upstream model is imported and no route or legacy table becomes grant authority.
- **Reactive boundary:** one cycle remains a cold `Mono` 0..1. Denial is a typed non-fatal terminal contained by the existing scheduled lifecycle. Application code neither subscribes nor blocks.
- **Architecture continuity:** no new domain term, aggregate, state transition, persistence pattern, ADR, C4 element, relationship, store, deployment node, event, outbox, queue, or audit authority is authorized.

## Acceptance criteria

### REVOCATION-AC-01 — Start from one exact durable pending creation

A real file-backed SQLite catalog contains one contract-version-1 online VANILLA creation for one canonical idempotency key, retained principal, stable parent `GroupId`, stable `RepositoryId`, exact name and canonical route, aggregate `RECOVERY_REQUIRED`, creation WAL `INTENT` revision 1 with null blocked reason, one stable sibling reservation, exact direct creator READ/PUSH grants, and one compatible UUID-addressed real bare repository. No legacy or governance state participates. Default/configured-one reconciliation uses the exact existing cold `Mono` 0..1 path.

### REVOCATION-AC-02 — Revoke only current stable-parent creation authority

Before the scheduled lifecycle starts, acceptance orchestration commits removal of exactly the retained principal's current `REPOSITORY_CREATE` grant for that stable parent. The principal remains active and unchanged; the Group, parent chain, repository aggregate, reservation, direct Repository grants, WAL, hosted repository, credentials, and every unrelated grant remain unchanged. Revocation is proved from the stable `group_id` grant shape completed by `REQ-SQLITE-013`, with no `permission_scope`, canonical-route, LOCAL-administrator, or legacy fallback.

### REVOCATION-AC-03 — Rediscover and reload current facts

One matching `ApplicationReadyEvent` installs the existing sole Bootstrap subscription and begins cycle 1 immediately. The existing indexed key-only query freshly discovers the same pending key. Completion reloads the exact revision-1 intent and then queries current creation authority using only the retained principal plus stable parent `GroupId`. No browser-held route, parent route, prior capability, creator status, LOCAL administrator designation, direct Repository grant, hosted path, or scheduler memory contributes to the decision.

### REVOCATION-AC-04 — Deny before hosted Git and completion

The current-grant query emits no positive `REPOSITORY_CREATE` grant, so cycle 1 terminates with the existing typed authorization denial before any hosted-repository provisioning/readiness verification or SQLite completion transaction. It emits no READY result. There is exactly one intent load and one current stable-parent authorization query, with zero second authorization, JGit/readiness invocation, completion invocation, allocation, begin transaction, or other effect.

### REVOCATION-AC-05 — Preserve every durable recovery authority

Post-revocation and post-denial snapshots are identical for the exact aggregate, stable sibling reservation, direct READ/PUSH grants, creation WAL including null blocked reason and revision 1, Group hierarchy, current grants other than the intentionally absent CREATE tuple, and unrelated SQLite state. The SQLite main-file bytes and complete hosted-repository tree bytes remain identical across the denied cycle. No block marker, denial record, retry counter, replacement key/identity, compensating delete, audit record, event, outbox, queue item, legacy row, governance row, Git ref/object, or filesystem artifact is created or changed.

### REVOCATION-AC-06 — Contain the denial as one safe scheduled outcome

The existing lifecycle classifies the non-fatal denial as exactly one sanitized `FAILED_SAFELY` cycle outcome. Logs disclose no key, principal, GroupId, RepositoryId, name, route, permission provenance, SQL/JDBC, path, Git detail, exception, credential, or stack trace. The denied cycle's actual terminal satisfies the existing quiescence fence; only then does the complete ordinary positive fixed delay begin. There is no immediate retry, backoff, special denial delay, overlap, second subscription, or deadline reset.

### REVOCATION-AC-07 — Restore only the same current grant during the ordinary delay

Acceptance orchestration independently restores exactly the removed `(principal, stable parent GroupId, REPOSITORY_CREATE)` tuple after cycle 1 has actually terminated and before the ordinary delay expires. Restoration is not performed by production reconciliation, does not alter the retained intent or any repository fact, and supplies no candidate, key, result, timer, or in-memory authority to the next cycle.

### REVOCATION-AC-08 — Complete the same identity on the next fresh cycle

Only after the complete ordinary delay does cycle 2 start. It performs a fresh SQLite lookup, rediscovers the same key, reloads the same revision-1 intent, observes the restored current grant on both existing authorization checks, verifies the same compatible UUID-addressed hosted repository, and commits the existing atomic aggregate-READY/WAL-COMPLETED revision-2 result. Exactly one READY result is emitted for the original `RepositoryId`; no allocation, reservation, direct-grant, begin-WAL, Git mutation, legacy, governance, or duplicate completion effect occurs.

### REVOCATION-AC-09 — Observe empty later and retain bounded reactive behavior

After another complete fixed delay, cycle 3 performs one fresh lookup, observes no pending candidate, and completes empty without mutation. Context close during the following wait prevents cycle 4 and disposes the sole outer subscription and timer resources. Maximum in-flight reconciliation remains one. Production application chains call no `block`, `blockLast`, internal `subscribe`, `Future.get`, or unbounded materialization; JDBC, JGit, and filesystem work remain behind existing bounded schedulers.

### REVOCATION-AC-10 — Supply current evidence and ordered review

Before production edits, reactor `test-compile` and focused `REQ-REPO-005/008/009/010/011`, `REQ-SQLITE-013`, and relevant creation-authorization semantic suites must pass. Preserve one fully bound meaningful production RED before edits and before any later clean or coverage command. After GREEN, run focused `REQ-REPO-012`, recovery and authorization regressions, test compilation, affected and full reactor verification, and aggregate Cucumber/javaspec coverage. Synchronize inventory and ARC42/C4, obtain an independent pre-promotion PASS, promote only `REQ-REPO-012`, reconcile documentation, and obtain a final independent same-revision PASS.

## Quality constraints

- Keep the exact stable parent `GroupId` and retained principal as the only creation-authorization inputs.
- Query current positive `REPOSITORY_CREATE`; never infer it from LOCAL administrator identity, route, parent path, previous capability, direct Repository grants, or hosted storage.
- Preserve both execution-time authorization checks in the existing completion path.
- Deny before JGit/readiness and before SQLite completion when the first check is negative.
- Preserve the same durable key, `RepositoryId`, aggregate, reservation, direct grants, and WAL after denial.
- Use only the existing ordinary scheduled recurrence after denial; no `retry`, retry-backoff, denial counter, block marker, or special scheduler policy.
- Preserve the exact default/configured-one `REQ-REPO-010` lifecycle path and the accepted `REQ-REPO-011` batch path unchanged.
- Keep JDBC, JGit, filesystem, and current-grant work on existing bounded schedulers and ACLs.
- Acceptance observers may measure/delegate real collaborators but must not replace current authorization, SQLite, JGit, timing, completion, or production wiring.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove:

- denial at the second pre-completion authorization check, revocation during JGit verification, inherited-versus-direct CREATE precedence variants, changed principal/parent, inactive principal, deny/override/role semantics, or repeated denial;
- retained-intent/aggregate/reservation/grant mismatch, blocked/corrupt WAL rows, incompatible/missing/corrupt hosted storage, SQLite/Git failure, fatal error, timeout/cancellation/non-cooperation, scheduler rejection/saturation, active-close race, or load/fairness behavior;
- batch-mode denial ordering, skip/dead-letter behavior, retry budgets, operator retry, durable failed-candidate classification, or changes to the accepted first-failure stop;
- abrupt crash, forced kill, power loss, corrupt shutdown, host reboot, filesystem failure, backup/restore, Java 21 runtime, multi-node ownership, lease, leader election, or HA;
- removal or migration of remaining `namespace_group`, `catalog_repository`, route-keyed sibling reservation, provisioning, or compatibility-read authority;
- public REST/HAL, browser, SSH, packaged application, container/orchestrator, supported deployment, live socket, security penetration, SLO, release, or project-completion evidence;
- any new domain behavior, security policy, event sourcing, aggregate event store, migration/recovery WAL, transactional outbox, audit store, queue, distributed transaction, compensating delete, or replacement identity;
- completion of ADR-0017 or the v0.1 release.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
