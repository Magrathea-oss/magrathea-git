# REQ-SQLITE-013 clean aggregate JaCoCo coverage

## Result and authority boundary

`PASS_WITH_GAPS` for source commit `2cb1a01f39ac1b42d7db7e2224901bbd9003fd71` / tree `8c1a19b0df7a7a499ca158ed45a95a29481b51a1`.

This is coverage evidence only. `REQ-SQLITE-013` remains source-declared `@not-implemented`; this report does not promote status, approve final requirements conformance, approve documentation, release the capability, or claim project-wide coverage completion.

The worktree was clean before and after the single coverage command. This report directory did not exist before that command. The committed meaningful production RED was available through technical manifest SHA-256 `9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2`; both existing validation outputs report `PASS`. The baseline SHA-256 is `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b`, and the canonical feature SHA-256 is `b3cb18a234356795b0b3d0a92e92597f3190bf531e3f503badbfbb7723e5b3df`.

## Exact command and result

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqSqlite010AcceptanceTest,ReqSqlite013AcceptanceTest,ReqNs002AcceptanceTest,ReqNs003AcceptanceTest,ReqWeb027AcceptanceTest,ReqRepo001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest,ReqCqrs001AcceptanceTest,ReqCqrs002AcceptanceTest,ReqCqrs003AcceptanceTest,ReqSqlite003AcceptanceTest,ReqSqlite009AcceptanceTest,ReqWeb001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

- Maven exit: `0`.
- Terminal result: `BUILD SUCCESS`.
- Reactor: 27/27 projects passed in `47.578 s`.
- One direct `clean verify` process; 26 module clean-goal executions.
- No target restoration, target synthesis, interposed command, or recovery-input copy occurred between `clean` and `verify`.

## Executed BDD evidence

### javaspec

All 39 committed domain javaspec classes passed: 169/169 examples, zero failures, errors, or skips.

| Domain module | Specification classes | Examples |
|---|---:|---:|
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

### Cucumber

| Runner | Scenarios | Steps |
|---|---:|---:|
| `ReqCqrs001AcceptanceTest` | 1/1 | 11/11 |
| `ReqCqrs002AcceptanceTest` | 1/1 | 11/11 |
| `ReqCqrs003AcceptanceTest` | 1/1 | 11/11 |
| `ReqNs002AcceptanceTest` | 1/1 | 7/7 |
| `ReqNs003AcceptanceTest` | 1/1 | 7/7 |
| `ReqRepo001AcceptanceTest` | 1/1 | 9/9 |
| `ReqRepo002AcceptanceTest` | 1/1 | 15/15 |
| `ReqRepo003AcceptanceTest` | 1/1 | 16/16 |
| `ReqRepo006AcceptanceTest` | 1/1 | 26/26 |
| `ReqSqlite003AcceptanceTest` | 1/1 | 12/12 |
| `ReqSqlite009AcceptanceTest` | 1/1 | 18/18 |
| `ReqSqlite010AcceptanceTest` | 1/1 | 16/16 |
| `ReqWeb001AcceptanceTest` | 1/1 | 9/9 |
| `ReqWeb027AcceptanceTest` | 1/1 | 30/30 |
| `ReqSqlite013AcceptanceTest` | 1/1 | 59/59 |
| **Total** | **15/15** | **257/257** |

Surefire's selected acceptance summary was 2,070 tests, zero failures/errors, and 2,055 skipped. Each runner's Cucumber summary independently records one selected passing scenario. The REQ-SQLITE-013 output retains `@not-implemented`.

## JaCoCo correlation and aggregate counters

JaCoCo 0.8.13 loaded execution data from all four domain modules and from `acceptance-tests`. Every domain module produced both javaspec Surefire XML and module-local JaCoCo data; the acceptance module produced Cucumber Surefire XML and JaCoCo data. Both configured BDD tools therefore correlate with coverage execution data.

The aggregate analyzed dependent reactor bundles even though `namespace-catalog-reactive-application`, `namespace-catalog-reactive-infrastructure`, and `bootstrap-application` had no module-local `jacoco.exec`. It contains all 14 changed production sources and 24 associated class entries, including covered application/infrastructure classes and the missed Bootstrap configuration class. Abstract ports appear without executable counters. This is cross-module evidence from the acceptance JVM rather than a module-local-only report.

