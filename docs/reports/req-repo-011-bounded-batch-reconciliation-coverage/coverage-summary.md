# REQ-REPO-011 clean aggregate JaCoCo coverage

## Result and authority boundary

`PASS_WITH_GAPS` for source commit `1f1856820992bf1d10213fc9a0e799d128c9bc98` / tree `40556e2392dfb6bdcad80ba0d3d91d4458f46aa4`.

This is coverage evidence only. `REQ-REPO-011` remains source-declared `@not-implemented`; this report does not promote status, approve final requirements conformance, approve documentation, release the capability, or claim project-wide coverage completion.

The worktree was clean before and after the single coverage command. The report output directory did not exist before that command. The committed fully-bound meaningful production RED was available through technical manifest SHA-256 `18553dcc758cdfb52a779769d1dfe6d5f70ca1d44ce8cc568b285e3c0cb6dd27`, whose two existing validation outputs both report `PASS`.

## Exact command and result

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

- Maven exit: `0`.
- Terminal result: `BUILD SUCCESS`.
- Reactor: 27/27 projects passed in `01:11 min`.
- One direct `clean verify` process; 26 module clean-goal executions.
- No target restoration, target synthesis, interposed command, or recovery-input copy occurred between `clean` and `verify`.

## Executed BDD evidence

### javaspec

All 39 committed javaspec classes under `*-domain` modules passed: 169/169 examples, zero failures, errors, or skips.

| Domain module | Specification classes | Examples |
|---|---:|---:|
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

### Cucumber

| Runner | Scenarios | Steps |
|---|---:|---:|
| `ReqRepo005AcceptanceTest` | 1/1 | 24/24 |
| `ReqRepo008AcceptanceTest` | 1/1 | 37/37 |
| `ReqRepo009AcceptanceTest` | 1/1 | 40/40 |
| `ReqRepo010AcceptanceTest` | 1/1 | 56/56 |
| `ReqRepo011AcceptanceTest` | 1/1 | 40/40 |
| `ReqSqlite011AcceptanceTest` | 1/1 | 26/26 |
| `ReqSqlite012AcceptanceTest` | 1/1 | 22/22 |
| **Total** | **7/7** | **245/245** |

Surefire's selected acceptance summary was 959 tests, zero failures/errors, and 952 skipped; each runner's Cucumber summary independently records one selected passing scenario. REQ-REPO-011 itself passed 1 scenario and 40 steps.

## JaCoCo correlation and aggregate counters

JaCoCo 0.8.13 loaded execution data from all four domain modules above and from `acceptance-tests`. Every domain module produced both javaspec Surefire XML and module-local JaCoCo data; the acceptance module produced Cucumber Surefire XML and JaCoCo data. The aggregate therefore correlates both configured BDD tools.

`bootstrap-application` had no module-local `jacoco.exec`, yet the aggregate analyzed its 40 classes and reports covered Bootstrap production classes. This proves dependent-reactor production coverage from the acceptance-test JVM rather than module-local-only reporting.

| Counter | Covered | Missed | Total | Percent |
|---|---:|---:|---:|---:|
| Instructions | 24,253 | 95,793 | 120,046 | 20.20% |
| Branches | 1,280 | 7,874 | 9,154 | 13.98% |
| Lines | 5,181 | 19,968 | 25,149 | 20.60% |
| Methods | 1,033 | 3,509 | 4,542 | 22.74% |
| Classes | 314 | 581 | 895 | 35.08% |

These aggregate percentages reflect a bounded recovery selection plus all domain specifications. They are not project-wide quality targets.

## Changed production coverage

### Source-level totals

| Changed source | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `VanillaRepositoryStartupReconciler.java` | 95/100 (95.00%) | 4/6 (66.67%) | 23/24 (95.83%) | 8/8 (100%) | 3/3 (100%) |
| `VanillaRepositoryStartupReconciliationLifecycle.java` | 330/374 (88.24%) | 26/40 (65.00%) | 89/99 (89.90%) | 18/20 (90.00%) | 2/2 (100%) |
| `LocalAuthenticationProperties.java` | 122/144 (84.72%) | 10/14 (71.43%) | 22/26 (84.62%) | 7/7 (100%) | 3/3 (100%) |
| `LocalAuthenticationConfiguration.java` | 620/779 (79.59%) | 1/10 (10.00%) | 154/196 (78.57%) | 57/66 (86.36%) | 1/1 (100%) |

The configuration class total includes many unrelated authentication and web bean paths. The changed lifecycle bean itself is fully covered.

### Reconciler methods and bounded branches

| Method | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| constructor | 15/15 | n/a | 4/4 | covered |
| `reconcileOnce` | 11/11 | n/a | 2/2 | covered |
| `reconcileBatch` | 22/27 | 2/4 | 5/6 | valid batch path covered; direct invalid bounds uncovered |
| batch source-generation lambda | 8/8 | n/a | 3/3 | covered |
| batch terminal handler lambda | 11/11 | 2/2 | 3/3 | READY and empty-step handling covered |
| `ReadyStep` constructor | 10/10 | n/a | 3/3 | covered |
| `EmptyStep` initialization | 9/9 | n/a | 2/2 | covered |

