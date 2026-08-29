# REQ-REPO-008 startup-reconciliation acceptance evidence

This directory is a bounded, hash-manifested evidence bundle for the source-declared `@implemented-and-validated` REQ-REPO-008 scenario at clean promoted commit `e3336f08d71036b6bf03eab3101b234fd6d2469f` and tree `f345685541e374aec035803ab14262843f65e225`.

The canonical feature is [`repository-creation-and-browsing.feature`](../../../src/test/resources/features/repository-creation-and-browsing.feature), SHA-256 `c74be19636e8301eec7649365d7be007b7f660b9c8351012f92512e9ff0026a5`.

## Authority boundary

- Approved intent, scope, criteria, and exclusions remain authoritative in [`BL-REPOSITORY-STARTUP-RECONCILIATION-v1`](../../baseline-repository-startup-reconciliation-receipt.md), SHA-256 `c636d7dbce7f6827437c580e08e342f6ba8b8aa5014f00a4ffb054bb269909f8`.
- The canonical feature is authoritative for current requirement wording, classification, and declared status.
- The central integrated architecture narrative remains the [ARC42 index](../../arc42/index.adoc), [requirements appendix](../../arc42/appendix-requirements.adoc), and [quality requirements](../../arc42/10-quality-requirements.adoc). At this evidence revision, their REQ-REPO-008 text is stale and still describes the earlier planned or not-implemented state. This task was expressly prohibited from changing ARC42. This bundle records observed verification only; it neither overrides ARC42 nor substitutes for the required LATE synchronization and independent requirements-quality review.
- The bundle creates no requirement, architecture decision, production behavior, Gherkin/status change, release claim, or coverage threshold.

## Current verification

All commands ran from the repository root at the source commit and tree above. Every command exited `0`.

| Evidence | Exact command | Cucumber scenarios | Cucumber steps | Maven tests / failures / errors / skipped |
|---|---|---:|---:|---:|
| Focused REQ-REPO-008 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo008AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 1 passed | 37 passed | 134 / 0 / 0 / 133 |
| Combined REQ-REPO-005/007/008 and REQ-SQLITE-011/012 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 5 passed | 128 passed | 670 / 0 / 0 / 665 |
| Reactor test compilation | `./mvnw test-compile -Dstyle.color=never` | 0 executed | 0 executed | 0 / 0 / 0 / 0 |
| Full unfiltered reactor verification | `./mvnw verify -Dstyle.color=never` | 170 passed | 2,118 passed | 14,924 / 0 / 0 / 14,575 |

The focused and combined Maven counts include JUnit Platform suite candidates skipped by tag selection; the Cucumber summaries show the semantically executed scenarios and steps. The full Maven total is the sum of seven module-level Surefire `Results` summaries: 179 javaspec tests plus 14,745 acceptance-module test entries. Its 349 non-skipped executions are 179 javaspec examples and 170 Cucumber scenario executions. `test-compile` intentionally executes no tests.

## Meaningful RED provenance

The meaningful RED was producer-observed at base commit `1ec9a6d67a320b8476c1d5d7c3e2a8d21f601b8b`. Fully bound runtime execution reached the fresh application context and failed because the exact revision-1 `INTENT` remained retained when automatic reconciliation was absent: 37 steps including the inherited Background, with 16 passed, 1 failed, and 20 skipped. The producer-recorded raw-log SHA-256 is `c9e72b2bc4fd641b03c27e8338a4ef8828562b37800147d4213e32a8cc716964`.

The raw RED bytes were later removed by the intentional clean coverage run. They are not present and were not reconstructed. This bundle preserves only the producer receipt and hash. Earlier undefined dry-runs establish missing glue only and are not meaningful RED provenance.

## Coverage and deferred gaps

[`coverage-summary.md`](coverage-summary.md) derives the compact counters from the validated aggregate JaCoCo run at production commit `dae061c2c85adb047db13c465d1973d9e08100cd`. The production bytecode inputs did not change through this bundle's source revision. The summary identifies the deferred branch and scenario matrices and does not claim a fresh coverage run.

## Sanitization and integrity

The four logs are complete command outputs: no causal line was filtered or truncated. Sanitization decoded UTF-8, normalized line endings to LF, removed ANSI control sequences, removed trailing horizontal whitespace, replaced repository-root and private dependency/home locations with stable placeholders, and redacted recognized credential values. The 6,572 normalized input lines remain 6,572 output lines. Exact transformation and replacement counts are in [`sanitization-report.json`](sanitization-report.json).

[`manifest.json`](manifest.json) records SHA-256, byte count, and LF line count for every payload file. [`validate-manifest.py`](validate-manifest.py) was run twice; [`manifest-validation-1.json`](manifest-validation-1.json) and [`manifest-validation-2.json`](manifest-validation-2.json) are required to be byte-identical. The manifest excludes itself and those two derived validation receipts to avoid self-reference; each receipt binds the manifest digest.

Current command output captures used only to derive the sanitized logs are not retained in this bundle. No story-driven event stream or training dataset was requested or produced.

## Bundle files

- `01-focused-req-repo-008.log`
- `02-combined-regression.log`
- `03-test-compile.log`
- `04-full-reactor-verify.log`
- `coverage-summary.md`
- `sanitization-report.json`
- `acceptance-receipt.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`
