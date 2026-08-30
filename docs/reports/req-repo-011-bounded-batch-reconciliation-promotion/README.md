# REQ-REPO-011 promotion acceptance evidence

This directory is the immutable, sanitized Story BDD acceptance bundle for the authorized `REQ-REPO-011` status promotion. Admission was clean commit `e8cee036035958b5ecb1023730efdd9bf16112a6`, tree `c04edabcbae44e57f06190ef64c9e20c37df34c5`.

The result is **promotion acceptance PASS**, not requirement completion, final requirements-quality approval, release approval, deployment evidence, or a new coverage claim.

## Review and status boundary

The independent pre-promotion `PASS` supplied to this task is bound exactly to commit `314fb079b954fa18b91728b4f9ab5868fc049ec3`, tree `9fb53ac5b0c21dc218f44d50a90c7fb679c2d16e`. It authorized promotion only. No reviewer artifact was supplied to this agent, so this bundle neither reconstructs nor self-issues that verdict.

A fresh independent final review against the final committed revision and tree remains **PENDING**. Inventory-index and ARC42/C4 synchronization also remain pending outside this task. Completion and release are explicitly withheld.

## Promoted source and scoped gate

Promotion commit `e8cee036035958b5ecb1023730efdd9bf16112a6` changed only `src/test/resources/features/repository-creation-and-browsing.feature`: the `REQ-REPO-011` status changed from `@not-implemented` to `@implemented-and-validated`, and the ordered gate phrase changed. No other scenario line or production path changed.

- Current feature SHA-256: `13b9566ad98dd8f043e4403f0a2c8ada0403fc48b92966529918ddb249b470bd`.
- Required title: **Reconcile at most two pending VANILLA creations serially in each scheduled cycle**.
- Required promoted tag line: `@REQ-REPO-011 @functional-requirement @non-functional-requirement @implemented-and-validated`.
- Required promoted scoped-block SHA-256: `3c34bb6a1e2dcc36c553f32dc8c2dcddedbc26bc84c2c02ed35b808b8f81c826`.
- Historical pre-promotion scoped-block SHA-256, now rejected: `696c66cc0eb22d4a1c1e7333a4b4afd3ff849558efef16ca2efae0255386913f`.

The acceptance harness extracts UTF-8 bytes from the unique `@REQ-REPO-011` requirement-tag line through the byte before the next requirement-tag line or EOF. It does not pin the whole feature and does not reference this promotion directory. The old block acceptance and obsolete old phrase binding were removed. The promoted phrase remains bound to the real runtime-and-evidence gate.

The in-memory downgrade probe changed only the promoted status bytes in memory. The canonical block passed; the downgraded block SHA-256 `a71c584c2bbf5de4643e5ed9b169b94e1a66ae2a5af5fdd368666ac5069c713e` was rejected. No tracked file was written by the probe.

## Pinned historical authorities

The real gate requires all of these unchanged authorities:

| Authority | SHA-256 |
|---|---|
| [Baseline receipt](../../baseline-repository-bounded-batch-reconciliation-receipt.md) | `30f63e454c91eac033f66c4562e0c24e6ee7c7beb4fb056eb5116a54d098665e` |
| [Technical manifest](../req-repo-011-bounded-batch-reconciliation/manifest.json) | `18553dcc758cdfb52a779769d1dfe6d5f70ca1d44ce8cc568b285e3c0cb6dd27` |
| [Aggregate coverage manifest](../req-repo-011-bounded-batch-reconciliation-coverage/manifest.json) | `8ae398849b63d6222ac42d5242567d3daeca9646ae990d1add6e770bbf8c19d5` |
| [Fully bound RED receipt](../req-repo-011-bounded-batch-reconciliation/fully-bound-red-receipt.json) | `9aa4e7f882201bc1e635aeeb3cd03cce1871b5a9e17e7561513aadce0f102cb3` |
| [Fully bound RED log](../req-repo-011-bounded-batch-reconciliation/fully-bound-red.log) | `7e5730f95d64f55ae50c83de6a2feec51074cd669b9a4567be975eda99c2afb2` |

