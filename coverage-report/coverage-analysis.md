# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-12

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 8.490 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result

| Counter | Covered | Total | Coverage |
|---|---:|---:|---:|
| Instructions | 3,476 | 3,793 | 91.6% |
| Branches | 189 | 265 | 71.3% |
| Lines | 714 | 792 | 90.2% |
| Methods | 154 | 160 | 96.2% |
| Classes | 28 | 32 | 87.5% |

## Module and package result

Each currently analyzable module contains one production package, so module and package line/branch results are identical.

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 2/2 (100.0%) | n/a | 2/2 |
| `namespace-catalog-reactive-application` | 28/28 (100.0%) | 2/2 (100.0%) | 4/4 |
| `namespace-catalog-reactive-infrastructure` | 47/47 (100.0%) | 4/4 (100.0%) | 1/1 |
| `repository-governance-domain` | 18/20 (90.0%) | n/a | 2/2 |
| `repository-governance-reactive-repository-application` | 24/25 (96.0%) | 1/2 (50.0%) | 4/4 |
| `repository-governance-reactive-application` | 112/131 (85.5%) | 16/28 (57.1%) | 10/11 |
| `repository-governance-reactive-infrastructure` | 481/532 (90.4%) | 166/229 (72.5%) | 4/4 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and are still present in the aggregate report.

## REQ-GOV-018 and cross-module evidence

The REQ-GOV-018 Cucumber runner passed 1 scenario and 8 steps with no failures. The test JVM is in `acceptance-tests`, while the aggregate attributes its execution data to dependent production bundles. This confirms cross-module reporting for the projection/rebuild slice:

| Production class | Lines | Branches |
|---|---:|---:|
| `RebuildGovernanceProjectionsUseCase` | 41/48 (85.4%) | 12/20 (60.0%) |
| `LocalFilesystemGovernanceProjectionStore` | 120/136 (88.2%) | 13/24 (54.2%) |
| `GovernanceAuthoritySnapshot` | 4/4 (100.0%) | n/a |
| `ProjectionRebuildReceipt` | 3/3 (100.0%) | n/a |
| `PublishedProfileVersion` | 10/10 (100.0%) | n/a |

The new projection port interfaces appear in XML but correctly have no executable counters. No coverage configuration gap was found: all new classes and source directories are visible through the existing aggregate dependencies, and the acceptance execution data is loaded.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 11 scenarios (62 steps) passed across the four requirement runners. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` each passed 1/1. Their module-local execution files were generated and loaded. Correlated domain coverage includes `NamespacePath` 2/2 lines, `ProfileSelection` 1/1, and `SemanticPolicyHash` 17/19.
- No separate server or CLI JVM is launched by either current test path, so no uncovered forked-process agent path was observed.

## Current gaps

Completely untested executable production classes:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Classes with missed branches:

- `RepositoryProfileBinding`: 1/2 branches
- `PublishProfileVersionUseCase`: 3/6
- `PublicPolicyAuthoringService`: 1/2
- `RebuildGovernanceProjectionsUseCase`: 12/20
- `LocalFilesystemGovernanceProjectionStore`: 13/24
- `StrictPolicyYamlValidator`: 106/145
- `LocalBareGovernanceGitStore`: 47/60

REQ-GOV-018 misses validation/error branches in `RebuildGovernanceProjectionsUseCase` (source lines 54-91) and missing/corrupt projection and filesystem failure branches in `LocalFilesystemGovernanceProjectionStore` (source lines 112-252). These should be covered through additional readable Cucumber resilience/operational scenarios, not direct JUnit tests.

## Gate recommendation (not configured)

Do not add hard gates from one run. First confirm this baseline over at least three clean, deterministic reactor runs. If stable, an initial non-regression ratchet can be rounded down from observed evidence to **90% lines, 70% branches, and 87% classes globally**, while tracking governance modules separately. Raise the branch gate only after the identified error-path scenarios exist; avoid masking gaps with exclusions.
