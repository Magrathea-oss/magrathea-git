# REQ-REPO-015 clean aggregate JaCoCo coverage

## Result and boundary

`PASS_WITH_GAPS` at clean source `c22584a87c52b445d77a674025adb4d4dd61d522` / tree `2cd7fd92b0f2ae86af4f53f707d3f627dcda1e39`.

Exactly one clean aggregate coverage invocation was authorized and performed. It exited 0 with `BUILD SUCCESS`; no retry, resume, or second coverage attempt occurred. This is validation-only evidence and introduces no production behavior.

Technical V3 manifest `a44fec539b58fbf6dcc38d0befb1d232cef4013c9c674e952430578625e20c93` remained immutable. Its committed and freshly observed self-validation output remained byte-identical at `f84220861394f187f365136d41930fd3d7b4a6563ea63f27f21156d7a59cf962`. REQ-REPO-015 remains source-declared `@not-implemented`; this bundle performs no promotion.

No production, POM, schema, configuration, Gherkin, baseline, or technical-V3 file changed. Only this coverage report directory is committed.

## Exact command and single-attempt chronology

```text
./mvnw -B -ntp clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicyPersistenceFieldsSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,StrictPolicyYamlValidatorSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo005AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,ReqRepo014AcceptanceTest,ReqRepo015AcceptanceTest,ReqSqlite010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

- Start: `2026-09-01T16:46:14Z`.
- End: `2026-09-01T16:48:14Z`.
- Maven: exit `0`; total `01:59 min`; 27/27 reactor projects passed; 26 `clean` goal executions; aggregate XML/CSV/HTML generated.
- Raw complete capture: SHA-256 `99f3f96cb2495ebb4eeb21b131ed906e4171abe271f3c45442c44e44c9739dc0`, 415,330 bytes, 2,110 LF lines (observation-only, not committed).
- Sanitized complete capture: SHA-256 `c496ce39b72acd8249f48fa23239f72e9dbcfb61dfc8465ad3f937bb196b2b4e`, 401,666 bytes, 2,110 LF lines.

## Executed BDD evidence

All current javaspec sources were selected explicitly and all 41 specification classes / 179 examples passed:

| Module | Specification classes | Examples |
| --- | ---: | ---: |
| `code-review-domain` | 4 | 27 |
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `repository-governance-reactive-application` | 1 | 7 |
| `repository-governance-reactive-infrastructure` | 1 | 3 |
| **Total** | **41** | **179** |

The canonical Cucumber matrix passed 9/9 scenarios and 423/423 executions including each tagged `After` hook (414 source steps):

| Runner | Requirement | Scenarios | Source steps | Passing executions including hook |
| --- | --- | ---: | ---: | ---: |
| `ReqRepo005AcceptanceTest` | `REQ-REPO-005` | 1 | 23 | 24 |
| `ReqRepo010AcceptanceTest` | `REQ-REPO-010` | 1 | 55 | 56 |
| `ReqRepo012AcceptanceTest` | `REQ-REPO-012` | 1 | 49 | 50 |
| `ReqRepo013AcceptanceTest` | `REQ-REPO-013` | 1 | 59 | 60 |
| `ReqRepo014AcceptanceTest` | `REQ-REPO-014` | 1 | 64 | 65 |
| `ReqRepo015AcceptanceTest` | `REQ-REPO-015` | 1 | 64 | 65 |
| `ReqSqlite010AcceptanceTest` | `REQ-SQLITE-010` | 1 | 15 | 16 |
| `ReqSqlite011AcceptanceTest` | `REQ-SQLITE-011` | 1 | 25 | 26 |
| `ReqSqlite013AcceptanceTest` | `REQ-SQLITE-013` | 1 | 60 | 61 |
| **Total** |  | **9** | **414** | **423** |

Surefire separately emitted an aggregate discovery summary of 1,278 tests / 1,269 skipped. The nine XML roots each inventory 224 concrete cases / 223 skipped, whose naive sum is 2,016 / 2,007. The discrepancy is preserved rather than normalized; Cucumber's own 9-scenario/423-execution summaries are the semantic totals.

## Cross-module correlation

The same successful invocation emitted 41 javaspec and nine Cucumber Surefire XML reports, then loaded seven JaCoCo execution-data files from the six javaspec-owning modules plus `acceptance-tests`. `report-aggregate` analyzed 24 production bundles. Relevant classes from `namespace-catalog-reactive-application`, `namespace-catalog-reactive-infrastructure`, `git-repository-reactive-infrastructure`, and `bootstrap-application` are present despite those task-path modules having no module-local execution-data file.

This correlates both test tools with dependent reactor production classes. Because JaCoCo merges probes, it cannot attribute an instruction exclusively to REQ-REPO-015 or prove temporal order.

## Aggregate counters

Aggregate XML SHA-256: `23729317c1bb05eb8c1789680efe050532e60a85495844162416ac8acb3103b6`; CSV SHA-256: `7f36c84cdb948465f26b5e42a5a3327a5af640f3efdd2a75c2960a72e4684b67`.

| Counter | Covered | Missed | Total | Percent |
| --- | ---: | ---: | ---: | ---: |
| Instruction | 30,809 | 90,845 | 121,654 | 25.33% |
| Branch | 1,713 | 7,625 | 9,338 | 18.34% |
| Line | 6,545 | 19,018 | 25,563 | 25.60% |
| Complexity | 1,678 | 7,622 | 9,300 | 18.04% |
| Method | 1,200 | 3,404 | 4,604 | 26.06% |
| Class | 342 | 563 | 905 | 37.79% |

These are bounded-selection observations, not a project-wide target or completion percentage; no threshold was configured or invented.

## Relevant class coverage

| Class | Instructions | Branches | Lines | Methods |
| --- | ---: | ---: | ---: | ---: |
| `SqliteOnlineVanillaRepositoryCompletionTransaction` | 741/839 | 49/88 | 197/230 | 24/25 |
| `OnlineVanillaRepositoryCompletionUseCase` | 153/153 | 2/2 | 29/29 | 12/12 |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter` | 103/128 | 9/16 | 26/35 | 6/6 |
| `VanillaRepositoryStartupReconciler` | 35/81 | 0/6 | 7/19 | 3/6 |
| `VanillaRepositoryStartupReconciliationLifecycle` | 272/341 | 23/40 | 77/93 | 15/19 |
| `CurrentStableGroupRepositoryCreationAuthorizationAcl` | 43/46 | 1/2 | 10/11 | 5/5 |
| `SqliteCurrentGroupPermissionAccess` | 128/143 | 11/16 | 32/35 | 4/4 |
| `SqliteNamespaceCatalogAdapter` | 854/2967 | 20/216 | 214/736 | 38/98 |
| `LocalHostedRepositoryReadinessAcl` | 44/49 | 1/2 | 9/10 | 4/4 |
| `LocalBareHostedRepositoryProvisioningAdapter` | 335/455 | 30/54 | 84/111 | 15/19 |

