# Coverage analysis

Status: **implemented-and-validated; severe long-baseline branch regression flagged**
Evidence date: 2026-07-13

## Verification

Command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 11.359 s. Maven reported 820 tests across the tested modules with no failures or errors. The acceptance runners passed 25 scenarios and 170 steps, including the REQ-GOV-014 scenario with 9/9 steps. JavaSpec passed `NamespacePathSpec` 1/1 and the repository-governance specifications 7/7, including `CompiledPolicySpec` 5/5.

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

The comparison baseline is the immediately preceding clean REQ-GOV-013 aggregate run recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-013 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 14,711 | 16,254 | 90.5% | 89.7% (10,955/12,218) | +0.8 pp |
| Branches | 651 | 1,049 | 62.1% | 62.7% (505/805) | -0.7 pp |
| Lines | 2,923 | 3,248 | 90.0% | 89.0% (2,187/2,458) | +1.0 pp |
| Methods | 603 | 623 | 96.8% | 96.4% (480/498) | +0.4 pp |
| Classes | 118 | 123 | 95.9% | 95.1% (97/102) | +0.8 pp |

REQ-GOV-014 lifecycle finish plus the CompiledPolicy lifecycle/composition additions add 790 executable lines, of which 736 are covered; 4,036 instructions, of which 3,756 are covered; 244 branches, of which 146 are covered; 125 methods, of which 123 are covered; and 21 classes, all of which are exercised.

There is **no new severe regression against the immediately preceding REQ-GOV-013 aggregate**: the largest decline is 0.7 percentage points in branches. However, the older REQ-GOV-010/011 branch baseline was 67.1%; the current 62.1% is a displayed 5.0-point decline, so the existing **severe long-baseline branch regression is flagged again**. The new lifecycle code substantially increases defensive branching while the single acceptance story exercises the successful finish path. Per user policy, this report does not add a broad test fix, coverage gate, or behavior change.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 435/456 (95.4%) | 101/120 (84.2%) | 32/32 |
| `repository-governance-reactive-repository-application` | 151/165 (91.5%) | 17/42 (40.5%) | 16/17 |
| `repository-governance-reactive-application` | 546/609 (89.7%) | 132/234 (56.4%) | 29/30 |
| `repository-governance-reactive-infrastructure` | 1,193/1,364 (87.5%) | 327/517 (63.2%) | 12/12 |
| `code-review-reactive-repository-application` | 61/67 (91.0%) | 6/12 (50.0%) | 6/6 |
| `code-review-reactive-application` | 93/107 (86.9%) | 23/46 (50.0%) | 5/5 |
| `code-review-reactive-infrastructure` | 270/291 (92.8%) | 33/54 (61.1%) | 2/2 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-014 focused coverage

The requested lifecycle adapter/store paths are named `LocalBareFeatureFinishAdapter` and `SqliteFeatureFinishStore` in the implementation.

| Production class or path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `CompiledPolicy.authorizeLifecycleTransition` | 139/139 (100.0%) | 51/51 (100.0%) | 16/16 (100.0%) | 1/1 (100.0%) |
| Lifecycle authorization/effect records | 124/134 (92.5%) | 21/23 (91.3%) | 6/8 (75.0%) | 5/5 (100.0%) |
| `CompiledPolicy` domain family | 2,145/2,234 (96.0%) | 417/436 (95.6%) | 101/120 (84.2%) | 87/88 (98.9%) |
| `FinishFeatureUseCase` family | 575/647 (88.9%) | 97/111 (87.4%) | 33/66 (50.0%) | 20/21 (95.2%) |
| `LocalBareFeatureFinishAdapter` | 533/583 (91.4%) | 105/115 (91.3%) | 20/34 (58.8%) | 25/25 (100.0%) |
| `SqliteFeatureFinishStore` | 824/869 (94.8%) | 188/200 (94.0%) | 19/32 (59.4%) | 31/31 (100.0%) |
| `CompiledPolicyPersistenceFields` | 674/722 (93.4%) | 115/127 (90.6%) | 43/62 (69.4%) | 10/10 (100.0%) |
| `StrictPolicyYamlValidator` | 1,404/1,528 (91.9%) | 284/336 (84.5%) | 182/261 (69.7%) | 28/28 (100.0%) |

The `CompiledPolicy` domain family expanded from 262 to 436 executable lines. Of the 174 added lines, 166 are covered. Branch coverage rises from 82.4% to 84.2%, while line coverage changes from 95.8% to 95.6%. The family adds 46 branches, 40 covered, and 31 methods, 30 covered.

### Lifecycle authorization and composition

`authorizeLifecycleTransition` and its `deniedLifecycle` helper are fully covered. Collectively, JavaSpec and the Cucumber story execute fail-closed decisions for missing declarations/facts and mismatched operation, source class/ref, origin, target, strategy, approvals, and checks, plus the allowed exact-ID lifecycle effect. The authorization method, all seven matching lambdas, and the typed allowed effect are covered.

The public four-argument CompiledPolicy composition constructor is 53/53 instructions and 17/17 lines covered. The JavaSpec composition example exercises canonical rules, optional bootstrap, optional pull-request merge, and lifecycle declarations in one semantic snapshot/hash. Remaining domain-family misses are defensive record null/invariant checks and one snapshot convenience method, not the lifecycle authorization algorithm.

