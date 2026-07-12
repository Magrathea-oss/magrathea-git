# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 9.096 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the preceding clean REQ-GOV-002/003 run recorded on 2026-07-13.

| Counter | Covered | Total | Coverage | Baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 4,777 | 5,192 | 92.0% | 91.9% (4,297/4,675) | +0.1 pp |
| Branches | 227 | 323 | 70.3% | 72.1% (220/305) | -1.8 pp |
| Lines | 967 | 1,067 | 90.6% | 90.5% (871/962) | +0.1 pp |
| Methods | 221 | 228 | 96.9% | 97.1% (198/204) | -0.2 pp |
| Classes | 53 | 57 | 93.0% | 91.8% (45/49) | +1.2 pp |

The REQ-GOV-001 slice added 105 executable lines and covered 96 of them, and added 24 methods and 8 classes with 23 methods and all 8 classes exercised. Branch coverage declined because the new orchestration, query consistency, SQLite rollback/not-found, and binding rejection defenses are only partly exercised. The 1.8 pp branch decrease is visible but is not a severe aggregate regression; line and instruction coverage remained stable or improved.

## Module and package result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 94/98 (95.9%) | 11/14 (78.6%) | 12/12 |
| `repository-governance-reactive-repository-application` | 24/25 (96.0%) | 1/2 (50.0%) | 4/4 |
| `repository-governance-reactive-application` | 168/192 (87.5%) | 25/42 (59.5%) | 15/16 |
| `repository-governance-reactive-infrastructure` | 507/563 (90.1%) | 178/241 (73.9%) | 6/6 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-001 focused coverage

### Creation orchestration and governed query

| Production class or path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `CreateGovernedRepositoryUseCase` | 126/137 (92.0%) | 25/27 (92.6%) | 4/8 (50.0%) | 7/7 (100.0%) |
| `ViewRepositoryGovernanceUseCase` | 62/67 (92.5%) | 18/19 (94.7%) | 1/2 (50.0%) | 4/4 (100.0%) |
| `GovernedRepositoryMetadataRow` | 31/31 (100.0%) | 6/6 (100.0%) | n/a | 1/1 (100.0%) |
| `NamespaceCatalogService.createGovernedRepositoryPending` | 20/20 (100.0%) | 5/5 (100.0%) | n/a | 1/1 (100.0%) |
| `NamespaceCatalogService.findGovernanceByCanonicalPath` | 0/5 (0.0%) | 0/1 (0.0%) | n/a | 0/1 (0.0%) |

The Cucumber scenario exercises the successful authorize → exact profile resolution → pending catalog creation → binding revision-one flow and then queries the joined catalog/authority result. Misses are the unauthorized creation path, exact-selection mismatch alternatives, and catalog/authority lifetime-family conflict. The unused `NamespaceCatalogService` query delegation is not on the production query path because `ViewRepositoryGovernanceUseCase` consumes `NamespaceCatalogQueryRepository` directly.

### SQLite governed-repository additions

| Production path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `SqliteNamespaceCatalogAdapter` (whole class) | 326/347 (93.9%) | 75/81 (92.6%) | 5/12 (41.7%) | 17/17 (100.0%) |
| `createGovernedRepositoryPending` wrapper + callable | 72/77 (93.5%) | 16/19 (84.2%) | n/a | 2/2 (100.0%) |
| `findGovernanceByCanonicalPath` wrapper + callable | 42/58 (72.4%) | 10/13 (76.9%) | 1/8 (12.5%) | 2/2 (100.0%) |

The successful transaction and successful joined query are covered. Misses are transaction rollback and query not-found/resource-close exception bytecode. The low generated branch count is therefore a defensive-path gap, not missing cross-module attribution.

### Local bare Governance Git binding path

| Production path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `create` wrapper and reactive lambda | 10/10 (100.0%) | 2/2 (100.0%) | n/a | 2/2 (100.0%) |
| `createBindingSynchronously` | 54/64 (84.4%) | 10/12 (83.3%) | 4/6 (66.7%) | 1/1 (100.0%) |
| `resolve` wrapper and reactive lambda | 21/21 (100.0%) | 4/4 (100.0%) | n/a | 2/2 (100.0%) |
| `bindingRevisionPath`, `encodeBinding`, and `decodeBinding` | 52/52 (100.0%) | 14/14 (100.0%) | n/a | 3/3 (100.0%) |
| `LocalBareGovernanceGitStore` (whole class) | 918/960 (95.6%) | 191/199 (96.0%) | 48/60 (80.0%) | 40/40 (100.0%) |

Binding revision-one creation, immutable manifest encoding, commit, and resolution are covered. The focused misses are rejection of a non-one initial revision and rejection of a semantic hash that differs from the published profile. Duplicate binding rejection is covered.

Cross-module attribution is working: REQ-GOV-001 executes production classes owned by namespace catalog application/infrastructure and repository governance infrastructure from `acceptance-tests`, and `report-aggregate` attributes those counters to the owning reactor modules.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 15 scenarios (87 steps) passed across seven requirement runners. REQ-GOV-001 contributed 1 scenario/8 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec`, `CompiledPolicySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path, so no uncovered forked-process agent path was observed.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate includes all new REQ-GOV-001 classes, dependent-module classes exercised by Cucumber, and all three expected execution-data files. Per policy, no Maven correction, broad fix, coverage gate, or behavior edit was made.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

The focused REQ-GOV-001 gaps are the negative/defensive paths listed above. Broader misses remain alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