| Counter | Covered | Missed | Total | Percent |
|---|---:|---:|---:|---:|
| Instructions | 32,712 | 88,722 | 121,434 | 26.94% |
| Branches | 1,760 | 7,544 | 9,304 | 18.92% |
| Lines | 6,859 | 18,655 | 25,514 | 26.88% |
| Methods | 1,261 | 3,332 | 4,593 | 27.45% |
| Classes | 347 | 556 | 903 | 38.43% |

These percentages reflect all domain specifications plus a bounded 15-runner Cucumber regression selection. They are not project-wide quality targets.

## Changed production source totals

| Changed source | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `LocalAuthenticationConfiguration.java` | 0/780 (0.00%) | 0/10 (0.00%) | 0/196 (0.00%) | 0/66 (0.00%) | 0/1 (0.00%) |
| `CurrentGroupPermissionGrantMigrationException.java` | 15/15 (100%) | n/a | 5/5 (100%) | 3/3 (100%) | 2/2 (100%) |
| `CurrentGroupRepositoryCreationAuthorization.java` | 53/53 (100%) | n/a | 12/12 (100%) | 5/5 (100%) | 1/1 (100%) |
| `RequestRepositorySummaryUseCase.java` | 95/95 (100%) | n/a | 23/23 (100%) | 7/7 (100%) | 1/1 (100%) |
| `SqliteCurrentGroupPermissionAccess.java` | 116/143 (81.12%) | 8/16 (50.00%) | 29/35 (82.86%) | 4/4 (100%) | 1/1 (100%) |
| `SqliteCurrentGroupPermissionGrantSchema.java` | 1,099/1,215 (90.45%) | 91/150 (60.67%) | 284/315 (90.16%) | 41/42 (97.62%) | 5/5 (100%) |
| `SqliteNamespaceCatalogAdapter.java` | 1,752/2,957 (59.25%) | 55/214 (25.70%) | 432/733 (58.94%) | 72/96 (75.00%) | 1/1 (100%) |
| `SqliteRepositoryDetailAccess.java` | 608/669 (90.88%) | 45/62 (72.58%) | 154/170 (90.59%) | 20/21 (95.24%) | 4/4 (100%) |
| `CurrentGroupPermissionGrantRow.java` | 43/43 (100%) | 6/6 (100%) | 9/9 (100%) | 1/1 (100%) | 1/1 (100%) |
| `CurrentGroupPermissionCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `CurrentGroupPermissionQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceGroupCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |

The large adapter and Bootstrap totals include unrelated methods. The method-level sections below isolate changed paths.

## Application, grant fact, and ports

- `CurrentGroupPermissionGrantMigrationException`: constructor 4/4 instructions and `category` 2/2; nested category initialization 9/9. All source instructions, lines, methods, and classes are covered.
- `CurrentGroupRepositoryCreationAuthorization`: constructor 15/15, `mayCreate` 22/22, route-resolution lambda 5/5, stable nearest-grant lambda 8/8, and class initialization 3/3 instructions. The compatibility route resolves before the stable `GroupId` CREATE query.
- `RequestRepositorySummaryUseCase`: constructor 15/15, `request` 17/17, `authorizeResolvedRepository` 24/24, allowed projection lambda 22/22, denied fallback lambda 9/9, repository-resolution lambda 5/5, and class initialization 3/3 instructions.
- `CurrentGroupPermissionGrantRow`: canonical constructor 43/43 instructions, 6/6 branches, and 9/9 lines, including the admitted CREATE/READ policy and rejected PUSH path.
- The current Group command/query ports and changed Namespace Catalog ports are abstract interfaces. JaCoCo correctly records no executable bytecode counters; their evidence comes from covered implementations and passing Cucumber behavior, not fabricated interface coverage.

## Stable Group-grant schema and migration

The REQ-SQLITE-013 scenario executes absent, exact-legacy, and exact-stable admission; stable replay; fresh direct creation; empty legacy migration; exact route-to-ID mapping; tuple count and bidirectional set proofs; foreign-key and integrity checks; and 20 independent rejection fixtures. It asserts 20 typed safe failures and 20 complete semantic rollbacks. JaCoCo still exposes honest lower-level branch gaps.

