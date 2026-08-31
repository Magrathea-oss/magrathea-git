# REQ-REPO-013 second-authorization revocation promotion evidence

This directory is the immutable, sanitized Story BDD evidence bundle for sealing the authorized `REQ-REPO-013` status promotion. Admission was clean commit `77d2de24fb116df463b2026ef5d8e1c3e0a9122e`, tree `29b3dfc379f255bc1a1e0c865eb3e2f3467a6550`.

The result is **promotion acceptance PASS** for an `ALREADY_IMPLEMENTED_VALIDATION_ONLY` behavior. It is not final requirements-quality approval, requirement completion, ADR-0017 completion, release approval, deployment evidence, or a new coverage claim.

## Authority and chronology

The immutable baseline is `BL-REPOSITORY-RECONCILIATION-SECOND-AUTHORIZATION-REVOCATION-v1`, SHA-256 `f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838`.

The independent pre-promotion `PASS` supplied to this task is bound to reviewed commit `cd32c1addbc91ffb70e429a628e4ce2b63570309`, tree `eb51a864e02dfb58e800144796fe9164c358eb43`. No reviewer artifact was supplied to this agent, so this bundle neither reconstructs nor self-issues that verdict.

| Boundary | Commit | Tree | Scope |
|---|---|---|---|
| Pre-promotion review | `cd32c1addbc91ffb70e429a628e4ce2b63570309` | `eb51a864e02dfb58e800144796fe9164c358eb43` | Delegated independent `PASS`; promotion only |
| Closed transition gate | `26822883adc9065cac4f27a692ff5de10e57a4fe` | `b504024359b4bdd8d54b996b60d85be04ef9d66b` | Accepted either the historical or authorized promoted tag/hash pair, each with 59 source steps |
| Promotion | `77d2de24fb116df463b2026ef5d8e1c3e0a9122e` | `29b3dfc379f255bc1a1e0c865eb3e2f3467a6550` | Changed only the `REQ-REPO-013` status token |
| Sealed acceptance gate | `54e548210f1a13d7db9dd8b8e2e1b9a78f1bd238` | `2c0365186dab8018a2c7bbcbbedc0d0294cccdb2` | Removed historical tag/hash acceptance from the REQ-REPO-013 harness |

## Promoted source and sealed gate

- Feature SHA-256: `bb55e06435951e0c81faecfde3ea422d42b93bd6c800f0e4199a7d00f1941dbd`.
- Feature Git blob: `f469044cb083a65387848b7494dcac8e3cd49b7a`.
- Required tag: `@REQ-REPO-013 @functional-requirement @non-functional-requirement @implemented-and-validated`.
- Required scoped-block SHA-256: `e4b410d06ea60b077943ec73284d6e03915f4c3dd4341eb3da5980b65cc00c21`.
- Required source-step count: 59.
- Executed focused count including the Cucumber after hook: 60.
- Sealed harness SHA-256: `5a7871f8327482cd856ba5a8b546527431c6ccbf3325c116d7c9aee6ca19057c`.

Promotion commit `77d2de24fb116df463b2026ef5d8e1c3e0a9122e` has one changed path, one insertion, and one deletion. The only replacement is `@not-implemented` to `@implemented-and-validated`; every other feature character is retained. `07-one-token-promotion-diff.json` binds the before/after feature blobs, feature hashes, and scoped-block hashes.

The seal keeps the existing dynamic requirement-scoped extraction. The current exact promoted tag, scoped-block hash, and 59-step count pass. In-memory probes reject a byte-identical status downgrade, cross-matched status/hash values, a partial status, duplicate target tags, malformed or absent next boundaries, and content inserted inside the scoped block. Changes before or after the scoped block leave its extracted bytes and hash unchanged.

## RED and direct downgrade proof

Before the seal edit, the compiled transition predicate accepted both current promoted bytes and an otherwise byte-identical `@not-implemented` downgrade. The direct probe exited `1`, giving a meaningful acceptance-gate RED with raw-capture SHA-256 `c67d3d72de3656dda7f33ac9738fa437e3dcc453a236fbdb80fc989144e16c46` and no tracked write.

After the seal, the bounded direct Java probe invoked the compiled package-visible `isPromotedScenarioBlock` predicate without writing a tracked file. The exact current block passed. An in-memory copy changing only the tag-line status token back to `@not-implemented` retained all scenario-content characters, produced historical block SHA-256 `55cd6c27c9f8be467a30c2cae39e3d5c458e64a09bd2263571a2e9936b781985`, and was rejected.

## Fresh verification at the seal boundary

