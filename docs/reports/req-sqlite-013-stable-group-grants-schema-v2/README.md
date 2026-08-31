# REQ-SQLITE-013 schema-exactness correction evidence (V2)

This immutable correction bundle records the strict Story BDD refinement RED→GREEN for pre-promotion blocker `RQR-REQ-SQLITE-013-SCHEMA-001`. It supplements, and does not rewrite, the historical [V1 technical bundle](../req-sqlite-013-stable-group-grants/) or [coverage bundle](../req-sqlite-013-stable-group-grants-coverage/).

## Authority boundary

- Base revision: `432fef65b990e5eadc0b07ba9c0c197dcdc3b0df` / tree `e1d9c3d068a7b69222f8bea7a857dcfb1d97b3d1`.
- Baseline: `BL-STABLE-GROUP-PERMISSION-GRANT-MIGRATION-v1`, SHA-256 `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b`, unchanged.
- Refined feature SHA-256: `6d8fa5fe0ecebdc336cb7398c40f0575d5c63d9eb0aedbfe770a2b18ec536813`, unchanged by this correction.
- Historical V1 technical manifest SHA-256: `9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2`.
- Historical coverage manifest SHA-256: `83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff`.
- The independent review verdict was `FAIL_BLOCKING_PRE_PROMOTION` for `RQR-REQ-SQLITE-013-SCHEMA-001`; this bundle records the producer correction, not a replacement independent review.
- `REQ-SQLITE-013` remains source-declared `@not-implemented`. No promotion, Gherkin, baseline, ARC42, C4, README, POM, domain, frontend, dataset, or historical report file was changed.

## Strict chronology

1. The clean base was confirmed at the revision and tree above.
2. The 26-project `test-compile` baseline passed, followed by the eight parent semantic scenarios (8 scenarios, 126 steps).
3. The refined scenario initially had exactly one new undefined step. Acceptance glue and the real file-backed SQLite harness were changed before production; a second dry-run passed 1 scenario and all 60 steps with zero undefined steps.
4. Eight added malformed fixtures were constructed and checked through real `PRAGMA index_xinfo` rows. The full matrix contained 28 independent database copies.
5. Before the production helper changed, the focused scenario failed after 49 passing steps with `MEANINGFUL_PRODUCTION_SCHEMA_EXACTNESS_RED`. The unchanged helper admitted six forbidden legacy/stable `NOCASE`, `RTRIM`, or descending-primary-key metadata shapes. This was neither setup/oracle failure nor unexpected GREEN.
6. The production schema helper was minimally extended to validate both the implicit primary-key index and explicit lookup index through `PRAGMA index_xinfo`. Every key term must have the exact expected column and column ID, `BINARY` collation, ascending order, and `key=1`; expression keys are rejected. Only the exact non-key auxiliary rowid metadata is tolerated. Existing lookup name, SQL, order, non-unique, and non-partial checks remain.
7. The focused scenario passed twice independently: 1 scenario and 60 steps each. All 28 fixtures produced the fixed typed safe failure and exact message, and all 28 pre-attempt snapshots were restored completely, including `index_xinfo` metadata.
8. Parent plus REQ-SQLITE-013 regression passed 9 scenarios and 186 steps. CQRS/SQLite/REST regression passed 6 scenarios and 72 steps. The browser regression passed 1 scenario and 68 steps.
9. Final 26-project test compilation, affected-reactor verification, and full unfiltered verification passed. The full run observed 174 Cucumber scenarios and 2,314 steps.
10. Production scans found `permission_scope` in only the dedicated legacy-source migrator and found zero forbidden reactive bridging calls in affected chains. RefactorKit diagnostics retained only the known unrelated javaspec/JDT classpath limitation and named no changed type.

## Proven schema and rollback boundary

`current_group_permission_grant` remains an Identity-and-Access current-state repository. Namespace Catalog supplies stable Group identity and ancestry through its ACL; SQLite co-location does not transfer ownership and no cross-context foreign key was added.

The exact metadata rule applies to legacy admission, stable admission, migration output, fresh initialization, empty migration, and stable replay. The positive migration/fresh/empty/replay/stable-only/nearest/direct-first paths remain passing. The correction changes neither grant semantics nor reactive orchestration and introduces no serialization, event store, WAL, outbox, queue, or external effect.

For each rejection copy, the rollback oracle includes table SQL, ordered tuples, table and foreign-key metadata, `index_list`, `index_info`, `index_xinfo`, index SQL, Group rows, unrelated SQLite authorities, and hosted Git bytes. Exact pre/post equality proves that rejection performs no guessed repair or partial migration.

## Bundle contents

- `refinement-red.log` and `refinement-red-receipt.json` — sanitized, hash-bound, fully bound production schema-exactness RED.
- `focused-green-run-1.log` and `focused-green-run-2.log` — two sanitized independent 1/60 focused PASS executions.
- `index-xinfo-proof.json` — exact runtime metadata, fixture, auxiliary-rowid, and rollback proof summary.
- `verification-receipt.json` — compact command chronology, counts, architecture boundaries, provenance, and coverage boundary.
- `source-hashes.json` — base and post-edit SHA-256/Git-blob inventory for the three changed existing files plus the unchanged feature boundary.
- `sanitization-report.json` — UTF-8, private-path, credential, control-byte, and JDBC URL scan receipt.
- `manifest.json` and `validate-manifest.py` — exact payload inventory and deterministic source/evidence validator.
- `manifest-validation-1.json` and `manifest-validation-2.json` — two independent validator PASS invocations.

Coverage was not rerun for this correction. No `clean` or coverage command was executed; status is `PENDING_JAVA_COVERAGE_TOOL_RERUN_AFTER_SCHEMA_CORRECTION`. This bundle requests no dataset recording and is not a training artifact.
