# REQ-REPO-009 separate-JVM reconciliation evidence

This directory is a bounded, sanitized, hash-manifested evidence bundle for validation-only `REQ-REPO-009` at clean committed source `06685c42c83650ed8f960e62b72b21da88341086` and tree `162e65cafba2435d637a3ba295535960a2d6faf6`.

The canonical scenario remains source-declared `@implemented-not-e2e-validated`. This report records a passing acceptance-classpath validation run; it does not change or promote the Gherkin status.

## Authority boundary

- Approved intent, acceptance criteria, and exclusions remain authoritative in [`BL-REPOSITORY-SEPARATE-JVM-RECONCILIATION-v1`](../../baseline-repository-separate-jvm-reconciliation-receipt.md), SHA-256 `f5a7fc11de2169d0aee40e5243e20a4d798ab3bdddc192b7388d699da8028da4`.
- [`repository-creation-and-browsing.feature`](../../../src/test/resources/features/repository-creation-and-browsing.feature), SHA-256 `4e7a86b8347af454a22eb338ccb63d12615a508808cae47d84c957974ee74936`, remains authoritative for requirement wording, classification, and declared status.
- ARC42, C4, and ADR artifacts remain the integrated architecture and decision authorities. At this source revision, their REQ-REPO-009 narrative still records validation evidence as absent. This task expressly prohibited changing them, so that documentation is stale for the observed run and requires a separate owner-controlled LATE synchronization.
- This bundle is evidence authority only for the commands and derived receipts named here. It creates no product recovery authority, requirement, architecture decision, production behavior, deployment claim, release claim, or coverage threshold.
- Real file-backed SQLite and UUID-addressed JGit state are the only recovery authorities. Child receipts, process output, `process-receipt.json`, and this report are derived acceptance evidence only.

## Fresh pinned verification

All commands ran from the repository root at the source commit and tree above. No `clean` command was run. Every command exited `0`.

| Sequence | Evidence | Exact command | Cucumber scenarios | Cucumber steps | Maven tests / failures / errors / skipped |
|---:|---|---|---:|---:|---:|
| 1 | Focused REQ-REPO-009 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo009AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 1 passed | 40 passed | 135 / 0 / 0 / 134 |
| 2 | REQ-REPO-005/007/008/009 + REQ-SQLITE-011/012 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 6 passed | 168 passed | 810 / 0 / 0 / 804 |
| 3 | Reactor test compilation | `./mvnw test-compile -Dstyle.color=never` | 0 executed | 0 executed | 0 / 0 / 0 / 0 |
| 4 | Full unfiltered reactor verification | `./mvnw verify -Dstyle.color=never` | 171 passed | 2,158 passed | 15,169 / 0 / 0 / 14,819 |

The full run contains 111 Cucumber runner summaries. Its Maven total is the sum of seven module-level result summaries: 179 javaspec executions plus 14,990 acceptance-module entries. The 350 non-skipped executions are 179 javaspec examples and 171 Cucumber scenario executions. Focused and combined Maven totals include suite candidates skipped by tag selection; their Cucumber summaries identify the semantically executed scenarios and steps. `test-compile` executes no tests.

## Process receipt

[`process-receipt.json`](process-receipt.json) strictly parses the single focused `PROCESS_EVIDENCE` line. It records:

- child A PID `579983`, start instant `2026-08-29T19:55:42.910Z`;
- child B PID `580132`, later start instant `2026-08-29T19:55:48.340Z`;
- distinct child PIDs, strict sequence, A termination before parent lock acquisition, parent lock release before B, installation-lock transfer, zero descendants, and no forced termination;
- acceptance classpath SHA-256 `c2fa2bd9d012e1ad92bea20ee6edd32b0279ad11fcdff6b2ddbf37629a0304d1` over 164 entries, without retaining the raw classpath or child argument vector; and
- child runtime Java feature `25` while the project target release remains `21`.

The child runtime feature may exceed the target release because this validation uses the current Maven/JVM launcher. This does not alter the Java 21 compilation target or widen the claim to packaged or deployed runtime evidence.

## ALREADY_IMPLEMENTED trajectory

Production behavior and bytecode were unchanged. No production RED exists or is required for this `ALREADY_IMPLEMENTED` validation trajectory. Historical intermediate failures were binding, classpath-admission, or test-oracle failures; none established a production defect. [`harness-trajectory-summary.md`](harness-trajectory-summary.md) binds those observations to the pre-existing raw-log hashes without copying failure stack traces or sensitive raw captures into this bundle.

## Coverage assessment

No production Java source or Maven descriptor changed between the validated REQ-REPO-008 coverage production commit `dae061c2c85adb047db13c465d1973d9e08100cd` and this source commit. Therefore this bundle reuses the existing [`REQ-REPO-008 coverage summary`](../req-repo-008-startup-reconciliation/coverage-summary.md), SHA-256 `cb71d081e5f64df0fb8da1907b719362f6f11bcf8d8cce168c10728f34a7e07a`.

No clean coverage run was performed. The reuse establishes no new production coverage claim for REQ-REPO-009; it only records that the previously covered production bytecode inputs are unchanged. Process-orchestration acceptance code is not promoted into a production coverage claim.

## Sanitization and integrity

The four sanitized logs preserve all 6,708 causal LF lines in their original order. Sanitization removed four carriage returns and 689 trailing-whitespace characters, then replaced private project, private-home, and Maven locations, UUID-shaped identity literals, request fingerprints, and encoded hosted-directory identities with stable placeholders. No current raw command capture is included in the bundle.

[`sanitization-report.json`](sanitization-report.json) records input hashes, output hashes, byte and line counts, every replacement category, and a zero-finding post-sanitization log scan. The validator additionally scans every manifest payload and the manifest for private or temporary paths, raw capture directories, PHC/bearer/key material, UUID literals, JDBC/SQL details, raw child command/classpath values, environment dumps, stack frames, ANSI, carriage returns, and trailing whitespace.

[`manifest.json`](manifest.json) records SHA-256, exact bytes, and LF-line counts. [`validate-manifest.py`](validate-manifest.py) was run twice. [`manifest-validation-1.json`](manifest-validation-1.json) and [`manifest-validation-2.json`](manifest-validation-2.json) are PASS and byte-identical. Ignored log payloads are force-staged only for the final cached diff check and then unstaged. No commit is created.

## Explicit limits and gaps

This evidence proves only one graceful, sequential, non-overlapping pair of separate JVM processes running production application source on the Maven acceptance classpath. It does not prove abrupt crash or forced kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged application, container or orchestrator restart, supported deployment, live socket, public endpoint, scheduled or batched reconciliation, polling, multi-intent recovery, detailed negative matrices, security changes, legacy cutover, recovery SLOs, release behavior, or a new coverage result.

ARC42/C4 synchronization and the independent requirements-quality review remain separate planner-owned gates.

## Bundle files

- `README.md`
- `01-focused-req-repo-009.log`
- `02-combined-regression.log`
- `03-test-compile.log`
- `04-full-reactor-verify.log`
- `process-receipt.json`
- `acceptance-receipt.json`
- `harness-trajectory-summary.md`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`
