# REQ-REPO-014 clean aggregate JaCoCo coverage

## Result and authority boundary

`PASS_WITH_GAPS` for source commit `c9969d60091f5ae88c3ccd55d6b91d522af56eec` / tree `50dce4455b93733efaec75d12f718e76e82052e2`.

This is bounded, validation-only coverage evidence for `REQ-REPO-014`. It does not promote the feature's source-declared `@not-implemented` status, establish release readiness, approve final baseline conformance, or claim project-wide coverage completion. No threshold was defined or invented.

Authority bindings:

- baseline `BL-REPOSITORY-RECONCILIATION-RESERVATION-OWNER-MISMATCH-v1`: SHA-256 `4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2`;
- feature: SHA-256 `adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de`;
- exact `@REQ-REPO-014` scenario block: SHA-256 `4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb`;
- historical technical manifest: SHA-256 `97e1091b6b437aa3a8de0c99ce5c58e67eced131223bb0f68cbf6ed622493a36`.

The historical technical validator ran twice before coverage. Both runs returned `PASS`, were byte-identical, and had SHA-256 `c986c4f7cae801c863c486cfe162e9823cf6d01b5cc8a97614fdbad0a7d88412`. The historical bundle was not rewritten.

Coverage changed no production, test, Gherkin, baseline, POM/configuration, ARC42, C4, README, or technical-evidence file. Only this report directory is committed.

## Exact clean command

Both attempts used the unchanged command below. Each started at the clean pinned source boundary and ran its own Maven `clean` before tests and aggregate reporting.

```text
./mvnw -B -ntp clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,ReqRepo014AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never
```

## Coverage attempt chronology

1. **Attempt 1 — retained failure.** Maven exited `1` after `01:25 min`: 25 reactor projects succeeded, `acceptance-tests` failed, and `coverage-report` was skipped. All 39 javaspec classes / 169 examples passed. `REQ-REPO-014` passed 1 scenario / 65 executions. Of the ten selected Cucumber scenarios, eight passed and two timed harness assertions failed: `REQ-REPO-010` reported `Cycle 4 started before cycle 3 terminal plus the full fixed delay`; `REQ-REPO-012` reported `Cycle 1 did not freshly emit only the canonical key`. The run recorded 398 passed, 59 skipped, and 2 failed executions out of 459. No aggregate report was generated.
2. **Attempt 2 — authoritative clean aggregate pass.** The unchanged command exited `0` after `01:49 min`. All 27/27 reactor projects passed; all 39 javaspec classes / 169 examples passed; all 10 Cucumber scenarios / 459 executions passed; and `coverage-report` generated the aggregate report.

The rerun was a fresh clean invocation, not a resume or reuse. Causality of the first-attempt timing failures is `UNKNOWN`; this evidence makes no independence claim. The retained failure prevents an unqualified repeatability claim and is one reason for `PASS_WITH_GAPS`.

## Bound Story BDD evidence

The unchanged historical technical bundle records:

- first fully bound GREEN: 1 scenario, 64 source steps, 65 passing executions including the cleanup hook;
- named recovery matrix: 10 scenarios, 449 source steps, 459 passing executions including hooks;
- final full reactor pass: 177 Cucumber scenarios / 2,490 executions and Maven 16,502 tests, 0 failures, 0 errors, 16,325 skipped;
- before that final pass, two preserved full-suite failures in existing timed recovery harnesses: first `REQ-REPO-012` plus `REQ-REPO-013`, then `REQ-REPO-010`. Causality is unknown and no independence claim is made.

## Executed BDD evidence

### javaspec

All 39 current domain javaspec specification classes passed 169/169 examples in the successful coverage invocation:

| Module | Specification classes | Examples |
| --- | ---: | ---: |
| `identity-access-domain` | 4 | 6 |
| `namespace-catalog-domain` | 9 | 23 |
| `repository-governance-domain` | 22 | 113 |
| `code-review-domain` | 4 | 27 |
| **Total** | **39** | **169** |

### Selected Cucumber matrix

