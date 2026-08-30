# Initial requirements baseline — stable GroupId permission-grant migration

- Baseline ID: `BL-STABLE-GROUP-PERMISSION-GRANT-MIGRATION-v1`
- Candidate requirement: `REQ-SQLITE-013`
- Parent requirements: `REQ-NS-002`, `REQ-NS-003`, `REQ-SQLITE-010`, `REQ-WEB-027`
- Parent authority: ADR-0017
- Starting revision: `c874a837b7c9e581db7d0a12ac306fd072262d04`
- Starting tree: `fcce6a1de4c4ac63804ef8e517d065a9246ed184`
- Recorded: 2026-08-30
- Status: approved bounded Story BDD scope; stable-GroupId current-grant migration absent

## Initial user intent and selected increment

After `REQ-REPO-011` received final independent PASS, the remaining ADR-0017 gaps included residual legacy authority and replacement of route-keyed inherited Group grants. The user supplied the bounded verbatim instruction:

> procedi next step

This baseline selects the smallest coherent migration increment: rebuild `current_group_permission_grant` from its legacy canonical-route key `permission_scope` to stable `group_id`, backfilling every current positive grant only through one exact route-to-`GroupId` mapping. Current command/query contracts then use stable `GroupId` for new grants and nearest-ancestor selection. Existing positive authorization semantics remain unchanged: direct Repository READ still precedes the nearest inherited Group READ, and repository creation still selects the nearest positive Group CREATE grant. Routes remain resolution and response-projection data, never grant identity.

This slice removes only the route key from current Group-grant persistence and current grant lookup. It does not remove every legacy table or compatibility read, introduce deny/override semantics, or complete the broader ADR-0017 cutover.

## Behavior classification and RED trajectory

This is **Story BDD with Cucumber** because forward schema migration, exact data preservation, rollback, stable-identity authorization, inherited-grant precedence, compatibility boundaries, and failure safety are security- and operations-relevant living documentation.

Before production edits, all steps must be fully bound against real file-backed SQLite and production application/adapter contracts. Meaningful RED must show that the current production schema and query still retain `permission_scope`, its foreign key to `namespace_group(path)`, and route-based inherited-grant joins. Undefined glue, a schema-only smoke assertion, or a test oracle defect is not production RED. No direct hand-written JUnit behavior test or javaspec dataset applies.

## Architecture assumptions to admit

- **Identity and Access authority:** current positive Group grants are Identity and Access current state. Stable `GroupId` is the Namespace Catalog published identity carried through the existing ACL/protocol boundary. The current co-located SQLite implementation does not transfer grant ownership to Namespace Catalog.
- **Namespace Catalog authority:** owns `GroupId`, current parent links, canonical route projection, and route-to-stable-ID resolution. It does not infer permission from a route.
- **Persistence pattern:** `current_group_permission_grant` remains a current-state grant table. This is a forward schema rebuild, not an event store, WAL, audit store, outbox, projection worker, or queue.
- **Cross-context foreign key:** the rebuilt grant table must not depend on legacy `namespace_group(path)` or another Namespace Catalog row through a physical foreign key. Stable IDs are opaque authority references at this boundary, matching the accepted direct Repository-grant migration pattern.
- **Reactive boundary:** JDBC migration and query work remains on the existing bounded SQLite scheduler. Application code neither blocks nor subscribes.
- **No new policy:** the only admitted permissions remain `REPOSITORY_CREATE` and `REPOSITORY_READ`; only current positive direct/ancestor grants participate. No deny, override, role, visibility, administrator fallback, history, cache, or policy language is introduced.

## Acceptance criteria

### GROUP-GRANT-AC-01 — Start from one exact legacy grant schema and stable group mapping

A real file-backed pre-migration SQLite catalog contains the exact legacy table:

