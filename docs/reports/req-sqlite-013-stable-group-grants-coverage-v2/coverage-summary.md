# REQ-SQLITE-013 schema-exact clean aggregate JaCoCo coverage V2

## Result and authority boundary

`PASS_WITH_GAPS` for clean Git source `a89afe269446eadfff4e0177df722c1fa65ce763` / tree `9944be2adad8c1dc917f1c9104b07c925e543692`.

This is coverage evidence only. `REQ-SQLITE-013` remains source-declared `@not-implemented`; this report does not promote status, approve final requirements conformance, approve documentation, release the capability, or claim project-wide coverage completion.

The baseline SHA-256 is `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b` and the refined canonical feature SHA-256 is `6d8fa5fe0ecebdc336cb7398c40f0575d5c63d9eb0aedbfe770a2b18ec536813`. Historical evidence remains immutable: [technical V1](../req-sqlite-013-stable-group-grants/) manifest `9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2` and [coverage V1](../req-sqlite-013-stable-group-grants-coverage/) manifest `83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff`. The [schema-exactness correction V2](../req-sqlite-013-stable-group-grants-schema-v2/) manifest is `a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3` and its two committed validation receipts both report `PASS`.

The worktree was clean before and after the single Maven command. The V2 report directory was absent before execution. No target restoration, target synthesis, copied recovery input, or command was interposed between Maven `clean` and `verify`.

## Exact command and result

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqSqlite010AcceptanceTest,ReqSqlite013AcceptanceTest,ReqNs002AcceptanceTest,ReqNs003AcceptanceTest,ReqWeb027AcceptanceTest,ReqRepo001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest,ReqCqrs001AcceptanceTest,ReqCqrs002AcceptanceTest,ReqCqrs003AcceptanceTest,ReqSqlite003AcceptanceTest,ReqSqlite009AcceptanceTest,ReqWeb001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

- Maven exit: `0`; terminal result: `BUILD SUCCESS`.
- Reactor: 27/27 projects passed in `28.933 s`.
- One clean aggregate invocation; 26 module clean-goal executions.
- The complete sanitized log preserves all 1,705 LF lines in original order; sanitization performs replacement and whitespace normalization only, with no filtering or truncation.
- `ReqWeb003AcceptanceTest` was not added: the correction changes the schema helper and REQ-SQLITE-013 harness, all of which the selected REQ-SQLITE-013 runner executes. REQ-WEB-003 constructs collaborators directly and would not close the Bootstrap bean gap.

## Executed BDD evidence

All 39 domain javaspec classes passed 169/169 examples with no failures, errors, or skips.

| Domain module | Specification classes | Examples |
|---|---:|---:|
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

The bounded Cucumber selection passed 15/15 scenarios and 258/258 steps. REQ-SQLITE-013 passed 1/1 scenario and 60/60 steps; the eight parent runners plus REQ-SQLITE-013 account for 9/9 scenarios and 186/186 steps. The six CQRS/SQLite/REST regressions account for 6/6 scenarios and 72/72 steps. Surefire reported 2,070 selected-discovery tests, zero failures/errors, and 2,055 skipped.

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
| `ReqSqlite013AcceptanceTest` | 1/1 | 60/60 |
| **Total** | **15/15** | **258/258** |

The selected REQ-SQLITE-013 output retains `@not-implemented`, lists all 28 independent rejection fixtures, and executes the aggregate assertions for 28 typed safe failures and 28 complete semantic rollbacks. Counts are cross-bound to the correction V2 proof rather than inferred from a status tag.

## Aggregate counters and cross-module correlation

JaCoCo 0.8.13 loaded execution data from all four domain modules and `acceptance-tests`. Both javaspec and Cucumber produced Surefire reports and JaCoCo data. The aggregate also analyzed dependent reactor bundles with no module-local execution file: Namespace Catalog application (68 classes), Namespace Catalog infrastructure (32 classes), and Bootstrap (40 classes).

| Counter | Covered | Missed | Total | Percent |
|---|---:|---:|---:|---:|
| Instruction | 32,894 | 88,730 | 121,624 | 27.05% |
| Branch | 1,786 | 7,556 | 9,342 | 19.12% |
| Line | 6,900 | 18,657 | 25,557 | 27.00% |
| Complexity | 1,799 | 7,496 | 9,295 | 19.35% |
| Method | 1,265 | 3,332 | 4,597 | 27.52% |
| Class | 348 | 556 | 904 | 38.50% |

**Bounded-selection warning:** these aggregate percentages reflect all 39 domain specifications plus a bounded 15-runner Cucumber regression set. They are not project-wide quality targets or completion evidence.

