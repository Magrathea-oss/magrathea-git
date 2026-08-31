# REQ-REPO-013 second-authorization revocation evidence

## Result

**PASS — `ALREADY_IMPLEMENTED` validation-only Story BDD.** The first fully bound semantic execution was GREEN: one scenario, 59 source steps, 60 reported Cucumber executions including the scoped cleanup hook, and zero undefined steps.

The accepted implementation boundary is commit `5b744f39dc9974469fb7da993aa50be18b3a07d0` (tree `9f8d17a693ef5c2183b57bae169d797e85fea864`). It adds only the dedicated Cucumber runner, glue, and production-delegating acceptance harness. Production Java, POMs, configuration, Gherkin, ARC42, C4, and status tags are unchanged. `REQ-REPO-013` remains intentionally declared `@not-implemented` pending the workflow's independent review and later promotion gates.

## Authority

- Baseline: `BL-REPOSITORY-RECONCILIATION-SECOND-AUTHORIZATION-REVOCATION-v1`, SHA-256 `f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838`
- Feature: SHA-256 `e1ddbccb5a118460d5be79c382333535b522bb339680759577f1a09bb9ce953e`
- Canonical 59-step block: SHA-256 `55cd6c27c9f8be467a30c2cae39e3d5c458e64a09bd2263571a2e9936b781985`
- Domain admission analysis: SHA-256 `23b032f70b0281a8725c5875e3703e31b6aa0d8a71a096209565c17773adf606`

Persistence classifications remain unchanged: Repository and grant rows are current-state repositories; the creation row is the existing WAL/idempotency/exact-result store; hosted objects and refs remain Git Repository Service authority. No event store, audit store, outbox, queue, retry state, domain behavior, or new production port was introduced.

## Deterministic acceptance interleaving

The one-shot acceptance decorator delegates the real hosted-readiness publisher. In cycle 1 it records the real JGit delegate's `onNext` and `onComplete` separately, withholds that exact verification object, captures `J1`, and waits. The Cucumber interleaving then triggers one committed deletion of the exact current `(principal, parent GroupId, REPOSITORY_CREATE)` tuple on one bounded acceptance-only scheduler. Only after committed deletion and `S1` capture does the decorator re-emit the same object instance. Production then subscribes its separately deferred second exact current query, observes absence, and raises the existing typed authorization denial before completion.

The decorator is unarmed thereafter. Cycle 2 freshly rediscovers the same key, reloads the same revision-1 intent, passes both independently restored current queries, performs the second real same-ID JGit verification, and commits one aggregate/WAL completion. Cycle 3 freshly observes empty. Bootstrap remains the sole production subscription boundary.

## Exact counts

| Fact | Cycle 1 | Cycle 2 | Cycle 3 | Total |
| --- | ---: | ---: | ---: | ---: |
| Indexed lookup subscriptions | 1 | 1 | 1 | 3 |
| Completion delegations / intent loads | 1 / 1 | 1 / 1 | 0 / 0 | 2 / 2 |
| Exact current point queries | allow, deny | allow, allow | none | 4 |
| Real JGit verifications | 1 | 1 | 0 | 2 |
| SQLite completion transactions | 0 | 1 | 0 | 1 |
| READY results | 0 | 1 | 0 | 1 |
| Scheduled outcome | `FAILED_SAFELY` | `READY` | `EMPTY` | 3 |

Acceptance-only current-grant writes are exactly one deletion and one restoration. Outer subscriptions total one; maximum reconciliation in flight is one; context close prevents cycle 4.

## Timing and snapshots

The harness proves cycle 2 and cycle 3 start no earlier than the preceding actual terminal plus the complete `PT3S` ordinary delay. The focused log's bounded outcome timestamps are `19:42:24.461`, `19:42:27.474`, and `19:42:30.476` at offset `+02:00`, giving observed outcome deltas of 3,013 ms and 3,002 ms.

- `S0`: exact grant-present `RECOVERY_REQUIRED` / `INTENT` revision-1 plan.
- `J1`: logical SQLite, SQLite main-file bytes, and complete hosted tree equal `S0` after real JGit delegate completion.
- `S1`: differs from `J1` only by absence of the exact current grant.
- `S2`: logical SQLite and main-file bytes equal `S1` after denial.
- `S3`: differs from `S2` only by restoration of the same tuple and logically equals `S0`; no physical-byte equality is claimed across delete/reinsert.
- `S4`: differs from `S3` only by aggregate `READY` and WAL `COMPLETED` / result `READY` / revision 2.
- `S5`: logical SQLite and main-file bytes equal `S4`.

The complete hosted-tree path/type/length/SHA-256 snapshot is identical across all boundaries.

## Verification

| Scope | Result | Evidence |
| --- | --- | --- |
| Pre-edit reactor `test-compile` | PASS, 26 projects | `00-pre-edit-test-compile.log` |
| Pre-edit REQ-REPO-001/005/010/012 + REQ-SQLITE-013 | PASS, 5 scenarios / 200 executions | `01-pre-edit-named-baseline.log` |
| Fully bound dry-run | PASS, 59 source steps / zero undefined; not semantic evidence | `02-fully-bound-dry-run.log` |
| First fully bound focused REQ-REPO-013 | **INITIAL GREEN**, 1 scenario / 60 executions | `03-initial-green-focused.log` |
| Named REQ-REPO-005/010/012/013 + REQ-SQLITE-013 | PASS, 5 scenarios / 251 executions | `04-named-regressions.log` |
| Reactor `test-compile` | PASS, 26 projects | `05-reactor-test-compile.log` |
| Affected reactor `verify` | PASS, 5 scenarios / 251 executions | `06-affected-reactor-verify.log` |
| Full reactor `verify` | PASS, 176 Cucumber scenarios / 2,425 executions; 16,245 Maven executions, 16,069 skipped | `07-full-reactor-verify.log` |

RefactorKit recognized the production seam and reported no diagnostic naming the new REQ-REPO-013 files. Its whole-project diagnostics retain known generated-javaspec/cross-module JDT noise; Maven compilation and all semantic verification passed.

## Coverage recommendation

Coverage was not run by `story-driven`. Delegate a fresh aggregate JaCoCo run to `java-coverage-tool`, correlating Cucumber and javaspec and including Bootstrap lifecycle wiring, the current-grant ACL, completion orchestration, SQLite adapters, and JGit readiness paths.

## Residual risk and exclusions

The acceptance restoration must complete within the ordinary `PT3S` delay. The initial GREEN and every later named, affected, and full run passed. A heavily stalled test host could cross that harness timing boundary; such a timing-only failure should be preserved and assessed as harness compatibility, not mislabeled as a REQ-REPO-013 production RED.

The slice does not validate first-check denial, grant inheritance, changed principal or parent, retained-state mismatch, corruption, incompatible storage, completion conflict, crash recovery, batch behavior, timeout, saturation, deployment, public interfaces, broader security, ADR-0017 completion, or release readiness.

Story execution is not a dataset target: `datasetRecordingRequested: false`, `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`, and no raw event-stream trajectory exists.
