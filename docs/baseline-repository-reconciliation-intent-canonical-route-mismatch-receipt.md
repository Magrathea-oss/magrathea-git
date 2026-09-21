# Initial requirements baseline — scheduled recovery under intent canonical-route mismatch

- Baseline ID: `BL-REPOSITORY-RECONCILIATION-INTENT-CANONICAL-ROUTE-MISMATCH-v1`
- Candidate requirement: `REQ-REPO-016`
- Parent requirements: `REQ-REPO-005`, `REQ-REPO-010`, `REQ-REPO-012`, `REQ-REPO-013`, `REQ-REPO-014`, `REQ-REPO-015`, `REQ-SQLITE-010`, `REQ-SQLITE-011`, `REQ-SQLITE-013`
- Parent authority: ADR-0017
- Starting revision: `c87bf951cda882479c020501272a025d1c1312c5`
- Starting tree: `d7c66407bc785fbe4096260a9cfdc56980091219`
- Recorded: 2026-09-21
- Status: approved bounded Story BDD scope with one production integrity gap; canonical-route re-derivation evidence absent

## Initial user intent and selected increment

After the documentation self-consistency pass produced the clean starting revision, the user directed a bounded continuation on `REQ-REPO-016` through javaspec-driven domain modeling: express the canonical Repository route as a domain rule (parent group route plus repository name), delegate the adapters to that rule, add the completion-transaction protection, and run the requirement's end-to-end acceptance scenario.

This baseline selects one smallest remaining ADR-0017 mismatch and no negative matrix. One otherwise exact contract-version-1 pending VANILLA recovery plan retains its begin-time canonical-route snapshot `engineering/recovery/gentle-bay`, while the protected parent group catalog row drifts to a different schema-valid canonical route `engineering/legacy`. The aggregate, reservation, creator direct grants, retained intent, and hosted Git authority remain exact. Existing scheduled recovery may discover the plan, perform both fresh current parent-authorizations, and verify the real compatible UUID-addressed JGit repository, but its short SQLite completion transaction must re-derive the canonical route from the current authoritative parent group route plus the repository name, detect the mismatch against the persisted intent snapshot, roll back, emit no READY result, preserve the recovery plan, and produce one sanitized `FAILED_SAFELY` cycle outcome. After the ordinary delay begins, acceptance independently repairs only that parent group route. The next fresh cycle completes the same key and `RepositoryId` exactly once, and a later cycle observes no pending candidate.

Unlike `REQ-REPO-015`, this is not an `ALREADY_IMPLEMENTED_VALIDATION_ONLY` increment. The completion transaction today never re-derives the canonical route against the current parent group route, so the first fully bound run must expose a production integrity gap and receive a meaningful RED before any production behavior change.

## Mechanism re-authorization

The initial axis — substituting the creation WAL `canonical_route` — was withdrawn during the schema-consistency check before any production change. The WAL route is the retained intent's authoritative begin-time snapshot; corrupting it would falsify the retained intent rather than expose the missing re-derivation, and it would contradict the requirement's own premise of intent-versus-current-parent drift with an exact retained intent. The re-authorized axis drifts the protected parent group catalog route while the retained intent keeps its begin-time snapshot. The user approved this axis explicitly; the approved history below records it without replacing this initial receipt.

## Behavior classification and trajectory

This is **Story BDD with Cucumber** because durable namespace-route drift detection, real SQLite/JGit collaboration, transactional rollback, externally controlled repair, scheduler containment, non-disclosure, and same-identity completion are resilience and operational-integrity behavior with living-documentation value.

The canonical route derivation itself is **pure-domain behavior** and is expressed through a javaspec subject: `RepositoryRoute` as a value object owned by `namespace-catalog-domain`, constructed from the current authoritative parent `GroupRoute` plus `RepositoryName`, with `canonicalPath()` as the single derivation. The creation begin transaction and the completion transaction both delegate to that rule instead of each assembling route text.

The initial undefined-step dry-run is authoring evidence only. The first fully bound run must produce a genuine semantic RED proving the absent re-derivation guard; only then may the smallest coherent GREEN change land. No direct hand-written JUnit behavior test, artificial failing assertion, production repair routine, or training dataset applies.

