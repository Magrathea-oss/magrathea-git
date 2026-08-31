# REQ-SQLITE-013 exact permission clean aggregate JaCoCo coverage V3

## Result and authority boundary

`PASS_WITH_GAPS` for clean Git source `98154f55b540ffa26a521b40448879ca9b4820b6` / tree `5260c94073855950e78bef859a251718bde99be0`.

This is coverage evidence only. `REQ-SQLITE-013` remains source-declared `@not-implemented`; this report does not promote status, approve final requirements conformance, approve documentation, release the capability, or claim project-wide coverage completion.

The baseline SHA-256 is `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b` and the refined canonical feature SHA-256 is `328546f7dc1349b0c1b30b2b694585fd55e928614ce945e9435649c78a0b2dec`. Historical evidence is immutable and linked as a sequence:

- [technical V1](../req-sqlite-013-stable-group-grants/) — manifest `9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2`;
- [coverage V1](../req-sqlite-013-stable-group-grants-coverage/) — manifest `83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff`;
- [schema correction V2](../req-sqlite-013-stable-group-grants-schema-v2/) — manifest `a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3`;
- [coverage V2](../req-sqlite-013-stable-group-grants-coverage-v2/) — manifest `7a3647df7595e059bad1f68d32c58dc96cb916fddd9b9751342d794a87d97195`;
- [exact permission correction V3](../req-sqlite-013-stable-group-grants-schema-v3/) — manifest `626ce7bded6009a5e9487e6b00d448a6d293181f2097ff02166084cd3d412e3e`, with both committed validator receipts reporting `PASS`;
- **coverage V3** — this directory.

The worktree was clean before and after the single Maven command. This V3 report directory was absent before execution. No target restoration, target synthesis, copied recovery input, or command was interposed between Maven `clean` and `verify`.

## Exact command and result

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqSqlite010AcceptanceTest,ReqSqlite013AcceptanceTest,ReqNs002AcceptanceTest,ReqNs003AcceptanceTest,ReqWeb027AcceptanceTest,ReqRepo001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest,ReqCqrs001AcceptanceTest,ReqCqrs002AcceptanceTest,ReqCqrs003AcceptanceTest,ReqSqlite003AcceptanceTest,ReqSqlite009AcceptanceTest,ReqWeb001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

- Maven exit: `0`; terminal result: `BUILD SUCCESS`.
- Reactor: 27/27 projects passed in `33.119 s`.
- One clean aggregate invocation; 26 module clean-goal executions.
- The complete sanitized log preserves all 1,707 LF lines in original order; sanitization performs replacement and whitespace normalization only, with no filtering or truncation.
- `ReqWeb003AcceptanceTest` was not added: the selected REQ-SQLITE-013 runner executes the changed schema helper and harness. The independent V3 technical bundle already records its 1-scenario/68-step browser regression, and selecting it here would not close the Bootstrap bean gap.

## Executed BDD evidence

All 39 domain javaspec classes passed 169/169 examples with no failures, errors, or skips.

| Domain module | Specification classes | Examples |
|---|---:|---:|
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

The bounded Cucumber selection passed 15/15 scenarios and 259/259 steps. REQ-SQLITE-013 passed 1/1 scenario and 61/61 steps; the eight parent runners plus REQ-SQLITE-013 account for 9/9 scenarios and 187/187 steps. The six CQRS/SQLite/REST regressions account for 6/6 scenarios and 72/72 steps. Surefire's Maven console summary reported 2,070 selected-discovery tests, zero failures/errors, and 2,055 skipped.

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
| `ReqSqlite013AcceptanceTest` | 1/1 | 61/61 |
| **Total** | **15/15** | **259/259** |

The selected REQ-SQLITE-013 output retains `@not-implemented`, lists all 29 independent rejection fixtures, and executes the aggregate assertions for 29 typed safe failures and 29 complete semantic rollbacks. The new `extra stable permission CHECK` fixture is an otherwise exact, integrity-valid empty stable table whose additional `CHECK(length(permission) = 15)` admits READ but behaviorally rejects CREATE. The V3 technical oracle proves that behavior independently and with rollback; this coverage run correlates the fixture with the production helper's covered false-equality branch.

## Aggregate counters and cross-module correlation

JaCoCo 0.8.13 loaded execution data from all four domain modules and `acceptance-tests`. Both javaspec and Cucumber produced Surefire reports and JaCoCo data. The aggregate also analyzed dependent reactor bundles with no module-local execution file: Namespace Catalog application (68 classes), Namespace Catalog infrastructure (32 classes), and Bootstrap (40 classes).

| Counter | Covered | Missed | Total | Percent |
|---|---:|---:|---:|---:|
| Instruction | 32,858 | 88,735 | 121,593 | 27.02% |
| Branch | 1,779 | 7,555 | 9,334 | 19.06% |
| Line | 6,890 | 18,658 | 25,548 | 26.97% |
| Complexity | 1,795 | 7,495 | 9,290 | 19.32% |
| Method | 1,264 | 3,332 | 4,596 | 27.50% |
| Class | 348 | 556 | 904 | 38.50% |

**Bounded-selection warning:** these aggregate percentages reflect all 39 domain specifications plus a bounded 15-runner Cucumber regression set. They are not project-wide quality targets or completion evidence.

Compared with coverage V2 under the same runner selection, the new scenario adds one Cucumber step and one rejection fixture while the production correction replaces larger substring/count logic with smaller whole-definition equality logic. Aggregate and schema instruction totals therefore decrease. That is not presented as a coverage regression or gain: the relevant semantic result is that the replacement method executes both equality outcomes and the selected behavior passes.

## Changed production source totals

| Changed or requirement-relevant source | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `LocalAuthenticationConfiguration.java` | 0/780 (0.00%) | 0/10 (0.00%) | 0/196 (0.00%) | 0/66 (0.00%) | 0/1 (0.00%) |
| `CurrentGroupPermissionGrantMigrationException.java` | 15/15 (100.00%) | n/a | 5/5 (100.00%) | 3/3 (100.00%) | 2/2 (100.00%) |
| `CurrentGroupRepositoryCreationAuthorization.java` | 53/53 (100.00%) | n/a | 12/12 (100.00%) | 5/5 (100.00%) | 1/1 (100.00%) |
| `RequestRepositorySummaryUseCase.java` | 95/95 (100.00%) | n/a | 23/23 (100.00%) | 7/7 (100.00%) | 1/1 (100.00%) |
| `SqliteCurrentGroupPermissionAccess.java` | 116/143 (81.12%) | 8/16 (50.00%) | 29/35 (82.86%) | 4/4 (100.00%) | 1/1 (100.00%) |
| `SqliteCurrentGroupPermissionGrantSchema.java` | 1245/1374 (90.61%) | 110/180 (61.11%) | 315/349 (90.26%) | 44/45 (97.78%) | 6/6 (100.00%) |
| `SqliteNamespaceCatalogAdapter.java` | 1752/2957 (59.25%) | 55/214 (25.70%) | 432/733 (58.94%) | 72/96 (75.00%) | 1/1 (100.00%) |
| `SqliteRepositoryDetailAccess.java` | 608/669 (90.88%) | 45/62 (72.58%) | 154/170 (90.59%) | 20/21 (95.24%) | 4/4 (100.00%) |
| `CurrentGroupPermissionCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `CurrentGroupPermissionGrantRow.java` | 43/43 (100.00%) | 6/6 (100.00%) | 9/9 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `CurrentGroupPermissionQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogCommandRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |
| `NamespaceGroupCatalogQueryRepository.java` | n/a | n/a | n/a | n/a | n/a |

Abstract repository ports correctly have no executable counters; their evidence is the covered implementations and Cucumber behavior, not fabricated interface coverage.

## Exact whole-DDL admission, index metadata, migration, and rollback

`SqliteCurrentGroupPermissionGrantSchema.java` is 1245/1374 (90.61%), 110/180 (61.11%), 315/349 (90.26%), 44/45 (97.78%), and 6/6 (100.00%). Its new fixed legacy/stable DDL constants and normalized whole-definition equality replace the removed permissive permission-predicate substring/literal-count logic.

| Method/path | Instructions | Branches | Lines | Evidence |
|---|---:|---:|---:|---|
| `requireExactTableDefinition` | 18/18 (100.00%) | 2/2 (100.00%) | 5/5 (100.00%) | exact legacy/stable admission and restrictive-CHECK rejection; both equality outcomes covered |
| `requireLegacyShape` | 48/53 (90.57%) | 1/2 (50.00%) | 11/12 (91.67%) | exact legacy path covered; a later defensive branch now fails earlier at whole-DDL admission |
| `requireStableShape` | 36/46 (78.26%) | 2/4 (50.00%) | 10/12 (83.33%) | exact stable path covered; post-admission defensive alternatives remain partial |
| `requireExactIndexes` | 143/143 (100.00%) | 19/28 (67.86%) | 40/40 (100.00%) | existing primary-key/lookup metadata matrix covered; some malformed DDL now fails earlier |
| `hasExactBinaryAscendingKeyTerms` | 86/89 (96.63%) | 17/28 (60.71%) | 19/20 (95.00%) | BINARY/ascending/expression/key checks executed; short-circuit alternatives partial |
| `readIndexTerms` | 44/44 (100.00%) | 2/2 (100.00%) | 13/13 (100.00%) | PRAGMA index_xinfo read fully covered |
| `lambda$migrateLegacyTable$0` | 32/32 (100.00%) | n/a | 14/14 (100.00%) | map/rebuild/prove/swap migration path fully covered |
| `requireExactMappedCopy` | 30/35 (85.71%) | 5/10 (50.00%) | 8/9 (88.89%) | successful count/set proof covered; manufactured alternatives partial |
| `transactionally` | 25/25 (100.00%) | n/a | 12/12 (100.00%) | commit and rejection rollback entry paths covered |
| `restoreConnectionPolicy` | 23/44 (52.27%) | 2/6 (33.33%) | 11/20 (55.00%) | normal restoration covered; restoration failures missed |
| `rollback` | 4/8 (50.00%) | n/a | 3/5 (60.00%) | successful rollback covered; rollback-failure suppression missed |
| `combine` | 0/9 (0.00%) | 0/2 (0.00%) | 0/4 (0.00%) | multiple restoration failures not manufactured |

All 29 semantic rejection copies prove exact rollback of their pre-attempt database and unrelated-authority snapshots. That does not imply coverage of a failing `Connection.rollback()`, failing restoration SQL, or multiple simultaneous restoration failures.

The production `requireExactTableDefinition` method is fully covered for instructions, branches, and lines. Correlation is bounded and explicit: the Cucumber log executes exact legacy and stable positives plus the restrictive extra-CHECK fixture, while the immutable V3 behavioral oracle separately establishes that the fixture admits `REPOSITORY_READ` and rejects `REPOSITORY_CREATE`. JaCoCo itself does not prove the SQL semantics in isolation.

## Retained gaps

- Schema object classification still misses the non-table object failure and the compiler-generated switch guard.
- Whole-DDL rejection now fails some malformed stable shapes before later foreign-key/index defenses; those later defensive branches remain honestly partial.
- Exact mapped-copy malformed-result and manufactured proof-corruption alternatives remain partial.
- Index-term size mismatch, short-circuit combinations, auxiliary-rowid alternatives, and the unknown-column guard remain uncovered; `readIndexTerms` is fully covered.
- Connection-policy restoration SQL failures remain uncovered; `restoreConnectionPolicy` is partial, `combine` is entirely uncovered, and rollback-failure suppression remains uncovered.
- Point-query and route-result defensive alternatives remain partial.
- `LocalAuthenticationConfiguration.repositoryReadAuthorizationPort` and both mapping lambdas remain entirely uncovered because selected harnesses construct collaborators directly.
- REQ-REPO-009 direct child-JVM instrumentation remains unresolved and was not selected.
- No artificial tests were added to increase percentages.

## Source and write-boundary integrity

Every requirement-relevant production file matched its committed Git blob after coverage; the clean pre-command boundary makes the same commit the Git-only input. The full SHA-256/Git-blob inventory is in `coverage-receipt.json`. The corrected schema helper is SHA-256 `e7c43cc50f9e6001aeeca436c251c2f003a4184a32b9f6daaac929dd951e573c` / Git blob `c510db5a816bddee91b0e5ebf5ef504e7122a182`. Coverage reused unchanged POMs: root `6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206`, aggregate `a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a`, and acceptance `19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0`.

Only this new bounded report directory is admitted to the report commit. It contains no symlink, private path, credential, Python cache, copied recovery input, persisted target artifact, or target link. Source, acceptance, Gherkin/status, baseline, ARC42, C4, README, POMs, and historical reports remain unchanged.
