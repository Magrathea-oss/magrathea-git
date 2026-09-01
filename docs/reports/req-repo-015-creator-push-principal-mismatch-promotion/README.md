# REQ-REPO-015 promotion bundle

This report directory seals Story BDD promotion evidence for creator PUSH principal-mismatch reconciliation at clean source commit `b4d6470acd0c2db41765736892e7c9ac2f780882`, tree `e86098dc2baf0b353af1e9b71ec8bc8f7ac8d615`.

See [`evidence-summary.md`](evidence-summary.md) for the verdict, totals, chronology, promoted-only gate proof, historical evidence boundaries, sanitization, and exclusions.

## Files

- `00-execution-hashes.sanitized.log` — one-shot command, capture, dependency, and source hashes.
- `01-full-reactor.sanitized.log` — fresh `./mvnw -B -ntp test` PASS.
- `02-official-gherkin-inventory.json` — fresh official Gherkin 36.1 promoted-source inventory PASS.
- `03-req-repo-012-correction-validator.sanitized.log` — current correction validator continuation PASS.
- `04-canonical-nine-evidence-pin.json` — immutable corrected same-source 9/423 evidence; no rerun.
- `05-historical-evidence-pins.json` — V3, coverage, and marker manifests/receipts at pinned revisions.
- `06-promotion-seal-proof.json` — transition gate, one-token promotion, promoted-only seal, and downgrade rejection.
- `07-full-reactor-receipt.json` — fresh full-reactor totals and single-observation boundary.
- `08-inventory-provenance.json` — helper, dependency, class, source-set, and inventory provenance.
- `09-source-and-scope-proof.json` — architecture admission and bundle-only write scope.
- `PromotedOfficialInventory.java` — retained authoritative corrected inventory logic specialized to promoted source.
- `chronology.json` — ordered initial failure, correction, validator lineage, independent PASS, and fresh gates.
- `evidence-summary.md` — acceptance evidence summary.
- `promotion-receipt.json` — structured Story BDD handoff and verification receipt.
- `sanitization-report.json` — transformations, scan policy, and zero-finding result.
- `manifest.json` — closed payload hashes, sizes, and LF counts.
- `validate-manifest.py` — deterministic promotion validator.
- `manifest-validation.json` — one-shot self-validation receipt generated before commit.

No canonical-nine or coverage rerun was performed. Historical validators were not executed against later source. No flake-exclusion or causal-independence claim is made.

`datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
