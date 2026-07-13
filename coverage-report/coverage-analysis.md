# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 9.841 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the preceding clean REQ-GOV-001 run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | Baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 6,651 | 7,235 | 91.9% | 92.0% (4,777/5,192) | -0.1 pp |
| Branches | 316 | 465 | 68.0% | 70.3% (227/323) | -2.3 pp |
| Lines | 1,319 | 1,454 | 90.7% | 90.6% (967/1,067) | +0.1 pp |
| Methods | 311 | 319 | 97.5% | 96.9% (221/228) | +0.6 pp |
| Classes | 68 | 72 | 94.4% | 93.0% (53/57) | +1.4 pp |

The combined classic-bootstrap and CompiledPolicy-bootstrap changes added 387 executable lines and covered 352 of them. They added 91 methods and 15 classes, with 90 methods and all 15 classes exercised. Branch coverage fell 2.3 percentage points because the new orchestration, policy-shape validation, Git failure defenses, provenance rollback/idempotency guards, and constructor invariants have substantially more alternatives than the successful REQ-GOV-008 scenario exercises. This is visible but not a severe aggregate regression: line coverage improved slightly, instruction coverage remained effectively stable, and method/class coverage improved.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 168/175 (96.0%) | 31/38 (81.6%) | 19/19 |
| `repository-governance-reactive-repository-application` | 40/41 (97.6%) | 3/6 (50.0%) | 6/6 |
| `repository-governance-reactive-application` | 264/298 (88.6%) | 54/92 (58.7%) | 19/20 |
| `repository-governance-reactive-infrastructure` | 673/751 (89.6%) | 216/305 (70.8%) | 8/8 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-008 and CompiledPolicy-bootstrap focused coverage

| Production class or scope | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `CompiledPolicy` domain family | 833/860 (96.9%) | 150/155 (96.8%) | 31/38 (81.6%) | 41/41 (100.0%) |
| `CompiledPolicy.checkBootstrap` | 91/102 (89.2%) | 18/20 (90.0%) | 12/14 (85.7%) | 1/1 (100.0%) |
| `CompiledPolicy.BootstrapDeclaration` | 71/76 (93.4%) | 15/16 (93.8%) | 1/2 (50.0%) | 4/4 (100.0%) |
| `CompiledPolicy.BootstrapConformance` | 19/24 (79.2%) | 4/5 (80.0%) | 1/2 (50.0%) | 1/1 (100.0%) |
| `InitializeGovernedRepositoryUseCase` | 344/384 (89.6%) | 60/67 (89.6%) | 18/34 (52.9%) | 19/20 (95.0%) |
| `LocalBareHostedRepositoryBootstrapAdapter` | 292/325 (89.8%) | 57/62 (91.9%) | 7/14 (50.0%) | 21/21 (100.0%) |
| `SqliteBootstrapProvenanceStore` | 374/409 (91.4%) | 78/85 (91.8%) | 10/18 (55.6%) | 24/24 (100.0%) |
| `StrictPolicyYamlValidator` | 997/1,076 (92.7%) | 204/241 (84.6%) | 134/181 (74.0%) | 20/20 (100.0%) |
| `StrictPolicyYamlValidator.inspectBootstrap` | 61/71 (85.9%) | 11/16 (68.8%) | 9/16 (56.3%) | 1/1 (100.0%) |
| `StrictPolicyYamlValidator.normalize` | 248/267 (92.9%) | 42/52 (80.8%) | 27/44 (61.4%) | 1/1 (100.0%) |

The CompiledPolicy javaspec covers declared bootstrap conformance, conflicting/extra/missing ref and atomicity violations, canonical bootstrap semantic hashing, candidate construction, and the new bootstrap records. The uncovered focused alternatives are bootstrap-not-declared and operation-mismatch results plus empty-ref, conformance-consistency, and blank-text constructor defenses.

The Cucumber scenario covers the authorized successful orchestration path: exact binding/profile resolution, ordinary policy check, seed commit creation, atomic expected-zero ref creation, complete resulting snapshot verification, durable provenance, activation, and a verified writable result. It also exercises the changed YAML validator's accepted classic-bootstrap declaration and compilation path.

Focused misses are unauthorized initialization, successful replay and failed retry, absent bootstrap declaration, exact-context and idempotency-request mismatch variants, ordinary-rule rejection, orchestration failure recording, a pre-existing or already-initialized Git ref snapshot, failed batch/verification defenses, SQLite outcome guards, activation rollback/not-found/idempotency-conflict defenses, and malformed/unsupported bootstrap YAML shapes. These are behavior/defensive-path gaps, not missing cross-module attribution.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 16 scenarios (95 steps) passed across eight requirement runners. REQ-GOV-008 contributed 1 scenario/8 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 2/2; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no uncovered forked-process agent path was observed.

Cross-module attribution is working: REQ-GOV-008 tests owned by `acceptance-tests` execute production classes from repository-governance domain, repository-application, application, and infrastructure modules, and `report-aggregate` attributes the counters to those owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate contains every focused class and all three expected execution-data files. Per policy, no Maven correction, broad fix, coverage gate, or behavior edit was made.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
