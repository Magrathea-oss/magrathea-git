# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-12

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 9.302 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the clean REQ-GOV-018 run recorded earlier on 2026-07-12.

| Counter | Covered | Total | Coverage | Baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 4,070 | 4,418 | 92.1% | 91.6% (3,476/3,793) | +0.5 pp |
| Branches | 214 | 293 | 73.0% | 71.3% (189/265) | +1.7 pp |
| Lines | 822 | 906 | 90.7% | 90.2% (714/792) | +0.6 pp |
| Methods | 182 | 188 | 96.8% | 96.2% (154/160) | +0.6 pp |
| Classes | 39 | 43 | 90.7% | 87.5% (28/32) | +3.2 pp |

REQ-GOV-026 added 114 executable lines and covered 108 of them in the aggregate comparison. No severe aggregate regression was observed; every aggregate percentage increased.

## Module and package result

Each currently analyzable module contains one production package, so module and package line/branch results are identical.

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 2/2 (100.0%) | n/a | 2/2 |
| `namespace-catalog-reactive-application` | 28/28 (100.0%) | 2/2 (100.0%) | 4/4 |
| `namespace-catalog-reactive-infrastructure` | 47/47 (100.0%) | 4/4 (100.0%) | 1/1 |
| `repository-governance-domain` | 94/98 (95.9%) | 11/14 (78.6%) | 12/12 |
| `repository-governance-reactive-repository-application` | 24/25 (96.0%) | 1/2 (50.0%) | 4/4 |
| `repository-governance-reactive-application` | 141/163 (86.5%) | 23/38 (60.5%) | 11/12 |
| `repository-governance-reactive-infrastructure` | 484/536 (90.3%) | 173/233 (74.2%) | 4/4 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and are still present in the aggregate report.

## REQ-GOV-026 focused coverage

The CompiledPolicy row combines the top-level class and its nine nested production classes.

| Production class/slice | Instructions | Lines | Branches | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `CompiledPolicy` family | 426/444 (95.9%) | 76/78 (97.4%) | 11/14 (78.6%) | 24/24 (100.0%) | 10/10 |
| `StrictPolicyYamlValidator` | 835/896 (93.2%) | 173/200 (86.5%) | 113/149 (75.8%) | 19/19 (100.0%) | 1/1 |
| `CompiledPolicyPersistenceFields` conversion | 148/160 (92.5%) | 25/28 (89.3%) | 7/10 (70.0%) | 3/3 (100.0%) | 1/1 |
| `PublishProfileVersionUseCase` | 86/103 (83.5%) | 16/19 (84.2%) | 3/6 (50.0%) | 4/4 (100.0%) | 1/1 |
| `RebuildGovernanceProjectionsUseCase` | 185/220 (84.1%) | 44/51 (86.3%) | 12/20 (60.0%) | 5/5 (100.0%) | 1/1 |

Cross-module attribution is working: `CompiledPolicy` is exercised by both its domain javaspec and the acceptance JVM, while validator, persistence conversion, publication, and rebuild execution from `acceptance-tests` is attributed to their owning production modules. Compared with the REQ-GOV-018 baseline, rebuild moved from 41/48 to 44/51 covered lines without losing covered lines; its branch result remains 12/20.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 12 scenarios (68 steps) passed across five requirement runners, including REQ-GOV-026 at 1 scenario/6 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec`, `CompiledPolicySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` each passed 1/1. The two domain execution files were generated and loaded. `CompiledPolicySpec` correlates with the focused CompiledPolicy coverage above.
- No separate server or CLI JVM is launched by either current test path, so no uncovered forked-process agent path was observed.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate report includes all newly introduced REQ-GOV-026 production classes and source directories, and all three expected execution-data files are loaded. No Maven or JaCoCo configuration was changed, and no coverage gate was added.

## Current gaps

Completely untested executable production classes remain unchanged:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Classes with missed branches:

- `CompiledPolicy`: 8/10
- `CompiledPolicy.ExactMatcher`: 3/4
- `RepositoryProfileBinding`: 1/2
- `PublishProfileVersionUseCase`: 3/6
- `PublicPolicyAuthoringService`: 1/2
- `CompiledPolicyPersistenceFields`: 7/10
- `RebuildGovernanceProjectionsUseCase`: 12/20
- `LocalFilesystemGovernanceProjectionStore`: 13/24
- `StrictPolicyYamlValidator`: 113/149
- `LocalBareGovernanceGitStore`: 47/60

The focused misses are primarily alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
