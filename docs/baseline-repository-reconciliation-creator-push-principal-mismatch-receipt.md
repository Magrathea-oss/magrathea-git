# Initial requirements baseline — scheduled recovery under creator PUSH-principal mismatch

- Baseline ID: `BL-REPOSITORY-RECONCILIATION-CREATOR-PUSH-PRINCIPAL-MISMATCH-v1`
- Candidate requirement: `REQ-REPO-015`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-010`, `REQ-REPO-014`, `REQ-SQLITE-010`, `REQ-SQLITE-011`
- Parent authority: ADR-0017
- Starting revision: `5a5df6f0fec8cec309df7d3d5023523ff02cf98b`
- Starting tree: `eacfca09f447565140dba25e8f4f1a14fd8033e4`
- Recorded: 2026-09-01
- Status: approved bounded validation-only Story BDD scope; creator direct-grant mismatch recovery evidence absent

## Initial user intent and selected increment

After `REQ-REPO-014` received final independent PASS, the user supplied these bounded continuation instructions:

> next step
>
> riprendi

The required parent baseline initially failed because two existing acceptance observers published partial observations. Those two test-oracle races were corrected without changing production, Gherkin, POM, schema, or configuration; the correction-only milestone received independent PASS at the starting revision. Fresh current admission then passed reactor `test-compile` and the canonical eight-runner semantic baseline exactly once each.

This baseline selects one smallest remaining ADR-0017 mismatch and no negative matrix. One otherwise exact contract-version-1 pending VANILLA recovery plan has exactly two current direct Repository grants for its retained `RepositoryId`. The creator's READ grant remains exact, while the PUSH grant is schema-valid but semantically corrupt because only its `principal_id` is a fresh, distinct canonical UUID rather than the retained creator UUID. Existing scheduled recovery may discover the plan, perform both fresh current parent-authorizations, and verify the real compatible UUID-addressed JGit repository, but its short SQLite completion transaction must reject the non-exact creator grant pair, roll back, emit no READY result, preserve the corrupt recovery plan, and produce one sanitized `FAILED_SAFELY` cycle outcome. After the ordinary delay begins, acceptance independently repairs only that PUSH-grant principal. The next fresh cycle completes the same key and `RepositoryId` exactly once, and a later cycle observes no pending candidate.

This is a validation-only increment. Current production already requires the exact creator READ/PUSH pair before aggregate/WAL completion and contains the existing scheduled failure-containment and recurrence behavior. No production behavior, schema, configuration, Maven build, or Gherkin status may be changed merely to manufacture a RED result.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because durable authorization-state inconsistency detection, real SQLite/JGit collaboration, transactional rollback, externally controlled repair, scheduler containment, non-disclosure, and same-identity completion are resilience and operational-integrity behavior with living-documentation value.

The initial undefined-step dry-run is authoring evidence only. After every step is bound through production collaborators, an immediate semantic GREEN is valid `ALREADY_IMPLEMENTED_VALIDATION_ONLY` evidence. If the first fully bound run instead exposes a production semantic failure, that result must be preserved and the slice re-admitted before any production edit. No direct hand-written JUnit behavior test, artificial failing assertion, javaspec slice, production repair routine, or training dataset applies.

## Architecture admission

Delegated read-only final admission returned `PASS — ALREADY_IMPLEMENTED_VALIDATION_ONLY` in wiki analysis `req-repo-015-creator-push-principal-mismatch-final-admission` (SHA-256 `6ea71a9050dfdad3dff39c6de2cdf8e5f4794438ab174f8a516e80982029dc88`).

- **Namespace Catalog** owns the Repository aggregate, stable sibling reservation, retained creation intent, deterministic discovery, and completion orchestration.
- **Identity and Access** owns current direct Repository grants and current exact-parent creation authority. Namespace Catalog consumes those facts across stable-ID ACL boundaries; SQLite co-location transfers no ownership.
- **Git Repository Service** owns UUID-addressed hosted Git objects, refs, repository shape, and readiness. Compatible verification remains real and read-only.
- **Bootstrap** owns the sole runtime subscription, actual-terminal/quiescence fence, ordinary delay, safe cycle outcome, and shutdown boundary; it owns no grant, repair, candidate, or recovery fact.
- Repository aggregate, stable reservation, and current grants remain current-state persistence. The creation row remains the existing WAL/idempotency/exact-result store. Hosted objects and refs remain Git authority.
- The acceptance-only corruption and inverse repair are guarded compare-and-set fixture controls around the real current-state authority. They are neither product recovery behavior nor an alternative authority.
- No new domain term, aggregate, state, persistence pattern, event, audit store, outbox, queue, table, scheduler, block marker, retry counter, ADR, C4 element, relationship, store, or deployment node is authorized.

Fresh admission at the starting revision reports:

- reactor `test-compile`: PASS, 26/26 projects, raw ephemeral output SHA-256 `b337e1c8be96d3f37ce6478a4daf22d48bed929fa64659fe38b22192ecc14a89`;
- canonical `REQ-REPO-005/010/012/013/014` plus `REQ-SQLITE-010/011/013` baseline: PASS, 8/8 scenarios, 358/358 steps, 1,128 Surefire discoveries with 8 executed and 1,120 skipped, 26/26 projects, raw ephemeral output SHA-256 `52a54149c6d74c857effa2d003df435eab64305aa24de3f9b195b2a0effe7f8f`.

Both commands ran exactly once with no retry.

## Acceptance criteria

### GRANT-MISMATCH-AC-01 — Start from one exact authorized recovery plan

A production begin operation commits one contract-version-1 pending VANILLA creation in a real file-backed SQLite catalog: canonical idempotency key; retained creator principal; stable parent `GroupId`; stable `RepositoryId`; exact name and route; aggregate `RECOVERY_REQUIRED`; WAL `INTENT` revision 1 with null blocked reason; stable reservation owned by `(REPOSITORY, retained RepositoryId)`; exactly creator READ and creator PUSH direct grants; and current exact-parent `REPOSITORY_CREATE` authority. One compatible real bare JGit repository exists only at the UUID-derived hosted location. No legacy or governance state participates. The default/configured-one scheduler path is used.

### GRANT-MISMATCH-AC-02 — Introduce only one schema-valid principal substitution

After production begin and compatible JGit preparation, acceptance validates creator, replacement principal, and `RepositoryId` as canonical UUID text and proves the replacement differs from the creator. While schema, foreign-key, and integrity enforcement remain enabled, one guarded SQLite `UPDATE` changes only the exact creator PUSH row's `principal_id` to that distinct UUID. It neither deletes/reinserts nor uses replacement semantics. Exactly one row changes; total grants remain two; creator READ remains; replacement-principal PUSH replaces only creator PUSH; no destination tuple or principal identity row exists or is fabricated; and SQLite integrity checks pass. RepositoryId, permission values, aggregate, WAL, reservation, hierarchy, current parent-authorization, hosted Git, and unrelated state remain exact. This one field substitution is the only admitted mismatch and is not decomposed into separate missing-plus-extra cases.

### GRANT-MISMATCH-AC-03 — Reach the real completion transaction

One production ready event installs the existing sole recurring subscription and starts cycle 1 immediately. One fresh indexed key-only `LIMIT 1` lookup finds the key. Completion loads the exact retained intent, performs the first fresh current stable-parent authorization, verifies the real compatible JGit repository using only retained `RepositoryId`, and performs the second fresh current authorization. Both authorizations allow. JGit changes no object, ref, file, content, size, or metadata. The real SQLite completion port is subscribed exactly once.

### GRANT-MISMATCH-AC-04 — Detect the exact grant mismatch and roll back

Inside one short writer transaction, unchanged production reloads and matches the supplied and retained intent, exact `RECOVERY_REQUIRED` Repository aggregate, and exact stable reservation. It then queries all direct grants for the retained `RepositoryId` and observes exactly creator READ plus distinct-principal PUSH rather than creator READ plus creator PUSH. Completion terminates with typed `OnlineVanillaRepositoryCompletionIntegrityException` reason `COMPLETION_EVIDENCE_MISMATCH`. Acceptance independently proves every other completion fact exact; the generic reason is not treated as field provenance. The transaction rolls back before aggregate or WAL completion and emits zero completion/READY result.

### GRANT-MISMATCH-AC-05 — Preserve the corrupt plan and hosted authority

At cycle-1 quiescence, the corrupt two-row grant state remains exact; aggregate remains `RECOVERY_REQUIRED`; reservation remains exact; WAL remains `INTENT`, result `RECOVERY_REQUIRED`, revision 1, and null-blocked; parent hierarchy, current creation authority, and unrelated SQLite facts remain unchanged. Hosted repository structure, refs, objects, sizes, and bytes remain identical. No replacement identity/key, compensating delete, automatic grant repair, block marker, retry counter, audit record, event, outbox, queue, legacy/governance row, Git mutation, or other production effect appears.

### GRANT-MISMATCH-AC-06 — Report one safe outcome and wait the ordinary delay

The lifecycle contains the non-fatal integrity failure as exactly one sanitized `FAILED_SAFELY` outcome without key, principal, parent, repository ID, name, route, grant tuple, SQL/JDBC, raw path, Git detail, credentials, exception, reason, stack, source detail, or scheduler internal. Only actual source terminal/quiescence releases the cycle fence; the complete ordinary positive fixed delay begins afterward. There is no immediate retry, mismatch-specific delay, overlap, second subscription, retry/backoff, or persisted failure classification.

### GRANT-MISMATCH-AC-07 — Repair only the PUSH principal during the delay

After cycle 1 terminally quiesces and before the full ordinary delay expires, acceptance independently performs one guarded inverse `UPDATE` from the exact distinct-principal PUSH tuple back to creator PUSH. Exactly one row changes; the destination tuple is absent before repair; total grants remain two; integrity checks pass; and every other durable and hosted fact is identical to the post-failure snapshot. Production reconciliation performs no direct-grant write and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance.

### GRANT-MISMATCH-AC-08 — Complete the same identity on the next fresh cycle

Only after the complete ordinary delay, cycle 2 freshly rediscovers the same key, reloads the same intent, allows both current parent-authorization queries, performs a second real compatible JGit verification, and enters the same completion transaction. The repaired exact creator READ/PUSH pair matches. Exactly one atomic commit advances only the same aggregate to `READY` and the same WAL to `COMPLETED`, result `READY`, revision 2. Exactly one post-commit READY result names the original `RepositoryId`; no allocation, begin, reservation/grant insert, Git mutation, legacy/governance effect, or duplicate completion occurs.

### GRANT-MISMATCH-AC-09 — Observe empty later and prove exact totals

After another full ordinary delay, cycle 3 performs one fresh lookup, observes empty, and leaves completed state unchanged. Context close prevents cycle 4 and disposes the sole subscription/timer. Exact totals are three lookups, two intent loads, four current parent-authorization queries, two real JGit verifications, two completion subscriptions with one rollback and one commit, one acceptance corruption update, one acceptance repair update, one READY result, and outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, with maximum in-flight one. Observer details are fully published before count/latch release. Production application code neither blocks nor subscribes internally and does not materialize unbounded work.

### GRANT-MISMATCH-AC-10 — Supply validation-only evidence and ordered review

Before Gherkin or acceptance edits, current reactor `test-compile` and the canonical named baseline pass. Preserve the initial fully bound semantic result: GREEN establishes validation-only behavior; any semantic RED requires re-admission before production edits. Run focused `REQ-REPO-015`, named recovery regressions, affected and full reactor verification, and aggregate Cucumber/javaspec coverage. Prove zero production/POM/schema/configuration change. Synchronize inventory and ARC42/C4; obtain independent pre-promotion PASS; promote only `REQ-REPO-015`; seal the status gate; reconcile documentation; and obtain final independent same-revision PASS.

## Quality constraints

- Exercise exactly one PUSH-grant principal substitution; do not add missing, extra, duplicate, READ, permission, RepositoryId, both-grant, noncanonical-principal, or principal-lifecycle variants.
- Construct the fixture through production begin plus one guarded acceptance-only `UPDATE`. Do not drop triggers, edit `sqlite_master`, disable enforcement, replace schema, delete/reinsert the grant, use `INSERT OR REPLACE`, or fabricate a principal identity row.
- Use real file-backed SQLite, real current authorization, real bounded JGit verification, and the existing scheduler/deadline/quiescence fence.
- Compare the post-corruption snapshot with the post-failure snapshot. Do not claim SQLite file-byte equality across deliberate corruption or repair commits.
- Keep the generic typed reason and independently establish mismatch provenance; do not widen production error detail or logs.
- Keep all JDBC, JGit, and filesystem work behind existing bounded schedulers. Acceptance may coordinate but may not become product recovery authority.
- Publish all observer details before any count/latch release; do not reintroduce partial-observation races, sleeps, timeout widening, or retry-until-green evidence.
- Preserve technical logs without credentials or private paths; reports and counters remain derived evidence only.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove missing, extra, or duplicate grant rows; creator READ, permission, RepositoryId, both-grant, noncanonical-principal, principal identity/lifecycle, inactive-principal, or downstream push-access behavior; any key, retained-principal, parent/name/kind, intent, aggregate, reservation, creation-WAL, storage-address, repository-shape, ref, object, or completion-CAS mismatch; authorization denial or fallback; incompatible, absent, mutating, or failed Git storage; unavailable/corrupt SQLite, corruption-update or repair-CAS zero-row/multi-row/contention/rollback/failure; batch mode or multiple candidates; repeated mismatch, timeout, cancellation, fatal/saturation, retry/backoff, load/capacity, or active-close race; abrupt crash, kill, power loss, corrupt shutdown, backup/restore, process/package/container/deployment/HA; residual legacy migration, governance behavior, public REST/HAL/browser/SSH behavior, SLO, broader security, ADR-0017 completion, release, or project completion; or any production repair path, new persistent state, compensation, event sourcing, aggregate event store, transactional outbox, audit store, or queue.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
