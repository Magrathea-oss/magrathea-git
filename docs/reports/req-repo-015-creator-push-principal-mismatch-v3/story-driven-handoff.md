# Story-driven handoff — REQ-REPO-015 authoritative technical V3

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
baseCommit: c4f2eae1872d5ff88bc75a6e782637325e421b58
baseTree: d7a434bdbd78183646bf637a18544ffed17519ab
validatedSourceCommit: b2537f81bb025dc036dc5591a3417d4568e3993a
validatedSourceTree: 849d27c6ddf2410d156d6df444ef2d19d6cff4a1
finalCommit: UNAVAILABLE_INSIDE_SELF_HASHED_COMMIT
finalTree: UNAVAILABLE_INSIDE_SELF_HASHED_COMMIT
finalBoundaryReason: Returned by story-driven after the bundle-only commit because a commit ID cannot be embedded into content that determines that ID
result: PASS_AUTHORITATIVE_TECHNICAL_EVIDENCE
verificationStatus: AUTHORITATIVE_TECHNICAL_EVIDENCE_PASS_COVERAGE_PENDING
classification: ALREADY_IMPLEMENTED_VALIDATION_ONLY
declaredStatus: not-implemented
coverage: PENDING_NOT_RUN
commitStatus: AUTHORIZED_ONLY_AFTER_SELF_VALIDATOR_PASS
```

## Result boundary

At validated source `b2537f81bb025dc036dc5591a3417d4568e3993a` / `849d27c6ddf2410d156d6df444ef2d19d6cff4a1`, immutable attempt-2 logs prove one canonical PASS with 9 scenarios and 423 executions and one full-reactor PASS with 178 Cucumber scenarios, 2,555 executions, and 179 javaspec examples. The V3 copies are byte-identical.

At clean assembly base `c4f2eae1872d5ff88bc75a6e782637325e421b58` / `d7a434bdbd78183646bf637a18544ffed17519ab`, the corrected official Gherkin inventory passed once: 21 features, 150 unique requirements, 2,123 source steps, 224 cases, F137, NF128, status vector 119/5/8/0/1/0/17/0, zero parse errors, and zero violations. REQ-REPO-015 remains 64 source steps and `not-implemented`; the exact REQ-REPO-014 block hash is `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d`.

Attempt 2 remains unchanged `REVIEW_REQUIRED` historical evidence. V3 maps its helper defect to `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_PRODUCT_RED` and classifies the corrected capture as `CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE`; it does not rewrite attempt 2.

## Files changed

- `docs/reports/req-repo-015-creator-push-principal-mismatch-v3/`

No production, Java outside the report, POM, schema, configuration, baseline, Gherkin, dataset, or documentation outside the V3 bundle changed.

## Pre-edit and post-edit hashes

- V3 bundle pre-edit state: `ABSENT`.
- Payload post-edit hashes: `manifest.json`.
- Attempt-1 manifest: `3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240`, unchanged.
- REQ-REPO-014 correction manifest: `1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba`, unchanged.
- Attempt-2 manifest: `33e4acd98095173270df9cad039ed01bafa59e764ed850e7da364ae23af8b7de`, unchanged.
- Baseline: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Feature: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- REQ-REPO-015 block: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.
- Corrected official inventory: `7b4c2f177628a9bc7432c3fbc3f623bc4e40c62e4e7dfb7d006840c48908f393`.

## RED and GREEN evidence

- Historical authoring failure: `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`; expected mismatch containment had already been observed.
- Historical attempt-1 canonical result: REQ-REPO-015 passed 65/65 while REQ-REPO-014 failed; causality remains `UNKNOWN`.
- Historical attempt-2 inventory result: `INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_PRODUCT_RED`; the official parser had zero parse errors and the helper omitted 19 valid dotted IDs.
- Historical first semantic GREEN: 1 scenario and 65/65 executions against unchanged production.
- Reused canonical GREEN: 9/9 scenarios and 423/423 executions, one invocation, zero retries.
- Reused full GREEN: 178/178 Cucumber scenarios, 2,555/2,555 executions, and 179/179 javaspec examples, one invocation, zero retries.
- Corrected inventory GREEN: one invocation, zero retries, exact official totals and zero violations.

## Verification commands and dispositions

1. Canonical Maven command recorded in `technical-runtime-receipt.json` — historical one-shot PASS reused; **not rerun by V3**.
2. Full Maven command recorded in `technical-runtime-receipt.json` — historical one-shot PASS reused; **not rerun by V3**.
3. Corrected official Gherkin inventory — captured one-shot PASS copied; **not rerun by V3**.
4. `python3 docs/reports/req-repo-015-creator-push-principal-mismatch-v3/validate-manifest.py` — V3 self-validation; PASS required before commit.
5. Git diff, exact hash, staged scope, and post-commit bundle-only checks — non-Maven validation.

No Maven test, `clean`, coverage, or extra inventory invocation was run while assembling V3.

## Exact runtime totals

The unchanged 64-definition binding plus `After` hook passed all 65 executions and observed 3 indexed lookups, 2 intent loads, 4 current authorization queries (`ALLOW` four times), 2 compatible UUID-only JGit verifications, 2 SQLite completion subscriptions (1 rollback, 1 commit), 1 guarded corruption, 1 guarded repair, 0 production direct-grant writes, 1 committed/emitted `READY`, outcomes `FAILED_SAFELY` / `READY` / `EMPTY`, 1 outer subscription, and maximum in-flight 1.

## Residual risks

REQ-REPO-014 retains its start-latch-before-delegate/subscription-publication risk. REQ-REPO-012 retains its candidate-count-before-associated-publications risk. Single-run evidence proves neither stress behavior, repeatability, flake exclusion, nor causal independence. Coverage and clean remain pending. Gherkin status promotion, architecture documentation reconciliation, and independent requirements-quality review remain pending outside this technical bundle.
