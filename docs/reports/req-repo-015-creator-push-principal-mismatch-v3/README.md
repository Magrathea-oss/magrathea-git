# REQ-REPO-015 authoritative technical V3 evidence

## Verdict

**AUTHORITATIVE TECHNICAL V3 PASS; COVERAGE PENDING.** This is an `ALREADY_IMPLEMENTED_VALIDATION_ONLY` bundle. It introduces no product behavior and does not promote the Gherkin declaration: REQ-REPO-015 remains `@not-implemented`.

The Maven evidence was not rerun. At validated source commit `b2537f81bb025dc036dc5591a3417d4568e3993a`, tree `849d27c6ddf2410d156d6df444ef2d19d6cff4a1`, immutable attempt 2 captured exactly one canonical nine-runner PASS and exactly one full-reactor PASS. Their sanitized logs are copied byte-for-byte into V3 with source and destination hashes bound by the manifest and validator.

At clean assembly base commit `c4f2eae1872d5ff88bc75a6e782637325e421b58`, tree `d7a434bdbd78183646bf637a18544ffed17519ab`, the corrected official inventory capture passed exactly once. Its task-authored helper admits the repository's valid dotted stable IDs and binds the helper source, compiled-class aggregate, Java runtime, and exact Gherkin/messages dependency fingerprints. V3 copied that output byte-for-byte and did not rerun the inventory.

## Technical gates

| Gate | Result | Exact observed totals |
|---|---|---|
| Canonical `ReqRepo005,010,012,013,014,015` plus `ReqSqlite010,011,013` | PASS; one invocation; zero retries; reused, not rerun | 9/9 scenarios; 423/423 executions; acceptance Surefire 1,278 tests, 0 failures, 0 errors, 1,269 skipped; 26 reactor projects |
| Full reactor test | PASS; one invocation; zero retries; reused, not rerun | 178/178 Cucumber scenarios; 2,555/2,555 executions; 179/179 javaspec examples; acceptance Surefire 16,761 tests, 0 failures, 0 errors, 16,583 skipped; 26 reactor projects |
| Corrected official Gherkin 36.1 inventory | PASS; one corrected invocation; zero retries; copied, not rerun | 21 features; 150 source definitions and unique requirements; 2,123 source steps; 224 concrete cases; F137; NF128; 0 parse errors; 0 inventory violations |
| V3 manifest, source, scope, provenance, and sanitization validator | PASS required before commit | Exact payload hashes; immutable history; bundle-only write scope; zero path or credential findings |
| Coverage and clean | PENDING / NOT RUN | Explicitly excluded by delegation |

These are single observations. They are not a stress run, repeatability campaign, flake-exclusion result, or causal-independence proof.

## Corrected official inventory

The effective implementation-status vector in the required order is:

```text
implemented-and-validated:         119
implemented-not-e2e-validated:       5
partial:                              8
config-only:                          0
placeholder:                          1
absent:                               0
not-implemented:                     17
needs-review:                          0
```

