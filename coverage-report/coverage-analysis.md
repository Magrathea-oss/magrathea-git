# Coverage analysis

Status: **implemented-and-validated; severe aggregate branch regression flagged**
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 10.536 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-010/011 run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-010/011 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 7,951 | 8,951 | 88.8% | 91.8% (6,859/7,471) | -3.0 pp |
| Branches | 362 | 583 | 62.1% | 67.1% (327/487) | -5.0 pp |
| Lines | 1,587 | 1,798 | 88.3% | 90.7% (1,366/1,506) | -2.4 pp |
| Methods | 373 | 390 | 95.6% | 97.6% (321/329) | -2.0 pp |
| Classes | 79 | 84 | 94.0% | 94.5% (69/73) | -0.5 pp |

The reactor changes since the baseline add 292 executable lines, of which 221 are covered; 1,480 instructions, of which 1,092 are covered; 96 branches, of which 35 are covered; 61 methods, of which 52 are covered; and 11 classes, of which ten are covered.

**Severe regression flag:** aggregate branch coverage falls 5.0 percentage points. Instruction, line, and method coverage also fall materially. The largest focused cause is intentional denial-only execution: the REQ-GOV-012 scenarios fully exercise the deny/audit path while the policy-allowed command-set construction and the adapter's complete ref-mutation path remain unexecuted. This report flags the regression rather than adding broad tests, a coverage gate, or behavior changes.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 168/175 (96.0%) | 31/38 (81.6%) | 19/19 |
| `repository-governance-reactive-repository-application` | 76/89 (85.4%) | 11/30 (36.7%) | 10/11 |
| `repository-governance-reactive-application` | 349/391 (89.3%) | 68/120 (56.7%) | 24/25 |
| `repository-governance-reactive-infrastructure` | 820/954 (86.0%) | 240/371 (64.7%) | 10/10 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-012 focused coverage

The counters below are from the clean aggregate report. REQ-GOV-012 is correlated separately through its tagged Cucumber result and the acceptance JVM execution data.

| Production class or path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `ExecuteRawReceivePackCommandSetUseCase` | 282/331 (85.2%) | 51/59 (86.4%) | 12/24 (50.0%) | 13/14 (92.9%) |
| `LocalBareHostedRawReceivePackMutationAdapter` | 201/414 (48.6%) | 44/89 (49.4%) | 4/30 (13.3%) | 14/20 (70.0%) |
| `SqliteRawReceivePackDenialAuditStore` | 269/286 (94.1%) | 60/65 (92.3%) | 8/12 (66.7%) | 13/13 (100.0%) |
| `CompiledPolicy.evaluate` | 58/58 (100.0%) | 10/10 (100.0%) | 4/4 (100.0%) | 1/1 (100.0%) |
| `CompiledPolicy.ExactMatcher.matches` | 21/21 (100.0%) | 2/2 (100.0%) | 3/4 (75.0%) | 1/1 (100.0%) |
| `CompiledPolicy` domain family | 833/860 (96.9%) | 150/155 (96.8%) | 31/38 (81.6%) | 41/41 (100.0%) |

### Raw command-set use case

The four REQ-GOV-012 examples cover current authoritative binding resolution, exact immutable profile resolution, accepted binding revision/hash verification, compiled-policy decoding and manifest-hash verification, complete command-set evaluation, deny receipt creation, and durable audit delegation. The `audit` and `receipt` helpers are fully covered. The nested `Context` record is also fully covered at 1/1 line and 1/1 method.

Eight use-case lines remain uncovered: invalid invocation rejection, the four-line entirely-allowed construction/mutation arm, and three fail-closed mismatch throw sites for accepted binding identity, immutable profile consistency, and compiled-profile manifest hash. The only uncovered synthetic method is the allowed-result mapping lambda. Thus denial is evidenced, while policy-allowed mutation is explicitly not claimed.

### Local JGit mutation adapter

The adapter contributes covered setup and observation paths used by the real acceptance fixture: constructor, commit graph storage, ref snapshots, ancestry checks, repository opening, bounded blocking scheduling, safe repository-path encoding, and close. This accounts for 44 covered lines.

The public `execute` method and `executeSynchronously` mutation path have 0 covered executable lines and methods. Consequently expected-old-ID checks, object validation, the atomic reftable guard, `BatchRefUpdate`, receive-command result checks, and post-transaction snapshot verification are not coverage-evidenced by this denial requirement. This is expected for four scenarios whose required outcome is rejection before mutation, but it is the main focused coverage gap and contributes strongly to the branch regression. The associated `PolicyAllowedRawReceivePackCommandSet` is a newly completely untested executable class (0/9 lines).

### SQLite denial audit store

The store covers initialization, the valid denied-command-set guard outcome, transactional batch insertion of all four denial forms, field binding, commit, durable ordered readback, decoding, bounded scheduling, connection opening, and close. All 13 methods are covered.

Five lines remain uncovered around empty/non-denied input rejection, incomplete batch detection, and SQL rollback/rethrow. The accepted denial transaction and durable readback path are coverage-evidenced; these defensive failures are not.

### Compiled policy denial path

`ExecuteRawReceivePackCommandSetUseCase.evaluate` strips `refs/heads/`, constructs exact branch facts, and invokes `CompiledPolicy.evaluate`. The aggregate report shows the entire `CompiledPolicy.evaluate` method covered, including deny precedence, allow, and no-match outcomes. `ExactMatcher.matches` has full line and instruction coverage; its one missing branch is an alternate optional-path condition outside the branch-only protected-main facts.

REQ-GOV-012 specifically demonstrates the protected-main exact matcher and deny result through four raw creation, fast-forward, divergent-force, and deletion proposals. Because the aggregate merges javaspec and all acceptance execution data, it does not attribute the allow and no-match branches exclusively to REQ-GOV-012; only the deny path is claimed for the focused scenarios.

The focused Cucumber result is 4 passed scenarios and 32 passed steps.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 23 scenarios (152 steps) passed across twelve requirement runners. REQ-GOV-012 contributed 4 scenarios/32 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 2/2; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no uncovered forked-process agent path was observed.

Cross-module attribution is working: REQ-GOV-012 tests owned by `acceptance-tests` execute production classes from repository-governance domain, repository-application, application, and infrastructure modules, and `report-aggregate` attributes the counters to those owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate contains all requested focused classes and all three expected execution-data files. No Maven correction was necessary. Per policy, no broad fix, coverage gate, or behavior edit was made.

## Current gaps

Completely untested executable production classes are:

- `PolicyAllowedRawReceivePackCommandSet`: 0/9 lines, 0/2 methods
- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, allow/mutation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
