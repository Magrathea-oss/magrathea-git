# REQ-REPO-008 coverage summary

## Provenance and scope

This is a compact derivation from the already validated Cucumber-correlated aggregate JaCoCo run at production commit `dae061c2c85adb047db13c465d1973d9e08100cd` and tree `4954957be7f70b250bbe3a21ae85f18bc5fb13e1`.

The validated command was:

```text
./mvnw clean verify -Pcoverage -Dtest=ReqRepo008AcceptanceTest,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

That run passed all 27 reactor projects and 5 Cucumber scenarios / 128 steps. It loaded the acceptance execution data into the cross-module aggregate report. It was focused Cucumber evidence and did not execute javaspec, so it is not represented as complete dual-tool coverage.

Production bytecode inputs are unchanged through current evidence commit `e3336f08d71036b6bf03eab3101b234fd6d2469f`. The commit-range diff from `dae061c2c85adb047db13c465d1973d9e08100cd` through `e3336f08d71036b6bf03eab3101b234fd6d2469f` contains only:

- `acceptance-tests/src/test/java/works/magrathea/git/reqrepo008/acceptance/VanillaRepositoryStartupReconciliationSteps.java`
- `src/test/resources/features/README.md`
- `src/test/resources/features/repository-creation-and-browsing.feature`

No production source or Maven descriptor changed in that range. The historical aggregate counters therefore remain applicable to the unchanged production classes; this bundle does not claim that coverage was rerun at the current commit.

## Compact counters

| Production surface | Instructions | Instruction coverage | Branches | Branch coverage |
|---|---:|---:|---:|---:|
| `PendingOnlineVanillaRepositoryReconciliationPort.Candidate` | 10 / 10 | 100% | no counters | not applicable |
| `VanillaRepositoryStartupReconciler` | 35 / 35 | 100% | no counters | not applicable |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter` | 103 / 128 | 80.47% | 9 / 16 | 56.25% |
| `VanillaRepositoryStartupReconciliationLifecycle` | 81 / 87 | 93.10% | 4 / 8 | 50% |
| Three changed `LocalAuthenticationConfiguration` bean methods | 35 / 35 | 100% | no counters | not applicable |

The three changed configuration methods are the SQLite discovery adapter, application reconciler, and Bootstrap lifecycle bean methods. Their 100% result is method-scoped and must not be widened to the whole configuration class.

## Deferred gaps

The aggregate report records 25 missed instructions and 7 missed branches in the SQLite adapter, plus 6 missed instructions and 4 missed branches in the lifecycle. JaCoCo branch counters are bytecode counters rather than named acceptance cases. Source inspection identifies these deferred path categories without asserting a one-to-one counter mapping:

- SQLite scheduler-bound rejection for an invalid thread cap or queue cap;
- malformed or non-canonical retained operation keys;
- the defensive more-than-one-row outcome, despite the production query's `LIMIT 1`;
- connection, PRAGMA, query, and cleanup/suppression failures;
- lifecycle scheduler-bound rejection for an invalid thread cap or queue cap;
- a repeated application-ready event after the one-shot trigger;
- lifecycle closure before or without an active subscription.

The scenario covers one real empty-discovery completion and one controlled post-Git completion failure. It expressly defers detailed empty-discovery, authorization-denial, retained-intent, aggregate, reservation, grant, hosted-storage, blocked/corrupt-row, incompatible-storage, and completion-failure matrices. Separate process, JVM, container, crash, scheduled, batched, polling, backoff, public API, browser, and release boundaries are also outside this evidence.
