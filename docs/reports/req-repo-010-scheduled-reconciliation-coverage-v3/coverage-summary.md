# REQ-REPO-010 post-promotion clean coverage v3

## Result

`PASS_WITH_GAPS` at commit `aeff6b4846829203c97a23521d5877d4a735ea68` / tree `b2ee1835cc5b30c85f5c3c20a9f7d773b3445c1a`. The worktree was clean at admission and remained source-clean through the one exact Git-only `clean verify` invocation. Maven exited `0` with `BUILD SUCCESS` across 27 coverage-profile reactor projects in `02:10 min`; no target restoration or command interposition occurred.

The canonical feature is SHA-256 `9f8dec2a1906695ebd8196e6b7198dde190f0be60f5e95b39ba0eecf2cde0b2a` and remains source-declared `@implemented-and-validated`. This coverage run does not issue final requirements-quality approval or LATE documentation approval.

## Exact command and BDD evidence

```text
./mvnw clean verify -Pcoverage -Dtest=RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

| Evidence | Result |
|---|---:|
| javaspec | 20/20 examples |
| Cucumber selected regression | 7/7 scenarios; 224/224 steps |
| REQ-REPO-010 | 1/1 scenario; 56/56 steps |
| JaCoCo aggregate | loaded domain and acceptance execution data |
| Cross-module Bootstrap coverage | PASS, with no bootstrap-local `jacoco.exec` |

## Aggregate counters

| Counter | Covered / total | Percent |
|---|---:|---:|
| Instructions | 8,999 / 119,903 | 7.51% |
| Branches | 445 / 9,135 | 4.87% |
| Lines | 2,133 / 25,111 | 8.49% |
| Methods | 452 / 4,533 | 9.97% |
| Classes | 119 / 893 | 13.33% |

All aggregate, focused-class, and changed-method counters are byte-for-byte data-equivalent to pre-promotion V2. Deterministic `index.html` and `jacoco.csv` hashes are unchanged; JaCoCo execution-data and session-bearing XML hashes changed as expected for a fresh run. These focused percentages are not project-wide quality evidence.

## Production and evidence continuity

All six production files remain byte-identical to production commit `34469f462026482d50455bc308692820f1154885`:

| Production path | SHA-256 |
|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `cc7fd7fc40991f862e85f3ada2325b1ee620f6e1dd7f9b9020b7042a5f7fb072` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java` | `e07907fe19a548d9ba6beeb0ad9386c02614b8d3aae5189c9645b96c04ca1488` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java` | `3cfb982b6646738bd646fd8b4a4adff05fc7dee0851fca99eb8f2116d95812c3` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java` | `8a00c19ec015c3be7c5852034de9e647cd56d0b94fb4b4e9aea1681d05d8103c` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.java` | `2f5baa1818bb43ba308ce1e5710bace8c8fbe196644ef0379f688ee6b26b6f36` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/PendingOnlineVanillaRepositoryReconciliationPort.java` | `2a4417976167e315d6f65bee9bb6d0e2b009a67887b60202fccc3002ad134382` |

Immutable evidence chain:

- V1 historical clean-precondition gap manifest: `eea75cc932e6370097804e52d6970231d06d85aefd84bf2441c3162ec61b600e`;
- V2 pre-promotion clean coverage manifest: `ac93b561c414774e8c5db1d896e331b718679946f73f4540936011e945b16ff7`;
- implementation/RED technical manifest: `54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae`; and
- promotion technical manifest: `01f065df98c7f513ce56e0f51c6fa83c53097bb4caa4b6e4075ea6896613f657`.

No prior bundle, source, Gherkin/status, POM, ARC42/C4, frontend, or dataset file was modified. No commit was created.

## Retained gaps and pending gates

- REQ-REPO-009 separate-JVM execution still lacks JaCoCo attachment.
- Focused uncovered branches remain the scheduler-capacity/duration negatives, owner-context conflicts, duplicate/foreign ready events, fatal outer termination, and secondary close paths.
- Final same-revision requirements-quality review is pending.
- LATE ARC42/C4 documentation reconciliation is pending.
