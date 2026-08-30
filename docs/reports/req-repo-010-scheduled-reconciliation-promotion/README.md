# REQ-REPO-010 post-promotion verification

This directory is the immutable, sanitized technical verification bundle for `REQ-REPO-010` at clean committed source `ad859e07d971afaca83925cb3aacc2d4f2d56494` and tree `79370802e184648eff31abb468c3a6aeae093ae7`.

The current feature is source-declared `@implemented-and-validated`. This task changed no existing file, ran no `clean` goal, and created no commit. Its only report output is this directory.

## Authority boundary

- [`repository-creation-and-browsing.feature`](../../../src/test/resources/features/repository-creation-and-browsing.feature), SHA-256 `9f8dec2a1906695ebd8196e6b7198dde190f0be60f5e95b39ba0eecf2cde0b2a`, remains authoritative for the requirement wording, effective status, and exclusions.
- [`BL-REPOSITORY-SCHEDULED-SINGLE-CANDIDATE-RECONCILIATION-v1`](../../baseline-repository-scheduled-single-candidate-reconciliation-receipt.md), SHA-256 `470edfb9525dac26b7e65d977bcb893a3c06d8ccf28adb5d900b37f09555da1d`, remains the requirements baseline.
- The historical [technical evidence bundle](../req-repo-010-scheduled-reconciliation/README.md), manifest SHA-256 `54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae`, remains authority for the two meaningful RED histories and the production behavior at implementation commit `34469f462026482d50455bc308692820f1154885`.
- The historical technical manifest intentionally retains its pre-promotion `not-implemented` declaration. It was not rewritten as if the earlier evidence had been produced after promotion.
- The clean-reproducible [V2 coverage bundle](../req-repo-010-scheduled-reconciliation-coverage-v2/README.md), manifest SHA-256 `ac93b561c414774e8c5db1d896e331b718679946f73f4540936011e945b16ff7`, remains the separate current coverage authority. Coverage was not rerun here.
- This bundle is evidence authority only for the named source hashes, current status-gate binding, five fresh sanitized logs, derived totals, and integrity receipts. It does not issue a requirements-quality verdict, milestone decision, deployment claim, release approval, or new coverage claim.

## Review boundary

The independent pre-promotion `PASS` at commit `9b002a73d10b462aa9147f962209e61b09b28875` and tree `25653acb8ddfaa19a2c21dc7183fe3a7e5fc34b0` is recorded only as delegated input. No reviewer artifact was supplied to this agent, so this bundle does not reconstruct, reissue, or self-approve that verdict.

A fresh independent final review against the exact promoted commit and tree remains **pending**. This technical `PASS` is not that final approval.

## Current status and inventory

The promoted feature and synchronized feature index bind this exact delegated inventory:

- 21 features;
- 144 unique requirements;
- 218 concrete cases;
- 131 functional-tagged and 122 non-functional-tagged requirements; and
- statuses `114 / 5 / 8 / 1 / 16 / 0` for implemented-and-validated, implemented-not-e2e-validated, partial, placeholder, not-implemented, and needs-review respectively.

The delegated promotion input identifies `io.cucumber:gherkin:36.1.0` as the inventory parser. This bundle binds those totals to the current feature and index hashes; it does not present them as a newly self-issued parser verdict.

The scenario title, body, and tables are byte-identical before and after promotion: 16,158 bytes, 91 LF lines, SHA-256 `a6d232fcfe631856882616afa6db7e3f963639563f442bbc7bf0749beb5f8618`. Only its effective status line changed in the feature.

## Status-gate continuity

The fresh focused and full runs passed the current status-gate step. The bound acceptance harness checked all of the following together:

1. the current `@implemented-and-validated` tag and feature SHA-256;
2. the unchanged historical technical manifest SHA-256 and its intentional pre-promotion `not-implemented` value;
3. the scheduled-retry RED receipt SHA-256 `9287db9d9eade87ad60267894eacb3959f1ab9e0c39e7f113b01bf3b4fd26d17` and raw capture SHA-256 `5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed`; and
4. the deadline/draining RED receipt SHA-256 `516eba9021364f1d13e5f3174e630d1d91d74815477c87e0c4053e909ec49d6d` and raw capture SHA-256 `6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c`.

The new target directory was absent throughout all five verification captures, and no tracked source referenced it. It was created only after the runs completed, so the verification has no circular target-bundle precondition.

## Fresh verification

The five profiles ran sequentially without a source edit or clean operation.