The technical and coverage manifests intentionally retain their historical `not-implemented` source declarations. They were not rewritten as if their evidence had been created after promotion. Their validators pass at their exact immutable boundary, commit `314fb079b954fa18b91728b4f9ab5868fc049ec3`, tree `9fb53ac5b0c21dc218f44d50a90c7fb679c2d16e`.

## Fresh verification

All commands ran without `clean`. The target report directory was absent and had zero tracked references throughout the captures.

| Sequence | Verification | Result |
|---:|---|---|
| 1 | Focused `ReqRepo011AcceptanceTest` | PASS — 1 scenario / 40 steps |
| 2 | REQ-REPO-005/008/009/010/011 plus REQ-SQLITE-011/012 | PASS — 7 scenarios / 245 steps |
| 3 | Full reactor `test-compile` | PASS — 26 reactor projects |
| 4 | Official `io.cucumber:gherkin:36.1.0` inventory | PASS |
| 5 | Historical technical evidence validator at `314fb07` | PASS |
| 6 | Historical coverage evidence validator at `314fb07` | PASS |
| 7 | In-memory scoped downgrade mutation | PASS — mutation rejected |

The official parser reports 21 features, 145 unique requirements, 219 concrete cases, 132 functional-tagged requirements, and 123 non-functional-tagged requirements. Status totals are `115 / 5 / 8 / 0 / 1 / 0 / 16 / 0` for implemented-and-validated, implemented-not-e2e-validated, partial, config-only, placeholder, absent, not-implemented, and needs-review.

`src/test/resources/features/README.md` remains unchanged by explicit task scope and still carries the pre-promotion `114 / 17` status pair. Its SHA-256 is `e1465b1a209b9d14d0a455b9f8f9b306d6a1a72b9fbfd6b3d182471d9a48445e`. That documented inventory mismatch is why synchronization and completion remain pending; this bundle does not conceal or repair it.

## Production continuity

Production remains byte-identical to implementation commit `1f1856820992bf1d10213fc9a0e799d128c9bc98`, tree `40556e2392dfb6bdcad80ba0d3d91d4458f46aa4`:

| Production path | SHA-256 |
|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `8cdde357b3bb3aa06c929ef38ef71236838c81eedffe921b961755f9693d0973` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java` | `06297bbd51a348783d0ab9401289a52c0e1afc814c3db82f691f747b6d274aba` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java` | `49e4498e61942d9c5676134ffc759ecb8ccc64313cb74280cf242a57ff3cdc41` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java` | `5ce42ac9d3ecd0d3004e428bc73069e824b340a67a2d5ba1fb00bea8094fcce5` |

Durable boundaries remain a current-state catalog repository, a WAL/idempotency/exact-result store, and hosted Git object/ref storage. Timers, counters, logs, and receipts remain evidence only.

## Integrity and sanitization

`promotion-receipt.json` carries the full source, review, inventory, verification, continuity, and provenance boundary. `sanitization-report.json` binds every ephemeral capture hash to its retained output. Raw captures are not retained in this bundle. Private project and Maven-repository roots were replaced, carriage-return progress was normalized, and no ANSI sequence, private path, credential assignment, JDBC URL, or private key remains.

`manifest.json` records SHA-256, exact bytes, and LF-line counts. `validate-manifest.py` checks the exact payload, external source pins, scoped extraction, gate-source shape, semantic run totals, historical validator receipts, production continuity, inventory output, downgrade rejection, review status, dataset boundary, and sensitive-content exclusions. It produced two byte-identical `PASS` receipts.

## Unchanged boundaries

This task changes only the two `REQ-REPO-011` acceptance Java files and this new report directory. It changes no production, Gherkin, feature index, project README, ARC42, C4, baseline, POM, historical manifest/status, frontend source, or dataset artifact.

Training is inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Bundle files

- `01-focused-req-repo-011.log`
- `02-combined-seven-runners.log`
- `03-reactor-test-compile.log`
- `04-official-inventory.json`
- `05-historical-technical-validation.json`
- `06-historical-coverage-validation.json`
- `07-downgrade-mutation-probe.json`
- `README.md`
- `promotion-receipt.json`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`
