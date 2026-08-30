# REQ-SQLITE-013 stable Group grants evidence

This immutable technical bundle records the Story BDD RED→GREEN implementation boundary for `REQ-SQLITE-013` without changing or promoting the Gherkin status.

## Authority boundary

- Baseline: `BL-STABLE-GROUP-PERMISSION-GRANT-MIGRATION-v1`, SHA-256 `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b`.
- Base revision: `e994e704284b079242eed5653100d719b1e202b0` / tree `495b293c26d5bf6f2dadd8744784457221e738fd`.
- Feature SHA-256: `b3cb18a234356795b0b3d0a92e92597f3190bf531e3f503badbfbb7723e5b3df`.
- Declared status remains `@not-implemented`; no promotion, inventory, ARC42, C4, README, baseline, POM, domain, frontend, or dataset artifact was changed.
- The bundle is verification evidence only. It is never migration authority, authorization evidence, recovery state, or a training dataset.

## Chronology

1. The 26-project `test-compile` baseline passed.
2. The pinned REQ-SQLITE-010, REQ-NS-002/003, REQ-WEB-027, and REQ-REPO-001/002/003/006 baseline passed: 8 scenarios and 126 steps.
3. A dedicated REQ-SQLITE-013 runner, glue, and real file-backed SQLite harness bound all 59 concrete Cucumber steps with zero undefined steps.
4. Before production edits, the selected scenario failed meaningfully after 13 passing steps because production retained `permission_scope`, its `namespace_group(path)` foreign key, and route-keyed inherited authorization.
5. GREEN replaced the current Group-grant fact and command/query ports with stable `GroupId`, added exact point and nearest-ancestor queries, resolved compatibility routes exactly once, and preserved direct Repository READ precedence in one SQLite snapshot.
6. A dedicated helper now admits only absent, exact legacy, or exact stable grant shapes. It creates fresh stable schema directly, validates stable replay without tuple-changing DML, and performs an exact binary route-to-GroupId transactional rebuild with count and bidirectional set proofs.
7. The complete twenty-fixture rejection matrix passed independently with typed sanitized failures and complete rollback.
8. Two separate focused executions passed: 1 scenario and 59 steps each.
9. Parent plus REQ-SQLITE-013 regression passed: 9 scenarios and 185 steps. CQRS/SQLite/REST regressions passed: 6 scenarios and 72 steps. REQ-WEB-003 passed: 1 scenario and 68 steps.
10. Final 26-project test compilation, affected-reactor verification, and full unfiltered reactor verification passed. The full run observed 174 Cucumber scenarios and 2,313 steps.
11. RefactorKit diagnostics remained red only because of the existing javaspec/JDT classpath limitation and named no changed REQ-SQLITE-013 type.

## Proven boundaries

- `current_group_permission_grant` is a current-state repository, not an event store, WAL, audit store, outbox, queue, immutable document store, or projection.
- Stable shape: `(principal_id, group_id, permission)`, exact composite primary key, CREATE/READ-only CHECK, zero foreign keys, and one non-unique `(group_id, permission, principal_id)` lookup index.
- Identity and Access retains grant ownership; Namespace Catalog supplies stable Group identity and ancestry through the co-located ACL.
- No current writer, port, point query, nearest query, repository-creation authorization, or repository-detail authorization uses a route key.
- No production application chain added blocking, internal subscription, future waiting, or unbounded materialization.

## Files

- `fully-bound-red.log` and `fully-bound-red-receipt.json` — path-sanitized, hash-bound meaningful RED evidence.
- `focused-green-run-1.log` and `focused-green-run-2.log` — independent path-sanitized focused PASS executions.
- `verification-receipt.json` — compact verification, migration, rollback, architecture, provenance, and coverage-boundary receipt.
- `source-hashes.json` — pre-edit and post-edit hashes for every changed production and acceptance source.
- `sanitization-report.json` — private-path, credential, control-byte, and JDBC URL scan receipt.
- `manifest.json` — exact byte, line, and SHA-256 inventory.
- `validate-manifest.py` — deterministic bundle and source-hash validator.
- `manifest-validation-1.json` and `manifest-validation-2.json` — two independent PASS invocations.

Coverage remains `PENDING_JAVA_COVERAGE_TOOL`; no `clean` or coverage command was run.
