# REQ-REPO-015 creator PUSH principal-mismatch promotion evidence

## Verdict

**PROMOTION EVIDENCE PASS at clean source `b4d6470acd0c2db41765736892e7c9ac2f780882` / tree `e86098dc2baf0b353af1e9b71ec8bc8f7ac8d615`.**

This Story BDD bundle seals the current promoted declaration and closed acceptance gate. It adds reports only. It does not change production, test or glue source, Gherkin, POMs, schemas, configuration, baselines, historical evidence, or dataset artifacts.

The bundle is acceptance evidence, not a self-issued final requirements-quality verdict. The independent PASS supplied for the intervening REQ-REPO-012 observer correction is preserved at the reviewed `b4d6470` boundary. A final independent review of this newly committed promotion bundle remains a planner gate.

## Fresh verification

| Verification | Result | Exact totals |
|---|---|---|
| `./mvnw -B -ntp test` | PASS; one invocation; zero retries | 26/26 reactor projects; javaspec 179/179; Cucumber 178/178 scenarios and 2,555/2,555 executions; acceptance Surefire 16,761 tests, 0 failures, 0 errors, 16,583 skipped; REQ-REPO-015 1 scenario and 65/65 executions |
| Official Gherkin 36.1 inventory | PASS; one invocation; zero retries | 21 features; 150 unique IDs; 2,123 source steps; 224 cases; F137; NF128; 0 parse errors; 0 violations |
| Current REQ-REPO-012 correction validator | PASS in a disposable shared clone; one invocation; zero retries | 11 payload entries; 0 findings; regenerated receipt byte-equal to the committed receipt |
| Promotion bundle self-validator | Must PASS once before commit | Closed payload inventory, source pins, chronology, gate proof, totals, sanitization, and write scope |

These are single observations. They are not a stress run, repeatability campaign, flake-exclusion result, or causal-independence proof.

## Corrected same-source canonical evidence

The canonical nine was **not rerun**. This bundle binds the immutable corrected same-source evidence at:

- log: `docs/reports/req-repo-012-candidate-observer-publication-order-correction/02-canonical-nine.sanitized.log`;
- log SHA-256: `c0a3ba1b8131af33f975dcaf37d1daf6114dd5b104d40d9192715e3273835fda`;
- correction manifest SHA-256: `dcfa40886b825965024d40252a781300590a53301f39965b3eef6ceee3263e5a`;
- corrected validation receipt SHA-256: `b3f94da6769333f3fc9d17856e764fb87927dfc1921e054a08e66a73c6fc1101`.

It passed 9/9 scenarios and 423/423 executions, including REQ-REPO-015 at 65/65. `04-canonical-nine-evidence-pin.json` records the nine runner totals and proves the feature plus corrected REQ-REPO-012 and sealed REQ-REPO-015 harness hashes match the reviewed source.

## Preserved failure and correction chronology

The initial promotion Gate 1 ran at clean `ff1183e77f15e43fc20cdc8f316b190df1edc63c`. REQ-REPO-015 passed 65/65 while REQ-REPO-012 failed its observer assertion. The unavailable source bytes are not reconstructed; only supplied hash references are preserved:

- raw: `13114c4953396b0c84e76f3d5e187ae1c0e42ab5f5a64d2665d96467d334c3d4`;
- sanitized: `5b8ca86f8089560a46cc5ccc6151b6a30cc8fe5c6ad2fe65db57292c1cb5cc9c`;
- child failure manifest: `2564bbe74bebbf54c8b7012ee928b6695ce8f77bf0fcf021c02628207c4e5597`.

The correction publishes the candidate thread, key, pending cycle, and `CANDIDATE_EMITTED` observation before the AtomicInteger readiness increment. Its first manifest validator then reported one validator-self-scan false positive (`validate-manifest.py contains JDBC URL`), retained as failed receipt SHA-256 `332152b41043a6f5951931f0636976886e0439aa29400637bad7145f0b925cc4`. The corrected manifest and validator subsequently passed, and the independent correction-only review supplied to this task passed at `b4d6470`.

No event in that chronology is rewritten as flake exclusion or causal independence.

## Promoted-only closed gate

The immutable baseline SHA-256 is `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.

The transition chain is:

1. pre-promotion PASS boundary `5f122c89742dbb0a381bb9d50091ced668ec57c3`;
2. closed two-pair transition gate `edc7b6d204c20b90adc673fe9622ca1abe1339ad`;
3. one-token status promotion `012fba8c18f3b71518c886e4019346dc611777a5`;
4. promoted-only seal `ff1183e77f15e43fc20cdc8f316b190df1edc63c`;
5. observer correction and reviewed source `b4d6470acd0c2db41765736892e7c9ac2f780882`.

The current promoted pair is:

- feature SHA-256 `caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76`;
- exact status `@implemented-and-validated`;
- scoped block SHA-256 `598b448f344e621a6af7f01ce60b264c19a1fffbb8e3f76005687775370648ad`;
- 64 source definitions and 65 executed steps including the Cucumber `After` hook.

The sealed harness retains only promoted positive constants. Its status-gate step accepts the current whole-feature/tag/block/64-step tuple and constructs a byte-identical-content historical downgrade. That historical tuple (`a7d197...`, `@not-implemented`, `98e502...`) and all cross-pairs are required to fail. The fresh full-reactor run executed this status-gate step and passed REQ-REPO-015 65/65. `06-promotion-seal-proof.json` binds the complete hashes and predicates.

REQ-REPO-014 remains independently pinned at block SHA-256 `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d` with 64 source steps.

## Official promoted-source inventory

The effective status vector in required order is:

```text
implemented-and-validated:         120
implemented-not-e2e-validated:       5
partial:                              8
config-only:                          0
placeholder:                          1
absent:                               0
not-implemented:                     16
needs-review:                          0
```

REQ-REPO-015 occurs once, has one case, is dual-classified, contains 64 source steps, and is declared `implemented-and-validated`. The helper retains the authoritative corrected dotted-ID grammar and official Gherkin AST logic. It pins Gherkin `36.1.0` and Messages `30.1.0` binary hashes.

## Historical evidence boundary

Historical V3, coverage, and authoring-marker validators were intentionally **not** run against the later promoted source. Their manifests and receipts are bound at their pinned revisions in `05-historical-evidence-pins.json`:

- technical V3 manifest `a44fec539b58fbf6dcc38d0befb1d232cef4013c9c674e952430578625e20c93`;
- coverage manifest `59c48050d6e892b7a4eb76d381cb8efe4ba289567ce845dfcec0147a0bbf6a70` (`PASS_WITH_GAPS` at its historical boundary);
- marker manifest `d5035aca5b234465816fe0199641d7d0a086397ae60867a5864876e4dbf44396`.

Coverage was reused, not rerun. No new coverage percentage or broader coverage claim is made.

## Scope and provenance

Only `docs/reports/req-repo-015-creator-push-principal-mismatch-promotion/` is added. Raw captures are not committed. The full-reactor log replaces private roots, normalizes the single carriage return and trailing whitespace, and is scanned with every other retained payload. No private path, JDBC URL, password hash, authorization value, credential assignment, private key, ANSI escape, carriage return, NUL, tab, invalid UTF-8, or trailing whitespace remains.

Story work is not a training target: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