- columns `principal_id`, `permission_scope`, and `permission`, all `NOT NULL`;
- primary key `(principal_id, permission_scope, permission)`;
- permission `CHECK` closed to `REPOSITORY_CREATE` and `REPOSITORY_READ`;
- one foreign key from `permission_scope` to legacy `namespace_group(path)`;
- non-unique lookup index ordered `(permission_scope, permission, principal_id)`.

Legacy group routes `engineering`, `engineering/platform`, and `engineering/platform/security` map one-to-one to distinct stable `GroupId` rows whose parent chain and canonical routes agree. The table contains exact grants inserted in a non-sorted order, including READ grants at multiple ancestor depths and one CREATE grant. Direct Repository grants, catalog rows, reservations, WAL rows, and Git state are captured separately and remain outside the rebuilt table.

### GROUP-GRANT-AC-02 — Backfill every grant through one exact route-to-ID mapping

The production migration validates from one coherent SQLite transaction that every distinct legacy `permission_scope` maps to exactly one `namespace_group_catalog.group_id` by exact canonical route. It creates no ID and derives no ID from route text. It copies every semantic tuple exactly once as `(principal_id, mapped group_id, permission)`. Count equality and bidirectional set comparison must prove no missing, duplicate, merged, or invented grant before the old table is removed.

### GROUP-GRANT-AC-03 — Install the exact stable current-state shape

After commit, `current_group_permission_grant` contains exactly:

- `principal_id TEXT NOT NULL`;
- `group_id TEXT NOT NULL`;
- `permission TEXT NOT NULL` with the unchanged closed two-value `CHECK`;
- primary key `(principal_id, group_id, permission)`;
- no foreign key to `namespace_group`, `namespace_group_catalog`, or another cross-context table;
- one non-unique stable lookup index ordered `(group_id, permission, principal_id)`.

SQLite foreign keys remain enabled, `foreign_key_check` and `integrity_check` pass, and no migration table or obsolete route-keyed grant index remains.

### GROUP-GRANT-AC-04 — Preserve source state and unrelated authorities

Every migrated principal, permission, and mapped stable `GroupId` is exact. Legacy `namespace_group` rows and current `namespace_group_catalog` rows remain byte-for-byte logically unchanged. Repository aggregates, legacy repository projections, reservations, direct Repository grants, creation WAL, provisioning/governance metadata, Git objects/refs, credentials, SSH keys, and audit data receive zero inserts, updates, or deletes. The migration emits no domain event and performs no authorization decision.

### GROUP-GRANT-AC-05 — Write and read an authoritative-only stable Group grant

A fourth current Group exists only in `namespace_group_catalog`, with stable `GroupId`, parent link, slug, and canonical route, and has no matching legacy `namespace_group` row. The production current Group-permission command stores READ and CREATE grants for that Group using only its `GroupId`. The production current query reads the exact permissions by the same stable ID. No legacy route row or path-keyed grant is fabricated.

### GROUP-GRANT-AC-06 — Select the nearest inherited stable GroupId

For a target stable descendant GroupId, a principal with READ grants on both root and nearer ancestor receives the nearer ancestor `GroupId`. The lookup recursively follows current stable `parent_group_id` links and joins grants only by `group_id`; canonical route is not a comparison key. Empty grant state emits empty. Repository detail authorization continues to evaluate a direct Repository READ first, then the nearest inherited Group READ from one coherent SQLite snapshot, and exposes no provenance publicly. Repository-creation authorization resolves its inbound canonical Group route to one stable target `GroupId` before the current grant query.

### GROUP-GRANT-AC-07 — Fail closed and roll back ambiguous or unmapped sources

Two migration failures are evaluated independently against fresh pre-migration copies:

1. a valid legacy route-scoped grant has no stable Group row with that exact canonical route;
2. a valid legacy route-scoped grant maps to two stable Group rows claiming the same canonical route.

