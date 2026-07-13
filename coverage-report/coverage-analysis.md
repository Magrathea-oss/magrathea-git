# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 10.075 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-008 run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-008 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 6,660 | 7,239 | 92.0% | 91.9% (6,651/7,235) | +0.1 pp |
| Branches | 315 | 463 | 68.0% | 68.0% (316/465) | 0.0 pp |
| Lines | 1,324 | 1,458 | 90.8% | 90.7% (1,319/1,454) | +0.1 pp |
| Methods | 312 | 320 | 97.5% | 97.5% (311/319) | 0.0 pp |
| Classes | 68 | 72 | 94.4% | 94.4% (68/72) | 0.0 pp |

REQ-GOV-009 produced a net change of +4 executable lines with +5 covered lines and +1 method with that method covered. Refactoring changed the instruction and branch shapes, yielding +9 covered instructions over +4 total instructions and -1 covered branch over -2 total branches. Rounded aggregate branch coverage is unchanged, while line and instruction coverage each improved by 0.1 percentage point. No severe regression is present.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 168/175 (96.0%) | 31/38 (81.6%) | 19/19 |
| `repository-governance-reactive-repository-application` | 40/41 (97.6%) | 3/6 (50.0%) | 6/6 |
| `repository-governance-reactive-application` | 260/293 (88.7%) | 50/86 (58.1%) | 19/20 |
| `repository-governance-reactive-infrastructure` | 682/760 (89.7%) | 219/309 (70.9%) | 8/8 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-009 focused coverage

The counters below are from the clean aggregate report. The REQ-GOV-009 runner is correlated separately through its tagged Cucumber result and the acceptance JVM execution data.

| Production class or scope | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `InitializeGovernedRepositoryCommand` | 60/71 (84.5%) | 13/13 (100.0%) | 2/4 (50.0%) | 2/2 (100.0%) |
| `InitializeGovernedRepositoryUseCase` | 316/351 (90.0%) | 56/62 (90.3%) | 14/28 (50.0%) | 18/19 (94.7%) |
| `SqliteBootstrapProvenanceStore` | 411/446 (92.2%) | 87/94 (92.6%) | 13/22 (59.1%) | 26/26 (100.0%) |
| `LocalBareHostedRepositoryBootstrapAdapter` | 292/325 (89.8%) | 57/62 (91.9%) | 7/14 (50.0%) | 21/21 (100.0%) |
| `ClasspathBundledPolicyProfileLoader` | 116/136 (85.3%) | 21/26 (80.8%) | 4/8 (50.0%) | 9/9 (100.0%) |
| `StrictPolicyYamlValidator` | 997/1,076 (92.7%) | 204/241 (84.6%) | 134/181 (74.0%) | 20/20 (100.0%) |

The changed initialization path is exercised through authorization, exact binding and published-profile resolution, durable pending-state enforcement, expected-zero hosted ref creation, complete snapshot conformance, verified provenance activation, same-key replay, and rejection of a later different-key initialization. `requirePending` is covered, including its already-active rejection branch. The use case retains six uncovered lines and one uncovered synthetic method; remaining misses are defensive alternatives rather than missing acceptance-to-production attribution.

The changed provenance store gained the pending-state query and transactional activation path. All 26 methods are exercised; seven lines and nine branches remain uncovered around wrong-outcome guards, rollback/not-found/conflict defenses, and alternate encoded data conditions.

The protected-profile acceptance path loads `protected-main-via-pr-1.0.0.yaml` through `ClasspathBundledPolicyProfileLoader`, validates and compiles its `INITIALIZE refs/heads/main` declaration through `StrictPolicyYamlValidator`, creates `main` from expected zero, persists the exact resulting refs, and confirms that an ordinary `PUSH` to `main` remains denied. The focused Cucumber result is 1 passed scenario and 8 passed steps. The resource itself has no bytecode counters; coverage is evidenced through the instrumented loader, validator, application, Git adapter, and SQLite store.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 17 scenarios (103 steps) passed across nine requirement runners. REQ-GOV-009 contributed 1 scenario/8 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 2/2; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no uncovered forked-process agent path was observed.

Cross-module attribution is working: REQ-GOV-009 tests owned by `acceptance-tests` execute production classes from repository-governance domain, repository-application, application, and infrastructure modules, and `report-aggregate` attributes the counters to those owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate contains every focused class and all three expected execution-data files. Per policy, no Maven correction, broad fix, coverage gate, or behavior edit was made. The aggregate delta does not meet the severe-regression threshold.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
