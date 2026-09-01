# REQ-REPO-014 reservation-owner mismatch promotion evidence

This directory is the immutable, sanitized Story BDD evidence bundle for sealing the authorized `REQ-REPO-014` status promotion. Admission was clean commit `2af18125bbb3a9c78075ef199defa410f68fe645`, tree `c8242747d4bed1406a8a06c6f84fa68f10fd5b7b`.

The result is **promotion acceptance PASS** for an `ALREADY_IMPLEMENTED_VALIDATION_ONLY` behavior. It is not final requirements-quality approval, requirement completion, ADR-0017 completion, release approval, deployment evidence, or a new coverage claim.

## Authority and chronology

The immutable baseline is `BL-REPOSITORY-RECONCILIATION-RESERVATION-OWNER-MISMATCH-v1`, SHA-256 `4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2`.

The independent pre-promotion `PASS` supplied to this task is bound to reviewed commit `1aeb93d4db1e0e371a140d1e206c72f11231fdcf`, tree `c3386e836561b5d914939432b15a17a0a7a1a931`. No reviewer artifact was supplied to this agent, so this bundle neither reconstructs nor self-issues that verdict.

| Boundary | Commit | Tree | Scope |
|---|---|---|---|
| Pre-promotion review | `1aeb93d4db1e0e371a140d1e206c72f11231fdcf` | `c3386e836561b5d914939432b15a17a0a7a1a931` | Delegated independent `PASS`; promotion only |
| Closed transition gate | `a48b5c4d73296d23c1daf86685b415f3cd3773a5` | `ea1667d5b718447711a474cd0aec8b0a864e0be3` | Accepted either the historical or authorized promoted tag/hash pair, each with 64 source steps |
| Promotion | `2af18125bbb3a9c78075ef199defa410f68fe645` | `c8242747d4bed1406a8a06c6f84fa68f10fd5b7b` | Changed only the `REQ-REPO-014` status token |
| Sealed acceptance gate | `ee1250fec8e3055cf5393f6512a0c427a560304b` | `47bad6ddfecc3193af31e75141171045a51c62ea` | Removed historical tag/hash acceptance from the REQ-REPO-014 harness |

## Promoted source and sealed gate

- Feature SHA-256: `47e2028faf978038294bafd2b0e71e77a63f93826900f12fa6fde06c8ad4dea6`.
- Feature Git blob: `38dd9d316799f4c16a16715566eec6e0aa51c060`.
- Required tag: `@REQ-REPO-014 @functional-requirement @non-functional-requirement @implemented-and-validated`.
- Required scoped-block SHA-256: `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d`.
- Required source-step count: 64.
- Executed focused count including the Cucumber after hook: 65.
- Sealed harness SHA-256: `c8b9ce6f297319d36c8af4540576cf40dd44006d1452856e473c6a5b22fb06fc`.

Promotion commit `2af18125bbb3a9c78075ef199defa410f68fe645` has one changed path, one insertion, and one deletion. The only replacement is `@not-implemented` to `@implemented-and-validated`; every other feature character is retained. `07-one-token-promotion-diff.json` binds the before/after feature blobs, feature hashes, and scoped-block hashes.

The seal keeps the existing dynamic requirement-scoped extraction. The current exact promoted tag, scoped-block hash, and 64-step count pass. In-memory probes reject a byte-identical status downgrade, cross-matched and historical status/hash values, a partial status, duplicate target tags, malformed or absent later boundaries, and content inserted or changed inside the scoped block. Synthetic unrelated content after a valid later requirement boundary leaves the extracted REQ-REPO-014 bytes and hash unchanged.

## RED and direct downgrade proof

Before the seal edit, the compiled transition predicate accepted both current promoted bytes and an otherwise byte-identical `@not-implemented` downgrade. The promoted-only probe exited `1`, giving a meaningful acceptance-gate RED with raw-capture SHA-256 `d3751cd7d2d049b9be64ab53259625fa4d808ff74e476465652af058aa3e803c` and no tracked write.

After the seal, the bounded direct Java probe invoked the compiled package-visible `isPromotedScenarioBlock` predicate after using the harness's existing dynamic scoped extraction. The exact current block passed. An in-memory copy changing only the tag-line status token back to `@not-implemented` retained all scenario-content characters, produced historical block SHA-256 `4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb`, and was rejected.

## Fresh verification at the seal boundary

All retained promotion captures ran at clean seal commit `ee1250fec8e3055cf5393f6512a0c427a560304b`, tree `47bad6ddfecc3193af31e75141171045a51c62ea`, while this report directory was absent. No Maven `clean` goal was run.

