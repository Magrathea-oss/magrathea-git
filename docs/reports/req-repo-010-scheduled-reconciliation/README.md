# REQ-REPO-010 scheduled reconciliation evidence

This directory is a bounded, sanitized, hash-manifested technical evidence bundle for `REQ-REPO-010` at clean committed source `34469f462026482d50455bc308692820f1154885` and tree `7439246336096c149a0398113cd873fdc7d1e181`.

The canonical scenario remains source-declared `@not-implemented`. This task changed no production, acceptance, Gherkin, status, POM, baseline, ARC42, C4, frontend, or dataset file and created no commit. Coverage has not yet been rerun and no coverage claim is made.

## Authority boundary

- Approved intent, acceptance criteria, quality constraints, and exclusions remain authoritative in [`BL-REPOSITORY-SCHEDULED-SINGLE-CANDIDATE-RECONCILIATION-v1`](../../baseline-repository-scheduled-single-candidate-reconciliation-receipt.md), SHA-256 `470edfb9525dac26b7e65d977bcb893a3c06d8ccf28adb5d900b37f09555da1d`.
- [`repository-creation-and-browsing.feature`](../../../src/test/resources/features/repository-creation-and-browsing.feature), SHA-256 `28639025bf5eef84899a52d69e8308496517d9a3deffae5b86772c715fc4a8ce`, remains authoritative for requirement wording, classification, exclusions, and declared status.
- ARC42 and Structurizr/C4 artifacts remain integrated architecture authorities. They were refined for deadline/draining semantics before production correction, but LATE implementation-evidence synchronization remains a separate owner-controlled task.
- This bundle is evidence authority only for the historical hashes, commands, sanitized logs, and derived receipts named here. It creates no product recovery authority, requirement, architecture decision, deployment claim, release claim, coverage claim, or status promotion.
- Real file-backed catalog state and UUID-addressed hosted Git objects and refs are the only recovery authorities. Timers, counters, logs, and receipts are derived operational evidence only.

## Meaningful RED histories

The two required fully bound production RED histories are preserved in causal order:

| Sequence | Production boundary | Cucumber result | Raw SHA-256 | Sanitized evidence |
|---:|---|---|---|---|
| 1 | One-shot production stopped after the controlled first cycle and never started delayed cycle 2. | 1 failed scenario; 38 reported steps: 18 passed, 19 skipped, 1 failed; zero undefined | `5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed` | [`01-scheduled-retry-red.log`](01-scheduled-retry-red.log), [`scheduled-retry-red-receipt.json`](scheduled-retry-red-receipt.json) |
| 2 | Cycles 1-3 retained GREEN; held real cycle 4 remained solely in flight beyond the maximum duration, but the scheduled production emitted no deadline outcome. | 1 failed scenario; 56 reported steps: 32 passed, 23 skipped, 1 failed; zero undefined | `6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c` | [`02-deadline-draining-red.log`](02-deadline-draining-red.log), [`deadline-draining-red-receipt.json`](deadline-draining-red-receipt.json) |

The deadline producer receipt is independently bound by SHA-256 `825e82a942315862e17ac19f4457d9adfb468acf3e5a3cbf3a8114971ad595db`.

[`chronology.md`](chronology.md) binds the complete order: first RED against one-shot production; controlled-error fixed-delay GREEN; baseline/domain review finding the missing cycle bound; Gherkin and ARC42/C4 refinement before deadline production correction; the second fully bound RED; and safe per-cycle cache/quiescence GREEN. Binding, latch, configuration, dry-run, and test-oracle failures are classified honestly and are never promoted to production RED.

## Fresh pinned verification

All commands ran from the repository root at the source commit and tree above. No `clean` command was run. No source changed between attempts.

| Sequence | Evidence | Exit | Cucumber scenarios | Cucumber steps | Maven tests / failures / errors / skipped |
|---:|---|---:|---:|---:|---:|
| 1 | Focused REQ-REPO-010 | 0 | 1 passed | 56 passed | 136 / 0 / 0 / 135 |
| 2 | REQ-REPO-005/007/008/009/010 + REQ-SQLITE-011/012 | 0 | 7 passed | 224 passed | 952 / 0 / 0 / 945 |
| 3 | Reactor `test-compile` | 0 | 0 executed | 0 executed | 0 / 0 / 0 / 0 |
| 4 | Affected `bootstrap-application` upstream reactor `verify` | 0 | 0 executed | 0 executed | 179 / 0 / 0 / 0 |
| 5 | Full unfiltered attempt 1 | 1 | 171 passed, 1 unrelated failed | 2,195 passed, 18 skipped, 1 failed | 15,416 / 0 / 1 / 15,065 |
| 6 | Full unfiltered attempt 2 | 1 | 171 passed, 1 unrelated failed | 2,204 passed, 9 skipped, 1 failed | 15,416 / 0 / 1 / 15,065 |
| 7 | Full unfiltered attempt 3 | 1 | 171 passed, 1 unrelated failed | 2,213 passed, 1 failed | 15,416 / 0 / 1 / 15,065 |
| 8 | Full unfiltered attempt 4 | 0 | 172 passed | 2,214 passed | 15,416 / 0 / 0 / 15,065 |

Exact commands:

1. `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo010AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never`
2. `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never`
3. `./mvnw test-compile -Dstyle.color=never`
4. `./mvnw -pl bootstrap-application -am verify -Dstyle.color=never`
5. `./mvnw verify -Dstyle.color=never` repeated without source edit or clean until the retained unrelated harness/environment failures were followed by a complete pass.

Every full attempt independently ran REQ-REPO-010 GREEN at 1 scenario / 56 steps. The retained unrelated failures were:

- attempt 1: REQ-SSH-SVC-006 listener setup encountered an address-in-use environment condition;
- attempt 2: REQ-WEB-020 browser protocol evaluation timed out; and
- attempt 3: REQ-WEB-003 browser cleanup observed a missing ephemeral cache entry.

They are not hidden and are not production RED. Complete sanitized logs precede the final passing log. The final full run contains 112 Cucumber runner summaries. Its 351 non-skipped Maven executions comprise 179 javaspec examples and 172 Cucumber scenario executions.

## Technical runtime receipt

[`technical-runtime-receipt.json`](technical-runtime-receipt.json) is machine-readable and binds the focused fresh run to committed source hashes. It records:

- exactly five serial cycles and one actual upstream cold-source subscription per cycle;
- maximum in-flight count 1 and zero overlap;
- monotonic lower-bound PASS for every three-second fixed delay, the one-second cycle deadline, and the full delay after actual cycle-4 source quiescence;
- timeout cancellation as an outcome-observer event, never source quiescence;
- no cycle 5 while cycle 4 remained held for longer than a complete delay;
- release, actual source quiescence, the complete ordinary delay, then empty cycle 5;
- cycles 1 and 2 each performing two current stable-parent authorizations and one real JGit verification, with exactly one committed READY result overall;
- exact final catalog and hosted-repository totals, including unchanged hosted refs, objects, and bytes;
- five bounded safe outcome logs, one deadline outcome, no attached throwable or private operational detail;
- all excluded allocation, write, provisioning, governance, legacy, event, outbox, queue, batch, and compensating effects at zero; and
- context close while waiting after cycle 5, disposal of the pending cycle 6 and timing resources, and no cycle 6 or resource leak.

The receipt also binds the source-level mechanism: every repeat enters a fresh `Mono.defer`, materializes and caches one terminal from one cold cycle, lets the deadline outcome and actual-quiescence concerns share that cache, fences both with `Mono.when`, and composes the ordinary delay only after the fence completes. It does not expose private identity values or raw runtime internals.

## RefactorKit limitation

The producer's RefactorKit diagnostic capture has SHA-256 `ab89adbc917d21b42d37b6e1c4367f9042fb81077ddd0a4abb3cd7be0a11694e`. The scan covered 1,093 Java files across 30 modules, but diagnostics exited 1 because of pre-existing JDT classpath and type-resolution failures in unrelated catalog and javaspec sources. No diagnostic line named a REQ-REPO-010 changed class. This limitation is recorded honestly; RefactorKit is not presented as a clean semantic gate. Maven test compilation and semantic verification remain authoritative.

## Source ancestry boundary

Commit `2da9a07a88a9766bb0b29fd8f26d7d49505f7c99` (`fix(template): replace gray-on-black dark chrome`) is unrelated frontend ancestry between baseline and REQ-REPO-010 architecture work. Its three frontend paths were not modified here and are not used as evidence.

## Sanitization and integrity

The ten sanitized logs preserve all 23,131 causal LF lines in original order. Sanitization used strict UTF-8, removed carriage returns and trailing horizontal whitespace, and replaced project, private-home, Maven, temporary, and generated-data locations; every UUID-shaped literal; credential/key/fingerprint and encoded hosted-identity material; persistence details; raw process internals; and stack details with deterministic placeholders. No raw current capture or private path remains in the bundle.

[`sanitization-report.json`](sanitization-report.json) records every input/output hash, exact byte and line count, transformation count, and the zero-finding post-sanitization scan. [`manifest.json`](manifest.json) records SHA-256, exact bytes, and LF-line counts for the bounded payload. [`validate-manifest.py`](validate-manifest.py) performs exact payload, source-boundary, semantic-receipt, whitespace, and sensitive-content checks. Its two final PASS receipts are byte-identical.

Ignored log payloads are force-staged only for `git diff --cached --check` and the bounded cached path check, then every bundle file is unstaged. No commit is created.

## Coverage and pending gates

No coverage command or clean command was run. No existing coverage result is reused or widened. Fresh aggregate coverage and impact interpretation remain `PENDING_JAVA_COVERAGE_TOOL`.

The scenario remains `@not-implemented` pending:

- fresh coverage evidence owned by `java-coverage-tool`;
- LATE ARC42/C4 implementation-evidence synchronization;
- an honest Gherkin status decision by the owning workflow agents; and
- independent pre-promotion and final same-revision requirements-quality review.

## Explicit limits

This bundle does not prove multiple candidates per cycle, batching, fairness, multi-instance ownership, abrupt crash, forced termination, power loss, corrupt shutdown, active-close termination of non-cooperative work, repeated deadlines, scheduler saturation, detailed timeout/backoff/dead-letter matrices, irreversible-commit race behavior, packaging, container or orchestrator operation, live socket or public endpoint behavior, browser behavior, deployment, release, recovery SLOs, new security semantics, legacy cutover, event sourcing, an outbox, a durable recovery queue, or a current coverage result.

## Bundle files

- `README.md`
- `01-scheduled-retry-red.log`
- `02-deadline-draining-red.log`
- `03-focused-req-repo-010.log`
- `04-combined-regression.log`
- `05-reactor-test-compile.log`
- `06-affected-reactor-verify.log`
- `07-full-unfiltered-verify-attempt-1.log`
- `08-full-unfiltered-verify-attempt-2.log`
- `09-full-unfiltered-verify-attempt-3.log`
- `10-full-unfiltered-verify-pass.log`
- `scheduled-retry-red-receipt.json`
- `deadline-draining-red-receipt.json`
- `technical-runtime-receipt.json`
- `acceptance-receipt.json`
- `chronology.md`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`

Training remains inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