| Sequence | Profile | Exit | Cucumber scenarios | Cucumber steps | Aggregated Maven tests / failures / errors / skipped |
|---:|---|---:|---:|---:|---:|
| 1 | Focused REQ-REPO-010 | 0 | 1 passed | 56 passed | 136 / 0 / 0 / 135 |
| 2 | REQ-REPO-005/007/008/009/010 plus REQ-SQLITE-011/012 | 0 | 7 passed | 224 passed | 952 / 0 / 0 / 945 |
| 3 | All-module reactor test compilation | 0 | 0 executed | 0 executed | 0 / 0 / 0 / 0 |
| 4 | `bootstrap-application` upstream reactor verification | 0 | 0 executed | 0 executed | 179 / 0 / 0 / 0 |
| 5 | Full unfiltered reactor verification, attempt 1 | 0 | 172 passed | 2,214 passed | 15,416 / 0 / 0 / 15,065 |

The full verification passed on the **first attempt**. No retry was performed. Its 112 Cucumber runner summaries include REQ-REPO-010 at 1 scenario and 56 steps, all passed. The 351 non-skipped Maven executions comprise 179 javaspec examples and 172 Cucumber scenario executions; the acceptance-module final is 15,237 total with 15,065 skipped.

The logs contain the complete 7,753 causal LF lines in original order. They do not contain executable invocations, private locations, UUID literals, credential or key values, persistence connection strings or statements, or stack details.

## Production hash continuity

No production path changed between the historical technical evidence and the promoted revision.

| Production path | SHA-256 |
|---|---|
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java` | `cc7fd7fc40991f862e85f3ada2325b1ee620f6e1dd7f9b9020b7042a5f7fb072` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java` | `e07907fe19a548d9ba6beeb0ad9386c02614b8d3aae5189c9645b96c04ca1488` |
| `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java` | `3cfb982b6646738bd646fd8b4a4adff05fc7dee0851fca99eb8f2116d95812c3` |
| `namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java` | `8a00c19ec015c3be7c5852034de9e647cd56d0b94fb4b4e9aea1681d05d8103c` |
| `namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.java` | `2f5baa1818bb43ba308ce1e5710bace8c8fbe196644ef0379f688ee6b26b6f36` |
| `namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/PendingOnlineVanillaRepositoryReconciliationPort.java` | `2a4417976167e315d6f65bee9bb6d0e2b009a67887b60202fccc3002ad134382` |

The durable mechanisms remain precisely classified as a current-state catalog repository, a WAL/idempotency/exact-result store, and hosted Git object/ref storage. Timers, counters, logs, and receipts remain evidence only and are not recovery authority. No persistence pattern was introduced.

## Sanitization and integrity

[`sanitization-report.json`](sanitization-report.json) binds every raw input hash to its sanitized output hash, exact bytes, LF-line count, and transformation counts. Raw captures are not retained in this bundle.

[`manifest.json`](manifest.json) records SHA-256, exact bytes, and LF-line counts for the bounded payload. [`validate-manifest.py`](validate-manifest.py) checks the exact payload, current and historical source bindings, semantic totals, source continuity, target-precondition boundary, and sensitive-content exclusions. The validator produced two byte-identical `PASS` receipts.

Ignored log payloads were force-staged only for the bounded cached whitespace and path checks. Every bundle file was then unstaged. No commit was created.

## Unchanged task boundaries

This task modified no source, Gherkin, status, baseline, historical technical evidence, coverage bundle, ARC42, C4, Maven POM, frontend, or dataset artifact. Generated build output is outside this immutable report payload and remains ignored.

## Exclusions

This evidence does not widen REQ-REPO-010 to cover:

- batching or multi-intent processing;
- physical termination of non-cooperative work;
- active-close races;
- detailed timeout, driver, scheduler-saturation, or repeated-timeout matrices;
- detailed authorization, mismatch, corruption, storage, or repeated-failure negative matrices;
- abrupt crash or forced kill, power loss, corrupt shutdown, host reboot, or filesystem failure;
- packaged application, container, orchestrator, supported deployment, or live public endpoint behavior;
- security changes or legacy cutover;
- retry, retry-backoff, or hard-termination semantics;
- recovery service-level objectives;
- release behavior; or
- project-wide coverage completion.

The retained V2 coverage authority still carries its own separate-JVM instrumentation and focused uncovered-branch limitations. This post-promotion verification neither removes nor broadens them.

## Bundle files

- `01-focused-req-repo-010.log`
- `02-combined-regression.log`
- `03-reactor-test-compile.log`
- `04-affected-reactor-verify.log`
- `05-full-unfiltered-verify-attempt-1.log`
- `README.md`
- `promotion-receipt.json`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`

Training remains inapplicable: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
