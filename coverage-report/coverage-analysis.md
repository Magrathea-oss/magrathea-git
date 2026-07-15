# Coverage analysis

Status: **implemented-and-validated; aggregate generated from correlated JavaSpec and implemented-only Cucumber execution data**
Evidence date: 2026-07-14

## Verification

Clean coverage-producing reactor command:

```text
./mvnw clean verify -Pcoverage -Dstyle.color=never
```

This is the repository's narrowest complete aggregate path: the `coverage` profile adds the `coverage-report` reactor module, whose dependencies expose every production module plus acceptance execution data to `report-aggregate`.

Result: all 27 reactor projects succeeded in 9.943 s. The normal acceptance run passed 40 scenarios and 355 concrete Gherkin steps across 22 requirement runners; every executed scenario carried `@implemented-and-validated`. Cucumber's native summaries total 370 executable events: 355 feature-step executions plus 12 tagged hook invocations for REQ-GOV-027 and three tagged hook invocations for REQ-GOV-028. Maven's final acceptance summary reported 1,452 test cases, 1,412 skipped by runner tag filtering, with no failures or errors.

Repository-governance JavaSpec passed 14/14: `CompiledPolicySpec` 9/9 and `GovernanceLimitSetSpec`, `NextSchemaCapabilityCompletenessSpec`, `ProfileFamilyContinuitySpec`, `ProfileSelectionSpec`, and `SemanticPolicyHashSpec` 1/1 each. `NamespacePathSpec` separately passed 1/1.

The focused `ReqGov028AcceptanceTest` Surefire suite reported 120 test cases, 117 skipped by tag filtering, and executed the three intended `Start one lifecycle ref from its exact declared origin` examples with no failure or error. Each example has 14 Gherkin steps, so REQ-GOV-028 passed 3/3 scenarios and 42/42 concrete feature steps. Its native Cucumber summary is 3 scenarios and 45 executable events because its tagged `After` hook adds one event per scenario.

JaCoCo 0.8.13 loaded fresh execution data from:

- `namespace-catalog-domain/target/jacoco.exec` (JavaSpec)
- `repository-governance-domain/target/jacoco.exec` (JavaSpec)
- `acceptance-tests/target/jacoco.exec` (Cucumber)

The aggregate goal ran during `coverage-report` verification and produced:

- HTML: `coverage-report/target/site/jacoco-aggregate/index.html`
- XML: `coverage-report/target/site/jacoco-aggregate/jacoco.xml`
- CSV: `coverage-report/target/site/jacoco-aggregate/jacoco.csv`

The counters below were read from the fresh aggregate XML; the CSV is generated from the same report execution.

## Aggregate instruction and branch result

The comparison baseline is the clean post-REQ-GOV-027 aggregate recorded on 2026-07-14: 91.5% instructions and 62.7% branches.

| Counter | Covered | Total | Coverage | REQ-GOV-027 baseline | Delta |
|---|---:|---:|---:|---:|---:|
| Instructions | 41,894 | 45,711 | 91.6% | 91.5% (38,021/41,545) | +0.1 pp |
| Branches | 2,034 | 3,222 | 63.1% | 62.7% (1,790/2,854) | +0.4 pp |

The executable surface grew by 4,166 instructions and 368 branches. Covered counters increased by 3,873 instructions and 244 branches, while missed counters increased by 293 instructions and 124 branches. These are aggregate snapshot deltas: the added `CompiledPolicySpec` example and REQ-GOV-028 acceptance path can cover counters on pre-existing classes, so the covered-counter increase is not represented as coverage of new code alone. The domain module demonstrates that effect directly: it gained 64 branch counters while covered branches increased by 66 and missed branches fell by two.

The aggregate instruction rate rose by 0.132 percentage points before one-decimal rounding; branch coverage rose by 0.410 percentage points. No behavior test, POM change, or coverage threshold was added by this coverage task to alter the result.

For completeness, the other fresh aggregate counters are 8,028/8,792 lines (91.3%), 1,538/1,600 methods (96.1%), and 296/309 classes (95.8%).

## Module instruction and branch result

| Module | Instructions | Branches |
|---|---:|---:|
| `namespace-catalog-domain` | 11/11 (100.0%) | n/a |
| `namespace-catalog-reactive-repository-application` | 55/55 (100.0%) | n/a |
| `namespace-catalog-reactive-application` | 470/491 (95.7%) | 7/12 (58.3%) |
| `namespace-catalog-reactive-infrastructure` | 326/347 (93.9%) | 5/12 (41.7%) |
| `repository-governance-domain` | 8,787/9,168 (95.8%) | 442/538 (82.2%) |
| `repository-governance-reactive-repository-application` | 3,199/3,511 (91.1%) | 57/112 (50.9%) |
| `repository-governance-reactive-application` | 10,209/11,492 (88.8%) | 495/893 (55.4%) |
| `repository-governance-reactive-infrastructure` | 16,715/18,289 (91.4%) | 966/1,543 (62.6%) |
| `code-review-reactive-repository-application` | 341/374 (91.2%) | 6/12 (50.0%) |
| `code-review-reactive-application` | 552/624 (88.5%) | 23/46 (50.0%) |
| `code-review-reactive-infrastructure` | 1,229/1,314 (93.5%) | 33/54 (61.1%) |
| `bootstrap-application` | 0/35 (0.0%) | n/a |

Modules containing only `package-info` or interfaces have no executable JaCoCo counters: all four identity-access modules, all four git-repository modules, `code-review-domain`, both SSH transport modules, and `web-experience-adapter`. They remain declared in and present in the aggregate report.

