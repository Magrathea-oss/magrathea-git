# REQ-REPO-009 separate-JVM reconciliation evidence V2

This directory is the corrected, immutable-intent V2 evidence bundle for `REQ-REPO-009` at clean committed source `d2a944389e5690740afeb25b79234aceb753d16c` and tree `a3004014298f88cd77aa66839f0232434aae34b2`. It binds the correction of reviewer blocker `RQR-REQ-REPO-009-FS-ID-001` and fresh committed-revision verification.

The canonical scenario remains source-declared `@implemented-not-e2e-validated`. This report records passing acceptance-classpath evidence; it does not change or promote that status.

## Authority boundary

- Approved intent, acceptance criteria, and exclusions remain authoritative in [`BL-REPOSITORY-SEPARATE-JVM-RECONCILIATION-v1`](../../baseline-repository-separate-jvm-reconciliation-receipt.md), SHA-256 `f5a7fc11de2169d0aee40e5243e20a4d798ab3bdddc192b7388d699da8028da4`.
- [`repository-creation-and-browsing.feature`](../../../src/test/resources/features/repository-creation-and-browsing.feature), SHA-256 `4e7a86b8347af454a22eb338ccb63d12615a508808cae47d84c957974ee74936`, remains authoritative for requirement wording, classification, and declared status.
- ARC42, C4, and ADR artifacts remain the integrated architecture and decision authorities. ARC42 still records REQ-REPO-009 validation as absent. Updating ARC42/C4/ADR/README outside V2 was prohibited and remains a separate owner-controlled LATE synchronization task.
- The V1 evidence bundle is unchanged. Its manifest remains SHA-256 `997df2ba148e73059a42e58dd90b110d7e82d6a587891b77badf7060fcb86af0`.
- This bundle is evidence authority only for the correction, commands, and derived receipts named here. It creates no product recovery authority, requirement, architecture decision, production behavior, deployment claim, release claim, or coverage threshold.
- Real file-backed SQLite and UUID-addressed JGit state are the only recovery authorities. Child receipts and report receipts are derived acceptance evidence only.

## Reviewer-blocker correction

[`correction-receipt.json`](correction-receipt.json) binds `RQR-REQ-REPO-009-FS-ID-001` to the two acceptance-only files committed by `d2a94438`.

- The preserved target-oracle RED is [`01-test-oracle-red.log`](01-test-oracle-red.log), SHA-256 `49d5da2643167654acafededd5dd4ca02f69cca146f3d448a66249d7c6941c5d`. It reports that `catalogDatabase`, `hostedRoot`, and `hostedRepository` had zero equality-oracle references. This is `TEST_ORACLE_COVERAGE_FAILURE_NOT_PRODUCTION_RED`.
- [`02-test-oracle-green.log`](02-test-oracle-green.log), SHA-256 `0e3ab6cb8939849e49ccc644d0a449b1c2f6ddee4d96da7c363797451e93b217`, is a byte-identical fresh rerun at the committed revision. Each formerly omitted accessor has both expected-side and actual-side comparator references.
- No production, Gherkin/status, POM, baseline, V1, ARC42, C4, ADR, or root README file changed while creating V2.

## Fresh exact committed-source verification

All commands ran from the repository root at the commit and tree above. No `clean` command was run. Every current command exited `0`.

| Actual sequence | Evidence | Exact command | Cucumber scenarios | Cucumber steps | Maven tests / failures / errors / skipped |
|---:|---|---|---:|---:|---:|
| 1 | Reactor test compilation | `./mvnw test-compile -Dstyle.color=never` | 0 executed | 0 executed | 0 / 0 / 0 / 0 |
| 2 | Focused REQ-REPO-009 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo009AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 1 passed | 40 passed | 135 / 0 / 0 / 134 |
| 3 | REQ-REPO-005/007/008/009 + REQ-SQLITE-011/012 | `./mvnw -pl acceptance-tests -am test -Dtest=ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never` | 6 passed | 168 passed | 810 / 0 / 0 / 804 |
| 4 | Full unfiltered reactor verification | `./mvnw verify -Dstyle.color=never` | 171 passed | 2,158 passed | 15,169 / 0 / 0 / 14,819 |

The full run contains 111 Cucumber runner summaries. Its Maven total is the sum of seven module-level result summaries: 179 javaspec executions plus 14,990 acceptance-module entries. The 350 non-skipped executions are 179 javaspec examples and 171 Cucumber scenario executions. `test-compile` passed all 26 reactor modules and executed no tests.

## Fresh process receipt

[`process-receipt.json`](process-receipt.json) strictly parses the focused run's single `PROCESS_EVIDENCE` line. It records:

- child A PID `971543`, start instant `2026-08-29T21:32:52.390Z`;
- child B PID `976645`, later start instant `2026-08-29T21:32:57.720Z`;
- distinct child PIDs, A distinct from the parent, strict sequence, A termination before parent lock acquisition, parent lock release before B, installation-lock transfer, zero descendants, and no forced termination;
- acceptance classpath SHA-256 `c2fa2bd9d012e1ad92bea20ee6edd32b0279ad11fcdff6b2ddbf37629a0304d1` over 164 entries, without retaining the raw classpath or child argument vector; and
- child runtime Java feature `25` while the project target release remains `21`.