The lifecycle authorization/effect record grouping comprises `LifecycleAuthorization`, `LifecycleEffectPlan`, and `LifecycleTransitionEffect`. Its two uncovered lines and two missed branch outcomes are defensive invalid-record checks; every method is exercised.

### Finish-feature orchestration

The successful REQ-GOV-014 scenario covers current binding and immutable-profile resolution, persisted-policy decoding/hash verification, feature state and principal authorization reads, domain lifecycle authorization, exact effect matching, hosted-Git execution, result topology validation, post-integration same-profile confirmation, completion/audit delegation, and receipt construction.

Fourteen use-case-family lines remain uncovered. They are fail-closed alternatives for unavailable binding/profile/state, unauthorized or non-active state, stale accepted facts, denied/mismatched lifecycle effects, malformed hosted-Git results, changed post-integration profile identity, inconsistent immutable profile metadata/hash, and the diagnostic-code reduction lambda. The successful orchestration path is coverage-evidenced; these denial/error paths are not.

### Local bare lifecycle adapter

All 25 adapter methods are exercised. Coverage includes bounded-scheduler execution, real bare-repository setup/opening, commit creation, origin/source/target ancestry checks, deterministic two-parent merge creation, expected-old-ID target compare-and-set, post-update ref verification, KEEP source disposition, and acceptance-visible ref/parent/ancestry helpers.

Ten lines remain uncovered in unsupported strategy/disposition, changed refs, invalid origin or result topology, post-CAS mismatch, invalid parent object, failed ref update, and missing-ref failures. These are defensive paths; the successful merge-commit/CAS path is evidenced.

### SQLite lifecycle store

All 31 methods are exercised. Coverage includes schema initialization, durable active-feature/origin facts, approvals/checks/permission writes, current state and authorization reads, transactional FINISHED transition, accepted-mutation audit/check/parent inserts, deterministic audit reload, SQLite reopening, and bounded scheduling.

Twelve lines remain uncovered around absent-state lookup, transaction rollback/rethrow, changed-before-completion rejection, failed audit insertion, missing generated audit ID, and alternate permission outcomes. The successful durable transaction and readback are evidenced; defensive database failures are not.

## YAML and persistence integration

| Lifecycle integration path | Instructions | Lines | Branches | Methods |
|---|---:|---:|---:|---:|
| `StrictPolicyYamlValidator.inspectLifecycleTransitions` | 97/103 (94.2%) | 15/18 (83.3%) | 14/26 (53.8%) | 1/1 |
| `StrictPolicyYamlValidator.normalizeLifecycleTransitions` | 103/118 (87.3%) | 20/23 (87.0%) | 8/12 (66.7%) | 1/1 |
| `CompiledPolicyPersistenceFields` lifecycle encoder slice | 121/121 (100.0%) | 18/18 (100.0%) | 4/4 (100.0%) | within `encode` |
| `CompiledPolicyPersistenceFields.decodeLifecycleTransitions` | 118/130 (90.8%) | 21/24 (87.5%) | 9/16 (56.3%) | 1/1 |

The bundled Git Flow YAML passes the strict shared schema and normalization path. Its typed `finish-feature` declaration is included in canonical semantic hashing, fully encoded into normalized persistence fields, decoded by the use case, and checked against the immutable profile manifest. The successful YAML-to-domain-to-persistence round trip is covered.

The remaining focused misses are malformed lifecycle sequence/mapping/scalar alternatives, incomplete persisted lifecycle fields, and unsupported persisted strategy/number/disposition values. They are defensive rejection paths and are not claimed by the successful REQ-GOV-014 scenario.

## Test-tool correlation

- **Cucumber:** the acceptance Surefire JVM received the JaCoCo `argLine`; 25 scenarios and 170 steps passed across fourteen requirement runners. REQ-GOV-014 contributed 1 scenario and 9 steps. `acceptance-tests/target/jacoco.exec` was generated and loaded by `report-aggregate`.
- **JavaSpec:** `NamespacePathSpec` passed 1/1; `CompiledPolicySpec` passed 5/5; `ProfileSelectionSpec` and `SemanticPolicyHashSpec` each passed 1/1. Both domain execution files were generated and loaded, preserving pure-domain coverage alongside acceptance execution data.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no missing forked-process agent path was observed.

Cross-module attribution is working: tests owned by `acceptance-tests` execute production classes from repository-governance domain, application, repository-application, and infrastructure modules, and `report-aggregate` attributes their counters to the owning modules.

## Coverage configuration assessment

No coverage configuration issue was found. The aggregate already declares all repository-governance production modules, contains every requested focused class, and loads all three expected execution-data files. No easy Maven correction was necessary. No POM, broad coverage fix, coverage gate, or behavior file was changed for this refresh.

## Current gaps

Completely untested executable production classes remain:

- `PolicyAllowedRawReceivePackCommandSet`: 0/9 lines, 0/2 methods
- `PolicyAuthoringResult.Published`: 0/3 lines, 0/1 methods
- `ExecutionCapacityProperties.WorkloadCapacity`: 0/1 lines, 0/1 methods
- `ExecutionCapacityProperties`: 0/1 lines, 0/1 methods
- `MagratheaGitApplication`: 0/3 lines, 0/2 methods

Broader misses remain alternate validation, authorization denial/error, malformed persisted-field, compatibility, rollback, and adapter-failure paths. Any behavior-level additions should be routed to readable Cucumber scenarios or focused pure-domain JavaSpec examples according to repository policy, not direct hand-written JUnit tests.
