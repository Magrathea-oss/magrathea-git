# Coverage analysis

Status: **implemented-and-validated; no new severe regression**
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 11.434 s. Maven reported 754 tests with no failures or errors. The acceptance runners passed 24 scenarios and 161 steps, including the REQ-GOV-013 scenario with 9/9 steps. JavaSpec passed `NamespacePathSpec` 1/1 and the repository-governance specifications 5/5, including `CompiledPolicySpec` 3/3.

JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (JavaSpec)
- `repository-governance-domain/target/jacoco.exec` (JavaSpec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

Reports:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The XML and CSV counters agree. The HTML report is generated from the same aggregate execution.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-012 aggregate run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-012 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 10,955 | 12,218 | 89.7% | 88.8% (7,951/8,951) | +0.8 pp |
| Branches | 505 | 805 | 62.7% | 62.1% (362/583) | +0.6 pp |
| Lines | 2,187 | 2,458 | 89.0% | 88.3% (1,587/1,798) | +0.7 pp |
| Methods | 480 | 498 | 96.4% | 95.6% (373/390) | +0.7 pp |
| Classes | 97 | 102 | 95.1% | 94.0% (79/84) | +1.1 pp |

The REQ-GOV-013 and CompiledPolicy merge changes add 660 executable lines, of which 600 are covered; 3,267 instructions, of which 3,004 are covered; 222 branches, of which 143 are covered; 108 methods, of which 107 are covered; and 18 classes, all of which are covered.

There is **no new severe regression** against the immediately preceding aggregate. Against the older REQ-GOV-010/011 baseline, branch coverage is still 4.4 percentage points lower (62.7% versus 67.1%), but this has narrowed from the previously flagged 5.0-point decline. Per policy, this report does not add a broad test fix, coverage gate, or behavior change.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 269/282 (95.4%) | 61/74 (82.4%) | 24/24 |
| `repository-governance-reactive-repository-application` | 76/89 (85.4%) | 11/30 (36.7%) | 10/11 |
| `repository-governance-reactive-application` | 384/430 (89.3%) | 89/148 (60.1%) | 24/25 |
| `repository-governance-reactive-infrastructure` | 860/1,003 (85.7%) | 270/417 (64.7%) | 10/10 |
| `code-review-reactive-repository-application` | 61/67 (91.0%) | 6/12 (50.0%) | 6/6 |
| `code-review-reactive-application` | 93/107 (86.9%) | 23/46 (50.0%) | 5/5 |
| `code-review-reactive-infrastructure` | 270/291 (92.8%) | 33/54 (61.1%) | 2/2 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-013 focused coverage

The counters below come from the clean aggregate. The REQ-GOV-013 Cucumber result is correlated separately through its runner result and the acceptance JVM execution data.

| Production class or path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `CompiledPolicy.authorizePullRequestMerge` | 97/97 (100.0%) | 22/22 (100.0%) | 14/14 (100.0%) | 1/1 (100.0%) |
| `CompiledPolicy` domain family | 1,340/1,397 (95.9%) | 251/262 (95.8%) | 61/74 (82.4%) | 57/57 (100.0%) |
| `ExecutePullRequestMergeUseCase` family | 420/481 (87.3%) | 70/82 (85.4%) | 21/42 (50.0%) | 13/14 (92.9%) |
| `LocalBarePullRequestMergeAdapter` | 447/487 (91.8%) | 92/100 (92.0%) | 14/22 (63.6%) | 23/23 (100.0%) |
| `SqlitePullRequestMergeStore` | 782/827 (94.6%) | 178/191 (93.2%) | 19/32 (59.4%) | 31/31 (100.0%) |
| `CompiledPolicyPersistenceFields` | 448/488 (91.8%) | 79/89 (88.8%) | 37/50 (74.0%) | 9/9 (100.0%) |
| `StrictPolicyYamlValidator` | 1,186/1,292 (91.8%) | 244/290 (84.1%) | 164/227 (72.2%) | 26/26 (100.0%) |

The four newly requested code-review/domain paths were absent from the REQ-GOV-012 report except for the older portion of the `CompiledPolicy` family. The family expanded from 155 to 262 executable lines: 101 of the 107 added lines are covered. Its branch coverage rose from 81.6% to 82.4%, while line coverage changed from 96.8% to 95.8% because defensive record-validation lines were added but not executed.

### CompiledPolicy merge authorization

The complete `authorizePullRequestMerge` method is covered, including fail-closed outcomes for no declaration, missing facts, undeclared target, disallowed strategy, insufficient approvals, missing checks, and the allowed single-strategy effect plan. Its `deniedMerge` helper is also fully covered at 11/11 instructions and 2/2 lines.

The aggregate combines JavaSpec and Cucumber data, so only the successful protected-main decision is attributed specifically to the REQ-GOV-013 scenario. The full decision matrix is evidenced collectively by `CompiledPolicySpec` and acceptance execution. Remaining `CompiledPolicy` family misses are defensive constructor invariants and older bootstrap/matcher alternatives, not the authorization method itself.

### Typed merge use case

The passing scenario covers current binding/profile resolution, persisted-policy decoding and semantic-hash verification, current pull-request and principal lookup, approval/check/tip/strategy policy authorization, typed merge delegation, returned two-parent topology validation, completion/audit delegation, and receipt construction.

The uncovered use-case paths are fail-closed alternatives: unavailable/unauthorized or non-open state, stale accepted merge facts, denied policy diagnostics, malformed returned topology, accepted-binding mismatch, immutable-profile inconsistency, and manifest-hash mismatch. The only entirely uncovered generated method is the diagnostic-code reduction lambda. The successful orchestration path is evidenced; these denial/error paths are not.

### Local bare Git merge adapter

The report covers all 23 methods and the successful real merge path: source and target ref reread, merge-commit creation, persisted parent-order verification, expected-old-ID target update, post-update ref verification, bounded scheduling, repository creation/opening, and acceptance fixture helpers.

Eight lines remain uncovered in unsupported-strategy, changed-ref, invalid-topology, failed post-CAS verification, invalid-parent-object, failed ref-update, and missing-ref exceptions. These are defensive failures; the successful merge-commit and compare-and-set path is coverage-evidenced.

### SQLite pull-request merge store

The report covers all 31 methods, including schema initialization, open pull-request/current approval/check/permission persistence, current state and authorization reads, transactional completion, audit/check/parent insertion, deterministic audit reload after reopening SQLite, connection setup, and bounded scheduling.

Thirteen lines remain uncovered around absent pull-request lookup, SQL rollback/rethrow, changed-before-completion rejection, failed audit insertion, missing generated audit ID, and alternate boolean outcomes. The successful transaction and durable readback are evidenced; defensive database failures are not.

## YAML and persistence integration

| Integration path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `StrictPolicyYamlValidator.inspectPullRequestMerge` | 47/53 (88.7%) | 8/11 (72.7%) | 6/12 (50.0%) | 1/1 |
| `StrictPolicyYamlValidator.normalizePullRequestMerge` | 47/52 (90.4%) | 12/13 (92.3%) | 6/10 (60.0%) | 1/1 |
| `CompiledPolicyPersistenceFields` merge encoder | 89/89 (100.0%) | 11/11 (100.0%) | 6/6 (100.0%) | 1/1 |
| `CompiledPolicyPersistenceFields.decodePullRequestMerge` | 53/65 (81.5%) | 13/16 (81.2%) | 8/14 (57.1%) | 1/1 |

The bundled protected-main YAML passes the strict shared schema and normalization path. Its typed merge declaration is included in canonical semantic hashing, encoded into normalized persistence fields, decoded by the merge use case, and checked against the immutable profile manifest. This successful YAML-to-domain-to-persistence round trip is covered.

The remaining focused misses are malformed merge mapping/sequence/scalar alternatives, incomplete persisted merge fields, and unsupported persisted numbers or strategy names. They are defensive rejection paths and are not claimed by the successful REQ-GOV-013 scenario.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 24 scenarios and 161 steps passed across thirteen requirement runners. REQ-GOV-013 contributed 1 scenario and 9 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **JavaSpec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 3/3; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving pure-domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no missing forked-process agent path was observed.

Cross-module attribution is working: tests owned by `acceptance-tests` execute production classes from code-review and repository-governance reactor modules, and `report-aggregate` attributes their counters to the owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate already declares all code-review and repository-governance production modules, contains every requested focused class, and loads all three expected execution-data files. No Maven correction was necessary. No POM, broad coverage fix, coverage gate, or behavior file was changed for this refresh.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAllowedRawReceivePackCommandSet`: 0/9 lines, 0/2 methods
- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, denial/error, malformed persisted-field, compatibility, rollback, and adapter-failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain JavaSpec examples according to repository policy, not direct hand-written JUnit tests.