The child runtime feature may exceed the target release because this validation uses the current Maven/JVM launcher. It does not alter the Java 21 compilation target or widen the claim to packaged or deployed runtime evidence.

## Five-field filesystem identity receipt

[`filesystem-identity-receipt.json`](filesystem-identity-receipt.json) binds the passing focused scenario to explicit equality evaluation for all five fields:

1. data directory;
2. installation lock;
3. main SQLite database;
4. hosted root; and
5. hosted repository.

All five operands passed for each required pair: post-A to post-B, post-A to final, and post-B to final. The receipt emits neither filesystem keys nor filesystem paths.

Hosted repository structure and content remain a separate oracle. The passing scenario independently records the post-A directory/refs/objects/content snapshot and verifies final equality of relative directory shape, refs, object-file count, regular-file sizes, and content SHA-256 values. It emits none of those path or content values and does not substitute that comparison for filesystem identity equality.

## Historical full-run failure and current source GREEN

The earlier working-tree full-run attempt is retained, not hidden:

- raw SHA-256 `ea5f3a7fada9fa03592a6caafb29ac8978f7a25e3ab87147609b3f54f4057f9a`;
- REQ-REPO-009 passed 1 scenario and 40 steps before the failure;
- the sole failure was a REQ-WEB-020 CDP `Runtime.evaluate` timeout;
- full result: 170 of 171 scenarios passed, with 1 error among 15,169 Maven tests; and
- that failed command is not source GREEN.

[`06-prior-full-attempt-bounded-failure.log`](06-prior-full-attempt-bounded-failure.log) preserves a safe causal excerpt. A historical same-command working-tree rerun passed, and the fresh exact committed-source full rerun in [`07-full-unfiltered-verify.log`](07-full-unfiltered-verify.log) also passed all totals, including REQ-WEB-020 at 1 scenario and 27 steps. Only the fresh exact run is current source GREEN.

The failure site and retained stack are outside the two corrected REQ-REPO-009 files, and REQ-REPO-009 had already passed. No direct source or stack relationship is observed. That does not prove causal independence under shared machine scheduling and process resources; `INTERMITTENT_REQ_WEB_020_CDP_TIMEOUT` remains an unresolved risk. See [`trajectory-and-flake-report.md`](trajectory-and-flake-report.md).

## Coverage boundary

No production Java source or Maven descriptor changed between the validated REQ-REPO-008 coverage production commit `dae061c2c85adb047db13c465d1973d9e08100cd` and this source commit. V2 therefore references the existing [`REQ-REPO-008 coverage summary`](../req-repo-008-startup-reconciliation/coverage-summary.md), SHA-256 `cb71d081e5f64df0fb8da1907b719362f6f11bcf8d8cce168c10728f34a7e07a`, only as unchanged-bytecode production coverage.

No clean coverage run was performed. This creates no new or widened production coverage claim for REQ-REPO-009, and acceptance process-orchestration code is not promoted into one.

## Sanitization and integrity

The four fresh sanitized command logs preserve all 6,708 causal LF lines in original order. Deterministic sanitization uses strict UTF-8 and LF, removes ANSI/carriage returns/trailing horizontal whitespace, and replaces private/project/Maven/temporary/data/receipt locations, UUID-shaped identities, PHC/credential values, identity fingerprints, encoded identities, raw child commands/classpaths, stack traces, and environment values with stable placeholders when present.

The historical failure artifact is intentionally bounded rather than represented as a full sanitized capture. It preserves relevant lines in original causal order, replaces the stack trace and command, and binds the complete raw capture by SHA-256, bytes, and line count.

[`sanitization-report.json`](sanitization-report.json) records per-log input/output hashes, bytes, lines, transformations, and the final zero-finding scan. [`manifest.json`](manifest.json) records SHA-256, exact bytes, and LF-line counts. [`validate-manifest.py`](validate-manifest.py) validates exact payload membership, receipts, committed-source bindings, comparison fields/pairs, log semantics, whitespace, and sensitive content. Its two validation receipts are PASS and byte-identical.

Ignored log payloads were force-staged only for the final cached-diff check and then unstaged. No commit was created.

## Explicit limits and gaps

This evidence proves only one graceful, sequential, non-overlapping pair of separate JVM processes running production application source on the Maven acceptance classpath. It does not prove abrupt crash or forced kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged application, container or orchestrator restart, supported deployment, live socket, public endpoint, scheduled or batched reconciliation, polling, multi-intent recovery, detailed negative matrices, security changes, legacy cutover, recovery SLOs, release behavior, or a new coverage result.

ARC42/C4 synchronization, the unresolved REQ-WEB-020 intermittent-timeout investigation, and a fresh independent requirements-quality review remain separate planner-owned gates.

Dataset fields are fixed for Story BDD: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.

## Bundle files

- `01-test-oracle-red.log`
- `02-test-oracle-green.log`
- `03-focused-req-repo-009.log`
- `04-combined-regression.log`
- `05-reactor-test-compile.log`
- `06-prior-full-attempt-bounded-failure.log`
- `07-full-unfiltered-verify.log`
- `README.md`
- `acceptance-receipt.json`
- `correction-receipt.json`
- `filesystem-identity-receipt.json`
- `process-receipt.json`
- `trajectory-and-flake-report.md`
- `sanitization-report.json`
- `manifest.json`
- `validate-manifest.py`
- `manifest-validation-1.json`
- `manifest-validation-2.json`