## Architecture admission

- **Namespace Catalog** owns the Repository aggregate, stable sibling reservation, retained creation intent, canonical route derivation, deterministic discovery, and completion orchestration.
- **Identity and Access** owns current direct Repository grants and current exact-parent creation authority; Namespace Catalog consumes those facts across stable-ID ACL boundaries.
- **Git Repository Service** owns UUID-addressed hosted Git objects, refs, repository shape, and readiness; compatible verification remains real and read-only.
- **Bootstrap** owns the sole runtime subscription, actual-terminal/quiescence fence, ordinary delay, safe cycle outcome, and shutdown boundary; it owns no route, repair, candidate, or recovery fact.
- `RepositoryRoute` is classified as a value object: identity is the canonical path text, invariants are the parent route plus repository name composition rules, consistency boundary is the enclosing Repository aggregate, and it has no lifecycle of its own. Aggregate roots remain final classes with invariant-preserving behavior; records remain the default for values.
- The namespace group catalog row remains the current-state parent-route authority; the creation row remains the existing WAL/idempotency/exact-result store. These mechanisms are not interchangeable, and no event-sourcing, outbox, audit-evidence, or projection mechanism is introduced.
- The acceptance-only parent-route corruption and inverse repair are guarded compare-and-set fixture controls around the real current-state authority. They are neither product recovery behavior nor an alternative authority.
- The authorized production change is exactly: the `RepositoryRoute` domain rule, the begin-transaction delegation to that rule, and the completion-transaction re-derivation guard. No new port, store, table, column, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, scheduler, C4 element, relationship, or deployment node is authorized.

## Acceptance criteria

### ROUTE-MISMATCH-AC-01 — Start from one exact authorized recovery plan

A production begin operation commits one contract-version-1 pending VANILLA creation in a real file-backed SQLite catalog: canonical idempotency key; retained creator principal; stable parent `GroupId` `7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b` at canonical route `engineering/recovery`; stable `RepositoryId` `3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8`; exact name `gentle-bay`; canonical-route snapshot `engineering/recovery/gentle-bay`; aggregate `RECOVERY_REQUIRED`; WAL `INTENT` revision 1 with null blocked reason; stable reservation owned by `(REPOSITORY, retained RepositoryId)`; exactly creator READ and creator PUSH direct grants; and current exact-parent `REPOSITORY_CREATE` authority. One compatible real bare format-version-1 reftable JGit repository exists only at the URL-safe Base64-without-padding UUID-derived location. The default/configured-one `REQ-REPO-010` scheduler path is used. No legacy or governance state participates.

### ROUTE-MISMATCH-AC-02 — Introduce only one schema-valid parent-route drift

After production begin and compatible JGit preparation, and while schema, foreign-key, and integrity enforcement remain enabled, one guarded acceptance-only `UPDATE` changes only the parent group catalog row's `canonical_route` from `engineering/recovery` to schema-valid `engineering/legacy`. Exactly one row changes. The creation WAL row, retained `INTENT`, `RECOVERY_REQUIRED` result, revision 1, canonical-route snapshot, aggregate, reservation, and both direct grants remain byte-exact. No repository, reservation, or grant row changes and no other group or catalog row or value changes. The corrupt quiescent snapshot `C0` differs logically from the pre-corruption snapshot `B0` only by that substitution, and SQLite integrity checks pass. This one parent-route drift is the only admitted mismatch; it is not decomposed into WAL-field, repository-name, storage-address, or route-derivation variants.

### ROUTE-MISMATCH-AC-03 — Reach the real completion transaction

One production ready event installs the existing sole recurring subscription and starts cycle 1 immediately through a fresh subscription to the existing cold `Mono` with 0..1 candidate and 0..1 result. One fresh indexed deterministic `LIMIT 1` key-only lookup finds canonical key `c3d6…`. Completion loads the exact retained revision-1 intent once rather than from fixture, observer, or scheduler memory, performs the first fresh current stable-parent authorization, verifies the real compatible JGit repository using only the retained `RepositoryId` without changing any object, ref, file, content, size, or metadata, and performs a second distinct fresh current authorization. Both authorizations return `ALLOW`. The real SQLite completion port is subscribed exactly once.

