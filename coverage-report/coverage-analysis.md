# Coverage analysis

Status: **implemented-and-validated; severe long-baseline branch regression flagged**
Evidence date: 2026-07-13

## Verification

Clean aggregate command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 11.476 s. The acceptance runners passed 26 scenarios and 177 steps, including the REQ-GOV-005 scenario with 7/7 hook-and-step executions. Acceptance Surefire reported 990 test cases, 964 skipped by runner filtering, with no failures or errors. JavaSpec passed `NamespacePathSpec` 1/1 and the repository-governance specifications 7/7 (`CompiledPolicySpec` 5/5, `ProfileSelectionSpec` 1/1, and `SemanticPolicyHashSpec` 1/1).

JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (JavaSpec)
- `repository-governance-domain/target/jacoco.exec` (JavaSpec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Aggregate reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-014 aggregate recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-014 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 16,202 | 17,976 | 90.1% | 90.5% (14,711/16,254) | -0.4 pp |
| Branches | 701 | 1,145 | 61.2% | 62.1% (651/1,049) | -0.8 pp |
| Lines | 3,245 | 3,616 | 89.7% | 90.0% (2,923/3,248) | -0.3 pp |
| Methods | 673 | 701 | 96.0% | 96.8% (603/623) | -0.8 pp |
| Classes | 128 | 133 | 96.2% | 95.9% (118/123) | +0.3 pp |

REQ-GOV-005 customization adds 368 executable lines, of which 322 are covered; 1,722 instructions, of which 1,491 are covered; 96 branches, of which 50 are covered; 78 methods, of which 70 are covered; and 10 classes, all of which are exercised. The added-code coverage is 87.5% lines and 52.1% branches.

There is **no severe regression against the immediately preceding aggregate**: the largest decline is 0.8 percentage points. The older REQ-GOV-010/011 branch baseline was 67.1%; the current 61.2% is a 5.9-point decline, so the existing **severe long-baseline branch regression is flagged again**. The successful customization story adds replay, collision, authorization, consistency, and transactional defensive branches that are not all exercised. Per user policy, no broad test fix, coverage gate, or behavior change was added.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 435/456 (95.4%) | 101/120 (84.2%) | 32/32 |
| `repository-governance-reactive-repository-application` | 183/199 (92.0%) | 21/48 (43.8%) | 20/21 |
| `repository-governance-reactive-application` | 682/763 (89.4%) | 155/276 (56.2%) | 34/35 |
| `repository-governance-reactive-infrastructure` | 1,347/1,544 (87.2%) | 350/565 (61.9%) | 13/13 |
| `code-review-reactive-repository-application` | 61/67 (91.0%) | 6/12 (50.0%) | 6/6 |
| `code-review-reactive-application` | 93/107 (86.9%) | 23/46 (50.0%) | 5/5 |
| `code-review-reactive-infrastructure` | 270/291 (92.8%) | 33/54 (61.1%) | 2/2 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-005 focused coverage

Focused command:

```text
./mvnw -pl acceptance-tests -am test -Pcoverage \
  -Dtest=ReqGov005AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Djacoco.destFile='${project.build.directory}/jacoco-req-gov-005.exec' \
  -Dstyle.color=never
```

The command passed in 3.784 s and generated `acceptance-tests/target/jacoco-req-gov-005.exec`. That isolated execution data was reported against the owning repository-governance application, repository-application, infrastructure, and domain class directories with the fully qualified JaCoCo 0.8.13 `report` goal. This preserves the clean reactor aggregate while directly proving cross-module execution from the acceptance module.

| Production class | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `StartProfileCustomizationUseCase` | 229/251 (91.2%) | 49/54 (90.7%) | 6/12 (50.0%) | 12/12 (100.0%) |
| `PublishProfileCustomizationUseCase` | 335/430 (77.9%) | 68/81 (84.0%) | 17/30 (56.7%) | 21/27 (77.8%) |
| `SqliteProfileCustomizationStore` | 566/660 (85.8%) | 135/159 (84.9%) | 18/40 (45.0%) | 25/27 (92.6%) |
| `PublishProfileVersionUseCase` | 86/103 (83.5%) | 16/19 (84.2%) | 3/6 (50.0%) | 4/4 (100.0%) |
| `StrictPolicyYamlValidator` | 1,013/1,528 (66.3%) | 207/336 (61.6%) | 119/261 (45.6%) | 23/28 (82.1%) |

The start path covers current SQLite authorization, exact current Governance Git binding resolution, immutable source and introducing-revision lookup, deterministic draft identity, and durable non-enforcing draft insertion. Its five uncovered lines are authorization denial, binding/source mismatch, and the unavailable-SHA-256 defensive fallback.

The publication path covers author reauthorization, explicit new family/version, unused-version lookup, durable publication intent, strict YAML validation and compilation, immutable Governance Git publication, SQLite completion, exact replay, and unchanged active binding. Uncovered alternatives include unauthorized or mismatched authors/requests, target collision, prepared-intent recovery, malformed completed state, and consistency failures.

The SQLite store covers schema initialization, authorization grant/read, replay-safe start, draft reload, publication preparation, published-state transition, exact replay reads, SQLite reopening, and bounded scheduling. Remaining misses are collision, rollback, concurrent-change, invalid-author, and malformed publication alternatives.

### Governance Git source lookup and publication

These method counters come only from the isolated REQ-GOV-005 execution:

| `LocalBareGovernanceGitStore` path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `resolveCustomizationSource` plus worker lambda | 28/28 (100.0%) | 5/5 (100.0%) | n/a | 2/2 |
| `loadProfile` | 49/49 (100.0%) | 11/11 (100.0%) | n/a | 1/1 |
| `findIntroducingRevision` | 45/55 (81.8%) | 13/15 (86.7%) | 5/8 (62.5%) | 1/1 |
| `publish` entry, worker lambda, and `publishSynchronously` | 63/68 (92.6%) | 12/13 (92.3%) | 2/4 (50.0%) | 3/3 |
| shared Git `commit` | 102/109 (93.6%) | 24/25 (96.0%) | 9/10 (90.0%) | 1/1 |

The focused story reads the exact source YAML and manifest, walks Git history to the introducing commit, publishes a new source/manifest pair, and updates the governance ref by expected-old-object-ID compare-and-set. Misses are the absent-history, duplicate immutable version, and failed compare-and-set alternatives; successful lookup and publication are evidenced.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; all 26 scenarios and 177 steps passed. REQ-GOV-005 contributed 1 scenario and 7 hook-and-step executions. Both aggregate and isolated execution files were observed.
- **JavaSpec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 5/5; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were loaded by `report-aggregate`, preserving pure-domain coverage alongside Cucumber evidence.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no missing forked-process coverage path was observed.

Cross-module attribution is working: tests owned by `acceptance-tests` execute and report production classes from repository-governance domain, application, repository-application, and infrastructure modules.

## Coverage configuration assessment

No coverage configuration defect was found. The aggregate declares all repository-governance production modules, includes every requested focused class, and loads all three expected aggregate execution-data files. The focused execution also reports the acceptance data against each owning module. No easy Maven correction was necessary; no coverage POM, broad coverage fix, coverage gate, or behavior file was changed for this refresh.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAllowedRawReceivePackCommandSet`: 0/9 lines, 0/2 methods
- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, authorization denial/error, malformed persisted-state, replay collision, rollback, concurrency, compatibility, and adapter-failure paths. They are recorded without adding broad fixes or gates.
