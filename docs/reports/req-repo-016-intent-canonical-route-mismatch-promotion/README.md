# REQ-REPO-016 promotion evidence bundle

Requirement: `REQ-REPO-016` — Contain a scheduled intent WAL canonical-route mismatch and complete only after delayed repair
Scope authority: [`BL-REPOSITORY-RECONCILIATION-INTENT-CANONICAL-ROUTE-MISMATCH-v1`](../../baseline-repository-reconciliation-intent-canonical-route-mismatch-receipt.md) (committed at `af9023d57bea2f645a13737067378a00b50caa51`, tree `f00e93b248a20be839fcd279f0f6db4684120e0a`, blob SHA-256 `b33af76049a554a8202bafe2b08d32055e7148904e80688d7611f94626b4129a`)
Slice classification: `STORY_BDD_PRODUCTION_DOMAIN_RULE_AND_COMPLETION_GUARD` — this slice is **not** validation-only
Status: source-declared `@implemented-and-validated`; promotion evidence recorded; independent requirements-quality reviews `pending: missing-agent-capability`

## What the slice changed

Production:

* `namespace-catalog-domain/.../RepositoryRoute.java` (new) — `RepositoryRoute.forRepositoryName(GroupRoute, RepositoryName)` is the single derivation of a repository canonical route; `canonicalPath()` is the only place a parent route is joined with a repository name. Classification: immutable value object; invariants are non-null parent route and admitted repository name; no identity beyond its value.
* `namespace-catalog-reactive-infrastructure/.../SqliteOnlineVanillaRepositoryCreationBeginTransaction.java` — delegates the canonical-route derivation to `RepositoryRoute` instead of concatenating segments.
* `namespace-catalog-reactive-infrastructure/.../SqliteOnlineVanillaRepositoryCompletionTransaction.java` — `requireCanonicalRouteMatchesCurrentParent` reads the current parent route inside the completion transaction, re-derives the canonical route through `RepositoryRoute`, and fails with the existing typed `COMPLETION_EVIDENCE_MISMATCH` before any catalog insert, projection upsert, state transition, or hosted-repository mutation.

No new port, no schema change, no new table or column, no trigger, timer, configuration key, or production repair authority. Acceptance adds only the dedicated runner, glue, production-delegating harness, and step definitions plus the canonical Gherkin block.

Test-only correction recorded separately: `acceptance-tests/.../ReqWeb020ManagementAcceptanceHarness.java` teardown (`deleteRecursively`) now tolerates the concurrent Chrome cache removal that aborted the first full-reactor attempt. Disposition `TEST_HARNESS_TEARDOWN_RACE_NOT_PRODUCTION_RED`, with no causal-independence or flake-exclusion claim. See `12-teardown-race-first-attempt.md`.

## Mechanism re-authorization

The originally authored axis was falsified: the retained `INTENT` row lives in the append-only WAL, whose `canonical_route` column is CHECK-constrained and participates in the route-overlap `UNIQUE` index, so a corrupted snapshot route is either rejected by the constraint or collides with the completed-catalog projection. The sealed baseline acknowledged only a deferred, never-delivered storage-integrity amendment.

The user-authorized substitute axis is a protected parent-route drift: the parent Group row in the mutable `namespace_group_catalog` moves from `engineering/recovery` to `engineering/legacy` under all ordinary SQLite constraints, while the retained `INTENT` keeps its immutable snapshot canonical route `engineering/recovery/gentle-bay`. Acceptance guarded-restores the parent route and the cycle completes. Stable identities: parent `GroupId` `7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b`, `RepositoryId` `3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8`, repository name `gentle-bay`. The mismatched value is still the retained intent's WAL canonical route; only the corruption mechanism changed.

## Sealed source boundary

* Promoted whole-feature SHA-256 `dc80dc129233c829c302bb516e964158f03829c7d6b5ea8a3464fa7810f2d177`
* `REQ-REPO-016` scoped-block SHA-256 `fc110942b971fb07fa60e97cdf1755224f1675870b84b21fcdcef843ab6f66d4` (harness extractor: requirement tag line through the next tag line; 64 source steps asserted)
* Promoted tag line `  @REQ-REPO-016 @functional-requirement @non-functional-requirement @implemented-and-validated`
* `REQ-REPO-015` scoped-block SHA-256 `eb8bd5d0270489214dfab829aa249f46841cff56ba54d66cacb18beebb72c21a` (unchanged by this slice); its harness whole-feature constant was re-pointed to the promoted bytes above

The whole-feature hash is a moving reference: any authorized edit to the shared feature file requires re-sealing it. The per-scenario block, tag line, and 64-step assertions are the tamper evidence. The harness accepts the promoted block, tag line, and step count and rejects the one-token downgrade to `@not-implemented` and the `@partial` variant.

