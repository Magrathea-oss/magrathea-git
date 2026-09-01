# REQ-REPO-015 technical V2 attempt 2

## Verdict

**REVIEW_REQUIRED.** At pinned commit `b2537f81bb025dc036dc5591a3417d4568e3993a` and tree `849d27c6ddf2410d156d6df444ef2d19d6cff4a1`, the canonical nine-runner suite passed on its only invocation, followed by a full reactor PASS on its only invocation. The official `io.cucumber:gherkin:36.1.0` parser was then invoked exactly once and parsed all 21 features with zero parse errors, 2,123 source steps, and 224 concrete cases.

The task-authored inventory helper nevertheless exited 1 because its requirement-ID classifier disallowed dot-suffixed stable IDs such as `@REQ-GOV-036.1`. It omitted 19 valid requirements and consequently emitted incorrect requirement, classification, and status totals. This is `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_GHERKIN_PARSE_FAILURE`. The parser was not retried, and arithmetic source analysis is not promoted to an authoritative inventory PASS. Therefore no authoritative technical V2 bundle or commit was created.

## Fresh one-shot gates

| Gate | Result | Exact observed totals |
|---|---|---|
| Canonical `ReqRepo005,010,012,013,014,015` plus `ReqSqlite010,011,013` | PASS, one invocation, zero retries | 9/9 scenarios; 423/423 executions; acceptance Surefire 1,278 tests, 0 failures, 0 errors, 1,269 skipped; 26 reactor projects |
| Full `./mvnw -B -ntp -Dstyle.color=never test` | PASS, one invocation, zero retries | 178/178 Cucumber scenarios; 2,555/2,555 executions; 179/179 javaspec examples; acceptance Surefire 16,761 tests, 0 failures, 0 errors, 16,583 skipped; 26 reactor projects |
| Official Gherkin 36.1 inventory | REVIEW_REQUIRED, one invocation, zero retries | Official parse: 21 features, 2,123 source steps, 224 cases, 0 parse errors; helper classifier omitted 19 dotted requirement IDs |
| Immutable manifest, exact diff, and source checks | PASS | Attempt-1 and correction manifests unchanged; zero production, POM, schema, configuration, baseline, or Gherkin changes |

These are single-observation gate results. They are not a stress run, repeatability campaign, causal-independence proof, or flake-exclusion result.

## Immutable evidence boundaries

- Attempt-1 bundle manifest remains byte-identical at SHA-256 `3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240`.
- REQ-REPO-014 correction bundle manifest remains byte-identical at SHA-256 `1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba`.
- A fresh correction-bundle validator run passed with zero findings.
- Baseline SHA-256: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Containing feature SHA-256: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- Unique 64-step REQ-REPO-015 block SHA-256: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.
- REQ-REPO-015 remains `@not-implemented`; no promotion occurred.
- This attempt changed no production, Java, POM, schema, configuration, baseline, Gherkin, or documentation outside this new attempt bundle.

## Preserved chronology

1. The first fully bound historical attempt stopped at source step 30 with `The declared F1 preservation matrix changed`. Production had already demonstrated typed `COMPLETION_EVIDENCE_MISMATCH`, rollback, zero READY, and `FAILED_SAFELY`. Its cause was one stale acceptance-only matrix label, so it remains `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`.
2. The first completed semantic REQ-REPO-015 run passed 1 scenario and 65/65 executions against unchanged production.
3. Attempt 1 later ran the canonical suite exactly once. REQ-REPO-015 passed 65/65, while REQ-REPO-014 failed at its candidate observer. Historical causality remains `UNKNOWN` and its bundle is unchanged.
4. The separate REQ-REPO-014 correction established a source-level acceptance-publication race and moved `candidates.incrementAndGet()` after the associated candidate observations as the final release publication. It did not rewrite attempt-1 chronology.
5. This attempt's fresh canonical and full suites passed once each after that correction.
6. The sole official inventory invocation then exposed the task-authored dotted-ID classifier defect. No parser retry followed.

## Exact REQ-REPO-015 runtime totals

The unchanged 64-definition binding plus tagged `After` hook passed all 65 executions inside both fresh Maven suites and revalidated: 3 fresh indexed lookups, 2 exact intent loads, 4 fresh current authorization queries (`ALLOW` four times), 2 real compatible UUID-only JGit verifications, 2 real SQLite completion subscriptions (1 rollback and 1 atomic commit), 1 guarded acceptance corruption, 1 guarded inverse repair, 0 production direct-grant writes, 1 committed/emitted READY result, outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, 1 outer subscription, and maximum in-flight 1.

## Residual risks and excluded claims

- REQ-REPO-014 still releases its start latch before delegate invocation and before real subscription observation is published.
- REQ-REPO-012 still releases candidate count before the associated candidate thread, key, pending-cycle, and `CANDIDATE_EMITTED` observations.
- The source correction explains the prior observer race at the correction boundary, but this single fresh pass makes no causal-independence, stress, repeatability, flake-exclusion, or broader concurrency claim.
- Coverage and clean execution were explicitly not run. Promotion, ARC42/C4 reconciliation, and independent requirements-quality review remain pending.
- No broader grant matrix, failure/storage, crash/restart/corruption, deployment, HA, public-interface, security, SLO, ADR-0017 completion, release, or project-completion claim is made.

## Evidence map

- `01-canonical-nine-runner.sanitized.log` and `02-full-reactor.sanitized.log` — path-safe derivatives with raw and derived hashes bound by `sanitization-report.json`.
- `03-official-gherkin-inventory.raw.json` — byte-identical one-shot helper output preserving the failed disposition and zero official parse errors.
- `04-correction-bundle-validator.json` — fresh zero-finding correction validator receipt.
- `05-exact-manifest-diff-source-checks.json` — immutable bundle, source, block, baseline, and zero-change proof.
- `06-inventory-helper-failure-analysis.json` — exact 19-ID classifier-failure analysis; not an authoritative inventory PASS.
- `chronology.json` and `technical-runtime-receipt.json` — ordered evidence, exact totals, provenance, exclusions, and stop state.
- `manifest.json` and `validate-manifest.py` — exact payload inventory and deterministic validator.

The report remains uncommitted because complete PASS was not reached. Coverage is pending.

Story execution is not a training target: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
