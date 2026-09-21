# REQ-REPO-016 promotion evidence summary

## Verdict

**PROMOTION EVIDENCE PASS.** The canonical scenario is source-declared `@implemented-and-validated` at the promoted whole-feature bytes `dc80dc129233c829c302bb516e964158f03829c7d6b5ea8a3464fa7810f2d177` with scoped block `fc110942b971fb07fa60e97cdf1755224f1675870b84b21fcdcef843ab6f66d4`.

This is a production slice, not validation-only: the `RepositoryRoute` domain rule, its use in the creation begin transaction, and the completion-transaction re-derivation guard are new or changed production behavior. The bundle adds reports only and changes no source, Gherkin, POM, schema, configuration, or historical evidence.

The independent pre-promotion and final same-revision requirements-quality reviews are `pending: missing-agent-capability` because the multi-agent workflow is under maintenance. No independent review approval, final requirements-quality PASS, completion, release, or deployment claim follows from this summary.

## Acceptance criteria evidence

| Criterion | Evidence | Disposition |
|---|---|---|
| ROUTE-MISMATCH-AC-01 — start from one exact authorized recovery plan | production begin commits one contract-version-1 pending VANILLA creation in real file-backed SQLite with the retained creator principal, stable `GroupId` `7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b`, `RepositoryId` `3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8`, name `gentle-bay`, canonical route `engineering/recovery/gentle-bay` | PASS |
| ROUTE-MISMATCH-AC-02 — introduce only one schema-valid parent-route drift | one guarded acceptance-only `UPDATE` moves the parent Group row from `engineering/recovery` to `engineering/legacy` with enforcement enabled; no trigger dropped, no `sqlite_master` edit, no WAL field touched | PASS |
| ROUTE-MISMATCH-AC-03 — reach the real completion transaction | one production ready event installs the sole recurring subscription and starts cycle 1 through a fresh subscription to the cold `Mono`; the real `SqliteOnlineVanillaRepositoryCompletionTransaction` runs | PASS |
| ROUTE-MISMATCH-AC-04 — re-derive the canonical route and fail closed | `requireCanonicalRouteMatchesCurrentParent` re-derives through `RepositoryRoute` inside the writer transaction and fails with typed `COMPLETION_EVIDENCE_MISMATCH` before any insert, upsert, state transition, or hosted mutation; the meaningful RED (guard absent) is recorded in `00-meaningful-red.sanitized.log` | PASS |
| ROUTE-MISMATCH-AC-05 — preserve the recovery plan and hosted authority | cycle-1 snapshot `F1` retains the corrupt recovery plan, is logically identical to `C0`, the main-file bytes are equal after quiescence, and hosted bare authority is unchanged | PASS |
| ROUTE-MISMATCH-AC-06 — report one safe outcome and wait the ordinary delay | exactly one sanitized `FAILED_SAFELY` outcome after cycle 1's real `onError` quiescence, disclosing no idempotency key, route, principal, or evidence detail | PASS |
| ROUTE-MISMATCH-AC-07 — repair only the parent route during the delay | acceptance restores `engineering/recovery` only, after cycle 1 quiescence and before the full `PT3S` delay expires | PASS |
| ROUTE-MISMATCH-AC-08 — complete the same identity on the next fresh cycle | cycle 2 rediscovers the same key, reloads revision-1 intent, passes two fresh point queries, and completes with `READY` | PASS |
| ROUTE-MISMATCH-AC-09 — observe empty later and prove exact totals | cycle 3 subscribes after another full `PT3S` delay, performs one indexed `LIMIT 1` lookup, observes empty, and the exact catalog, projection, grant, WAL, and hosted totals are asserted | PASS |
| ROUTE-MISMATCH-AC-10 — supply promotion evidence and ordered review | this bundle plus the sealed baseline; the ordered independent reviews are `pending: missing-agent-capability` | PARTIAL — reviews outstanding |

## Falsification and re-authorization

The authored axis (substituting the creation WAL `canonical_route`) was falsified during the schema-consistency check before any production change: that column is CHECK-constrained and participates in the route-overlap `UNIQUE` index, so a corrupted snapshot route is either rejected or collides with the completed-catalog projection, and the sealed baseline acknowledged only a deferred, never-delivered storage-integrity amendment. The user-authorized substitute is protected parent-route drift in the mutable `namespace_group_catalog`. The mismatched value remains the retained intent's WAL canonical route; only the corruption mechanism changed. The scenario title is unchanged because a title edit would move the sealed block hash.

## Verification totals

| Command | Result |
|---|---|
| `mvn -q test -pl acceptance-tests -am -Dtest='ReqRepo016AcceptanceTest,ReqRepo015AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false` | PASS; `2` scenarios / `130` executions after the baseline correction (`14-promoted-seal-green-after-baseline-correction` pair log `13-…`) |
| named regression batches (`04-`, `05-`, `06-`, `07-` logs) | PASS; 360 + 163 + 97 executions, zero failures |
| `mvn -q test -pl namespace-catalog-domain` | PASS; `24` tests, `0` failures, `0` errors, `RepositoryRouteSpec` 1/1 |
| `mvn -q test-compile` (full reactor) | PASS; exit 0 |
| `mvn test` (full reactor) | PASS; one invocation, zero retries; 26 reactor projects SUCCESS (`coverage-report` is `coverage`-profile-only); Cucumber 179 scenarios / 2,620 executions; acceptance Surefire 17,022 tests run, 0 failures, 0 errors, 16,843 skipped; `REQ-REPO-016` 1 scenario / 65 executions |
| recomputed Gherkin AST inventory | 21 features, 151 requirements, 2,187 source steps, 225 concrete cases, F138/NF129, statuses 121/5/8/0/1/0/16/0, 0 parse errors |
| `python3 docs/reports/req-repo-016-intent-canonical-route-mismatch-promotion/validate-manifest.py` | PASS; 24/24 checks |

## Boundaries

Coverage is `NOT_RECORDED_FOR_THIS_SLICE`; no JaCoCo run was executed at this boundary and sibling historical coverage manifests are not reused. The C4 dynamic view `ScheduledVanillaReconciliationIntentCanonicalRouteMismatch` is `planned` with structural self-check only. Excluded claims: abrupt crash, kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged or containerized restart, multi-node behaviour, security changes, legacy cutover, recovery SLOs, additional negative matrices, performance or load suitability, and ADR-0017 completion.
