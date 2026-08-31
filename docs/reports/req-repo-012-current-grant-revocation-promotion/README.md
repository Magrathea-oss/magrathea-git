# REQ-REPO-012 current-grant recovery promotion evidence

This directory is the immutable, sanitized Story BDD evidence bundle for sealing the authorized `REQ-REPO-012` status promotion. Admission was clean commit `5ec2f0053d7fa7972da0d0e535a36b899a402cf1`, tree `2382b2879a883bb8a185d1823ee5f58a3b85bf6b`.

The result is **promotion acceptance PASS**. It is not final requirements-quality approval, requirement completion, release approval, deployment evidence, or a new coverage claim.

## Authority and chronology

The immutable baseline is `BL-REPOSITORY-RECONCILIATION-CURRENT-GRANT-REVOCATION-v1`, SHA-256 `89fa44b1cad86b4cbbb203d5d7c211804828a650e70df955f3b827f0a885f72a`.

The independent pre-promotion `PASS` supplied to this task is bound to reviewed commit `75776983db259e83a2896c1736280fc1f1aa9d1f`, tree `492143bcdeddd8bceebb1687361491c4259a55a4`. No reviewer artifact was supplied to this agent, so this bundle neither reconstructs nor self-issues that verdict.

| Boundary | Commit | Tree | Scope |
|---|---|---|---|
| Pre-promotion review | `75776983db259e83a2896c1736280fc1f1aa9d1f` | `492143bcdeddd8bceebb1687361491c4259a55a4` | Delegated independent `PASS`; promotion only |
| Closed transition gate | `9127ff4f93366dfa68b726b22d97758a8235b223` | `53876f33aeec6deeb763d56113344bcd6cc78462` | Accepted only the historical tag/hash pair or the authorized promoted tag/hash pair, each with 49 source steps |
| Promotion | `5ec2f0053d7fa7972da0d0e535a36b899a402cf1` | `2382b2879a883bb8a185d1823ee5f58a3b85bf6b` | Changed only the `REQ-REPO-012` status token |
| Sealed acceptance gate | `37110a44d2cff7b9a462f136ad5e39bd5b7cb6ed` | `e7dd2681ec2a05823afa1347fb2f842470cdadf0` | Removed historical tag/hash acceptance from the REQ-REPO-012 harness |

## Current source and sealed gate

- Feature SHA-256: `e9d50e3bff20435993229d1bd394effd5a2b6e26ac0bf6e1bd46661a60117886`.
- Feature Git blob: `08512162678a1f7cd69801f63638d05b35fd2a89`.
- Required tag: `@REQ-REPO-012 @functional-requirement @non-functional-requirement @implemented-and-validated`.
- Required scoped-block SHA-256: `b9149822cc3f613159ba348ad3d04807bcf25c432bd7d79b6194b286db5db96e`.
- Required source-step count: 49.
- Executed focused count including the Cucumber after hook: 50.
- Sealed harness SHA-256: `7de4e038366b7c3196a8a2236a8a145da47a58602619726708af421eeeb4f9f9`.

Promotion commit `5ec2f0053d7fa7972da0d0e535a36b899a402cf1` has one changed path, one insertion, and one deletion. The only replacement is `@not-implemented` to `@implemented-and-validated`; every other feature character is retained. `07-one-token-promotion-diff.json` binds the before/after feature blobs, feature hashes, and scoped-block hashes.

The bounded direct Java probe invoked the compiled package-visible promotion predicate without writing a tracked file. The exact current block passed. An in-memory copy changing only the tag-line status token back to `@not-implemented` produced historical block SHA-256 `eba90a2956a2a8dba6416f088392be946d1c0279e672cf57ffe1be08fccdb0d6` and was rejected.

## Fresh verification at the seal boundary

All commands ran without `clean` while the promotion-report target was absent.

| Verification | Result |
|---|---|
| Focused `ReqRepo012AcceptanceTest` | PASS — 1 scenario / 50 executed steps |
| Full reactor `test-compile` | PASS — 26 reactor projects |
| Official `io.cucumber:gherkin:36.1.0` inventory | PASS — zero parse errors and zero inventory violations |
| Direct in-memory status downgrade | PASS — current accepted, downgrade rejected |

The official inventory reports 21 features, 147 unique requirements, 1,936 source steps, 221 concrete cases, F134, and NF125. Effective statuses are 117 `implemented-and-validated`, 5 `implemented-not-e2e-validated`, 8 `partial`, 0 `config-only`, 1 `placeholder`, 0 `absent`, 16 `not-implemented`, and 0 `needs-review`.

## Separately pinned historical evidence

The historical technical and coverage manifests intentionally retain their original `not-implemented` source declaration. They were not rewritten and their historical validators were not rerun against promoted source.

| Historical authority | SHA-256 | Promotion pin |
|---|---|---|
| `docs/reports/req-repo-012-current-grant-revocation/manifest.json` | `9b051e9049e2e39e25d90508124d4ef846110d269698a7ac7a68e1eb17b6cc36` | `05-historical-technical-manifest-pin.json` |
| `docs/reports/req-repo-012-current-grant-revocation-coverage/manifest.json` | `25f9450da5f33e330dd4f8ce03083c81757764c963ed5b330e2369faf637fbcd` | `06-historical-coverage-manifest-pin.json` |

This bundle makes no new coverage claim.

## Pending documentation and final review

Feature source is normative and now reports the promoted 117/5/8/1/16 non-zero status totals. The unchanged feature index and ARC42 requirements appendix still record pre-promotion `REQ-REPO-012` status and 116/5/8/1/17 non-zero totals. The current C4 workspace retains the `ScheduledVanillaReconciliationCurrentGrantRevocation` view, but ARC42/C4 reconciliation remains pending. `08-pending-documentation-boundary.json` pins this exact mismatch.

The remaining mandatory gates are:

1. reconcile the feature index and ARC42/C4 documentation with the promoted source;
2. commit that final documentation boundary; and
3. obtain a fresh independent requirements-quality review on that exact final revision.

Completion and release remain withheld.

## Integrity, sanitization, and scope

Raw captures are not retained. Private project and Maven-home roots were replaced, carriage-return progress was normalized, and no private path, credential assignment, authorization value, JDBC URL, private key, ANSI escape, carriage return, or NUL byte remains. `sanitization-report.json` binds raw capture hashes to retained outputs.

`manifest.json` records SHA-256, exact bytes, and LF-line counts. `validate-manifest.py` verifies payload integrity, baseline and historical pins, Git chronology, the one-token promotion diff, current source and harness sealing, focused execution totals, test compilation, official inventory, direct downgrade rejection, pending documentation status, dataset boundaries, and sensitive-content exclusions. Two successive validations must produce byte-identical `PASS` receipts.

This task changes no production, glue, Gherkin, feature index, ARC42, C4, project README, POM, baseline, historical report, or dataset artifact. Training is inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Bundle files

- `01-focused-req-repo-012.log`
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
