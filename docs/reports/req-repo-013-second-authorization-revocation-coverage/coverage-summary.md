# REQ-REPO-013 clean aggregate JaCoCo coverage

## Result and authority boundary

`PASS_WITH_GAPS` for clean source commit `a55462d2a500bba4001b16457470340597a805fb` / tree `bd0dcb215ff38f4fbf6df81d562f44ddb33696ea`.

This is bounded coverage evidence for validation-only `REQ-REPO-013`; it does not promote the source-declared `@not-implemented` status, approve final baseline conformance, claim release readiness, or establish project-wide coverage completion. The immutable baseline is `BL-REPOSITORY-RECONCILIATION-SECOND-AUTHORIZATION-REVOCATION-v1` / SHA-256 `f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838`. The technical manifest SHA-256 is `19da226ed4e6efd5e3b0a7d96a4c0efb8c63ee3ae0319f8cedc510c28a3b2c72`.

Before coverage, the technical validator was run twice with `python3 docs/reports/req-repo-013-second-authorization-revocation/validate-manifest.py`. Both runs returned `PASS`, were byte-identical, and had SHA-256 `1c09b5d90b5e0c7dd03eb223af7b0fc18277a200014930fd3af67692c474154e`. No production, acceptance, Gherkin/status, POM/configuration, baseline, ARC42, C4, README, or coverage configuration changed.

## Exact clean command and attempts