Semantic Cucumber execution demonstrates all three bounded stop modes: the first batch stops on candidate error without discovering C, the second stops at maximum two without a third lookup, and the third stops after one empty lookup. The direct `reconcileBatch` exception branches for values below 2 and above 32 remain uncovered.

### Bootstrap lifecycle methods

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| constructor and single/batch source selection | 55/60 | 4/6 | 13/14 | both maximum-one and maximum-two modes covered; invalid scheduler bounds uncovered |
| `recurringCycles` | 5/5 | n/a | 1/1 | covered |
| `runCycleThenDelay` assembly | 4/4 | n/a | 1/1 | covered |
| complete shared-cycle lambda | 45/45 | n/a | 15/15 | covered |
| deadline recovery lambda | 3/3 | n/a | 1/1 | covered by selected REQ-REPO-010 |
| `reconcileBatchToTerminal` | 12/12 | n/a | 4/4 | COMPLETED, error propagation, and empty terminal paths exercised |
| `classifyCycleOutcome` | 25/25 | 6/6 | 8/8 | error, empty, typed batch, and single READY classification covered |
| `preserveFatalFailure` | 12/12 | 2/2 | 4/4 | normal and non-fatal error signals covered; a true fatal-error matrix is not proven |
| `reportCycleOutcome` | 23/23 | 5/6 | 7/7 | all five explicit outcome arms covered; compiler-generated switch guard remains missed |
| `close` | 31/34 | 2/4 | 10/11 | active subscription disposal covered; second close and null-subscription branch uncovered |
| outer error subscriber callback | 0/4 | n/a | 0/1 | uncovered |

The selected REQ-REPO-010 scenario executes the inherited whole-cycle deadline behavior. It does not establish detailed deadline behavior for a multi-candidate batch, repeated timeouts, non-cooperative workers, or fatal scheduling termination.

### Configuration properties and lifecycle bean

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `effectiveVanillaRepositoryReconciliation` | 8/8 | 2/2 | 3/3 | omitted schedule and explicit schedule covered |
| default schedule class initialization | 15/15 | n/a | 3/3 | covered |
| `ReconciliationSchedule` constructor | 36/36 | 4/4 | 7/7 | normal values and both configured bound failures covered |
| schedule positive/finite duration validation | 11/25 | 1/2 | 4/7 | negative/zero and overflow paths not covered |
| `LocalAuthenticationConfiguration.vanillaRepositoryStartupReconciliationLifecycle` | 21/21 | n/a | 9/9 | fully covered |

Cucumber proves schedule omitted, maximum omitted, maximum 1, maximum 2, non-integer, 0, 33, and overflowing integer cases. Non-integer and integer-overflow rejection occurs in Spring binding code, so it is semantic acceptance evidence rather than a branch counter attributable to these project classes.

## Retained gaps

- Direct invalid bounds in `reconcileBatch`, lifecycle maximum validation, scheduler thread/queue validation, duration validation, and capacity validation remain partly uncovered.
- Conflicting lifecycle owner context; repeated, closed, or foreign ready events; second close; close without a subscription; and active-close races remain uncovered or partial.
- Detailed batch timeout, repeated timeout, cancellation, non-cooperative JDBC/JGit/filesystem work, fatal-error propagation, scheduler rejection/saturation, and repeated-failure matrices remain out of this focused execution.
- Unrelated branches in the large `LocalAuthenticationConfiguration` remain uncovered; the changed lifecycle bean is 100% covered.
- REQ-REPO-009 still launches a direct child JVM without `-javaagent` and clears inherited environment. Its child-JVM production execution is therefore absent from JaCoCo data.
- No artificial tests were added to increase percentages.

## Source and configuration integrity

The following production SHA-256 values were identical before and after coverage and match committed Git blobs:

| Path | SHA-256 |
|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `8cdde357b3bb3aa06c929ef38ef71236838c81eedffe921b961755f9693d0973` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java` | `06297bbd51a348783d0ab9401289a52c0e1afc814c3db82f691f747b6d274aba` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java` | `49e4498e61942d9c5676134ffc759ecb8ccc64313cb74280cf242a57ff3cdc41` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java` | `5ce42ac9d3ecd0d3004e428bc73069e824b340a67a2d5ba1fb00bea8094fcce5` |

Coverage configuration was reused unchanged: root POM SHA-256 `6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206`, aggregate POM `a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a`, and acceptance POM `19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0`.

Baseline SHA-256 remains `30f63e454c91eac033f66c4562e0c24e6ee7c7beb4fb056eb5116a54d098665e`; feature SHA-256 remains `c292333139f844f2f6fb7a4e8560a2a361ee8697948cc02427cbf254381e9987`.

Only this bounded report directory is admitted to the report commit. It contains no symlink, private path, credential, Python cache, copied recovery input, or persisted target artifact.