| Runner | Requirement | Scenarios | Source steps | Passing executions including hook |
| --- | --- | ---: | ---: | ---: |
| `ReqRepo005AcceptanceTest` | `REQ-REPO-005` | 1 | 23 | 24 |
| `ReqRepo008AcceptanceTest` | `REQ-REPO-008` | 1 | 36 | 37 |
| `ReqRepo009AcceptanceTest` | `REQ-REPO-009` | 1 | 39 | 40 |
| `ReqRepo010AcceptanceTest` | `REQ-REPO-010` | 1 | 55 | 56 |
| `ReqRepo011AcceptanceTest` | `REQ-REPO-011` | 1 | 39 | 40 |
| `ReqRepo012AcceptanceTest` | `REQ-REPO-012` | 1 | 49 | 50 |
| `ReqRepo013AcceptanceTest` | `REQ-REPO-013` | 1 | 59 | 60 |
| `ReqRepo014AcceptanceTest` | `REQ-REPO-014` | 1 | 64 | 65 |
| `ReqSqlite011AcceptanceTest` | `REQ-SQLITE-011` | 1 | 25 | 26 |
| `ReqSqlite013AcceptanceTest` | `REQ-SQLITE-013` | 1 | 60 | 61 |
| **Total** |  | **10** | **449** | **459** |

## Cucumber, javaspec, and cross-module correlation

JaCoCo 0.8.13 attached to the Surefire JVMs in the same successful invocation that emitted the 39 javaspec and 10 Cucumber Surefire XML report sets. `report-aggregate` then loaded these five execution-data files:

- `identity-access-domain/target/jacoco.exec`;
- `namespace-catalog-domain/target/jacoco.exec`;
- `repository-governance-domain/target/jacoco.exec`;
- `code-review-domain/target/jacoco.exec`;
- `acceptance-tests/target/jacoco.exec`.

It analyzed 24 dependent production bundles. Relevant classes from `namespace-catalog-reactive-application`, `namespace-catalog-reactive-infrastructure`, `git-repository-reactive-infrastructure`, and `bootstrap-application` are present even though those modules have no module-local execution-data file in this run. Cucumber and javaspec report data therefore correlate with the loaded parent-JVM JaCoCo data.

Known warning: `REQ-REPO-009` deliberately launches separate child JVMs without a JaCoCo `-javaagent` and clears inherited environment. Its parent Cucumber report passed, but production work occurring only in those child JVMs is absent from the aggregate probes.

## Aggregate report

Authoritative XML: SHA-256 `e6c353b0020a8a2d99fadd98f71f4b63c98119c6ed23eccf093bfa6289a5643a`, 3,496,616 bytes.

| Counter | Covered | Missed | Total | Percent |
| --- | ---: | ---: | ---: | ---: |
| Instruction | 26,395 | 95,259 | 121,654 | 21.70% |
| Branch | 1,422 | 7,916 | 9,338 | 15.23% |
| Line | 5,705 | 19,858 | 25,563 | 22.32% |
| Complexity | 1,558 | 7,742 | 9,300 | 16.75% |
| Method | 1,126 | 3,478 | 4,604 | 24.46% |
| Class | 331 | 574 | 905 | 36.57% |

These are bounded-selection counters for all current domain javaspec specifications plus the named ten-runner Cucumber matrix. They are not a project-wide target or completion percentage.

## Relevant production class coverage

| Class | Instructions | Branches | Lines | Methods |
| --- | ---: | ---: | ---: | ---: |
| `SqliteOnlineVanillaRepositoryCompletionTransaction` | 736/839 | 48/88 | 195/230 | 24/25 |
| `OnlineVanillaRepositoryCompletionUseCase` | 153/153 | 2/2 | 29/29 | 12/12 |
| `SqlitePendingOnlineVanillaRepositoryReconciliationAdapter` | 103/128 | 9/16 | 26/35 | 6/6 |
| `VanillaRepositoryStartupReconciler` | 76/81 | 4/6 | 18/19 | 6/6 |
| `VanillaRepositoryStartupReconciliationLifecycle` | 297/341 | 26/40 | 83/93 | 17/19 |
| `CurrentStableGroupRepositoryCreationAuthorizationAcl` | 43/46 | 1/2 | 10/11 | 5/5 |
| `SqliteCurrentGroupPermissionAccess` | 128/143 | 11/16 | 32/35 | 4/4 |
| `SqliteNamespaceCatalogAdapter` | 557/2,967 | 13/216 | 144/736 | 27/98 |
| `LocalHostedRepositoryReadinessAcl` | 44/49 | 1/2 | 9/10 | 4/4 |
| `LocalBareHostedRepositoryProvisioningAdapter` | 335/455 | 30/54 | 84/111 | 15/19 |

## Relevant method and path coverage