### REQ-GOV-028 surface and gaps since REQ-GOV-027

Only the four repository-governance production modules gained executable counters. Their aggregate snapshot changes are:

| Module | Instruction covered/total delta | Net missed-instruction delta | Branch covered/total delta | Net missed-branch delta |
|---|---:|---:|---:|---:|
| `repository-governance-domain` | +767/+793 | +26 | +66/+64 | -2 |
| `repository-governance-reactive-repository-application` | +324/+358 | +34 | +5/+10 | +5 |
| `repository-governance-reactive-application` | +1,075/+1,168 | +93 | +59/+110 | +51 |
| `repository-governance-reactive-infrastructure` | +1,707/+1,847 | +140 | +114/+184 | +70 |
| **Aggregate delta** | **+3,873/+4,166** | **+293** | **+244/+368** | **+124** |

The directly named lifecycle-start production families currently cover 3,012/3,267 instructions (92.2%) and 145/258 branches (56.2%), leaving 255 instructions and 113 branches uncovered:

| Lifecycle-start family | Instructions | Branches | Current gaps |
|---|---:|---:|---:|
| `CompiledPolicy.LifecycleStart*` domain types | 299/319 (93.7%) | 11/16 (68.8%) | 20 instructions, 5 branches |
| Lifecycle-start repository ports and records | 324/358 (90.5%) | 5/10 (50.0%) | 34 instructions, 5 branches |
| `StartLifecycle*` application types | 913/984 (92.8%) | 43/84 (51.2%) | 71 instructions, 41 branches |
| `LocalBareLifecycleStartAdapter` and `SqliteLifecycleStartStore` | 1,476/1,606 (91.9%) | 86/148 (58.1%) | 130 instructions, 62 branches |
| **Named lifecycle-start families** | **3,012/3,267 (92.2%)** | **145/258 (56.2%)** | **255 instructions, 113 branches** |

The largest named gaps are `StartLifecycleUseCase` at 694/747 instructions and 41/80 branches, `SqliteLifecycleStartStore` at 979/1,055 instructions and 57/96 branches, and `LocalBareLifecycleStartAdapter` at 456/510 instructions and 29/52 branches. The focused happy-path examples execute exact-origin creation, durable intent/completion, replay, conflicting fingerprint, and recovery-required evidence, but do not exhaust every validation, denial, compare-and-swap, persistence, or adapter failure branch. `LifecycleStartJournalPort.Replay` remains unexecuted at 0/6 instructions; record constructor alternatives account for additional small gaps.

The named families do not comprise all counter growth. Existing production families also expanded to persist and compile the lifecycle-start declaration. Across those and any newly covered baseline counters, the remaining aggregate delta is +861 covered instructions on +899 total instructions, and +99 covered branches on +110 total branches. These are net deltas rather than isolated added-code rates because the clean REQ-GOV-027 XML was replaced by `clean` and the aggregate report does not retain counter provenance between snapshots.

These remaining gaps are candidates for JavaSpec where they express pure `CompiledPolicy` invariants and for Cucumber where they express observable orchestration, persistence, Git, recovery, or failure behavior. They are not justification for direct hand-written JUnit behavior tests.

## Test-tool correlation

- **Cucumber:** Surefire ran all 22 requirement runners in the instrumented acceptance JVM. The requested normalization is 40/40 scenarios and 355/355 concrete Gherkin steps. Native Cucumber summaries contain 370 events after adding 15 tagged hook invocations. REQ-GOV-028 is directly correlated through `ReqGov028AcceptanceTest`: its three non-skipped test cases are the three intended examples and correspond to 42 feature steps plus three `After` hooks. `acceptance-tests/target/jacoco.exec` was freshly written after these runner reports.
- **JavaSpec:** fresh Surefire XML reports repository-governance JavaSpec 14/14 and `NamespacePathSpec` 1/1. Their two owning domain modules produced the two domain `jacoco.exec` files that `report-aggregate` explicitly loaded.
- **Cross-module attribution:** `report-aggregate` analyzed all production bundles, including 95 repository-governance domain classes, 64 repository-application classes, 80 application classes, and 38 infrastructure classes. Acceptance execution therefore contributes to classes in their owning reactor modules rather than being limited to the test module.
- **Uncorrelated data:** none observed. A clean artifact scan found exactly the three fresh execution-data files loaded by the aggregate. Neither current path launches a separate server, CLI, Failsafe, or other forked application JVM. The configured integration-agent preparation produced no `jacoco-it.exec` because no integration-test JVM ran, so there is no orphan integration execution file to reconcile.

## Configuration assessment and honest gaps

No JaCoCo/Maven configuration defect was found. The aggregate includes the REQ-GOV-028 owning modules and consumes both JavaSpec and Cucumber data, so no scaffolder handoff is required. Existing configuration was used unchanged. No POM, behavior test, production file, documentation file outside this owned report, or dataset artifact was changed by this coverage task.

The quality evidence is report-based; Maven has no configured numeric JaCoCo `check` threshold. Against REQ-GOV-027, aggregate instruction coverage is 91.6%, up from 91.5%, and aggregate branch coverage is 63.1%, up from 62.7%. The aggregate nevertheless gained 293 missed instructions and 124 missed branches, including 255 instructions and 113 branches in the directly named lifecycle-start families. Filling behavior gaps must remain routed to Cucumber or JavaSpec ownership according to behavior value rather than direct hand-written JUnit tests.
