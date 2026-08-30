# REQ-REPO-010 scheduled reconciliation coverage

## Status and source boundary

This is fresh, focused JaCoCo coverage and impact evidence only. It makes no final completion, release, status-promotion, or end-to-end claim. The canonical `@not-implemented` status was not changed.

- HEAD: `0846822d3f250eb5bcdd363fe3d7e3d64ee6957f`
- Tree: `3936d9293156e48b18ae1366edc8ca6dfdb9dcac`
- Production commit: `34469f462026482d50455bc308692820f1154885`
- Production tree: `7439246336096c149a0398113cd873fdc7d1e181`
- Canonical feature SHA-256: `28639025bf5eef84899a52d69e8308496517d9a3deffae5b86772c715fc4a8ce`
- Existing technical-bundle manifest SHA-256: `54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae`
- Existing technical-bundle validation receipt SHA-256: `a77da81af2e49dfe57a4ed48b6f53ce64dab37aeb4897f0707cfd9c6e4cc4c90`

The existing root `coverage` profile and `coverage-report` aggregate module were viable. JaCoCo `0.8.13` attached to Surefire and the aggregate report included reactor dependencies. No POM or coverage configuration changed.

## Commands and outcomes

The selected tests were the seven repository-domain javaspec classes plus the established REQ-REPO-005/007/008/009/010 and REQ-SQLITE-011/012 Cucumber regression set.

Initial combined clean attempt:

