# Coverage analysis

Status: **implemented-and-validated**  
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 9.811 s. JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (javaspec)
- `repository-governance-domain/target/jacoco.exec` (javaspec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-009 run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-009 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 6,859 | 7,471 | 91.8% | 92.0% (6,660/7,239) | -0.2 pp |
| Branches | 327 | 487 | 67.1% | 68.0% (315/463) | -0.9 pp |
| Lines | 1,366 | 1,506 | 90.7% | 90.8% (1,324/1,458) | -0.1 pp |
| Methods | 321 | 329 | 97.6% | 97.5% (312/320) | +0.1 pp |
| Classes | 69 | 73 | 94.5% | 94.4% (68/72) | +0.1 pp |

REQ-GOV-010/011 and their supporting capability/atomic adapter changes added 48 executable lines, of which 42 are covered; 232 instructions, of which 199 are covered; 24 branches, of which 12 are covered; nine methods, all covered; and one class, covered. The new defensive and short-circuit alternatives reduce rounded instruction coverage by 0.2 percentage point, branch coverage by 0.9 point, and line coverage by 0.1 point. Method and class coverage each improve by 0.1 point. The decline is visible but does not constitute a severe regression.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 168/175 (96.0%) | 31/38 (81.6%) | 19/19 |
| `repository-governance-reactive-repository-application` | 41/42 (97.6%) | 3/6 (50.0%) | 7/7 |
| `repository-governance-reactive-application` | 267/300 (89.0%) | 53/90 (58.9%) | 19/20 |
| `repository-governance-reactive-infrastructure` | 716/800 (89.5%) | 228/329 (69.3%) | 8/8 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-010/011 focused coverage

The counters below are from the clean aggregate report. The REQ-GOV-010/011 runners are correlated separately through their tagged Cucumber results and the acceptance JVM execution data.

| Production class or scope | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `HostedRepositoryBootstrapPort.Capabilities` | 6/6 (100.0%) | 1/1 (100.0%) | n/a | 1/1 (100.0%) |
| `InitializeGovernedRepositoryUseCase` | 357/392 (91.1%) | 63/69 (91.3%) | 17/32 (53.1%) | 21/22 (95.5%) |
| `LocalBareHostedRepositoryBootstrapAdapter` | 444/510 (87.1%) | 91/102 (89.2%) | 16/34 (47.1%) | 26/26 (100.0%) |
| `SqliteBootstrapProvenanceStore` | 411/446 (92.2%) | 87/94 (92.6%) | 13/22 (59.1%) | 26/26 (100.0%) |
| `ClasspathBundledPolicyProfileLoader` | 116/136 (85.3%) | 21/26 (80.8%) | 4/8 (50.0%) | 9/9 (100.0%) |
| `StrictPolicyYamlValidator` | 997/1,076 (92.7%) | 204/241 (84.6%) | 134/181 (74.0%) | 20/20 (100.0%) |

### Application capability preflight

`InitializeGovernedRepositoryUseCase.requireStorageCapabilities` is executed, with all three source lines and its method covered. Its capability decision lambda has all four source lines covered and 3/4 branches. REQ-GOV-010 covers the supported required-atomic path; REQ-GOV-011 covers fail-closed rejection when required atomicity is unavailable. In the latter case, initialization fails before `requirePending` or hosted ref mutation and failure provenance is recorded. The capability value class is fully covered.

The overall use case retains six uncovered lines and one uncovered synthetic method. Misses are authorization, absent-bootstrap, non-conforming-candidate, failed-attempt retry, exact-context mismatch, and different-request idempotency defenses rather than an acceptance-to-production attribution failure in the new capability path.

### Local JGit atomic adapter

The adapter's public `capabilities` method and its blocking lambda are fully covered. `supportsAtomicRefTransactions` has all five source lines covered (33/34 instructions and 4/8 branches), demonstrating evaluation against bare repository, format-v1, reftable, and JGit `performsAtomicTransactions()` conditions. Uncovered branches are short-circuit alternatives for invalid repository configurations.

`initializeSynchronously` has 21/28 lines and 6/14 branches covered. The covered REQ-GOV-010 path parses the real seed commit, observes an empty complete ref snapshot, requests one atomic `BatchRefUpdate`, creates `refs/heads/main` and `refs/heads/develop` from expected zero, verifies every command result, and verifies the complete resulting snapshot. Reftable repository creation is also covered at 18/20 lines and 4/8 branches.

The adapter's internal unsupported-storage guard is not entered because application preflight rejects REQ-GOV-011 before invoking mutation. Other remaining misses are defensive alternatives for an already-complete snapshot, a non-empty unexpected snapshot, a rejected atomic request, failed receive commands, and post-update snapshot mismatch. Thus the atomic success and capability-reporting paths are evidenced, while those adapter-local failures are not claimed as covered.

### Provenance and YAML loading

`SqliteBootstrapProvenanceStore` retains full method coverage. REQ-GOV-010 exercises pending-state verification, deterministic multi-ref provenance encoding, transactional verified activation, and durable readback. REQ-GOV-011 exercises failed-closed provenance without activation. Seven lines and nine branches remain uncovered around wrong-outcome guards, rollback/activation failure, idempotency conflict, missing metadata, and alternate encoded-data conditions.

`ClasspathBundledPolicyProfileLoader` loads the changed `git-flow-1.0.0.yaml` through the same ordered public catalog path as the other bundled profiles; all nine methods are covered. Its five uncovered lines are missing-resource, failed-validation, and descriptor-identity defenses. `StrictPolicyYamlValidator` validates and normalizes the Git Flow `INITIALIZE` declaration with exact refs `refs/heads/main` and `refs/heads/develop` and `REQUIRED` atomicity. All 20 validator methods are covered. The YAML resource itself has no bytecode counters; its evidence is the instrumented loader, validator/compiler, use case, JGit adapter, and provenance store.

The focused Cucumber result is 2 passed scenarios and 17 passed steps: REQ-GOV-010 contributes 1 scenario/9 steps and REQ-GOV-011 contributes 1 scenario/8 steps.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 19 scenarios (120 steps) passed across eleven requirement runners. REQ-GOV-010/011 contributed 2 scenarios/17 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **javaspec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 2/2; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no uncovered forked-process agent path was observed.

Cross-module attribution is working: REQ-GOV-010/011 tests owned by `acceptance-tests` execute production classes from repository-governance domain, repository-application, application, and infrastructure modules, and `report-aggregate` attributes the counters to those owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate contains every focused class and all three expected execution-data files. Per policy, no Maven correction, broad fix, coverage gate, or behavior edit was made. The aggregate delta does not meet the severe-regression threshold.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, deny/error, malformed persisted-field, compatibility, and failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain javaspec examples according to repository policy, not direct hand-written JUnit tests.