```text
./mvnw clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo001AcceptanceTest,ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

The command was captured with `set -o pipefail`, `tee` to an external temporary raw log, and Maven's exit code from `PIPESTATUS[0]`. Each invocation started from a Git-clean source boundary and executed its own Maven `clean`; no target restoration, synthesized exec file, recovery copy, or interposed command occurred between `clean` and `verify`.

1. **Attempt 1: retained failure.** Maven exit `1`, 25 reactor projects succeeded, `acceptance-tests` failed, and `coverage-report` was skipped in `02:38 min`. All 39 javaspec classes / 169 examples passed. Eight Cucumber scenarios passed, including `REQ-REPO-013` at 1 scenario / 60 executions. `REQ-REPO-012` failed at `Cycle 1 did not freshly emit only the canonical key` with 16 passed, 33 skipped, and 1 failed execution. This attempt generated no aggregate report and is not coverage evidence.
2. **Attempt 2: authoritative clean aggregate pass.** The unchanged exact command exited `0`; all 27/27 reactor projects passed in `01:59 min`, and the aggregate report was generated. Surefire reported 1,260 selected-discovery tests, zero failures/errors, and 1,251 skipped.

The retained first-attempt failure prevents an unqualified repeatability claim. The second attempt is a fresh clean aggregate pass, not a resume or reuse of attempt 1.

## Executed BDD evidence

### javaspec

All 39 committed domain javaspec specification classes passed 169/169 examples: Identity and Access 4/6, Namespace Catalog 9/23, Repository Governance 22/113, and Code Review 4/27. Their Surefire evidence and four domain-module JaCoCo exec files came from the same successful Maven invocation.

### Selected Cucumber

| Runner | Requirement | Scenarios | Passing executions |
| --- | --- | ---: | ---: |
| `ReqRepo001AcceptanceTest` | `REQ-REPO-001` | 1/1 | 9/9 |
| `ReqRepo005AcceptanceTest` | `REQ-REPO-005` | 1/1 | 24/24 |
| `ReqRepo008AcceptanceTest` | `REQ-REPO-008` | 1/1 | 37/37 |
| `ReqRepo009AcceptanceTest` | `REQ-REPO-009` | 1/1 | 40/40 |
| `ReqRepo010AcceptanceTest` | `REQ-REPO-010` | 1/1 | 56/56 |
| `ReqRepo011AcceptanceTest` | `REQ-REPO-011` | 1/1 | 40/40 |
| `ReqRepo012AcceptanceTest` | `REQ-REPO-012` | 1/1 | 50/50 |
| `ReqRepo013AcceptanceTest` | `REQ-REPO-013` | 1/1 | 60/60 |
| `ReqSqlite013AcceptanceTest` | `REQ-SQLITE-013` | 1/1 | 61/61 |
| **Total** |  | **9/9** | **377/377** |

`REQ-REPO-013` contributed 59 source steps and 60 passing Cucumber executions including its scoped cleanup hook. Its semantic run proves denial on the second separately deferred current authorization query after the real JGit verification, followed by a later cycle in which both fresh queries allow completion. The aggregate branch counter alone cannot encode invocation order.

## Bounded aggregate totals and cross-module correlation

JaCoCo 0.8.13 loaded execution data from the four javaspec domain modules and `acceptance-tests`, then analyzed 24 dependent reactor bundles. Namespace Catalog application/infrastructure, Git Repository infrastructure, and Bootstrap target classes are present even though those modules have no module-local exec file in this run.

| Counter | Covered | Missed | Total | Percent |
| --- | ---: | ---: | ---: | ---: |
| Instruction | 32,093 | 89,561 | 121,654 | 26.38% |
| Branch | 1,759 | 7,579 | 9,338 | 18.84% |
| Line | 6,790 | 18,773 | 25,563 | 26.56% |
| Complexity | 1,784 | 7,516 | 9,300 | 19.18% |
| Method | 1,285 | 3,319 | 4,604 | 27.91% |
| Class | 361 | 544 | 905 | 39.89% |

These totals describe all 39 domain javaspec specifications plus the bounded nine-runner Cucumber selection; they are not a project-wide target or completion percentage.

## Target class coverage

| Class | Instructions | Branches | Lines | Methods | Classes |
| --- | ---: | ---: | ---: | ---: | ---: |
| `OnlineVanillaRepositoryCompletionUseCase` | 153/153 (100.00%) | 2/2 (100.00%) | 29/29 (100.00%) | 12/12 (100.00%) | 1/1 (100.00%) |
| `CurrentStableGroupRepositoryCreationAuthorizationAcl` | 43/46 (93.48%) | 1/2 (50.00%) | 10/11 (90.91%) | 5/5 (100.00%) | 1/1 (100.00%) |
| `VanillaRepositoryStartupReconciliationLifecycle` | 297/341 (87.10%) | 26/40 (65.00%) | 83/93 (89.25%) | 17/19 (89.47%) | 1/1 (100.00%) |
| `SqliteNamespaceCatalogAdapter` | 878/2967 (29.59%) | 22/216 (10.19%) | 215/736 (29.21%) | 39/98 (39.80%) | 1/1 (100.00%) |
| `SqliteCurrentGroupPermissionAccess` | 128/143 (89.51%) | 11/16 (68.75%) | 32/35 (91.43%) | 4/4 (100.00%) | 1/1 (100.00%) |
| `SqliteOnlineVanillaRepositoryCompletionTransaction` | 714/839 (85.10%) | 46/88 (52.27%) | 186/230 (80.87%) | 22/25 (88.00%) | 1/1 (100.00%) |
| `LocalHostedRepositoryReadinessAcl` | 44/49 (89.80%) | 1/2 (50.00%) | 9/10 (90.00%) | 4/4 (100.00%) | 1/1 (100.00%) |
| `LocalBareHostedRepositoryProvisioningAdapter` | 389/455 (85.49%) | 31/54 (57.41%) | 98/111 (88.29%) | 18/19 (94.74%) | 1/1 (100.00%) |

### Key method/path coverage

| Path | Instructions | Branches | Lines | Methods |
| --- | ---: | ---: | ---: | ---: |
| Completion use case (`execute`) | 22/22 (100.00%) | n/a | 6/6 (100.00%) | 1/1 (100.00%) |
| Shared authorization (`authorize`) | 12/12 (100.00%) | n/a | 4/4 (100.00%) | 1/1 (100.00%) |
| Authorization allow/deny branch (`lambda$authorize$2`) | 12/12 (100.00%) | 2/2 (100.00%) | 3/3 (100.00%) | 1/1 (100.00%) |
| Current stable-group ACL (`resolveCurrentPrincipalCapabilities`) | 21/24 (87.50%) | 1/2 (50.00%) | 6/7 (85.71%) | 1/1 (100.00%) |
| Lifecycle cycle composition (`lambda$runCycleThenDelay$0`) | 45/45 (100.00%) | n/a | 15/15 (100.00%) | 1/1 (100.00%) |
| Lifecycle outcome classification (`classifyCycleOutcome`) | 25/25 (100.00%) | 6/6 (100.00%) | 8/8 (100.00%) | 1/1 (100.00%) |
| SQLite exact query entry (`findCurrentGroupPermission`) | 8/8 (100.00%) | n/a | 1/1 (100.00%) | 1/1 (100.00%) |
| SQLite exact query lambda (`lambda$findCurrentGroupPermission$0`) | 13/13 (100.00%) | n/a | 2/2 (100.00%) | 1/1 (100.00%) |
| SQLite exact row lookup (`findExact`) | 64/69 (92.75%) | 5/8 (62.50%) | 16/17 (94.12%) | 1/1 (100.00%) |
| SQLite completion entry (`complete`) | 10/10 (100.00%) | n/a | 2/2 (100.00%) | 1/1 (100.00%) |
| SQLite completion transaction (`executeCompletion`) | 69/91 (75.82%) | 2/4 (50.00%) | 22/31 (70.97%) | 1/1 (100.00%) |
| SQLite aggregate conditional write (`conditionallyUpdateAggregate`) | 28/28 (100.00%) | n/a | 6/6 (100.00%) | 1/1 (100.00%) |
| SQLite WAL conditional write (`conditionallyCompleteWal`) | 64/64 (100.00%) | n/a | 12/12 (100.00%) | 1/1 (100.00%) |
| Readiness ACL entry (`provisionAndVerifyEmpty`) | 13/13 (100.00%) | n/a | 3/3 (100.00%) | 1/1 (100.00%) |
| Readiness ACL translation (`translate`) | 18/23 (78.26%) | 1/2 (50.00%) | 3/4 (75.00%) | 1/1 (100.00%) |
| JGit readiness entry (`provisionAndVerifyEmpty`) | 12/12 (100.00%) | n/a | 3/3 (100.00%) | 1/1 (100.00%) |
| JGit readiness blocking work (`provisionAndVerifyEmptySynchronously`) | 57/67 (85.07%) | 3/6 (50.00%) | 15/17 (88.24%) | 1/1 (100.00%) |

### Authorization paths

`OnlineVanillaRepositoryCompletionUseCase` is fully covered at class level: 153/153 instructions, 2/2 branches, 29/29 lines, and 12/12 methods. Its shared allow/deny lambda is 2/2 branches. `REQ-REPO-012` supplies the first current-check revocation semantics; `REQ-REPO-013` supplies second-check revocation after JGit and later both-check success. JaCoCo merges invocations of `authorize(Intent)`, so this ordinal attribution is a correlation with Cucumber, not a coverage-counter claim.

`CurrentStableGroupRepositoryCreationAuthorizationAcl` covers the exact deferred query, present-grant mapping, and absent-grant fallback. Its class total is 43/46 instructions, 1/2 branches, 10/11 lines, and 5/5 methods; only the blank-principal defensive short circuit is missed.

### Lifecycle

`VanillaRepositoryStartupReconciliationLifecycle` covers 297/341 instructions, 26/40 branches, 83/93 lines, and 17/19 methods. The selected cycle composition lambda, shared-terminal fencing, timeout branch, outcome classification, reporting, fixed delay, recurring execution, and close path execute. Constructor/input rejection, foreign/duplicate ready-event combinations, subscriber terminal callbacks, and some idempotent-close defenses remain partial.

### SQLite exact current query and completion collaborators

`SqliteNamespaceCatalogAdapter.findCurrentGroupPermission`, its JDBC lambda, `open()`, and `openExistingSchema()` are fully covered. `open(boolean)` is 42/48 instructions and 4/6 branches. `SqliteCurrentGroupPermissionAccess.findExact` is 64/69 instructions, 5/8 branches, and 16/17 lines; present and absent results execute, while duplicate-row and defensive query-input/resource paths remain partial.

`SqliteOnlineVanillaRepositoryCompletionTransaction` covers 714/839 instructions, 46/88 branches, 186/230 lines, and 22/25 methods. `loadExactIntent` and `complete` entries are full; both successful conditional writes are full (28/28 and 64/64 instructions). The transaction body is 69/91 instructions and 2/4 branches; conditional-conflict, rollback, malformed retained evidence, and resource-failure paths remain partial.

### Readiness ACL and JGit adapter

`LocalHostedRepositoryReadinessAcl.provisionAndVerifyEmpty` is fully covered; translation is 18/23 instructions and 1/2 branches because the mismatched-RepositoryId rejection is not selected. `LocalBareHostedRepositoryProvisioningAdapter.provisionAndVerifyEmpty` is fully covered, while its synchronous readiness work is 57/67 instructions and 3/6 branches. Normal JGit configuration, storage creation, symbolic `main` HEAD, compatibility, and empty refs/objects execute; defensive symlink, incompatible storage, and non-empty tenant paths remain partial.

## Honest retained gaps

- The first exact clean aggregate attempt failed the `REQ-REPO-012` cycle-1 freshness assertion; the second unchanged clean invocation passed. This bundle therefore reports `PASS_WITH_GAPS`, not twice-green aggregate reproducibility.
- `REQ-REPO-009` launches child JVMs without a JaCoCo `-javaagent` and clears inherited environment. Parent Cucumber evidence passes, but production work occurring only in those children is absent from aggregate execution data.
- Authorization invocation order is semantic Cucumber evidence; JaCoCo merges both calls to the shared authorization method.
- Defensive gaps remain in lifecycle admission/terminal handling, SQLite malformed/conflict/rollback/resource paths, readiness identity mismatch, and JGit incompatible/non-empty/symlink paths.
- No direct hand-written JUnit behavior test or artificial percentage-only test was added.

## Integrity and scope

Both raw Maven captures were sanitized without line filtering, reordering, or truncation. The report bundle contains only immutable evidence under `docs/reports/req-repo-013-second-authorization-revocation-coverage/`; generated `target/**` artifacts are observation-only and are not committed. Source, test, feature/status, POM/configuration, baseline, and architecture authorities remain unchanged.
