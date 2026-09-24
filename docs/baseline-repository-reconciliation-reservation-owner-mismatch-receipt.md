# Initial requirements baseline — scheduled recovery under reservation-owner mismatch

- Baseline ID: `BL-REPOSITORY-RECONCILIATION-RESERVATION-OWNER-MISMATCH-v1`
- Candidate requirement: `REQ-REPO-014`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-010`, `REQ-REPO-013`
- Parent authority: ADR-0017
- Starting revision: `7d4b57cdf35643165a9eabab9ecf18b900939075`
- Starting tree: `cd6d747cee92b06fd182fdb0b9aa89464e51c1de`
- Recorded: 2026-08-31
- Status: approved bounded validation-only Story BDD scope; reservation-owner mismatch evidence absent

## Initial user intent and selected increment

After `REQ-REPO-013` received final independent PASS, the remaining ADR-0017 recovery gaps included retained intent, aggregate, reservation, direct-grant, WAL, and hosted-storage mismatches; corruption and crash handling; residual legacy authority; and packaged/public validation. The user supplied the bounded verbatim instruction:

> procedi next step

This baseline selects one smallest coherent behavior and no negative matrix. One otherwise exact contract-version-1 pending VANILLA recovery plan retains its stable parent/name reservation, but that single reservation is schema-valid and semantically corrupt: its owner tuple is `(GROUP, fresh distinct canonical UUID)` instead of `(REPOSITORY, retained RepositoryId)`. The existing scheduled recovery may discover the plan, perform both fresh current authorizations, and verify the real compatible UUID-addressed JGit repository, but its short SQLite completion transaction must detect the exact reservation-owner mismatch, roll back, emit no READY result, preserve the corrupt recovery plan, and produce one sanitized `FAILED_SAFELY` cycle outcome. After the ordinary delay begins, acceptance independently repairs only that reservation owner tuple. The next fresh cycle completes the same key and `RepositoryId` exactly once, and a later cycle observes no pending candidate.

This is a validation-only increment. Current production already validates the exact reservation tuple before aggregate/WAL completion and contains the existing scheduled failure-containment and recurrence behavior. No production behavior, schema, configuration, or Maven build may be changed merely to manufacture a RED result.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because durable corruption detection, real SQLite/JGit collaboration, rollback, forward repair, scheduler containment, non-disclosure, and same-identity completion are resilience- and operational-integrity behavior with living-documentation value.

The initial undefined-step dry-run is authoring evidence only. After every step is bound through production collaborators, an immediate semantic GREEN is valid `ALREADY_IMPLEMENTED_VALIDATION_ONLY` evidence. If the first fully bound run instead exposes a production semantic failure, that result must be preserved and the slice re-admitted before any production edit. No direct hand-written JUnit behavior test, artificial failing assertion, javaspec slice, production repair routine, or training dataset applies.

## Architecture admission

Delegated read-only admission returned `PASS — ALREADY_IMPLEMENTED_VALIDATION_ONLY` in wiki analysis `adr-0017-scheduled-reservation-owner-mismatch-admission` (SHA-256 `76edd01182b2d205b763055b683e17c7cc158de8b77794b46e38b4a7415489f4`).

- **Namespace Catalog** owns the Repository aggregate, stable sibling reservation, creation intent, discovery, and completion orchestration.
- **Identity and Access** owns current exact parent creation authority and is consumed through the stable-`GroupId` ACL; it does not own or repair the reservation.
- **Git Repository Service** owns UUID-addressed hosted Git objects, refs, and readiness. Compatible verification remains real and read-only in this slice.
- **Bootstrap** owns the sole runtime subscription, actual-terminal fence, ordinary delay, safe cycle outcome, and shutdown boundary; it owns no reservation or repair fact.
- Repository aggregate, stable reservation, and current grants remain current-state persistence. The creation row remains the existing WAL/idempotency/exact-result store. Hosted objects and refs remain Git authority.
- The acceptance-only corruption and repair operations are guarded compare-and-set fixture controls around the real authority. They are neither product recovery behavior nor an alternative authority.
- No new domain term, aggregate, state, persistence pattern, event, audit store, outbox, queue, table, scheduler, block marker, retry counter, ADR, C4 element, relationship, store, or deployment node is authorized.

Fresh admission evidence at the starting revision reports reactor `test-compile` PASS across 26 projects and the named `REQ-REPO-005/010/012/013`, `REQ-SQLITE-011/013` baseline PASS at 6 scenarios, 277 source steps, 840 executions, zero failures/errors, and 834 skips; output SHA-256 `0a9cded07f37620b81d2c2144da0a3889c9b140f6c1c23af32779614a9810eaa`.

## Acceptance criteria

### RESERVATION-MISMATCH-AC-01 — Start from one exact authorized recovery plan

A production begin operation commits one contract-version-1 pending VANILLA creation in a real file-backed SQLite catalog: canonical idempotency key; retained principal; stable parent `GroupId`; stable `RepositoryId`; exact name and route; aggregate `RECOVERY_REQUIRED`; WAL `INTENT` revision 1 with null blocked reason; exact creator READ/PUSH grants; and current exact-parent `REPOSITORY_CREATE` authority. One compatible real bare JGit repository exists only at the UUID-derived hosted location. No legacy or governance state participates. The default/configured-one scheduler path is used.

### RESERVATION-MISMATCH-AC-02 — Introduce only one schema-valid owner mismatch

After production begin and compatible JGit preparation, acceptance performs one guarded SQLite update of the exact stable sibling reservation while foreign-key and schema enforcement remain enabled. Parent `GroupId` and admitted name remain exact. Only the owner tuple changes from `(REPOSITORY, retained RepositoryId)` to `(GROUP, fresh distinct canonical UUID)`. Exactly one row changes; SQLite integrity checks pass; no corresponding Group row is fabricated; aggregate, WAL, grants, hierarchy, current authorization, hosted Git, and unrelated state remain byte/logically exact. This single composite owner tuple is the only admitted mismatch.

### RESERVATION-MISMATCH-AC-03 — Reach the real completion transaction

One production ready event installs the existing sole recurring subscription and starts cycle 1 immediately. One fresh indexed key-only `LIMIT 1` lookup finds the key. Completion loads the exact retained intent, performs the first fresh current stable-parent authorization, verifies the real compatible JGit repository using only the retained `RepositoryId`, then performs the second fresh current authorization. Both authorizations allow. JGit verification changes no object, ref, file, or metadata. The real SQLite completion port is subscribed exactly once.

### RESERVATION-MISMATCH-AC-04 — Detect the exact mismatch and roll back

Inside one short writer transaction, unchanged production reloads and matches the supplied and retained intent and the exact `RECOVERY_REQUIRED` Repository aggregate, then queries the stable reservation by retained owner ID or exact parent/name. The sole row fails the required `(parent, name, REPOSITORY, retained RepositoryId)` tuple and terminates with typed `OnlineVanillaRepositoryCompletionIntegrityException` reason `COMPLETION_EVIDENCE_MISMATCH`. Acceptance independently proves every other completion fact was exact; the generic reason is not treated as field provenance. The transaction rolls back before aggregate or WAL completion and emits zero completion/READY result.

### RESERVATION-MISMATCH-AC-05 — Preserve the corrupt plan and hosted authority

At cycle-1 quiescence, the corrupt `(GROUP, distinct UUID)` reservation tuple remains exact; aggregate remains `RECOVERY_REQUIRED`; WAL remains `INTENT`, result `RECOVERY_REQUIRED`, revision 1, and null-blocked; creator grants, parent hierarchy, current creation authority, and unrelated SQLite facts remain unchanged. Hosted repository structure, refs, objects, sizes, and bytes remain identical. No replacement identity/key, compensating delete, automatic repair, block marker, retry counter, audit record, event, outbox, queue, legacy/governance row, Git mutation, or other production effect appears.

### RESERVATION-MISMATCH-AC-06 — Report one safe outcome and wait the ordinary delay

The lifecycle contains the non-fatal integrity failure as exactly one sanitized `FAILED_SAFELY` outcome without key, principal, parent, repository ID, name, route, owner tuple, SQL/JDBC, raw path, Git detail, credentials, exception, reason, or stack. Only actual source terminal/quiescence releases the cycle fence; the complete ordinary positive fixed delay begins afterward. There is no immediate retry, mismatch-specific delay, overlap, second subscription, retry/backoff, or persisted failure classification.

### RESERVATION-MISMATCH-AC-07 — Repair only the reservation during the delay

After cycle 1 terminally quiesces and before the full ordinary delay expires, acceptance independently performs one guarded compare-and-set update from the exact corrupt owner tuple back to `(REPOSITORY, retained RepositoryId)`. Exactly one row changes and integrity checks pass. Every other durable and hosted fact is identical to the post-failure snapshot. Production reconciliation performs no reservation write and receives no repair result, key, candidate, timer, or recovery authority from acceptance.

### RESERVATION-MISMATCH-AC-08 — Complete the same identity on the next fresh cycle

Only after the complete ordinary delay, cycle 2 freshly rediscovers the same key, reloads the same intent, allows both current authorization queries, performs a second real compatible JGit verification, and enters the same completion transaction. The now-exact reservation matches. Exactly one atomic commit advances only the same aggregate to `READY` and the same WAL to `COMPLETED`, result `READY`, revision 2. Exactly one post-commit READY result names the original `RepositoryId`; no allocation, begin, reservation insert, grant write, Git mutation, legacy/governance, or duplicate effect occurs.

### RESERVATION-MISMATCH-AC-09 — Observe empty later and prove exact totals

After another full ordinary delay, cycle 3 performs one fresh lookup, observes empty, and leaves the completed state unchanged. Context close prevents cycle 4 and disposes the sole subscription/timer. Exact totals are three lookups, two intent loads, four current authorization queries, two real JGit verifications, two completion subscriptions with one rollback and one commit, one acceptance corruption update, one acceptance repair update, one READY result, and outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, with maximum in-flight one. Production application code neither blocks nor subscribes internally and does not materialize unbounded work.

### RESERVATION-MISMATCH-AC-10 — Supply validation-only evidence and ordered review

Before acceptance edits, current reactor `test-compile` and the narrow named baseline must pass. Preserve the initial fully bound semantic result: GREEN establishes validation-only behavior; any semantic RED requires re-admission before production edits. Run focused `REQ-REPO-014`, named recovery regressions, affected and full reactor, and aggregate Cucumber/javaspec coverage. Prove zero production/POM/schema/configuration change. Synchronize inventory and ARC42/C4; obtain independent pre-promotion PASS; promote only `REQ-REPO-014`; seal the status gate; reconcile documentation; and obtain final independent same-revision PASS.

## Quality constraints

- Exercise exactly one composite reservation-owner mismatch; do not add missing, duplicate, parent, name, owner-type-only, owner-ID-only, aggregate, intent, grant, WAL, or storage variants.
- Construct the fixture through the production begin path plus one guarded acceptance-only update. Do not drop triggers, edit `sqlite_master`, disable foreign keys, replace the schema, or insert a corresponding fake Group.
- Use real file-backed SQLite, real current authorization, real bounded JGit verification, and the existing scheduler/deadline/quiescence fence.
- Compare the post-corruption snapshot with the post-failure snapshot. Do not claim SQLite file-byte equality across deliberate corruption or repair commits.
- Keep the generic typed reason and independently establish mismatch provenance; do not widen production error detail or logs.
- Keep all JDBC, JGit, and filesystem work behind existing bounded schedulers. Acceptance may coordinate but may not become product recovery authority.
- Preserve technical logs without credentials or private paths; reports and counters remain derived evidence only.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove any second mismatch or missing/duplicate row; intent, aggregate, direct-grant, WAL, key, identity, parent/name, storage-address, repository-shape, ref, object, or completion-CAS mismatch; authorization denial or fallback; incompatible, absent, mutating, or failed Git storage; SQLite busy/unavailable, rollback or repair failure; batch mode or multiple candidates; repeated mismatch, deadline, cancellation, fatal/saturation, retry/backoff, or active-close race; abrupt crash, kill, power loss, corrupt shutdown, backup/restore, process/package/container/deployment/HA; residual legacy migration, governance behavior, public REST/HAL/browser/SSH behavior, SLO, broader security, ADR-0017 completion, release, or project completion; or any production repair path, new persistent state, compensation, event sourcing, or transactional outbox.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
