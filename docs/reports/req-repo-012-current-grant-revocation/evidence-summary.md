# REQ-REPO-012 current-grant revocation evidence

## Result

`PASS` for the bounded Story-BDD implementation at commit `39b009272cc34090bc7775ee94f329724c5e1837` (tree `56598bff51b1e2122a98c5d215e985c9e6ed0ef1`). The feature remains intentionally declared `@not-implemented`; no promotion or documentation-status update is part of this slice.

The production correction adds a purpose-specific Bootstrap ACL that translates only `CREATE_REPOSITORY` to the exact current `(principal, GroupId, REPOSITORY_CREATE)` point query. Online VANILLA begin and completion use that ACL. LOCAL root/subgroup/list/read behavior remains on the existing LOCAL REST ACL. The exact current query opens an already admitted schema without replaying unrelated Namespace schema/backfill work.

Persistence remains unchanged: Repository and permission rows are current-state repositories; the creation row is the existing WAL/idempotency/exact-result store; hosted objects and refs remain JGit authority. No event store, audit store, outbox, queue, retry table, block marker, scheduler, subscription, table, or domain behavior was added.

## RED

The fully bound pre-production run reached the real defect after 17 passed executions: two LOCAL capability authorizations, zero stable-grant queries, one JGit invocation, one SQLite completion, and one READY result after the exact Group CREATE grant had been removed.

- Sanitized log: `red-focused.log`
- Log SHA-256: `533905b2d8349731bc2d01f9a34c35252977479b14bd41e24a533d0be900a4bf`
- Receipt: `red-receipt.json`
- Exact failure: `MEANINGFUL_PRODUCTION_RED: current stable-group authorization was bypassed; intentLoads=1, authorizationCalls=2, stableQueries=0, gitInvocations=1, completionInvocations=1, readyResults=1, outcome=COMPLETED`

## GREEN

The focused run passed one scenario with 49 source steps and 50 reported Cucumber executions including its scoped cleanup hook.

| Cycle | Lookup | Intent loads | Exact current queries | JGit | Completion | READY | Outcome |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 1 | 1 | 1 | 1 | 0 | 0 | 0 | `FAILED_SAFELY` |
| 2 | 1 | 1 | 2 | 1 | 1 | 1 | `COMPLETED` |
| 3 | 1 | 0 | 0 | 0 | 0 | 0 | `EMPTY` |

Cycle 2 and cycle 3 each started only after the preceding actual terminal plus the full `PT3S` delay. Grant restoration occurred during cycle 1's ordinary delay and did not reset or shorten it. Maximum in-flight reconciliation was one, and context close prevented cycle 4 beyond a complete delay.

The denied cycle preserved the complete logical catalog snapshot, SQLite main-file bytes, hosted-tree path/type/length/SHA-256 snapshot, null blocked reason, stable key and RepositoryId, reservation, direct Repository grants, and all unrelated state. It reached no JGit, second authorization, completion, READY, legacy, governance, audit, event, outbox, queue, compensation, or block effect.

## Verification

| Scope | Result | Count | Sanitized log SHA-256 |
| --- | --- | --- | --- |
| Focused REQ-REPO-012 | PASS | 1 scenario / 50 executions | `d8387c416d8bfe803b5328eefcd06668fca922b8e8cd3d5ce92fd01a0c0a37af` |
| Named REQ-REPO-001/005/008/009/010/011/012 + REQ-SQLITE-013 | PASS | 8 scenarios / 317 steps | `261a28b6d53fb9cc8dba1dfdf3a9997df04ba64777f9b633c9ea52bfe6b8479e` |
| Reactor `test-compile` | PASS | 26 projects | `fc176685a19ac014eaeba5a8c7a2ba3f1255548391a770f7c664bf81fa17c1d9` |
| Affected reactor `verify` | PASS | 8 scenarios / 317 steps | `8652055c8cbba53c1f11ce8bf2f3f790e37610aebc20e35f41f32a2aec44fb5a` |
| Full reactor `verify` | PASS | 175 Cucumber scenarios / 2,365 steps; 15,990 Maven executions, 15,815 skipped | `0dec1ff0f37501839483a991c018249e7e22afa87f9924fa180de65f4262ee74` |

RefactorKit scan and symbol/reference lookup recognized the new ACL and its production and regression call sites. RefactorKit whole-project diagnostics remained noisy because its JDT view does not resolve generated javaspec support and some cross-module types; Maven compilation and all semantic verification passed.

## Coverage recommendation

Coverage was not run by `story-driven`. Delegate a fresh aggregate JaCoCo run to `java-coverage-tool`, correlating Cucumber and javaspec and including Bootstrap wiring plus dependent infrastructure classes.

## Residual risks and exclusions

The slice does not validate second-authorization revocation, inherited-grant variants, changed principal/parent, repeated denial, corrupt or mismatched retained state, incompatible storage, timeout/cancellation/saturation, batch-denial behavior, crash/power-loss recovery, public REST/HAL/browser behavior, packaging, deployment, broader security, recovery SLOs, ADR-0017 completion, or release readiness.

Story execution is not a dataset target: `datasetRecordingRequested: false`, `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`, and no raw trajectory exists.