| Method/path | Instructions | Branches | Lines | Methods |
| --- | ---: | ---: | ---: | ---: |
| Completion transaction `complete` | 10/10 | n/a | 2/2 | 1/1 |
| Completion transaction `executeCompletion` | 75/91 | 2/4 | 25/31 | 1/1 |
| Completion transaction `requireExactRecoveryAggregate` | 97/103 | 9/16 | 26/28 | 1/1 |
| Completion transaction `requireExactReservation` | 83/83 | 10/14 | 20/20 | 1/1 |
| Completion transaction `requireExactCreatorGrants` | 65/70 | 3/4 | 15/17 | 1/1 |
| Completion transaction `conditionallyUpdateAggregate` | 28/28 | n/a | 6/6 | 1/1 |
| Completion transaction `conditionallyCompleteWal` | 64/64 | n/a | 12/12 | 1/1 |
| Completion transaction `rollbackPreservingOriginalFailure` | 4/8 | n/a | 3/5 | 1/1 |
| Completion use case `execute` | 22/22 | n/a | 6/6 | 1/1 |
| Completion use case shared allow/deny lambda | 12/12 | 2/2 | 3/3 | 1/1 |
| Pending SQLite adapter `findNextCandidate` | 7/7 | n/a | 2/2 | 1/1 |
| Pending SQLite adapter `queryNextCandidate` | 44/49 | 6/10 | 9/10 | 1/1 |
| Reconciler `reconcileOnce` | 11/11 | n/a | 2/2 | 1/1 |
| Reconciler `reconcileBatch` | 22/27 | 2/4 | 5/6 | 1/1 |
| Lifecycle cycle composition lambda | 45/45 | n/a | 15/15 | 1/1 |
| Lifecycle `classifyCycleOutcome` | 25/25 | 6/6 | 8/8 | 1/1 |
| Lifecycle `preserveFatalFailure` | 12/12 | 2/2 | 4/4 | 1/1 |
| Exact authorization ACL `resolveCurrentPrincipalCapabilities` | 21/24 | 1/2 | 6/7 | 1/1 |
| SQLite exact grant lookup `findExact` | 64/69 | 5/8 | 16/17 | 1/1 |
| Namespace adapter exact query `findCurrentGroupPermission` | 8/8 | n/a | 1/1 | 1/1 |
| Namespace adapter exact query lambda | 13/13 | n/a | 2/2 | 1/1 |

The complete descriptor-bound matrix is in `class-method-coverage.json`.

## REQ-REPO-014 semantic correlation

The successful run's `REQ-REPO-014` scenario proves one composite owner mismatch only. Cycle 1 loads the exact retained INTENT, performs both current stable-parent authorization checks and real JGit readiness, reaches `requireExactRecoveryAggregate`, then detects the reservation mismatch in `requireExactReservation`. Production raises `COMPLETION_EVIDENCE_MISMATCH`; `executeCompletion` takes the runtime-failure rollback path before aggregate/WAL DML. After the acceptance-only tuple repair during the ordinary delay, cycle 2 repeats fresh discovery, authorization, and readiness and commits READY; cycle 3 completes empty.

Coverage correlates with that semantic evidence: `requireExactReservation` is 83/83 instructions and 20/20 lines, `executeCompletion` is covered on both success and failure control flow, and `rollbackPreservingOriginalFailure` is executed. JaCoCo merges all selected invocations, so these counters cannot attribute a probe exclusively to `REQ-REPO-014` or establish temporal order without Cucumber.

## Honest gaps and exclusions

- `requireExactReservation` still has 4 uncovered branches. Empty, duplicate, resource, and other defensive variants are not fully covered.
- `executeCompletion` remains 2/4 branches. The rollback helper is 4/8 instructions and 3/5 lines; rollback-failure suppression is not exercised.
- Lifecycle admission/terminal defenses, pending discovery input/resource defenses, reconciler invalid bounds, the ACL blank-principal short circuit, SQLite query defenses, and JGit incompatible/non-empty/symlink paths remain partial.
- Exactly one reservation mismatch is exercised: retained exact parent/name with `owner_type = GROUP` and one distinct canonical owner UUID. Other mismatch shapes and repeated mismatch are excluded.
- Crash, restart-during-transaction, SQLite unavailability/storage failure/contention, corruption-update or repair-CAS zero/multi-row, rollback failure, unavailable/failed/mutating Git storage, and production repair authority are not exercised or inferred.
- Authorization denial/fallback, public API, browser, SSH, packaging, deployment, release, and end-to-end production-runtime claims are excluded.
- No production method was modified in this validation-only coverage slice. Therefore zero modified production methods are at zero coverage; this is a vacuous boundary check, not a claim that all production methods are covered.
- No direct hand-written JUnit behavior test, weakened filter/assertion, artificial percentage-only test, or fake coverage claim was added.

## Integrity

Both raw Maven captures were sanitized without line filtering, reordering, or truncation. Raw logs and generated `target/**` artifacts are observation-only and are not committed. `manifest.json` binds the immutable payloads; `validate-manifest.py` is intended to be run twice and must emit byte-identical `PASS` receipts.