Against immutable coverage V1 with the same runner selection, the correction adds 190 schema instructions (182 covered), 38 branches (26 covered), 43 lines (41 covered), four covered methods, and one covered nested class. No unrelated production counter changed.

## Changed production source totals

| Changed source | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `LocalAuthenticationConfiguration.java` | 0/780 (0.00%) | 0/10 (0.00%) | 0/196 (0.00%) | 0/66 (0.00%) | 0/1 (0.00%) |
| `CurrentGroupPermissionGrantMigrationException.java` | 15/15 (100.00%) | n/a | 5/5 (100.00%) | 3/3 (100.00%) | 2/2 (100.00%) |
| `CurrentGroupRepositoryCreationAuthorization.java` | 53/53 (100.00%) | n/a | 12/12 (100.00%) | 5/5 (100.00%) | 1/1 (100.00%) |
| `RequestRepositorySummaryUseCase.java` | 95/95 (100.00%) | n/a | 23/23 (100.00%) | 7/7 (100.00%) | 1/1 (100.00%) |
| `SqliteCurrentGroupPermissionAccess.java` | 116/143 (81.12%) | 8/16 (50.00%) | 29/35 (82.86%) | 4/4 (100.00%) | 1/1 (100.00%) |
| `SqliteCurrentGroupPermissionGrantSchema.java` | 1281/1405 (91.17%) | 117/188 (62.23%) | 325/358 (90.78%) | 45/46 (97.83%) | 6/6 (100.00%) |
| `SqliteNamespaceCatalogAdapter.java` | 1752/2957 (59.25%) | 55/214 (25.70%) | 432/733 (58.94%) | 72/96 (75.00%) | 1/1 (100.00%) |
| `SqliteRepositoryDetailAccess.java` | 608/669 (90.88%) | 45/62 (72.58%) | 154/170 (90.59%) | 20/21 (95.24%) | 4/4 (100.00%) |
| `CurrentGroupPermissionCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `CurrentGroupPermissionGrantRow.java` | 43/43 (100.00%) | 6/6 (100.00%) | 9/9 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `CurrentGroupPermissionQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceGroupCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |

Abstract repository ports correctly have no executable counters; their evidence is the covered implementations and Cucumber behavior, not fabricated interface coverage.

## Schema-exactness, legacy/stable/fresh, and transaction paths

The schema source is 1,281/1,405 instructions, 117/188 branches, 325/358 lines, 45/46 methods, and 6/6 executable classes. The selected scenario executes absent, exact-legacy, and exact-stable admission; legacy five-tuple migration; stable replay; fresh stable creation; empty legacy migration; stable writes/queries; and all 28 rejection copies.

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `ensure` | 13/13 (100.00%) | n/a | 6/6 (100.00%) | sanitized success/failure boundary covered |
| `ensureChecked` | 21/21 (100.00%) | 3/4 (75.00%) | 9/9 (100.00%) | ABSENT, LEGACY, and STABLE arms covered; compiler guard missed |
| `classifyTable` | 54/59 (91.53%) | 9/10 (90.00%) | 15/16 (93.75%) | three admitted shapes and unexpected columns covered; non-table object missed |
| `createFreshStableTable` | 5/5 (100.00%) | n/a | 2/2 (100.00%) | fresh path covered |
| fresh transaction lambda | 15/15 (100.00%) | n/a | 7/7 (100.00%) | fresh create/check path covered |
| `migrateLegacyTable` | 5/5 (100.00%) | n/a | 2/2 (100.00%) | legacy migration entry covered |
| legacy transaction lambda | 32/32 (100.00%) | n/a | 14/14 (100.00%) | map/rebuild/prove/swap path covered |
| `requireLegacyShape` | 52/52 (100.00%) | 2/2 (100.00%) | 12/12 (100.00%) | legacy exact-shape validation covered |
| `requireStableShape` | 35/45 (77.78%) | 2/4 (50.00%) | 10/12 (83.33%) | normal shape covered; stable FK and residual-index defenses missed |
| `requireEveryScopeMapsExactlyOnce` | 25/25 (100.00%) | 4/6 (66.67%) | 5/5 (100.00%) | unmapped/ambiguous semantics covered; malformed result alternatives partial |
| `requireExactMappedCopy` | 30/35 (85.71%) | 5/10 (50.00%) | 8/9 (88.89%) | successful count/set proof covered; manufactured corruption alternatives partial |
| `requireExactIndexes` | 143/143 (100.00%) | 20/28 (71.43%) | 40/40 (100.00%) | legacy/stable PK and lookup metadata plus rejection matrix covered |
| `hasExactBinaryAscendingKeyTerms` | 86/89 (96.63%) | 17/28 (60.71%) | 19/20 (95.00%) | binary/ascending/expression/key checks executed; size and short-circuit defenses partial |
| `columnOrdinal` | 15/20 (75.00%) | 3/4 (75.00%) | 4/5 (80.00%) | all admitted columns covered; unknown-column guard missed |
| `readIndexTerms` | 44/44 (100.00%) | 2/2 (100.00%) | 13/13 (100.00%) | PRAGMA index_xinfo read fully covered |
| `requireDatabaseIntegrity` | 42/42 (100.00%) | 6/8 (75.00%) | 12/12 (100.00%) | foreign-key/integrity failures covered; result-shape alternatives partial |
| `transactionally` | 25/25 (100.00%) | n/a | 12/12 (100.00%) | commit and rejection rollback entry paths covered |
| `restoreConnectionPolicy` | 23/44 (52.27%) | 2/6 (33.33%) | 11/20 (55.00%) | normal restoration covered; restoration failures missed |
| `rollback` | 4/8 (50.00%) | n/a | 3/5 (60.00%) | successful rollback covered; rollback failure suppression missed |
| `combine` | 0/9 (0.00%) | 0/2 (0.00%) | 0/4 (0.00%) | multiple restoration failures not manufactured |