## Relevant method proof

| Method | Instructions | Branches | Lines | Methods |
| --- | ---: | ---: | ---: | ---: |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#complete` | 10/10 | n/a | 2/2 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#executeCompletion` | 75/91 | 2/4 | 25/31 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#requireExactRecoveryAggregate` | 97/103 | 9/16 | 26/28 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#requireExactReservation` | 83/83 | 10/14 | 20/20 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#requireExactCreatorGrants` | 70/70 | 4/4 | 17/17 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#requireTrustedStorageVerification` | 37/43 | 8/16 | 9/11 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#conditionallyUpdateAggregate` | 28/28 | n/a | 6/6 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#conditionallyCompleteWal` | 64/64 | n/a | 12/12 | 1/1 |
| `SqliteOnlineVanillaRepositoryCompletionTransaction#rollbackPreservingOriginalFailure` | 4/8 | n/a | 3/5 | 1/1 |
| `OnlineVanillaRepositoryCompletionUseCase#execute` | 22/22 | n/a | 6/6 | 1/1 |
| `OnlineVanillaRepositoryCompletionUseCase#lambda$authorize$2` | 12/12 | 2/2 | 3/3 | 1/1 |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter#findNextCandidate` | 7/7 | n/a | 2/2 | 1/1 |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter#queryNextCandidate` | 44/49 | 6/10 | 9/10 | 1/1 |
| `VanillaRepositoryStartupReconciler#reconcileOnce` | 11/11 | n/a | 2/2 | 1/1 |
| `VanillaRepositoryStartupReconciler#reconcileBatch` | 0/27 | 0/4 | 0/6 | 0/1 |
| `VanillaRepositoryStartupReconciliationLifecycle#lambda$runCycleThenDelay$0` | 45/45 | n/a | 15/15 | 1/1 |
| `VanillaRepositoryStartupReconciliationLifecycle#reconcileBatchToTerminal` | 0/12 | n/a | 0/4 | 0/1 |
| `VanillaRepositoryStartupReconciliationLifecycle#classifyCycleOutcome` | 20/25 | 5/6 | 7/8 | 1/1 |
| `CurrentStableGroupRepositoryCreationAuthorizationAcl#resolveCurrentPrincipalCapabilities` | 21/24 | 1/2 | 6/7 | 1/1 |
| `SqliteCurrentGroupPermissionAccess#findExact` | 64/69 | 5/8 | 16/17 | 1/1 |
| `SqliteNamespaceCatalogAdapter#findCurrentGroupPermission` | 8/8 | n/a | 1/1 | 1/1 |

