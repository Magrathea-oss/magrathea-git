# Story-driven handoff — REQ-REPO-015

```yaml
implementationPromptVersion: bdd-java-story-driven-v6
workflowName: bdd-java
toolRegistryStatus: TOOL_REGISTRY_UNAVAILABLE
reason: PI_TOOL_REGISTRY_FINGERPRINT was not supplied by the harness
captureMode: UNAVAILABLE
implementationTraceId: UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE
rawEventStreamLocation: UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE
datasetRecordingRequested: false
datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN
baseCommit: bb5d31ccc5ae52a971e5b1c6d2b41c39195fa6b9
baseTree: f159382ba3a21d14eed7c2cf920ef76dba0b027a
finalCommit: 5c1a9b1714da0fb7281b17039fe194c3480e06af
finalTree: afbbd4210758b82be059966df4582a06065c7236
classification: ALREADY_IMPLEMENTED_VALIDATION_ONLY
statusTag: "@not-implemented (unchanged)"
```

## Authority checks

- Baseline receipt SHA-256: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Containing feature SHA-256: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- Unique scoped REQ-REPO-015 block SHA-256: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.
- Source: 64 Gherkin steps, 64 dedicated definitions, one tagged `After` hook, 65 observed Cucumber executions.
- Static binding check: 64/64 matched exactly; zero missing, ambiguous, or unused expressions.
- The historical no-glue disposition remains `EXPECTED_AUTHORING_UNDEFINED_SKIPPED_NOT_SEMANTIC_RED`; it was not reclassified as RED/GREEN.

## Persistence and boundary classification

- Repository aggregate, sibling reservation, direct Repository grants, and Group grants: current-state repositories.
- Creation row: WAL/idempotency/exact-result store.
- Hosted Git objects and refs: Git-owned artifact/current-pointer authority.
- Acceptance observations: non-authoritative evidence only.
- Namespace Catalog, Identity and Access, Git Repository Service, and Bootstrap remain separated through existing production ports. No new domain behavior or term was introduced.

## Files changed

- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo015AcceptanceTest.java`
- `acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationSteps.java`
- `acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java`

No production, Gherkin, POM, schema, configuration, documentation, or dataset file changed. Base-to-final non-acceptance diff count: `0`.

## Pre-edit hashes

All three changed paths were `ABSENT` at the clean base.

## Post-edit hashes

| Path | SHA-256 | Git blob |
|---|---|---|
| `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo015AcceptanceTest.java` | `24239f2e2810174146cb084a18a81df196e926f2030d3d3bdde16cff0ffcbbdd` | `204127896dd80c1ecf482b4c7feed9066a0f9abb` |
| `acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationSteps.java` | `bb7f010f63807fcb39dd0b7bff8267bfd3068aef248bb2a63e01977f598461f8` | `b23bcaedf0c05cd19f37dba4858d8a884739e93e` |
| `acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java` | `6fb08018fdf71e587cd8d8df4d003104b6c77453d73a7c1e66bd8aa8fd7e3955` | `e0093460118ae2013fbbc59666b8212fb829842d` |

## RED / authoring evidence

No semantic product RED was observed or manufactured.

The first focused command stopped at source step 30 with acceptance assertion `The declared F1 preservation matrix changed`. Production had already produced the expected typed `COMPLETION_EVIDENCE_MISMATCH`, rollback, zero READY, and `FAILED_SAFELY`. Root cause was one stale REQ-REPO-014 DataTable label in the new harness. It is classified `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`, was reported before retry, and is preserved in:

- `target/req-repo-015/focused-attempt-01-receipt.md`
- sanitized log `target/req-repo-015/req-repo-015-first-fully-bound.log`, SHA-256 `9d985e71eb65ac30413a5d2430554d1113fa3b9a4dd1cffe1e222f8fee5f1cee`
- pre-sanitization ephemeral capture SHA-256 `85726855d099139b75f407509eb6ff4053cff5c60cf2ea141cd4c600547a855f`

The correction changed only that acceptance-harness label. This attempt is not represented as product RED or semantic GREEN.

## GREEN evidence

The first completed semantic execution after the reported harness-only correction passed immediately against unchanged production:

- 1/1 Cucumber scenario.
- 65/65 executions.
- Surefire: 142 discovered, 1 executed, 141 skipped, 0 failures/errors.
- 26/26 reactor projects successful.
- Sanitized log SHA-256: `6e7851f12df7b12f951236cc652b82f58bcbd2b9c64a0f541968f574236ac10d`.

Nearest scoped regression REQ-REPO-014 passed once:

- 1/1 Cucumber scenario.
- 65/65 executions.
- Surefire: 142 discovered, 1 executed, 141 skipped, 0 failures/errors.
- 26/26 reactor projects successful.
- Sanitized log SHA-256: `4ea766bfbe470f4d2e7e3c072112d1930f0d25f4989012c4ff93545ef4f1eac8`.

## Exact instrumentation and totals

- Fresh indexed lookup subscriptions: `3`.
- Exact intent loads: `2`.
- Fresh current authorization queries: `4`, all `ALLOW`.
- Real compatible UUID-only JGit verifications: `2`.
- Real SQLite completion subscriptions: `2` — first rollback with zero DML; second commit with only aggregate and WAL updates.
- Acceptance-only guarded creator-PUSH principal corruption: `1`.
- Acceptance-only guarded inverse repair: `1`.
- Production direct-grant writes: `0`.
- Committed/emitted READY results: `1`.
- Sanitized outcomes: `FAILED_SAFELY`, `READY`, `EMPTY`.
- Outer recurring subscriptions: `1`.
- Maximum reconciliations in flight: `1`.

The JDBC observer captured both real creator-grant queries and their fully materialized rows before publication: cycle 1 observed creator READ plus replacement-principal PUSH; cycle 2 observed the restored creator pair. Candidate details precede candidate counts, real discovery subscription precedes cycle-start latch release, current-query/result/log details precede their list/count/latch release, and the terminal log publishes complete cycle detail before terminal release.

## Verification commands

1. `./mvnw -B -ntp -pl acceptance-tests -am test-compile -Dstyle.color=never`
   - PASS, 26/26 projects.
   - Sanitized log: `target/req-repo-015/test-compile-attempt-01.log`.
   - SHA-256: `920c5dd6283ae1dab2ffda928a857772796da830ad103950f5ed1fa317330d63`.
2. `./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never -Dtest=ReqRepo015AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test`
   - Attempt 01: harness-authoring failure described above; preserved, not semantic RED.
   - Corrected completed semantic run: PASS, 1 scenario/65 executions.
3. `./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never -Dtest=ReqRepo014AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test`
   - PASS once, 1 scenario/65 executions.
4. `git diff --check`
   - PASS.
5. RefactorKit scan/diagnostics
   - New Java types parsed and resolved; repository-wide diagnostics retain unrelated pre-existing javaspec classpath findings.

Per delegation, no clean, coverage, full reactor, or broader named suite was run.

## Remaining risks

- The source remains correctly declared `@not-implemented`; promotion, coverage, full verification, documentation reconciliation, and independent requirements-quality review remain planner-owned later gates.
- The reported harness-authoring attempt means two focused REQ-REPO-015 Maven invocations exist, although only the corrected invocation completed semantic execution. This is retained transparently rather than concealed.
- No claim is made for excluded grant matrices, failure/storage variants, deployment, public protocol, ADR-0017 completion, release, or project completion.