| Schema method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `ensure` | 13/13 | n/a | 6/6 | success and sanitized failure boundary covered |
| `ensureChecked` | 21/21 | 3/4 | 9/9 | ABSENT, LEGACY, and STABLE arms covered; synthetic switch guard missed |
| `classifyTable` | 54/59 | 9/10 | 15/16 | three admitted shapes and unexpected columns covered; non-table object failure missed |
| `createFreshStableTable` | 5/5 | n/a | 2/2 | covered |
| `migrateLegacyTable` | 5/5 | n/a | 2/2 | covered |
| fresh/legacy transaction lambdas | 47/47 | n/a | 21/21 | covered |
| `requireLegacyShape` | 52/52 | 2/2 | 12/12 | covered |
| `requireStableShape` | 35/45 | 2/4 | 10/12 | normal shape covered; stable-FK and residual-legacy-index failures missed |
| `requireEveryScopeMapsExactlyOnce` | 25/25 | 4/6 | 5/5 | unmapped/ambiguous semantic failures covered; malformed result-shape alternatives partial |
| `requireExactMappedCopy` | 30/35 | 5/10 | 8/9 | successful count/set proof covered; manufactured proof-corruption alternatives missed |
| `requireExactIndexes` | 130/130 | 16/24 | 36/36 | rejection matrix covers many shape failures; short-circuit alternatives remain |
| `requireDatabaseIntegrity` | 42/42 | 6/8 | 12/12 | foreign-key and integrity failure paths covered; result-shape alternatives partial |
| `transactionally` | 25/25 | n/a | 12/12 | commit and rejection rollback entry paths covered |
| `restoreConnectionPolicy` | 23/44 | 2/6 | 11/20 | normal restoration covered; restoration SQL failures missed |
| `rollback` | 4/8 | n/a | 3/5 | successful rollback covered; rollback failure suppression missed |
| `combine` | 0/9 | 0/2 | 0/4 | multiple restoration failures not manufactured |
| whole source | 1,099/1,215 | 91/150 | 284/315 | 41/42 methods; 5/5 executable classes |

The 20 successful semantic rollback assertions do not imply coverage of the lower-level case where `Connection.rollback()` itself fails or where connection-policy restoration raises multiple exceptions.

## Stable grant query access

| Method | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `findExact` | 52/69 | 2/8 | 13/17 | exact hit covered; empty and impossible duplicate-result paths missed |
| `findNearest` | 39/39 | 2/2 | 9/9 | nearest stable ancestry and empty result covered |
| `requireQuery` | 22/32 | 4/6 | 6/8 | admitted CREATE/READ and PUSH rejection covered; blank-principal and some short-circuit alternatives missed |

## Changed SQLite adapter paths

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `initialize` plus lambda | 14/14 | n/a | 5/5 | covered |
| `ensureSchema` | 21/24 | 3/4 | 8/9 | normal schema path covered; one transaction-state alternative missed |
| `applySchema` | 87/102 | 1/2 | 24/27 | Group-grant helper path covered; surrounding rollback alternative partial |
| `findGroupByCanonicalPath` plus lambda | 65/70 | 8/12 | 15/16 | exact and absent route paths covered; ambiguity/result-shape alternatives partial |
| stable grant write plus lambda | 41/41 | n/a | 10/10 | covered |
| exact stable grant query plus lambda | 21/21 | n/a | 3/3 | covered |
| nearest stable grant query plus lambda | 21/21 | n/a | 3/3 | covered |
| `findCurrentPermissionGroup` plus lambda | 49/61 | n/a | 11/17 | successful coherent-snapshot path covered; SQL/runtime rollback alternatives partial |
| `open` | 40/46 | 2/4 | 15/18 | normal bounded SQLite setup covered; setup-failure alternatives partial |
| two rollback-preservation overloads | 8/16 | n/a | 6/10 | successful rollback covered; rollback failure suppression missed |

The whole `SqliteNamespaceCatalogAdapter` source total includes many unrelated catalog, provisioning, governance, and recovery methods outside this bounded selection.

## Repository-detail authorization

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| constructor | 8/8 | n/a | 2/2 | stable grant access wiring covered |
| `authorizeRepositoryRead` | 39/39 | 4/4 | 7/7 | direct, inherited, and denied outcomes covered |
| `hasDirectRepositoryReadGrant` | 22/22 | n/a | 5/5 | covered |
| `resolveAuthorizationParent` | 30/38 | 4/6 | 10/12 | authoritative/legacy parent paths partial |
| `readAuthoritativeParent` | 46/46 | 4/6 | 12/12 | covered instructions; result-shape branch alternatives partial |

Cucumber proves direct Repository READ precedence before inherited stable Group READ within one supplied SQLite snapshot and keeps grant provenance internal.

## Bootstrap wiring gap

`LocalAuthenticationConfiguration` appears in the aggregate as a dependent reactor production class, proving the report can see Bootstrap classes. The selected acceptance harnesses construct adapters and use cases directly, so the changed wiring was not executed:

| Changed method/path | Instructions | Branches | Lines |
|---|---:|---:|---:|
| `repositoryReadAuthorizationPort` | 0/9 | n/a | 0/2 |
| request lambda | 0/16 | n/a | 0/4 |
| decision-mapping lambda | 0/22 | 0/4 | 0/5 |

This is an honest test-selection gap, not an aggregate-report omission. No test was invented to increase the percentage.

## Retained gaps

- Schema branch coverage is 91/150. Misses include non-table schema-object, stable-shape foreign-key, exact-copy corruption, trigger, missing/ambiguous schema SQL, connection-policy restoration, and rollback-failure paths.
- Point-query empty/duplicate-result and blank-principal guards remain uncovered; nearest ancestry lookup is fully covered.
- Canonical-route ambiguity/result-shape and SQLite rollback/setup alternatives remain partial.
- Unrelated branches in the large Namespace Catalog adapter and all Bootstrap configuration paths are outside the bounded selection.
- Abstract repository ports have no executable counters.
- The known REQ-REPO-009 gap remains: its direct child Java command has no JaCoCo `-javaagent` and clears inherited environment. REQ-REPO-009 was not selected in this run, so no child execution is represented here; the instrumentation path remains unresolved.
- No artificial tests were added for percentages.

## Source and configuration integrity

Every changed production file had identical SHA-256 before and after coverage and still matched its committed Git blob:

| Path | SHA-256 | Git blob |
|---|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `0e5264755b1ce4b2286f313c25978c7f54c4f38729bae7b2f5e466263e779ed6` | `d1ac4e55e04968781e81d71df4fd1a406d30774d` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java` | `11f57f5d17b7a84dd14f70a95d63c9a3ed8fdfd6728ff1179a468346f364cea6` | `ceaac1301955fb1e76ff9165f74797f64687e86c` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java` | `d891ee9075a5f059327c4a465b33a2b7244782470eb3c726ff8a7c931a1d4478` | `fed45575fff9afe16ae4f46e555e0ce3744555bd` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java` | `eee3fed7215a84ab37bbc0f7659c46ea179b30b532faaf03da62ed85c359bb16` | `4248cef5582dda66ab25a7482dc63779be978c8b` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java` | `7f63baa673ac783e9fc01c865e60680f2c25197509d501985342a2cb259e8ed9` | `73113b6416ff347679b732b4a8f01aa9e0c1a0a2` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java` | `db7e3e042d8e285253a7473e85cc2d6b1fc3e292dda870d60077a1fe38da4d12` | `b3abc81068b0a1a7126a4243dc51d94142bdd18b` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java` | `6dfa68f108eb1ded69d9f3b9f045651fc4a7e261b8e190ace2f938ca9e667543` | `543d8b957a642bd39a1e5c2c8798112b2e5a01ae` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java` | `61e478683e45c15c516b84db262ac47b5fbfc475cc48f83439be81b9c519308f` | `507df3ac07a3d12b72c561df73a2a4880a081625` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java` | `95e4213d3d5702c1ad6bc8e930316baaa01a45893f1ba8f0d9bdb76d0a098ee6` | `ce0124ea6b93e241971f3418178f9991d153af55` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java` | `680161f08b64de2f717caeb3d28d9bdd1486f3963a06bbd8127290ec76495062` | `9fe3f965776358d6f4453270d26b9e468c5eaa33` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java` | `36a356a349bb747f3edc994e8f968fb5ffd088831c47d6541d7d960ccd837ce6` | `540a668fda4e024a5d8d448be16d63dc716c3e98` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java` | `9b50ff588154feced3451d469ed53ee2bc6670bf7f1e8d7e6ae0ded660bcd330` | `a3e6f800841db81bedd4af94ff3ef5b430f6a251` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java` | `a714eb7c951db04b23d8a0dd45e13e00bf0b81cda20594249e660e88b7243b24` | `68bf9e4aebfeaea998940dfc54065746a6d2fcf4` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java` | `a2bae71f0ac91a37e4e7c6a8472f334ff15f3ae139cf7b1a91db979e6ffcf555` | `7a21378cecf4853d0878231a21bb15b06ad03e2b` |

Coverage configuration was reused unchanged: root POM SHA-256 `6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206`, aggregate POM `a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a`, and acceptance POM `19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0`.

Only this bounded report directory is admitted to the report commit. It contains no symlink, private path, credential, Python cache, copied recovery input, persisted target report, or target link.