`requireExactCreatorGrants` is fully covered in the merged selection: 70/70 instructions, 4/4 branches, 17/17 lines, and 1/1 method. Its loop and exact-list comparison outcomes were both observed. This is correlation, not proof that REQ-REPO-015 alone supplied both probe outcomes.

`OnlineVanillaRepositoryCompletionUseCase` is fully covered, including both allow and deny outcomes in its shared authorization lambda. The exact grant ACL is partial only at its blank-principal short circuit. Exact SQLite current-grant lookup and the namespace adapter delegation are covered, with non-singular and invalid-input defenses still partial.

## Defensive gaps

- The completion transaction remains 741/839 instructions and 49/88 branches. Missing/duplicate/corrupt INTENT variants, alternative recovery/reservation mismatch shapes, storage-verification variants, conditional-write conflicts, JDBC open/close failure, non-canonical UUID, SQL-exception, and rollback-failure suppression paths are not all observed.
- `requireExactReservation` is 83/83 instructions but 10/14 branches; owner mismatch plus exact success are observed, not every absent/duplicate/field-mismatch combination.
- The SQLite discovery query is 44/49 instructions and 6/10 branches; empty and one-candidate behavior are observed, while the duplicate-row and non-canonical-key defenses remain partial.
- The tasked canonical set omits REQ-REPO-011. `reconcileOnce` is fully covered, but `reconcileBatch` and lifecycle `reconcileBatchToTerminal` are 0-covered. Batch/COMPLETED scheduler mode is therefore an explicit gap.
- Lifecycle foreign/duplicate/closed ready-event admission, invalid candidate and duration bounds, COMPLETED reporting, and close variants remain partial.

## Runtime and excluded claims

Coverage ran on Oracle GraalVM Java 25.0.3 (`25.0.3+9-LTS-jvmci-b01`) through Maven Wrapper 3.9.11. Maven compilation remained `release 21`; the observed production class major version was 65 (Java 21). Runtime Java 25 is therefore disclosed and is not presented as a Java 21 runtime run.

This bundle claims no public-interface, browser, HTTP, SSH, end-to-end, packaged, deployed, production, release, stress, repeatability, causal-independence, race-exclusion, flake-exclusion, or project-completion coverage. It does not promote Gherkin status or replace independent requirements-quality review.

## Integrity

The complete raw Maven capture was sanitized without line filtering, reordering, or truncation. Raw logs, JaCoCo XML/CSV/HTML, execution data, and Surefire XML remain observation-only under ignored `target/**` paths. `manifest.json` binds the durable payloads; `validate-manifest.py` validates hashes, source and technical bindings, single-attempt facts, report correlation, method counters, privacy scans, and bundle-only Git scope.