### ROUTE-MISMATCH-AC-04 — Re-derive the canonical route and fail closed

Inside one short writer transaction, unchanged production reloads and exactly matches the supplied and retained intent, the retained `RECOVERY_REQUIRED` Repository aggregate, and the exact stable reservation before any DML. It then re-derives the canonical route from the current authoritative parent group route `engineering/legacy` plus repository name `gentle-bay` through the `RepositoryRoute` domain rule and compares it with the persisted intent canonical route `engineering/recovery/gentle-bay`. The mismatch terminates with typed `OnlineVanillaRepositoryCompletionIntegrityException` reason `COMPLETION_EVIDENCE_MISMATCH`, with acceptance independently proving the parent-route drift as the sole cause. The transaction rolls back before aggregate or creation-WAL completion, commits no durable change, and emits zero completion or READY result.

### ROUTE-MISMATCH-AC-05 — Preserve the recovery plan and hosted authority

At cycle-1 quiescence, snapshot `F1` retains exactly the corrupt recovery plan and is logically identical to `C0`, with SQLite main-file bytes equal to `C0` after quiescence and complete hosted-tree relative paths, types, lengths, and SHA-256 values equal to `B0` and `C0`. No replacement identity or key, compensating delete, automatic route repair, block marker, retry counter, denial or audit record, event, outbox, queue item, legacy or governance row, Git mutation, or other production effect appears.

### ROUTE-MISMATCH-AC-06 — Report one safe outcome and wait the ordinary delay

Only after cycle 1's real cold source terminates with `onError` and reaches actual quiescence does the lifecycle emit exactly one sanitized `FAILED_SAFELY` outcome that discloses no idempotency key, principal, parent `GroupId`, `RepositoryId`, repository name, route, grant tuple, SQL/JDBC text, raw path, Git detail, credential, exception, reason, stack, source detail, or scheduler internal. That actual terminal and quiescence boundary starts the complete ordinary positive `PT3S` fixed delay, with no immediate retry, mismatch-specific delay, overlap, second subscription, retry, or backoff.

### ROUTE-MISMATCH-AC-07 — Repair only the parent route during the delay

After cycle 1 has actually quiesced and before that full ordinary delay expires, acceptance independently proves the authoritative derived route `engineering/recovery/gentle-bay` and performs one guarded inverse `UPDATE` restoring the parent group `canonical_route` to `engineering/recovery`. Exactly one row changes; enforcement remains enabled; integrity checks pass; and the quiescent repaired snapshot differs from `F1` only by that parent-route restoration. Production reconciliation performs zero parent-route writes and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance.

### ROUTE-MISMATCH-AC-08 — Complete the same identity on the next fresh cycle

Only after the complete ordinary delay, cycle 2 freshly rediscovers the same key, reloads the same retained revision-1 intent, performs two distinct fresh current point queries for the same exact principal, stable parent `GroupId`, and `REPOSITORY_CREATE` tuple with both returning `ALLOW`, performs a second real compatible JGit verification, and enters the same completion transaction subscribed exactly once. The re-derived canonical route now matches the persisted intent route. Exactly one atomic commit advances only the same aggregate to `READY` and the same WAL to `COMPLETED` with result `READY` at revision 2 while the restored parent route, reservation, and grants remain exact. No completion result is emitted before commit; only after commit does exactly one READY result name the original `RepositoryId`.

### ROUTE-MISMATCH-AC-09 — Observe empty later and prove exact totals