REQ-REPO-015 has one occurrence, one concrete case, 64 source steps, dual functional/non-functional classification, declared status `not-implemented`, and scoped block SHA-256 `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.

REQ-REPO-014 has one occurrence, one concrete case, 64 source steps, declared status `implemented-and-validated`, and exact scoped block SHA-256 `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d`.

Attempt 2's classifier rejected 19 valid dotted IDs after the official parser reported zero parse errors. V3 classifies that event as `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_PRODUCT_RED`, while preserving the historical bundle's original `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_GHERKIN_PARSE_FAILURE` wording. The corrected result is `CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE`.

## Exact REQ-REPO-015 runtime totals

The unchanged 64-definition binding plus tagged `After` hook passed all 65 executions in each reused Maven capture and established:

- 3 fresh indexed lookup subscriptions;
- 2 exact intent loads;
- 4 fresh current authorization queries, all `ALLOW`;
- 2 real compatible UUID-only JGit verifications;
- 2 real SQLite completion subscriptions: 1 rollback and 1 atomic commit;
- 1 guarded acceptance corruption and 1 guarded inverse repair;
- 0 production direct-grant writes;
- 1 committed and emitted `READY` result;
- scheduled outcomes `FAILED_SAFELY`, `READY`, `EMPTY`;
- 1 outer recurring subscription; and
- maximum in-flight reconciliation count 1.

## Immutable history and authority hashes

- Attempt-1 manifest: `3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240`, unchanged.
- REQ-REPO-014 correction manifest: `1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba`, unchanged.
- Attempt-2 manifest: `33e4acd98095173270df9cad039ed01bafa59e764ed850e7da364ae23af8b7de`, unchanged.
- Baseline: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Containing feature: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- REQ-REPO-015 block: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.
- REQ-REPO-014 block: `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d`.
- Canonical sanitized log: `24df7b03b6d5dfab4018230f86cbec44d1407e16f46b5c4e32658f1eedd9652a`.
- Full-reactor sanitized log: `ca20120d527cde38e0cb9cc3a46841724b5d5ed05ab3b6299d60870cb659197d`.
- Corrected official inventory: `7b4c2f177628a9bc7432c3fbc3f623bc4e40c62e4e7dfb7d006840c48908f393`.
- Corrected helper source: `2dd42bd61de12f287d043f5df7f0b22585057cdc4af6bc2444b439cc5c8ac0b3`.
- Corrected compiled-class aggregate: `753d280d579b9bd98d85018daeab6688f858cba7178ffacd28dcf0a5eabd61af`.
- Gherkin 36.1.0 dependency: `6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2`.
- Messages 30.1.0 dependency: `287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733`.

Attempt 2 remains immutable `REVIEW_REQUIRED` historical evidence. V3 resolves only its inventory-helper defect; it does not rewrite its chronology, result, manifest, or validation receipt.

## Scope and sanitization

V3 changes only `docs/reports/req-repo-015-creator-push-principal-mismatch-v3/`. Relative to both the validated source and the clean assembly base, this work makes zero production, POM, schema, configuration, baseline, or Gherkin changes. It does not run Maven tests, `clean`, coverage, or another inventory invocation.

The self-contained standard-library validator checks payload hashes and sizes, source-copy identity, runtime totals, inventory totals, helper/dependency fingerprints, immutable manifests, exact source and block hashes, pre-commit or bundle-only post-commit Git scope, and text safety. The scan covers private paths, JDBC values, password hashes, authorization values, credential assignments, private keys, ANSI escapes, carriage returns, NUL bytes, invalid UTF-8, and trailing whitespace. No private staging path is retained.

## Residual risks and excluded claims

- REQ-REPO-014 still releases its start latch before delegate invocation and before real subscription observation is published.
- REQ-REPO-012 still releases candidate count before the associated candidate thread, key, pending-cycle, and `CANDIDATE_EMITTED` observations.
- The REQ-REPO-014 correction establishes the prior source-level publication issue at its own boundary, but one fresh Maven pass does not prove causal independence or eliminate concurrency flakiness.
- Coverage, clean execution, Gherkin status promotion, ARC42/C4 reconciliation, and independent requirements-quality review remain pending.
- No broader grant-matrix, failure/storage, crash/restart/corruption, deployment, HA, public-interface, security, SLO, ADR-0017, release, or project-completion claim is made.

## Evidence map

- `01-canonical-nine-runner.sanitized.log` — byte-identical attempt-2 canonical PASS copy.
- `02-full-reactor.sanitized.log` — byte-identical attempt-2 full-reactor PASS copy.
- `03-corrected-official-inventory.json` — byte-identical corrected official inventory PASS copy.
- `CorrectedOfficialInventory.java` and `inventory-provenance.json` — helper, class, runtime, dependency, and copy fingerprints.
- `source-boundary.json` — immutable manifests, baseline/feature/block/source hashes, and zero-change boundary.
- `chronology.json` and `technical-runtime-receipt.json` — complete ordered lineage, exact totals, exclusions, and provenance.
- `sanitization-report.json` — copy and path/credential scan policy and result.
- `story-driven-handoff.md` — compact planner handoff.
- `manifest.json`, `manifest-validation.json`, and `validate-manifest.py` — deterministic integrity inventory and validation receipt.

Story execution is not a training target: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
