# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 9.220 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the clean REQ-GOV-026 run recorded on 2026-07-12.

| Counter | Covered | Total | Coverage | Baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 4,297 | 4,675 | 91.9% | 92.1% (4,070/4,418) | -0.2 pp |
| Branches | 220 | 305 | 72.1% | 73.0% (214/293) | -0.9 pp |
| Lines | 871 | 962 | 90.5% | 90.7% (822/906) | -0.2 pp |
| Methods | 198 | 204 | 97.1% | 96.8% (182/188) | +0.3 pp |
| Classes | 45 | 49 | 91.8% | 90.7% (39/43) | +1.1 pp |

The bundled initial-catalog slice added 56 executable lines and covered 49 of them; all 16 added methods and all 6 added classes were exercised. Instruction, branch, and line percentages declined slightly because the loader's defensive failure paths were not exercised. This is not a severe aggregate regression.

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
| `repository-governance-reactive-application` | 168/192 (87.5%) | 25/42 (59.5%) | 15/16 |
| `repository-governance-reactive-infrastructure` | 506/563 (89.9%) | 177/241 (73.4%) | 6/6 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and are still present in the aggregate report.

## REQ-GOV-002/003 focused coverage

| Production class | Instructions | Lines | Branches | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `ViewInitialProfileCatalogUseCase` | 38/38 (100.0%) | 13/13 (100.0%) | n/a | 3/3 (100.0%) | 1/1 |
| `ClasspathBundledPolicyProfileLoader` | 116/136 (85.3%) | 21/26 (80.8%) | 4/8 (50.0%) | 9/9 (100.0%) | 1/1 |

Cross-module attribution is working: the REQ-GOV-002/003 Cucumber runner executes both classes from `acceptance-tests`, and the aggregate report attributes them to their owning application and infrastructure modules. The use case is fully covered. Loader misses are its missing-resource, public-validation-failure, and descriptor-identity-mismatch defenses; these do not indicate a JaCoCo attachment or aggregation problem.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 14 scenarios (79 steps) passed across six requirement runners, including REQ-GOV-002/003 at 2 scenarios/11 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec`, `CompiledPolicySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` each passed 1/1. The two domain execution files were generated and loaded, preserving domain coverage alongside the acceptance execution data.
- No separate server or CLI JVM is launched by either current test path, so no uncovered forked-process agent path was observed.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate report includes the new REQ-GOV-002/003 application and infrastructure classes and their source directories, and all three expected execution-data files are loaded. No Maven or JaCoCo configuration was changed, and no coverage gate was added.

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
- `InitialProfileCatalogQuery`: 1/2
- `PublicPolicyAuthoringService`: 1/2
- `CompiledPolicyPersistenceFields`: 7/10
- `InitialProfileCatalog.Entry`: 1/2
- `RebuildGovernanceProjectionsUseCase`: 12/20
- `ClasspathBundledPolicyProfileLoader`: 4/8
- `LocalFilesystemGovernanceProjectionStore`: 13/24
- `StrictPolicyYamlValidator`: 113/149
- `LocalBareGovernanceGitStore`: 47/60

The focused misses are primarily defensive loader failures; broader misses remain alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
