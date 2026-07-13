# Coverage analysis

Status: **implemented-and-validated; severe long-baseline branch regression flagged**
Evidence date: 2026-07-13

## Verification

Clean aggregate command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 11.785 s. Cucumber passed 27 scenarios and 184 steps. Acceptance Surefire reported 1,056 test cases, 1,029 skipped by runner filtering, with no failures or errors. JavaSpec passed `NamespacePathSpec` 1/1 and the repository-governance specifications 8/8 (`CompiledPolicySpec` 5/5 and `ProfileFamilyContinuitySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` 1/1 each).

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

The comparison baseline is the immediately preceding clean REQ-GOV-005 aggregate recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-005 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 17,091 | 18,924 | 90.3% | 90.1% (16,202/17,976) | +0.2 pp |
| Branches | 737 | 1,201 | 61.4% | 61.2% (701/1,145) | +0.2 pp |
| Lines | 3,447 | 3,829 | 90.0% | 89.7% (3,245/3,616) | +0.3 pp |
| Methods | 717 | 745 | 96.2% | 96.0% (673/701) | +0.2 pp |
| Classes | 138 | 143 | 96.5% | 96.2% (128/133) | +0.3 pp |

REQ-GOV-006 and its supporting profile-family-continuity slice add 213 executable lines, of which 202 are covered; 948 instructions, of which 889 are covered; 56 branches, of which 36 are covered; 44 methods, all covered; and 10 classes, all exercised. The added-code coverage is 94.8% lines and 64.3% branches.

There is **no severe regression against the immediately preceding aggregate**; every displayed counter improves. The older REQ-GOV-010/011 branch baseline was 67.1%; the current 61.4% remains 5.7 percentage points lower, so the existing **severe long-baseline branch regression is flagged again**. Per user policy, no broad test fix, coverage gate, or behavior change was added.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 444/465 (95.5%) | 113/134 (84.3%) | 33/33 |
| `repository-governance-reactive-repository-application` | 209/228 (91.7%) | 24/54 (44.4%) | 22/23 |
| `repository-governance-reactive-application` | 760/845 (89.9%) | 167/294 (56.8%) | 39/40 |
| `repository-governance-reactive-infrastructure` | 1,436/1,637 (87.7%) | 359/583 (61.6%) | 15/15 |
| `code-review-reactive-repository-application` | 61/67 (91.0%) | 6/12 (50.0%) | 6/6 |
| `code-review-reactive-application` | 93/107 (86.9%) | 23/46 (50.0%) | 5/5 |
| `code-review-reactive-infrastructure` | 270/291 (92.8%) | 33/54 (61.1%) | 2/2 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-006 focused coverage

Focused Cucumber command:

```text
./mvnw -pl acceptance-tests -am test -Pcoverage \
  -Dtest=ReqGov006AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Djacoco.destFile='${project.build.directory}/jacoco-req-gov-006.exec' \
  -Dstyle.color=never
```

The command passed in 3.837 s: the REQ-GOV-006 scenario passed 1/1 with 7/7 hook-and-step executions, and `acceptance-tests/target/jacoco-req-gov-006.exec` was generated. The isolated data was then reported in 0.698 s against the owning domain, repository-application, application, and infrastructure class directories:

```text
./mvnw \
  -pl repository-governance-domain,repository-governance-reactive-repository-application,repository-governance-reactive-application,repository-governance-reactive-infrastructure \
  org.jacoco:jacoco-maven-plugin:0.8.13:report \
  -Djacoco.dataFile=/home/paperboy/workspace/magrathea-git/acceptance-tests/target/jacoco-req-gov-006.exec \
  -Dstyle.color=never
```

The module-local focused HTML, XML, and CSV reports are under each owning module's `target/site/jacoco/`. This preserves the clean reactor aggregate while directly proving cross-module execution from the acceptance module.

| Production class | Aggregate lines / branches | Focused instructions | Focused lines | Focused branches | Focused methods |
|---|---:|---:|---:|---:|---:|
| `ProfileFamilyContinuity` | 9/9; 12/14 | 44/54 (81.5%) | 7/9 (77.8%) | 9/14 (64.3%) | 4/4 (100.0%) |
| `RequestProfileBindingUseCase` | 57/59; 10/14 | 235/245 (95.9%) | 57/59 (96.6%) | 10/14 (71.4%) | 8/8 (100.0%) |
| `GovernanceGitRequestProfileBindingAdapter` | 5/5; n/a | 20/20 (100.0%) | 5/5 (100.0%) | n/a | 3/3 (100.0%) |
| `SqliteRequestProfileBindingStore` | 84/88; 9/18 | 356/377 (94.4%) | 84/88 (95.5%) | 9/18 (50.0%) | 20/20 (100.0%) |

`ProfileFamilyContinuitySpec` supplements the focused story in the aggregate, raising the domain policy from 7/9 to 9/9 lines and from 9/14 to 12/14 branches. The focused story covers the different-family rejection, stable decision code and explanation, and unchanged binding. Its domain-only misses are invalid-constructor inputs and the same-family result, which is covered by JavaSpec in the aggregate.

The use case covers durable metadata lookup, exact current binding and published candidate resolution, execution-time authorization, family-continuity rejection, immutable active binding, and durable denial-audit persistence. Its two uncovered lines are defensive authority-consistency exceptions for a conflicting binding or mismatched Governance Git candidate.

The task-named Governance Git adapter is fully exercised. The SQLite store covers schema initialization, metadata lookup, authorization grant and read, denial insertion and decoding, bounded scheduling, and close. Its focused misses are absent metadata, the false/missing authorization alternatives, and the defensive unexpected insert-count exception. These are recorded as narrow gaps; no broad fix was made.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; all 27 scenarios and 184 steps passed. REQ-GOV-006 contributed one passing scenario and its isolated execution file was observed.
- **JavaSpec:** `ProfileFamilyContinuitySpec` passed 1/1 as part of the repository-governance 8/8 result. The clean aggregate loaded its domain execution file alongside Cucumber data. The focused Cucumber report intentionally contains only isolated story execution.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no missing forked-process coverage path was observed.

Cross-module attribution is working: tests owned by `acceptance-tests` execute and report the domain policy, application use case, Governance Git adapter, SQLite audit store, and repository-application data classes from their owning reactor modules.

## Coverage configuration assessment

No coverage configuration defect was found. The aggregate declares every repository-governance production module, includes all requested focused classes, and loads all three expected clean execution-data files. The focused acceptance execution can be reported against every owning class directory. No easy Maven correction was necessary; no coverage POM, broad coverage fix, coverage gate, or behavior file was changed for this refresh.

## Current severe or easy findings

- **Severe:** aggregate branch coverage remains 5.7 percentage points below the older REQ-GOV-010/011 baseline, although it improves by 0.2 points from the immediately preceding clean aggregate.
- **Easy coverage-tooling fixes:** none identified.

Completely untested executable production classes remain unchanged:

- `PolicyAllowedRawReceivePackCommandSet`: 0/9 lines, 0/2 methods
- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods
