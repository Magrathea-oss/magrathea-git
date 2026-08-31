# REQ-REPO-012 clean aggregate JaCoCo coverage

## Result and authority boundary

`PASS_WITH_GAPS` for clean Git source `dcdbca0060226753c3a475cd7e63f30abd443ddf` / tree `9d5186f18cc8a1a7af8db0e98ed9d8f3286ddc40`.

This is bounded coverage evidence only. `REQ-REPO-012` remains source-declared `@not-implemented`; this report does not promote requirement status, approve final baseline conformance, release the capability, or claim project-wide coverage completion.

The immutable baseline is `BL-REPOSITORY-RECONCILIATION-CURRENT-GRANT-REVOCATION-v1` / SHA-256 `89fa44b1cad86b4cbbb203d5d7c211804828a650e70df955f3b827f0a885f72a`. The production implementation is `39b009272cc34090bc7775ee94f329724c5e1837` / tree `56598bff51b1e2122a98c5d215e985c9e6ed0ef1`. The technical evidence manifest is SHA-256 `9b051e9049e2e39e25d90508124d4ef846110d269698a7ac7a68e1eb17b6cc36` and its validator passed twice before coverage.

The worktree was clean before and after the one aggregate command, and this report directory was absent before execution. No production, acceptance, Gherkin/status, baseline, POM, or coverage configuration changed.

## Exact command and clean result

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo001AcceptanceTest,ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,ReqRepo012AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

The command was captured as `set -o pipefail; <Maven command> 2>&1 | tee <external-temporary-log>`, with Maven's own exit read from `PIPESTATUS[0]`. The temporary raw capture was sanitized without filtering or truncation and is not part of the repository.

- Maven exit: `0`; terminal result: `BUILD SUCCESS`.
- Reactor: 27/27 projects passed in `01:26 min`.
- One Maven invocation; 26 module clean-goal executions.
- No target restoration, target synthesis, recovery-input copy, or command was interposed between Maven `clean` and `verify`.
- A separate focused rerun was unnecessary: the clean aggregate invocation itself selected and passed `ReqRepo012AcceptanceTest`.

## Executed BDD evidence

### javaspec

All 39 committed domain javaspec classes passed 169/169 examples with zero failures, errors, or skips.

| Domain module | Specification classes | Examples |
|---|---:|---:|
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

### Selected Cucumber

| Runner | Requirement | Scenarios | Passing step executions |
|---|---|---:|---:|
| `ReqRepo001AcceptanceTest` | `REQ-REPO-001` | 1/1 | 9/9 |
| `ReqRepo005AcceptanceTest` | `REQ-REPO-005` | 1/1 | 24/24 |
| `ReqRepo008AcceptanceTest` | `REQ-REPO-008` | 1/1 | 37/37 |
| `ReqRepo009AcceptanceTest` | `REQ-REPO-009` | 1/1 | 40/40 |
| `ReqRepo010AcceptanceTest` | `REQ-REPO-010` | 1/1 | 56/56 |
| `ReqRepo011AcceptanceTest` | `REQ-REPO-011` | 1/1 | 40/40 |
| `ReqRepo012AcceptanceTest` | `REQ-REPO-012` | 1/1 | 50/50 |
| `ReqSqlite013AcceptanceTest` | `REQ-SQLITE-013` | 1/1 | 61/61 |
| **Total** |  | **8/8** | **317/317** |

REQ-REPO-012 contributed one scenario with 49 source steps and 50 passing Cucumber executions including its scoped cleanup hook. Surefire reported 1,112 selected-discovery tests, zero failures/errors, and 1,104 skipped.

## Aggregate counters and cross-module correlation

JaCoCo 0.8.13 loaded execution data from all four domain modules and `acceptance-tests`. Both javaspec and Cucumber produced Surefire reports and JaCoCo data. The aggregate analyzed dependent Namespace Catalog and Bootstrap classes even though those modules had no module-local `jacoco.exec`.

| Counter | Covered | Missed | Total | Percent |
|---|---:|---:|---:|---:|
| Instruction | 32,093 | 89,561 | 121,654 | 26.38% |
| Branch | 1,759 | 7,579 | 9,338 | 18.84% |
| Line | 6,790 | 18,773 | 25,563 | 26.56% |
| Complexity | 1,784 | 7,516 | 9,300 | 19.18% |
| Method | 1,285 | 3,319 | 4,604 | 27.91% |
| Class | 361 | 544 | 905 | 39.89% |

These percentages describe the bounded eight-runner Cucumber selection plus all domain javaspec specifications; they are not project-wide targets.

## Changed production coverage

### Source/class totals

| Changed source | Instructions | Branches | Lines | Methods | Classes |
|---|---:|---:|---:|---:|---:|
| `CurrentStableGroupRepositoryCreationAuthorizationAcl.java` | 43/46 (93.48%) | 1/2 (50.00%) | 10/11 (90.91%) | 5/5 (100.00%) | 1/1 (100.00%) |
| `LocalAuthenticationConfiguration.java` | 626/785 (79.75%) | 1/10 (10.00%) | 155/197 (78.68%) | 58/67 (86.57%) | 1/1 (100.00%) |
| `SqliteNamespaceCatalogAdapter.java` | 878/2967 (29.59%) | 22/216 (10.19%) | 215/736 (29.21%) | 39/98 (39.80%) | 1/1 (100.00%) |

### CurrentStableGroupRepositoryCreationAuthorizationAcl

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `<init>` | 9/9 (100.00%) | n/a | 3/3 (100.00%) | covered |
| `resolveCurrentPrincipalCapabilities` | 21/24 (87.50%) | 1/2 (50.00%) | 6/7 (85.71%) | partial |
| `lambda$resolveCurrentPrincipalCapabilities$1` | 3/3 (100.00%) | n/a | 1/1 (100.00%) | covered |
| `lambda$resolveCurrentPrincipalCapabilities$0` | 7/7 (100.00%) | n/a | 1/1 (100.00%) | covered |
| `<clinit>` | 3/3 (100.00%) | n/a | 1/1 (100.00%) | covered |

The non-blank path, deferred exact query, positive mapping, and empty-grant fallback execute. The one missed branch is the blank-principal short-circuit at source lines 44-45; it is defensive and not part of the selected current-grant scenario.

### LocalAuthenticationConfiguration changed bean wiring

| Bean method | Instructions | Lines | Methods |
|---|---:|---:|---:|
| `groupCatalogService` | 12/12 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `groupCatalogAuthorizationPort` | 5/5 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `currentStableGroupRepositoryCreationAuthorizationAcl` | 5/5 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `onlineVanillaRepositoryCreationUseCase` | 7/7 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |
| `onlineVanillaRepositoryCompletionUseCase` | 8/8 (100.00%) | 1/1 (100.00%) | 1/1 (100.00%) |

All five changed bean methods are fully covered and have no JaCoCo branch counters. The whole configuration class remains partial because unrelated authentication, error-response, repository-read callback, and signing-key replacement paths were not selected.

### SqliteNamespaceCatalogAdapter exact current-grant point query

| Method/path | Instructions | Branches | Lines | Result |
|---|---:|---:|---:|---|
| `findCurrentGroupPermission` | 8/8 (100.00%) | n/a | 1/1 (100.00%) | covered |
| `open` | 4/4 (100.00%) | n/a | 1/1 (100.00%) | covered |
| `openExistingSchema` | 4/4 (100.00%) | n/a | 1/1 (100.00%) | covered |
| `open` `open(boolean)` | 42/48 (87.50%) | 4/6 (66.67%) | 16/19 (84.21%) | partial |
| `lambda$findCurrentGroupPermission$0` | 13/13 (100.00%) | n/a | 2/2 (100.00%) | covered |
| support `findExact` | 64/69 (92.75%) | 5/8 (62.50%) | 16/17 (94.12%) | partial defensive matrix |
| support `requireQuery` | 22/32 (68.75%) | 4/6 (66.67%) | 6/8 (75.00%) | partial defensive matrix |

`findCurrentGroupPermission` and its lambda execute completely through `openExistingSchema()`. Selected ordinary work also drives `open(true)`, so both schema-initialization outcomes execute. `open(boolean)` misses only the manufactured connection-close failure path. The delegated exact SQL helper executes both positive and empty grant outcomes; duplicate-row/resource-failure defenses remain partial.

## Honest retained gaps

- The ACL blank-principal branch is uncovered (1/2 branches covered in `resolveCurrentPrincipalCapabilities`).
- Unrelated zero-covered Bootstrap callbacks remain in `LocalAuthenticationConfiguration`: key replacement, bearer-carrier/error-response callbacks, REST placeholder invocation, and repository-read mapping callbacks. None is changed REQ-REPO-012 wiring.
- `SqliteNamespaceCatalogAdapter.open(boolean)` covers both `initializeSchema` outcomes and normal/failed handoff, but not a failing `Connection.close()` while another failure is pending.
- `SqliteCurrentGroupPermissionAccess.findExact` covers present and absent rows; its duplicate-row guard and generated JDBC resource-failure defenses remain partial.
- REQ-REPO-009 launches child JVMs with a direct argument vector containing no `-javaagent` and clears inherited environment. Production work executed only in those children is absent from JaCoCo data; the parent Cucumber report still passes.
- No direct JUnit behavior tests or artificial percentage-only tests were added.

## Source and configuration integrity

| Path | SHA-256 |
|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java` | `1e41f02cc0b425122d1b35b31c420ce8c30e59201643ae990f3f3de04a008728` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `4e07ac72d76ef0c474e24ef93f4eed26e399c49c0887595b8c1262274b600f29` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java` | `2d9333ea4cd8e5b4f884d1ad1c3307de342e79789b9795c0004d399574c53472` |
| `pom.xml` | `6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206` |
| `coverage-report/pom.xml` | `a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a` |
| `acceptance-tests/pom.xml` | `19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0` |

Only `docs/reports/req-repo-012-current-grant-revocation-coverage/` is admitted to the report commit. The bundle contains no symlink, private path, credential, Python cache, copied target artifact, or recovery input.