All retained promotion captures ran at clean seal commit `54e548210f1a13d7db9dd8b8e2e1b9a78f1bd238`, tree `2c0365186dab8018a2c7bbcbbedc0d0294cccdb2`, while this report directory was absent. No Maven `clean` goal was run.

| Verification | Result |
|---|---|
| Focused `ReqRepo013AcceptanceTest` | PASS — 1 scenario / 60 executed steps |
| Full reactor `test-compile` | PASS — 26 reactor projects |
| Official `io.cucumber:gherkin:36.1.0` inventory | PASS — zero parse errors and zero inventory violations |
| Direct in-memory status downgrade | PASS — current accepted, downgrade rejected |

The official inventory reports 21 features, 148 unique requirements, 1,995 source steps, 222 concrete cases, F135, and NF126. Effective statuses are 118 `implemented-and-validated`, 5 `implemented-not-e2e-validated`, 8 `partial`, 0 `config-only`, 1 `placeholder`, 0 `absent`, 16 `not-implemented`, and 0 `needs-review`.

The focused semantic run continues to delegate production Spring, file-backed SQLite current-state and WAL authorities, and UUID-addressed real JGit. It passes one scenario with 59 source steps and 60 executions including the hook. This promotion task does not replace or widen the historical technical behavior evidence.

## Separately pinned historical evidence

The historical technical and coverage manifests intentionally retain their original `not-implemented` source declaration. They were not rewritten, their historical validators were not rerun against promoted source, and coverage was not rerun.

| Historical authority | SHA-256 | Promotion pin |
|---|---|---|
| `docs/reports/req-repo-013-second-authorization-revocation/manifest.json` | `19da226ed4e6efd5e3b0a7d96a4c0efb8c63ee3ae0319f8cedc510c28a3b2c72` | `05-historical-technical-manifest-pin.json` |
| `docs/reports/req-repo-013-second-authorization-revocation-coverage/manifest.json` | `ad61adadc17f6b064e4986753d3793b25ba979319b15cae8cc6432bb50527225` | `06-historical-coverage-manifest-pin.json` |

The coverage authority remains `PASS_WITH_GAPS`: its first clean attempt retained a `REQ-REPO-012` freshness failure while REQ-REPO-013 passed, and its unchanged second attempt passed. This promotion bundle makes no causal-independence, twice-green reproducibility, new coverage, or project-wide coverage claim.

## Pending documentation and final review

Feature source is normative and now reports the promoted 118/5/8/1/16 non-zero status totals. The unchanged feature index and ARC42 requirements documentation still record pre-promotion `REQ-REPO-013` status and 117/5/8/1/17 non-zero totals. The current C4 workspace retains `ScheduledVanillaReconciliationSecondAuthorizationRevocation`; final ARC42/C4 reconciliation remains pending. `08-pending-documentation-boundary.json` pins this exact boundary.

The remaining mandatory gates are:

1. reconcile the feature index and Phase-2 LATE ARC42/C4 documentation with promoted source;
2. commit that final documentation boundary; and
3. obtain the final requirements-quality review through a fresh independent run on that exact final revision.

Completion, ADR-0017 completion, and release remain withheld.

## Integrity, sanitization, and scope

Raw captures are not retained. Private project and Maven-home roots were replaced, carriage-return progress was normalized, and no private path, credential assignment, authorization value, JDBC URL, private key, ANSI escape, carriage return, or NUL byte remains. `sanitization-report.json` binds raw capture hashes to retained outputs.

`manifest.json` records SHA-256, exact bytes, and LF-line counts. `validate-manifest.py` verifies payload integrity, baseline and historical pins, Git chronology, the one-token promotion diff, current source and harness sealing, focused execution totals, test compilation, official inventory, direct downgrade rejection, pending documentation status, dataset boundaries, and sensitive-content exclusions. Two successive validations must produce byte-identical `PASS` receipts.

The seal changes only the REQ-REPO-013 harness. This evidence task changes only this report directory. Neither task changes production, glue, Gherkin, the feature index, ARC42, C4, project README, POMs, the baseline, historical reports, or dataset artifacts. Training is inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Bundle files

- `01-focused-req-repo-013.log`
- `02-reactor-test-compile.log`
- `03-official-inventory.json`
- `04-downgrade-mutation-probe.json`
- `05-historical-technical-manifest-pin.json`
- `06-historical-coverage-manifest-pin.json`
- `07-one-token-promotion-diff.json`
- `08-pending-documentation-boundary.json`
- `README.md`
- `promotion-receipt.json`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`
