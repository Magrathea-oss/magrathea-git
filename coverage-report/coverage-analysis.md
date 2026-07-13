# Coverage analysis

Status: **implemented-and-validated; no severe regression or easy low-risk coverage-tooling fix identified**
Evidence date: 2026-07-13

## Verification

Clean aggregate command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

Result: all 27 reactor projects succeeded in 12.011 s. Cucumber passed 28 scenarios and 200 steps. Acceptance Surefire reported 1,122 test cases, 1,094 skipped by runner filtering, with no failures or errors. JavaSpec passed `NamespacePathSpec` 1/1 and the repository-governance specifications 9/9 (`CompiledPolicySpec` 6/6 and `ProfileFamilyContinuitySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` 1/1 each).

JaCoCo 0.8.13 loaded execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (JavaSpec)
- `repository-governance-domain/target/jacoco.exec` (JavaSpec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

The aggregate goal ran during `coverage-report` verification and produced:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The counters shared by XML and CSV agree; class totals come from XML. The HTML report is generated from the same aggregate execution data.

## Aggregate result and delta

The comparison baseline is the immediately preceding clean REQ-GOV-006 aggregate recorded in this report on 2026-07-13.

| Counter | Covered | Total | Coverage | REQ-GOV-006 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 19,609 | 21,608 | 90.7% | 90.3% (17,091/18,924) | +0.4 pp |
| Branches | 893 | 1,429 | 62.5% | 61.4% (737/1,201) | +1.1 pp |
| Lines | 3,975 | 4,394 | 90.5% | 90.0% (3,447/3,829) | +0.5 pp |
| Methods | 790 | 820 | 96.3% | 96.2% (717/745) | +0.1 pp |
| Classes | 156 | 161 | 96.9% | 96.5% (138/143) | +0.4 pp |

REQ-GOV-007 and its supporting compatible-upgrade slice add 565 executable lines, of which 528 are covered; 2,684 instructions, of which 2,518 are covered; 228 branches, of which 156 are covered; 75 methods, of which 73 are covered; and 18 classes, all exercised. Added-code coverage is 93.5% lines and 68.4% branches.

There is no regression against the immediately preceding clean aggregate: every displayed counter improves. The older REQ-GOV-010/011 branch baseline was 67.1%; the current 62.5% is 4.6 percentage points lower. This has recovered from the previous 5.7-point severe long-baseline flag and is not flagged as severe in this refresh. No broad test fix, coverage gate, or behavior change was added.

## Module result

| Module | Lines | Branches | Classes |
|---|---:|---:|---:|
| `namespace-catalog-domain` | 2/2 (100.0%) | n/a | 1/1 |
| `namespace-catalog-reactive-repository-application` | 8/8 (100.0%) | n/a | 3/3 |
| `namespace-catalog-reactive-application` | 89/93 (95.7%) | 7/12 (58.3%) | 11/11 |
| `namespace-catalog-reactive-infrastructure` | 75/81 (92.6%) | 5/12 (41.7%) | 1/1 |
| `repository-governance-domain` | 600/627 (95.7%) | 158/182 (86.8%) | 41/41 |
| `repository-governance-reactive-repository-application` | 244/269 (90.7%) | 27/60 (45.0%) | 27/28 |
| `repository-governance-reactive-application` | 903/1,002 (90.1%) | 195/344 (56.7%) | 43/44 |
| `repository-governance-reactive-infrastructure` | 1,630/1,842 (88.5%) | 439/707 (62.1%) | 16/16 |
| `code-review-reactive-repository-application` | 61/67 (91.0%) | 6/12 (50.0%) | 6/6 |
| `code-review-reactive-application` | 93/107 (86.9%) | 23/46 (50.0%) | 5/5 |
| `code-review-reactive-infrastructure` | 270/291 (92.8%) | 33/54 (61.1%) | 2/2 |
| `bootstrap-application` | 0/5 (0.0%) | n/a | 0/3 |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters and remain present in the aggregate report.

## REQ-GOV-007 focused coverage

Focused Cucumber command:

```text
./mvnw -pl acceptance-tests -am test -Pcoverage \
  -Dtest=ReqGov007AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Djacoco.destFile='${project.build.directory}/jacoco-req-gov-007.exec' \
  -Dstyle.color=never
```

The command passed in 4.031 s: the REQ-GOV-007 scenario passed 1/1 with 16/16 steps, and `acceptance-tests/target/jacoco-req-gov-007.exec` was generated. The isolated data was then reported in 0.694 s against all four owning repository-governance class directories:

```text
./mvnw \
  -pl repository-governance-domain,repository-governance-reactive-repository-application,repository-governance-reactive-application,repository-governance-reactive-infrastructure \
  org.jacoco:jacoco-maven-plugin:0.8.13:report \
  -Djacoco.dataFile=/home/paperboy/workspace/magrathea-git/acceptance-tests/target/jacoco-req-gov-007.exec \
  -Dstyle.color=never
```

The module-local focused HTML, XML, and CSV reports are under each owning module's `target/site/jacoco/`. This preserves the clean reactor aggregate while directly proving cross-module execution from the acceptance module.

The following counters isolate the REQ-GOV-007 executable additions in changed source files; for the two new files, they cover the complete executable source. `ConfirmProfileUpgradeUseCase` includes its one-line `Context` record counter.

| Requested production slice | Aggregate lines / branches | Focused lines / branches |
|---|---:|---:|
| `CompiledPolicy` compatible-upgrade additions | 159/165 (96.4%); 44/48 (91.7%) | 125/165 (75.8%); 25/48 (52.1%) |
| `ConfirmProfileUpgradeUseCase` and `Context` | 99/108 (91.7%); 16/32 (50.0%) | 99/108 (91.7%); 16/32 (50.0%) |
| `StrictPolicyYamlValidator` upgrade parsing additions | 50/56 (89.3%); 46/72 (63.9%) | 50/56 (89.3%); 46/72 (63.9%) |
| `LocalBareGovernanceGitStore` append/current-binding logical-CAS additions | 31/37 (83.8%); 19/28 (67.9%) | 30/37 (81.1%); 18/28 (64.3%) |
| `LocalBareHostedCompatibleUpgradeConformanceAdapter` | 29/31 (93.5%); 8/14 (57.1%) | 29/31 (93.5%); 8/14 (57.1%) |
| `SqliteRequestProfileBindingStore` acknowledgement/audit additions | 79/81 (97.5%); 6/10 (60.0%) | 79/81 (97.5%); 6/10 (60.0%) |

### Focused interpretation

- `CompiledPolicy.authorizeCompatibleUpgrade` is 27/41 lines and 14/28 branches in the isolated story. The JavaSpec domain trajectory supplements the story's allow path and raises that method to 41/41 lines and 27/28 branches in the aggregate. Across all compatible-upgrade additions, the six aggregate missed lines are defensive constructor/comparator/invariant paths; the behavior-bearing authorization method has no aggregate line miss.
- `ConfirmProfileUpgradeUseCase` executes exact authority resolution, execution-time authorization, actor-bound acknowledgement, real-ref evidence resolution, policy authorization, durable intent, append, completed audit, and stale confirmation rejection. Its focused misses are defensive empty/unauthorized/denied and authority/compiler/hash inconsistency outcomes; no method is completely missed.
- `StrictPolicyYamlValidator` executes valid `compatibleUpgrades` inspection and normalization, exact source version/hash handling, required-head-ref parsing, and compilation into the semantic snapshot. Misses are malformed-shape and invalid-version/ref alternatives; the valid runtime parsing path requested by REQ-GOV-007 is covered.
- `LocalBareGovernanceGitStore` executes the append, current-revision scan, successful logical CAS, immutable revision retention, and stale revision/hash CAS rejection. Misses are invalid next-binding/candidate/path-identity and absent-authority defenses. Other clean scenarios add one current-binding line and one branch beyond the isolated story.
- `LocalBareHostedCompatibleUpgradeConformanceAdapter` executes its bounded scheduler, real bare-JGit repository open, exact `main`/`develop` lookup, evidence construction, and close. The misses are repository-identity mismatch and invalid-ref rejection paths.
- `SqliteRequestProfileBindingStore` executes schema creation, authorization delegation, exact acknowledgement insert/resolve, intent insert, completion update, and durable completed-audit decoding. Its only two missed added lines are defensive unexpected-row-count exceptions for intent and completion persistence.

## Test-tool correlation

- **Cucumber:** the clean acceptance Surefire JVM received the JaCoCo `argLine`; all 28 scenarios and 200 steps passed. REQ-GOV-007 contributed one passing scenario and its isolated execution file was observed.
- **JavaSpec:** repository-governance specifications passed 9/9, including `CompiledPolicySpec` 6/6. The clean aggregate loaded its domain execution file alongside Cucumber data and provides the additional domain denial/invariant coverage described above. The focused report intentionally contains only isolated story execution.
- No separate server or CLI JVM is launched by either current test path. JGit and SQLite run in the instrumented acceptance JVM, so no missing forked-process coverage path was observed.

Cross-module attribution is working: the acceptance-owned REQ-GOV-007 runner reports compatible-upgrade domain records and authorization, repository-application contracts, application orchestration, strict YAML parsing, Governance Git append/CAS, real hosted-JGit conformance, and SQLite acknowledgement/audit behavior from their owning reactor modules.

## Coverage configuration assessment

No coverage configuration defect was found. The aggregate declares every repository-governance production module, includes every requested class, and loads all three expected clean execution-data files. The focused acceptance execution reports successfully against every owning class directory. No coverage POM, broad coverage fix, coverage gate, behavior test, or production file was changed for this refresh.

## Current severe or easy low-risk findings

- **Severe:** none. All immediate aggregate counters improve, and the remaining 4.6-point gap from the older 67.1% branch baseline no longer meets the prior severe long-baseline condition.
- **Easy low-risk coverage-tooling fixes:** none identified.
