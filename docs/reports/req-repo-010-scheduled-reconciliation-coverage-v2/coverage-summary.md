# REQ-REPO-010 clean-reproducible coverage summary

## Authority and outcome

Source boundary: commit `ee45f2070221430f08d70c4cfe543f76471fd455`, tree `7e21a5c5de4f8e0b2cc362e766c6ca8ea388f5b9`. The worktree was clean before execution. All six REQ-REPO-010 production sources are byte-identical to production commit `34469f462026482d50455bc308692820f1154885`.

The existing JaCoCo `0.8.13` coverage profile passed without POM changes:

```text
./mvnw clean verify -Pcoverage -Dtest=RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

Maven result: exit `0`, `BUILD SUCCESS`, all 27 profile reactor projects successful in `01:03`.

## Clean-from-Git proof

The four historical target producer files were absent before execution and when the read-only observer saw the root clean marker. A 20 ms read-only polling observer saw none become present during verification, and all four remained absent after verification:

- `target/req-repo-010-scheduled-reconciliation/red-attempt-4.raw.log`
- `target/req-repo-010-scheduled-reconciliation/scheduled-retry-red-receipt.json`
- `target/req-repo-010-scheduled-reconciliation/deadline-attempt-1.raw.log`
- `target/req-repo-010-scheduled-reconciliation/deadline-meaningful-red-receipt.json`

No restoration, copy, synthesis, or producer write into `target` occurred between `clean` and `verify`. The passing status gate read only the committed technical manifest and committed RED receipts:

- technical manifest: `54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae`;
- scheduled-retry receipt: `9287db9d9eade87ad60267894eacb3959f1ab9e0c39e7f113b01bf3b4fd26d17`;
- deadline/draining receipt: `516eba9021364f1d13e5f3174e630d1d91d74815477c87e0c4053e909ec49d6d`.

REQ-REPO-010 passed `1` scenario and `56` steps. The selected Cucumber regression passed `7` scenarios and `224` steps. The selected javaspec suite passed `20` examples.

## BDD execution data and cross-module aggregation

| Tool | Execution data | SHA-256 | Bytes | Result |
|---|---|---|---:|---|
| javaspec | `namespace-catalog-domain/target/jacoco.exec` | `054fa08d12dc6494897abaf7dc3699c7d415cea27bd3e1dd0e48fb0b11efdc3d` | 59,230 | 20/20 passed |
| Cucumber | `acceptance-tests/target/jacoco.exec` | `7276b6a1544eb03e696a3390b1430f6177ea2ff0b28d3cdbb7245925624c71e2` | 340,508 | 7/7 scenarios; 224/224 steps |

`report-aggregate` loaded both files. `bootstrap-application/target/jacoco.exec` was absent, yet the aggregate reported covered Bootstrap classes exercised by acceptance tests. This is the required dependent-reactor-module correlation.

| Aggregate artifact | SHA-256 | Bytes |
|---|---|---:|
| `index.html` | `ec3e767bf3428d820a4709cb313ad3880985a8f9db59bd1616db045a628c3335` | 19,649 |
| `jacoco.xml` | `4086610d02f05b44ebbe11d06be3579496383fc16260c6cd8f20b7f67df7ec32` | 3,444,017 |
| `jacoco.csv` | `3dc06cb537299d75d59b12973707a4878b8b338f62448e3b712ebb2dfd37283c` | 167,087 |

Focused aggregate totals are unchanged from v1: 8,999/119,903 instructions (7.51%), 445/9,135 branches (4.87%), 2,133/25,111 lines (8.49%), 452/4,533 methods (9.97%), and 119/893 classes (13.33%). These low reactor-wide percentages reflect the focused selection and are not a project-wide quality claim.

## Focused class coverage

| Production surface | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `VanillaRepositoryStartupReconciliationLifecycle` | 247/286 (86.36%) | 19/31 (61.29%) | 68/77 (88.31%) | 13/15 (86.67%) | 1/1 |
| `LocalAuthenticationProperties` | 61/64 (95.31%) | 3/4 (75%) | 7/7 | 4/4 | 1/1 |
| `LocalAuthenticationProperties.ReconciliationSchedule` | 33/47 (70.21%) | 1/2 (50%) | 9/12 (75%) | 2/2 | 1/1 |
| `LocalAuthenticationConfiguration` | 618/777 (79.54%) | 1/10 (10%) | 153/195 (78.46%) | 57/66 (86.36%) | 1/1 |
| `VanillaRepositoryStartupReconciler` | 35/35 | no counter | 7/7 | 3/3 | 1/1 |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter` | 103/128 (80.47%) | 9/16 (56.25%) | 26/35 (74.29%) | 6/6 | 1/1 |
| `PendingOnlineVanillaRepositoryReconciliationPort.Candidate` | 10/10 | no counter | 3/3 | 1/1 | 1/1 |

Focused method coverage is also unchanged from v1:

- `effectiveVanillaRepositoryReconciliation`: 8/8 instructions, 2/2 branches, 3/3 lines, 1/1 method.
- `LocalAuthenticationProperties.<clinit>`: 14/14 instructions, 2/2 lines, 1/1 method.
- `ReconciliationSchedule` constructor: 22/22 instructions, 5/5 lines, 1/1 method.
- `ReconciliationSchedule.requirePositiveFinite`: 11/25 instructions, 1/2 branches, 4/7 lines, 1/1 method.
- `vanillaRepositoryStartupReconciliationLifecycle`: 19/19 instructions, 8/8 lines, 1/1 method.

## Drift and retained gaps

The v1 manifest remains `eea75cc932e6370097804e52d6970231d06d85aefd84bf2441c3162ec61b600e` and retains authority only for the historical clean-precondition gap. Aggregate counters, all focused class counters, all focused method counters, `index.html`, and `jacoco.csv` are unchanged. JaCoCo execution-data hashes and the session-bearing XML hash changed as expected for a new run; no coverage-counter drift occurred.

REQ-REPO-009 still launches a separate JVM without a JaCoCo `-javaagent` and clears inherited environment. That child production execution is not represented in the acceptance execution data. Same-process REQ-REPO-008 and REQ-REPO-010 cover the focused Bootstrap surfaces, but the separate-JVM instrumentation gap remains explicit.

Unexercised focused branches remain the invalid scheduler-capacity and duration matrix, owner-context conflicts, duplicate/foreign ready events, fatal outer termination, and secondary close paths. Existing exclusions remain in force: batching, multi-instance ownership, non-cooperative physical termination, crash/power-loss/filesystem failure, repeated-failure and saturation matrices, packaging/deployment/release behavior, new security semantics, legacy cutover, and new durable recovery mechanisms.

No test, exclusion, assertion, requirement status, source, Gherkin, POM, architecture, frontend, or dataset artifact was changed. This report does not promote REQ-REPO-010 from `@not-implemented`.