After another complete `PT3S` ordinary delay from cycle 2's actual terminal and quiescence boundary, cycle 3 freshly subscribes, performs one indexed `LIMIT 1` lookup, observes empty, and emits one sanitized `EMPTY` outcome with zero candidate, intent load, authorization, JGit verification, completion subscription, or durable write. Snapshot `E3` is logically and SQLite-main-file byte-identical to `C2` and its complete hosted tree remains identical to `B0`. Context close during the following ordinary delay prevents cycle 4 and disposes the sole outer subscription and timer. Exact totals are three fresh indexed lookup subscriptions, two exact intent loads, four fresh current authorization queries, two real compatible JGit verifications, two real SQLite completion subscriptions with one rollback then one atomic commit, one acceptance-only parent-route drift, one acceptance-only guarded parent-route repair, zero production parent-route repair writes, one committed and emitted READY result, and outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, with one outer recurring subscription and maximum in-flight one.

### ROUTE-MISMATCH-AC-10 — Supply validation-only evidence and ordered review

Before Gherkin or acceptance edits, current reactor `test-compile` and the canonical named baseline pass. Preserve the meaningful semantic RED that proves the absent re-derivation guard. Run focused `REQ-REPO-016`, the named recovery regressions, affected and full reactor verification, and aggregate Cucumber/javaspec coverage. Prove no production change beyond the approved re-derivation guard delegating to `RepositoryRoute.forRepositoryName` and the begin-transaction delegation to that same domain rule. Synchronize inventory and ARC42/C4 including the planned view `ScheduledVanillaReconciliationIntentCanonicalRouteMismatch`; obtain independent pre-promotion PASS; promote only `REQ-REPO-016`; seal the status transition; reconcile documentation; and obtain final independent same-revision PASS.

## Quality constraints

- Exercise exactly one parent group route drift; do not add WAL-field, repository-name, storage-address, route-derivation, missing, extra, duplicate, or second-mismatch variants.
- Construct the fixture through production begin plus one guarded acceptance-only `UPDATE`. Do not drop triggers, edit `sqlite_master`, disable enforcement, replace schema, delete and reinsert the group row, or fabricate a parent identity row.
- Use real file-backed SQLite, real current authorization, real bounded JGit verification, and the existing scheduler/deadline/quiescence fence.
- Derive the canonical route only through the `RepositoryRoute` domain rule; do not reassemble route text inside an adapter, and do not widen the completion error detail.
- Compare the post-corruption snapshot with the post-failure snapshot; do not claim SQLite file-byte equality across deliberate corruption or repair commits.
- Keep all JDBC, JGit, and filesystem work behind existing bounded schedulers. Acceptance may coordinate but may not become product recovery authority.
- Publish all observer details before any count/latch release; do not reintroduce partial-observation races, sleeps, timeout widening, or retry-until-green evidence.
- Suite step definitions must not embed quoted literals inside `@When`/`@Then` patterns; all quoted values remain `{string}` placeholders validated against constants.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove WAL `canonical_route`, repository-name, storage-address, or route-derivation changes; any second mismatch; any missing, extra, or duplicate group, repository, reservation, intent, aggregate, or grant row; any parent, name, kind, `RepositoryId`, intent, aggregate, reservation, direct-grant, creation-WAL, storage-address, repository-shape, ref, object, or completion-CAS mismatch or corruption; authorization denial or fallback; incompatible, absent, mutating, or failed Git storage; unavailable or failed SQLite storage; corruption-update or repair-CAS zero-row, multi-row, contention, rollback, or failure variants; repeated mismatch; production repair; compensation; new persistent failure state; replacement recovery authority; batch mode or multiple candidates; timeout, cancellation, fatal or saturation behavior, retry or backoff, load or capacity, or active-close race; abrupt crash, kill, power loss, corrupt shutdown, backup or restore; process, package, container, deployment, multi-node, or HA behavior; public REST, HAL, browser, or SSH behavior; residual legacy migration or governance behavior; SLO or broader security behavior; ADR-0017 completion, release, or project completion; or event sourcing, aggregate event store, transactional outbox, audit-evidence store, or queue.

## Approved change history

- 2026-09-21 — the corruption axis was re-authorized from a creation WAL `canonical_route` substitution to protected parent group route drift in `namespace_group_catalog`, with the retained intent keeping its begin-time canonical-route snapshot. The user approved this axis explicitly after the schema-consistency check reported the initial axis as semantically falsifying the retained intent. The scenario, step definitions, and harness were rewritten to the approved axis before any production behavior change.