All 28 semantic rejection copies prove exact rollback of their pre-attempt database and unrelated-authority snapshots. That does not imply coverage of a failing `Connection.rollback()`, failing restoration SQL, or multiple simultaneous restoration failures.

## Grant fact/access, adapter, detail, application, and wiring

- **Migration exception:** 15/15 instructions, 5/5 lines, 3/3 methods, and 2/2 classes, including constructor, safe category, and category initialization.
- **Grant row:** 43/43 instructions, 6/6 branches, 9/9 lines, and 1/1 method; READ/CREATE admission and PUSH rejection are covered.
- **Application:** `CurrentGroupRepositoryCreationAuthorization` is 53/53 instructions and 5/5 methods; `RequestRepositorySummaryUseCase` is 95/95 instructions and 7/7 methods.

| Method/path | Instructions | Branches | Lines |
|---|---:|---:|---:|
| Grant access `findExact` | 52/69 (75.36%) | 2/8 (25.00%) | 13/17 (76.47%) |
| Grant access `findNearest` | 39/39 (100.00%) | 2/2 (100.00%) | 9/9 (100.00%) |
| Grant access `requireQuery` | 22/32 (68.75%) | 4/6 (66.67%) | 6/8 (75.00%) |
| Adapter `initialize` + lambda | 14/14 (100.00%) | n/a | 5/5 (100.00%) |
| Adapter `ensureSchema` | 21/24 (87.50%) | 3/4 (75.00%) | 8/9 (88.89%) |
| Adapter `applySchema` | 87/102 (85.29%) | 1/2 (50.00%) | 24/27 (88.89%) |
| Adapter route lookup lambda | 55/60 (91.67%) | 8/12 (66.67%) | 13/14 (92.86%) |
| Adapter stable grant write lambda | 30/30 (100.00%) | n/a | 7/7 (100.00%) |
| Adapter exact grant query lambda | 13/13 (100.00%) | n/a | 2/2 (100.00%) |
| Adapter nearest grant query lambda | 13/13 (100.00%) | n/a | 2/2 (100.00%) |
| Adapter current permission Group path + lambda | 49/61 (80.33%) | n/a | 11/17 (64.71%) |
| Adapter `open` | 40/46 (86.96%) | 2/4 (50.00%) | 15/18 (83.33%) |
| Repository detail `authorizeRepositoryRead` | 39/39 (100.00%) | 4/4 (100.00%) | 7/7 (100.00%) |
| Repository detail direct grant | 22/22 (100.00%) | n/a | 5/5 (100.00%) |
| Repository detail parent resolution | 30/38 (78.95%) | 4/6 (66.67%) | 10/12 (83.33%) |
| Repository detail authoritative parent | 46/46 (100.00%) | 4/6 (66.67%) | 12/12 (100.00%) |
| Bootstrap `repositoryReadAuthorizationPort` | 0/9 (0.00%) | n/a | 0/2 (0.00%) |
| Bootstrap request lambda | 0/16 (0.00%) | n/a | 0/4 (0.00%) |
| Bootstrap decision lambda | 0/22 (0.00%) | 0/4 (0.00%) | 0/5 (0.00%) |

The whole `SqliteNamespaceCatalogAdapter` source is 1,752/2,957 instructions because it contains many unrelated catalog, provisioning, governance, and recovery paths. Both rollback-preservation overloads are 4/8 instructions: successful rollback is covered, rollback-failure suppression is not.

`LocalAuthenticationConfiguration` is visible in the aggregate but remains 0/780 instructions. Its changed bean is 0/9 instructions, request lambda 0/16, and decision lambda 0/22 with 0/4 branches. This is an honest bounded harness-selection gap, not an aggregate omission; no artificial test was added.

## Retained gaps

- Schema object classification still misses the non-table object failure and the compiler-generated switch guard.
- Stable-shape defensive failures for an unexpected cross-context foreign key and a residual legacy index remain uncovered.
- Exact mapped-copy malformed-result and manufactured proof-corruption alternatives remain partial.
- Index-term size mismatch, some short-circuit combinations, auxiliary-rowid alternatives, and columnOrdinal's unknown-column guard remain uncovered; readIndexTerms itself is fully covered.
- Trigger, missing or ambiguous schema SQL, foreign-key enabled result-shape, and other defensive metadata alternatives remain partial.
- Connection-policy restoration SQL failures remain uncovered; restoreConnectionPolicy is partial, combine is entirely uncovered, and rollback-failure suppression remains uncovered.
- Point-query empty or duplicate-result and blank-principal guards remain partial; nearest ancestry lookup is fully covered.
- Canonical-route ambiguity/result-shape and surrounding SQLite open/rollback alternatives remain partial.
- LocalAuthenticationConfiguration.repositoryReadAuthorizationPort and both mapping lambdas remain entirely uncovered because selected harnesses construct collaborators directly.
- REQ-REPO-009 direct child-JVM instrumentation remains unresolved and was not selected.
- No artificial tests were added to increase percentages.

## Source and write-boundary integrity

Every relevant production file matched its committed Git blob after coverage; the clean pre-command boundary makes the same commit the Git-only input. SHA-256 values are:

| Path | SHA-256 | Git blob |
|---|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `0e5264755b1ce4b2286f313c25978c7f54c4f38729bae7b2f5e466263e779ed6` | `d1ac4e55e04968781e81d71df4fd1a406d30774d` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java` | `11f57f5d17b7a84dd14f70a95d63c9a3ed8fdfd6728ff1179a468346f364cea6` | `ceaac1301955fb1e76ff9165f74797f64687e86c` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java` | `d891ee9075a5f059327c4a465b33a2b7244782470eb3c726ff8a7c931a1d4478` | `fed45575fff9afe16ae4f46e555e0ce3744555bd` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java` | `eee3fed7215a84ab37bbc0f7659c46ea179b30b532faaf03da62ed85c359bb16` | `4248cef5582dda66ab25a7482dc63779be978c8b` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java` | `7f63baa673ac783e9fc01c865e60680f2c25197509d501985342a2cb259e8ed9` | `73113b6416ff347679b732b4a8f01aa9e0c1a0a2` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java` | `b91891d338e3a4208028d202d3923def5e2ac40c447ecc416af28df8419d8380` | `424b49f2e10e9228c4109b7a005bdafc346d8380` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java` | `6dfa68f108eb1ded69d9f3b9f045651fc4a7e261b8e190ace2f938ca9e667543` | `543d8b957a642bd39a1e5c2c8798112b2e5a01ae` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java` | `61e478683e45c15c516b84db262ac47b5fbfc475cc48f83439be81b9c519308f` | `507df3ac07a3d12b72c561df73a2a4880a081625` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java` | `95e4213d3d5702c1ad6bc8e930316baaa01a45893f1ba8f0d9bdb76d0a098ee6` | `ce0124ea6b93e241971f3418178f9991d153af55` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java` | `680161f08b64de2f717caeb3d28d9bdd1486f3963a06bbd8127290ec76495062` | `9fe3f965776358d6f4453270d26b9e468c5eaa33` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java` | `36a356a349bb747f3edc994e8f968fb5ffd088831c47d6541d7d960ccd837ce6` | `540a668fda4e024a5d8d448be16d63dc716c3e98` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java` | `9b50ff588154feced3451d469ed53ee2bc6670bf7f1e8d7e6ae0ded660bcd330` | `a3e6f800841db81bedd4af94ff3ef5b430f6a251` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java` | `a714eb7c951db04b23d8a0dd45e13e00bf0b81cda20594249e660e88b7243b24` | `68bf9e4aebfeaea998940dfc54065746a6d2fcf4` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java` | `a2bae71f0ac91a37e4e7c6a8472f334ff15f3ae139cf7b1a91db979e6ffcf555` | `7a21378cecf4853d0878231a21bb15b06ad03e2b` |

Coverage reused unchanged POMs: root `6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206`, aggregate `a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a`, and acceptance `19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0`.

Only this new bounded report directory is admitted to the report commit. It contains no symlink, private path, credential, Python cache, copied recovery input, persisted target artifact, or target link. Source, acceptance, Gherkin/status, baseline, ARC42, C4, README, POMs, and historical reports remain unchanged.
