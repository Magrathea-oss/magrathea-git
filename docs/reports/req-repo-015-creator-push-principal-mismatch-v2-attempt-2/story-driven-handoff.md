# Story-driven handoff — REQ-REPO-015 technical V2 attempt 2

```yaml
implementationPromptVersion: bdd-java-story-driven-v6
workflowName: bdd-java
toolRegistryStatus: TOOL_REGISTRY_UNAVAILABLE
toolRegistryReason: PI_TOOL_REGISTRY_FINGERPRINT was not supplied by the harness
captureMode: UNAVAILABLE
implementationTraceId: UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE
rawEventStreamLocation: UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE
datasetRecordingRequested: false
datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN
baseCommit: b2537f81bb025dc036dc5591a3417d4568e3993a
baseTree: 849d27c6ddf2410d156d6df444ef2d19d6cff4a1
finalCommit: b2537f81bb025dc036dc5591a3417d4568e3993a
finalTree: 849d27c6ddf2410d156d6df444ef2d19d6cff4a1
result: REVIEW_REQUIRED
classification: ALREADY_IMPLEMENTED_VALIDATION_ONLY_WITH_INVENTORY_HELPER_FAILURE
coverage: PENDING_NOT_RUN
commitStatus: NOT_COMMITTED
```

## Stop reason

The canonical nine-runner suite passed once with 9 scenarios and 423 executions. The full reactor passed once with 178 Cucumber scenarios, 2,555 executions, and 179 javaspec examples. Neither command was retried.

The sole official Gherkin 36.1 invocation parsed 21 features with zero parse errors, 2,123 source steps, and 224 concrete cases, but the task-authored inventory classifier rejected 19 valid dot-suffixed requirement IDs. It exited 1 and was not retried. This is `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_GHERKIN_PARSE_FAILURE`; arithmetic correction is preserved only as analysis, not authoritative inventory PASS.

## Files changed

- `docs/reports/req-repo-015-creator-push-principal-mismatch-v2-attempt-2/`

No production, Java, POM, schema, configuration, baseline, Gherkin, dataset, or documentation outside this report bundle changed.

## Pre-edit hashes

- `docs/reports/req-repo-015-creator-push-principal-mismatch-v2-attempt-2/`: `ABSENT`

## Post-edit hashes

- Payload file hashes: recorded in `manifest.json` after payload finalization.
- Attempt-1 manifest: `3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240`, unchanged.
- Correction manifest: `1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba`, unchanged.
- Baseline: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Feature: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- REQ-REPO-015 block: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.

## RED and GREEN evidence

- Historical authoring failure: `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`; source step 30; expected product containment already observed.
- Historical first completed semantic GREEN: 1 scenario, 65/65 executions, unchanged production.
- Historical attempt-1 canonical result: REQ-REPO-015 passed, REQ-REPO-014 failed; causality remains `UNKNOWN`.
- Separate correction: source-level REQ-REPO-014 acceptance-publication race established and corrected without rewriting history.
- Fresh canonical GREEN: one invocation, zero retries, 9/9 scenarios and 423/423 executions.
- Fresh full GREEN: one invocation, zero retries, 178/178 Cucumber scenarios, 2,555/2,555 executions, and 179/179 javaspec examples.
- Current stop: no product RED; the one-shot inventory helper failed after the official parser reported zero parse errors.

## Verification commands

1. `./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never -Dtest=ReqRepo005AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,ReqRepo014AcceptanceTest,ReqRepo015AcceptanceTest,ReqSqlite010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` — PASS once, no retry.
2. `./mvnw -B -ntp -Dstyle.color=never test` — PASS once, no retry.
3. Official `io.cucumber:gherkin:36.1.0` AST inventory over every sorted direct canonical feature — one invocation, no retry, helper exit 1.
4. `python3 docs/reports/req-repo-014-candidate-publication-ordering-correction/validate-manifest.py` — PASS, zero findings.
5. Exact Git, manifest, source, feature, block, and baseline checks — PASS.
6. `python3 docs/reports/req-repo-015-creator-push-principal-mismatch-v2-attempt-2/validate-manifest.py` — recorded in `manifest-validation.json`.

## Residual risks

REQ-REPO-014 retains its start-latch-before-real-subscription-publication risk. REQ-REPO-012 retains its candidate-count-before-associated-publications risk. The fresh green suites are single observations and prove neither causal independence nor stress, repeatability, or flake exclusion. Coverage, clean execution, promotion, documentation reconciliation, and independent requirements-quality review remain pending.