Each migration terminates with a sanitized typed migration failure before exposing a usable stable grant table. The original route-keyed table SQL, tuples, foreign key, primary key, lookup index, legacy/stable Group rows, and unrelated authorities remain identical; no temporary table, stable partial copy, generated ID, fallback route, or retry is retained.

### GROUP-GRANT-AC-08 — Replay idempotently and create fresh databases in stable form

Reapplying schema migration to an already migrated file performs no tuple-changing DML and leaves the stable table/index/schema identical. A fresh database creates the stable `group_id` shape directly and never creates the route-keyed grant schema as an intermediate authority. An unexpected third schema shape, unexpected foreign key, column, primary key, permission check, or index fails closed rather than being guessed or rebuilt.

### GROUP-GRANT-AC-09 — Preserve bounded reactive and disclosure boundaries

Migration, stable writes, and queries use short JDBC transactions on the existing bounded SQLite scheduler. Production application chains contain no `block`, `blockLast`, internal `subscribe`, `Future.get`, or unbounded materialization. Errors expose only a stable migration category and no principal, route, GroupId, permission tuple, SQL, schema text, JDBC URL, or database path. Test receipts may contain bounded fixture labels and counts but never become authorization or migration authority.

### GROUP-GRANT-AC-10 — Supply current evidence and ordered review

Before production edits, reactor `test-compile` and the narrow `REQ-SQLITE-010`, `REQ-NS-002/003`, `REQ-WEB-027`, repository creation, browsing, and ref-discovery semantic baseline must pass. Preserve the fully bound meaningful route-key RED before production edits and before any clean/coverage run. After GREEN, run focused `REQ-SQLITE-013`, affected authorization/migration regressions, test compilation, affected and full reactor verification, and aggregate Cucumber/javaspec coverage. Synchronize inventory and ARC42/C4; obtain independent pre-promotion PASS, promote only `REQ-SQLITE-013`, reconcile documentation, and obtain a final same-revision PASS.

## Quality constraints

- Use Java 21 constructs only where they naturally clarify immutable stable-ID protocol values and migration validation.
- Perform one transactional forward rebuild with complete rollback; no per-row autocommit migration.
- Validate the exact legacy shape before migration and the exact stable shape after migration.
- Require one and only one stable route mapping for every legacy permission scope.
- Preserve every semantic tuple and reject collisions rather than relying on `INSERT OR IGNORE`.
- Keep stable current command/query ports typed with `GroupId`; do not retain a production route-keyed grant writer.
- Resolve any compatibility route to `GroupId` before permission lookup.
- Keep direct Repository grants separate and preserve direct-before-inherited precedence.
- Keep current positive-grant semantics unchanged.
- Do not add physical cross-context foreign keys, event sourcing, outbox, queue, audit semantics, or compensating writes.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Explicit exclusions

This slice does not authorize or prove:

- removal of `namespace_group`, `catalog_repository`, route-keyed sibling reservations, provisioning rows, or every legacy compatibility read;
- automatic assignment/backfill of missing stable GroupIds or remediation of ambiguous routes;
- group rename, move, delete, redirect, mutable canonical routes, or route-history semantics;
- deny grants, override precedence, roles, teams, visibility, administrator fallback, revocation history, audit history, or permission caching;
- route-keyed legacy grant dual-write or a long-running mixed-schema deployment;
- cross-process migration concurrency, crash/power-loss at every DDL point, backup/restore rehearsal, online schema migration, or zero-downtime rollout;
- multi-node Identity and Access ownership, HA, external database, or distributed transactions;
- changes to direct Repository-grant semantics, SSH authorization, online creation recovery, governed repository policy, or Git storage;
- public REST/HAL/browser behavior, packaged/container/deployed migration, live sockets, security penetration testing, SLOs, or release completion;
- completion of ADR-0017 or the v0.1 release.

## Approved change history

No change to this baseline has been approved at creation time. Any later scope change requires explicit user approval and must be recorded without replacing this initial receipt.