```text
./mvnw clean verify -Pcoverage -Dtest=RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

Outcome: exit `1`. `clean` removed ignored `target/req-repo-010-scheduled-reconciliation/**` RED preconditions. REQ-REPO-010 then reached and passed its production behavior through context shutdown but failed its final status-gate step because the gate still reads those ignored target files. The aggregate module was skipped. This is retained in `00-initial-clean-verify-failure.log`, not hidden as a successful run.

Final clean sequence:

```text
./mvnw clean -Dstyle.color=never
```

Outcome: exit `0`, all 26 non-coverage reactor modules cleaned.

After that clean, the ignored target-only preconditions were restored without changing source or the committed technical bundle:

- historical scheduled-retry RED bytes, SHA-256 `5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed`;
- a target copy of the committed deadline RED receipt, SHA-256 `516eba9021364f1d13e5f3174e630d1d91d74815477c87e0c4053e909ec49d6d`.

Final fresh coverage command:

```text
./mvnw verify -Pcoverage -Dtest=RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

Outcome: exit `0`; all 27 profile reactor projects passed in `01:04`.

- javaspec: 20 examples passed, zero failures/errors/skips.
- Cucumber: 7 scenarios and 224 steps passed.
- Acceptance Surefire summary: 952 executions, zero failures/errors, 945 skipped discovery entries.
- REQ-REPO-010: 1 scenario and 56 steps passed.
- Aggregate JaCoCo report: generated successfully.

No test was manufactured and no exclusion, assertion, status, or test selection rule was weakened.

## BDD-tool and cross-module correlation

Both configured BDD tools produced distinct report and execution data:

| Tool | Test evidence | Execution data | SHA-256 | Bytes |
|---|---|---|---|---:|
| javaspec | `namespace-catalog-domain/target/surefire-reports/TEST-spec.*Repository*Spec.xml` | `namespace-catalog-domain/target/jacoco.exec` | `4eae5f5df3a1215f90daa9b3ea324eec6f9bd0d46ae0631f828160a716ba61b0` | 59,230 |
| Cucumber | `acceptance-tests/target/surefire-reports/TEST-works.magrathea.git.acceptance.Req*.xml` | `acceptance-tests/target/jacoco.exec` | `b94e1db135aeff24f0c3120a8c94d4f8cb2c4952ae402a4ca0343d454a56e7b0` | 337,397 |

`report-aggregate` explicitly loaded those two `.exec` files. There is no `bootstrap-application/target/jacoco.exec`, yet the aggregate reports covered Bootstrap classes. This proves the report correlated production classes exercised from `acceptance-tests`, rather than limiting coverage to the test-owning module.

One explicit limitation remains: REQ-REPO-009 launches child JVMs with a fixed argument vector containing no `-javaagent` and clears inherited environment variables. Those child-JVM executions do not contribute JaCoCo data. Same-process REQ-REPO-008 and REQ-REPO-010 do cover the focused Bootstrap code, but the separate-JVM coverage path remains absent.

## Aggregate report artifacts

| Artifact | SHA-256 | Bytes |
|---|---|---:|
| `coverage-report/target/site/jacoco-aggregate/index.html` | `ec3e767bf3428d820a4709cb313ad3880985a8f9db59bd1616db045a628c3335` | 19,649 |
| `coverage-report/target/site/jacoco-aggregate/jacoco.xml` | `89c82690c34ce0e5e87bd4fadd20370a554e22b9bbcbab0f3d451023cc02394e` | 3,444,017 |
| `coverage-report/target/site/jacoco-aggregate/jacoco.csv` | `3dc06cb537299d75d59b12973707a4878b8b338f62448e3b712ebb2dfd37283c` | 167,087 |

The focused aggregate totals are 8,999/119,903 instructions (7.51%), 445/9,135 branches (4.87%), 2,133/25,111 lines (8.49%), 452/4,533 methods (9.97%), and 119/893 classes (13.33%). These intentionally low reactor-wide percentages reflect the focused selection and are not a project-wide quality claim.

## Focus coverage

| Production surface | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `VanillaRepositoryStartupReconciliationLifecycle` | 247/286 (86.36%) | 19/31 (61.29%) | 68/77 (88.31%) | 13/15 (86.67%) | 1/1 (100%) |
| `LocalAuthenticationProperties` outer class | 61/64 (95.31%) | 3/4 (75%) | 7/7 (100%) | 4/4 (100%) | 1/1 (100%) |
| `LocalAuthenticationProperties.ReconciliationSchedule` | 33/47 (70.21%) | 1/2 (50%) | 9/12 (75%) | 2/2 (100%) | 1/1 (100%) |
| `LocalAuthenticationConfiguration` whole class | 618/777 (79.54%) | 1/10 (10%) | 153/195 (78.46%) | 57/66 (86.36%) | 1/1 (100%) |
| `VanillaRepositoryStartupReconciler` | 35/35 (100%) | no counters | 7/7 (100%) | 3/3 (100%) | 1/1 (100%) |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter` | 103/128 (80.47%) | 9/16 (56.25%) | 26/35 (74.29%) | 6/6 (100%) | 1/1 (100%) |
| `PendingOnlineVanillaRepositoryReconciliationPort.Candidate` | 10/10 (100%) | no counters | 3/3 (100%) | 1/1 (100%) | 1/1 (100%) |
| `PendingOnlineVanillaRepositoryReconciliationPort` interface | no executable counters | no counters | no counters | no counters | no counters |

Changed-method detail:

- `effectiveVanillaRepositoryReconciliation`: 8/8 instructions, 2/2 branches, 3/3 lines, 1/1 method. Both default and explicit schedule selection were exercised.
- `LocalAuthenticationProperties.<clinit>`: 14/14 instructions and 2/2 lines. Default schedule construction was exercised.
- `ReconciliationSchedule` valid constructor: 22/22 instructions, 5/5 lines, 1/1 method.
- `ReconciliationSchedule.requirePositiveFinite`: 11/25 instructions, 1/2 branches, 4/7 lines, 1/1 method. The positive path was exercised; rejection paths were not.
- `LocalAuthenticationConfiguration#vanillaRepositoryStartupReconciliationLifecycle`: 19/19 instructions, 8/8 lines, 1/1 method, with no branch counters. The complete fixed-delay, maximum-duration, and timing-capacity wiring is covered. Whole-class configuration percentages must not be used to dilute or widen this method-scoped result.

## Lifecycle impact and gaps

Covered in the current aggregate:

- one matching ready event and one retained outer subscription;
- controlled non-fatal error classification and safe reporting;
- READY, EMPTY, and DEADLINE_EXCEEDED named outcomes;
- the shared-terminal cache, bounded outcome observer, actual-source-quiescence fence, and delay after quiescence;
- a late empty terminal after the deadline while cycle 4 remained draining;
- active-subscription disposal, scheduler disposal, and owner-context clearing on close;
- valid positive fixed delay and maximum duration.

All four named enum outcomes reached `reportCycleOutcome`. JaCoCo's one missed switch branch is the compiler-generated default edge, not an untested named outcome.

Unexercised lifecycle branches are:

- invalid lifecycle scheduler thread/queue bounds;
- conflicting owner-context reassignment;
- closed, duplicate-ready/already-started, and foreign-context ready events;
- an outer fatal/scheduling terminal reaching the error subscriber callback;
- zero/negative and nanosecond-overflow duration rejection paths;
- a second idempotent close and close with no active subscription.

`preserveFatalFailure` has full local instruction and branch coverage because both error and non-error signals reached it, but the observed error was non-fatal. That does not prove a fatal throwable propagates through the outer subscriber callback.

The active close/dispose path is covered. Active-close races, physical termination of non-cooperative work, repeated deadlines, detailed timeout/fatal/configuration/cancellation matrices, and scheduler saturation remain explicitly excluded from REQ-REPO-010; no missing branch is represented as silently completed.

## Configuration impact

The normal explicit schedule path is covered by REQ-REPO-010, while same-process REQ-REPO-008 exercises the default-selection side. Positive finite values and non-null timing capacity reached production construction and wiring.

The invalid schedule matrix remains uncovered: null duration/timing, zero or negative duration, overflow beyond nanoseconds, and invalid timing capacity. These gaps belong to the excluded detailed configuration matrix and should not be filled by manufactured coverage-only tests.

## Comment-only production files

The production diff from the parent of `34469f4` changes only Javadoc in these files:

- `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java`
- `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.java`
- `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/PendingOnlineVanillaRepositoryReconciliationPort.java`

No executable Java token changed in those hunks, so they introduce no executable bytecode behavior change. Debug line metadata may move when comments move, but runtime behavior does not. Their counters are reported only as regression context, not as REQ-REPO-010 behavior additions.

## Clean-run reproducibility finding

The final `.exec` files and aggregate report were created after a successful clean and exactly one final coverage verify. However, clean reproducibility from Git alone is currently blocked by test infrastructure: `requireStatusGateRemainsHonest()` reads a raw RED log and a deadline receipt from ignored `target/**` paths. The committed sanitized evidence and receipts do not satisfy that lookup after `clean`. In addition, the deadline target file is checked for existence rather than a pinned digest.

This report did not alter that test because production/test Java is outside coverage ownership. The issue requires handoff to the Story BDD owner.

## Result

Status: `coverage-generated-with-gaps`.

Fresh aggregate coverage exists and cross-module correlation is demonstrated for both javaspec and Cucumber. Separate-JVM JaCoCo attachment and clean-from-Git status-gate reproducibility remain unresolved. No final completion claim is made.