## Evidence

| Artifact | Content |
| --- | --- |
| `00-meaningful-red.sanitized.log` | Meaningful RED with the guard absent: `requireCompletionSourceOrder` fails because the real completion transaction no longer validates intent, aggregate, reservation, grants, and storage before mutation (30 passed, 34 skipped, 1 failed of 65 summary steps) |
| `01-green-behavioral-before-reseal.sanitized.log` | Behavioral GREEN with the inherited seal still stale: 58 passed, 6 skipped, 1 failed |
| `02-green-sealed-at-not-implemented.sanitized.log` | Focused GREEN after re-sealing to the then-current `@not-implemented` state: 1 scenario / 65 executions |
| `03-promoted-seal-green-reqrepo016-and-015.sanitized.log` | Promoted-state seal GREEN: `REQ-REPO-016` 1/65 and `REQ-REPO-015` 1/65 |
| `04-regression-batch.sanitized.log` | Nine reconciliation regressions: 360 executions, zero failures |
| `05-regression-named.sanitized.log` | `REQ-REPO-010`, `REQ-SQLITE-010`, `REQ-WEB-027`, `REQ-SQLITE-013`: 163 executions |
| `06-regression-web022-and-016.sanitized.log` | `REQ-WEB-022` and `REQ-REPO-016`: 97 executions |
| `07-reqrepo015-seal-repoint.sanitized.log` | `REQ-REPO-015` after the whole-feature re-point: 1/65 |
| `08-reactor-test-compile.sanitized.log` | Full-reactor `test-compile`, exit 0 |
| `09-domain-javaspec.sanitized.log` | `namespace-catalog-domain` 24 tests, zero failures/errors; `RepositoryRouteSpec` 1/1 |
| `10-full-reactor.sanitized.log` | 26 reactor projects SUCCESS; Cucumber 179 scenarios / 2,620 executions; acceptance Surefire 17,022 tests run, 0 failures, 0 errors, 16,843 skipped; `REQ-REPO-016` 1/65 |
| `11-current-gherkin-inventory.json` | Recomputed Gherkin AST inventory: 21 features, 151 requirements, 2,187 source steps, 225 concrete cases, F138/NF129, statuses 121/5/8/0/1/0/16/0 |
| `12-teardown-race-first-attempt.md` | First full-reactor attempt failure and its test-only correction; raw log not retained |
| `14-full-reactor-after-baseline-correction.sanitized.log` | Full-reactor re-verification at the promotion state of record: 26 reactor projects SUCCESS (`coverage-report` is `coverage`-profile-only), Cucumber 179 scenarios / 2,620 executions, acceptance Surefire 17,022 tests / 0 failures / 0 errors / 16,843 skipped |
| `evidence-summary.md` | Acceptance-criteria-by-criterion evidence table, falsification and re-authorization record, verification totals, and boundaries |
| `13-promoted-seal-green-after-baseline-correction.sanitized.log` | Promoted-state seal GREEN re-captured after the baseline AC-10 wording correction: `REQ-REPO-016` 1/65 and `REQ-REPO-015` 1/65 |
| `chronology.json` | Append-only chronology, including the baseline mis-binding correction and the mechanism re-authorization |
| `promotion-receipt.json` | Production/acceptance/test-only change sets, sealed hashes, evidence totals, review gates, open items, and excluded claims |
| `sanitization-report.json` | Path-token replacements, whitespace normalization, raw and output hashes, bytes, and LF counts |
| `manifest.json` | Bundle manifest with per-file SHA-256, byte length, and LF counts |
| `validate-manifest.py` | Read-only self-validator; emits `manifest-validation.json` |

## Boundaries and honest status

* Coverage: `NOT_RECORDED_FOR_THIS_SLICE`. No JaCoCo run was executed at this boundary and sibling historical coverage manifests are not reused as this slice's evidence.
* Independent pre-promotion and final same-revision requirements-quality reviews: `pending: missing-agent-capability`. The multi-agent workflow is under maintenance, so no independent reviewer agent was available in this session. No independent review approval, final requirements-quality PASS, completion, release, or deployment claim follows.
* The `ScheduledVanillaReconciliationIntentCanonicalRouteMismatch` C4 dynamic view is recorded `planned`: there is no in-repository DSL validator, only a structural self-check, and no independent owner validation was performed.
* Excluded claims: abrupt crash, kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged or containerized restart, multi-node behaviour, security changes, legacy cutover, recovery SLOs, additional negative matrices, and performance or load suitability.
* `REQ-REPO-016` completion is authorized only by the independent review gates above; until they close this bundle records evidence, not completion.


The sanitized logs are deliverable evidence and are committed despite the repository-wide `*.log` ignore rule, matching the sibling promotion bundles.