| Verification | Result |
|---|---|
| Focused `ReqRepo014AcceptanceTest` | PASS — 1 scenario / 65 executed steps |
| Full reactor `test-compile` | PASS — 26 reactor projects |
| Official `io.cucumber:gherkin:36.1.0` inventory | PASS — zero parse errors and zero inventory violations |
| Direct in-memory status downgrade | PASS — current accepted, downgrade rejected |

The official inventory reports 21 features, 149 unique requirements, 2,059 source steps, 223 concrete cases, F136, and NF127. Effective statuses are 119 `implemented-and-validated`, 5 `implemented-not-e2e-validated`, 8 `partial`, 0 `config-only`, 1 `placeholder`, 0 `absent`, 16 `not-implemented`, and 0 `needs-review`.

The focused semantic run continues to delegate production Spring, file-backed SQLite current-state and WAL authorities, current authorization, and UUID-addressed real JGit. It passes one scenario with 64 source steps and 65 executions including the hook. This promotion task does not replace or widen the historical technical behavior evidence.

## Separately pinned historical evidence

The historical technical and coverage manifests intentionally retain their original `not-implemented` source declaration. They were not rewritten, their historical validators were not rerun against promoted source, and coverage was not rerun.

| Historical authority | SHA-256 | Promotion pin |
|---|---|---|
| `docs/reports/req-repo-014-reservation-owner-mismatch/manifest.json` | `97e1091b6b437aa3a8de0c99ce5c58e67eced131223bb0f68cbf6ed622493a36` | `05-historical-technical-manifest-pin.json` |
| `docs/reports/req-repo-014-reservation-owner-mismatch-coverage/manifest.json` | `01ccb5ce2bd89b51d0f019aaf25a2c27bcd50a45330623ab8727247821f46171` | `06-historical-coverage-manifest-pin.json` |

The historical technical bundle retained an initial existing REQ-REPO-013 baseline failure, then a focused diagnostic and two exact combined passes without a tracked change. Its full verification retained existing REQ-REPO-012/013 timed failures on attempt 1 and an existing REQ-REPO-010 timed failure on attempt 2 before the unchanged third attempt passed 177 scenarios and 2,490 executions.

The coverage authority remains `PASS_WITH_GAPS`. Its first clean attempt retained existing REQ-REPO-010 and REQ-REPO-012 timing failures while REQ-REPO-014 passed 1 scenario and 65 executions; the unchanged second clean command passed javaspec 169/169 and the selected Cucumber matrix 10/459 before producing the aggregate report. Across both historical bundles, causality is unknown. This promotion evidence makes no independence, twice-green reproducibility, unqualified repeatability, new coverage, or project-wide coverage claim.

## Pending documentation and final review

Feature source is normative and now reports the promoted 119/5/8/1/16 non-zero status totals. The unchanged feature index and ARC42 requirements documentation still record pre-promotion REQ-REPO-014 status and 118/5/8/1/17 non-zero totals. The current C4 workspace retains `ScheduledVanillaReconciliationReservationOwnerMismatch`; final ARC42/C4 reconciliation and review remain pending. `08-pending-documentation-boundary.json` pins this exact boundary.

The remaining mandatory gates are:

1. reconcile the feature index and Phase-2 LATE ARC42/C4 documentation with promoted source;
2. commit that final documentation boundary; and
3. obtain the final requirements-quality review through a fresh independent run on that exact final revision.

Completion, ADR-0017 completion, and release remain withheld.

## Integrity, sanitization, and scope

Raw captures are not retained. Private project and Maven-home roots were replaced, carriage-return progress was normalized, and no private path, credential assignment, authorization value, JDBC URL, private key, ANSI escape, carriage return, or NUL byte remains. `sanitization-report.json` binds raw capture hashes to retained outputs.

`manifest.json` records SHA-256, exact bytes, and LF-line counts. `validate-manifest.py` verifies payload integrity, baseline and historical pins, Git chronology, the one-token promotion diff, current source and harness sealing, focused execution totals, test compilation, official inventory, direct downgrade rejection, pending documentation status, dataset boundaries, and sensitive-content exclusions. Two successive validations must produce byte-identical `PASS` receipts.

The seal changes only the REQ-REPO-014 harness. This evidence task changes only this report directory. Neither task changes production, glue, Gherkin, the feature index, ARC42, C4, project README, POMs, the baseline, historical reports, or dataset artifacts. Training is inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Bundle files

- `01-focused-req-repo-014.log`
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
