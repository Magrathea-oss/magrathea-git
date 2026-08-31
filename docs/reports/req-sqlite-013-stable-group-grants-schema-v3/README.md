# REQ-SQLITE-013 exact permission-constraint correction evidence (V3)

This immutable Story BDD bundle records the fully bound RED→GREEN correction for pre-promotion blocker `RQR-REQ-SQLITE-013-SCHEMA-002`. It supplements, and does not rewrite, the historical [V1 technical bundle](../req-sqlite-013-stable-group-grants/), [V2 schema-exactness bundle](../req-sqlite-013-stable-group-grants-schema-v2/), [V1 coverage bundle](../req-sqlite-013-stable-group-grants-coverage/), or [V2 coverage bundle](../req-sqlite-013-stable-group-grants-coverage-v2/).

## Authority boundary

- Clean base revision: `024ce95546b89844616b28aba057f6d676dff7f7` / tree `c606db41acca2abd3e2464cff09cc39a8ce6b9dc`.
- Baseline: `BL-STABLE-GROUP-PERMISSION-GRANT-MIGRATION-v1`, SHA-256 `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b`, unchanged.
- Feature SHA-256: `328546f7dc1349b0c1b30b2b694585fd55e928614ce945e9435649c78a0b2dec`, unchanged by this correction.
- Historical V1 technical manifest SHA-256: `9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2`.
- Historical V2 schema manifest SHA-256: `a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3`; its production source revision remains `a89afe269446eadfff4e0177df722c1fa65ce763`.
- Historical V2 coverage manifest SHA-256: `7a3647df7595e059bad1f68d32c58dc96cb916fddd9b9751342d794a87d97195`.
- The second independent review verdict supplied to this producer was `FAIL_BLOCKING_PRE_PROMOTION` for `RQR-REQ-SQLITE-013-SCHEMA-002`. No repository-local review artifact was supplied, so this bundle records the finding identifier and verdict without inventing a path or hash.
- `REQ-SQLITE-013` remains source-declared `@not-implemented`. This bundle is correction evidence only; it performs no promotion.
- No Gherkin, status, baseline, ARC42, C4, root README, POM, domain, frontend, dataset, historical report, or coverage file changed.

## Strict RED→GREEN chronology

1. The exact clean base commit/tree and clean status were confirmed.
2. Before acceptance or production changes, the 26-project `test-compile` baseline passed and the eight parent semantic scenarios passed with 126 steps.
3. The focused dry-run reproduced exactly one undefined new assertion: 1 scenario, 61 executable steps, and 1 undefined step.
4. Only the REQ-SQLITE-013 glue and real SQLite harness changed. A second dry-run then passed 1 scenario and all 61 steps with zero undefined steps while the production schema helper retained SHA-256 `b91891d338e3a4208028d202d3923def5e2ac40c447ecc416af28df8419d8380`.
5. The acceptance harness created a twenty-ninth independent fixture: an otherwise exact empty stable table with the admitted two-value permission check plus `CHECK(length(permission) = 15)`. Real SQLite integrity checks passed. A behavioral oracle, independent of production SQL-text matching, admitted `REPOSITORY_READ` and rejected `REPOSITORY_CREATE` in isolated work that was always rolled back and proved byte/logical snapshot equality.
6. Before any production edit, the focused scenario produced `MEANINGFUL_PRODUCTION_EXACT_PERMISSION_CONSTRAINT_RED`: the current helper admitted that restrictive stable table. The RED had 50 passing steps before the single failed step, 10 skipped steps, zero undefined steps, and no setup/oracle failure.
7. The production helper replaced permissive permission-predicate substring/count admission with state-specific normalized whole-table-definition equality against fixed canonical legacy and stable DDL constants. Existing `table_xinfo`, foreign-key, table-policy, `index_list`, `index_info`, `index_xinfo`, exact lookup-index SQL, trigger/residue, foreign-key-check, and integrity-check defenses remain.
8. The exact production-created stable DDL, exact admitted legacy DDL, migration output, fresh initialization, empty migration, stable replay, stable-only read/create, push rejection, nearest inherited read, compatibility route resolution, and direct-first repository detail paths passed.
9. Both independent focused GREEN executions passed 1 scenario and 61 steps. All 29 rejection fixtures returned the fixed typed safe migration failure and exact safe message, and every fixture retained exact pre-attempt schema, tuples, metadata, unrelated authorities, and hosted Git bytes.
10. Parent plus REQ-SQLITE-013 regression passed 9 scenarios and 187 steps; CQRS/SQLite/REST regression passed 6 scenarios and 72 steps; browser regression passed 1 scenario and 68 steps. Final test compilation, affected-reactor verification, and full unfiltered verification passed; full verification observed 174 Cucumber scenarios and 2,315 steps.
11. RefactorKit scanned 1,104 files across 30 modules. Its diagnostics retained only the known unrelated javaspec/JDT classpath limitation and named no changed type. Route-key and reactive scans passed.

## Persistence and architecture boundary

`current_group_permission_grant` remains an Identity-and-Access current-state repository. Namespace Catalog supplies stable Group identity, ancestry, and exact route resolution through the existing ACL. SQLite co-location transfers no aggregate ownership. The correction changes only schema admission in the infrastructure helper; it adds no domain rule, cross-context foreign key, serialization, event store, WAL, audit store, outbox, projection, queue, external effect, or reactive bridge.

Normalization remains deliberately narrow and explicit: comparison uppercases SQL text, removes the already admitted identifier-quoting characters, and removes whitespace before whole-definition equality. It does not parse SQL, search for predicate substrings, count permission literals, or admit added constraints, collations, modes, conflict clauses, or other definition text.

## Bundle contents

- `refinement-red.log` and `refinement-red-receipt.json` — sanitized, hash-bound, fully bound meaningful production RED.
- `focused-green-run-1.log` and `focused-green-run-2.log` — two sanitized independent 1/61 focused GREEN executions.
- `behavioral-oracle-proof.json` — distinct valid principal/GroupId probes, isolated rollback, restrictive-fixture behavior, and unchanged-state proof.
- `exact-ddl-admission-proof.json` — state-specific canonical DDL allowlist, retained metadata checks, 29-fixture rejection proof, and positive-path evidence.
- `verification-receipt.json` — exact command chronology, result totals, scans, architecture classification, provenance, and coverage boundary.
- `source-hashes.json` — base and post-edit SHA-256/Git-blob inventory for the three changed existing files and unchanged feature.
- `sanitization-report.json` — UTF-8, private-path, credential, control-byte, and JDBC URL scan receipt.
- `manifest.json` and `validate-manifest.py` — exact payload inventory and deterministic source/evidence validator.
- `manifest-validation-1.json` and `manifest-validation-2.json` — two independent validator PASS executions.

Coverage was not rerun. No `clean` or coverage command was executed. Coverage status is `PENDING_JAVA_COVERAGE_TOOL_RERUN_AFTER_EXACT_PERMISSION_CONSTRAINT_CORRECTION`. This Story BDD work requests no dataset recording and is not a training artifact.
