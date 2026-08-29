# REQ-REPO-009 correction trajectory and flake assessment

## Boundary

This is a compact acceptance-evidence trajectory, not a raw event stream, training trajectory, or production RED record. It binds correction and verification captures by hash without copying private paths, commands, classpaths, stack traces, environments, filesystem keys, or filesystem paths.

Story-driven provenance is intentionally unavailable for dataset capture:

- `captureMode`: `UNAVAILABLE`
- `implementationTraceId`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `rawEventStreamLocation`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `datasetRecordingRequested`: `false`
- `datasetWriterStatus`: `NOT_APPLICABLE_STORY_DRIVEN`

## RQR-REQ-REPO-009-FS-ID-001 correction

| Sequence | Evidence | SHA-256 | Classification |
|---:|---|---|---|
| 1 | Target oracle RED, 7 LF lines and 356 bytes | `49d5da2643167654acafededd5dd4ca02f69cca146f3d448a66249d7c6941c5d` | `TEST_ORACLE_COVERAGE_FAILURE_NOT_PRODUCTION_RED`: three captured accessors had no equality use. |
| 2 | Oracle GREEN, 5 LF lines and 327 bytes | `0e3ab6cb8939849e49ccc644d0a449b1c2f6ddee4d96da7c363797451e93b217` | `TEST_ORACLE_GREEN`: every previously omitted accessor appears on both sides of an explicit equality. |
| 3 | Focused current-commit scenario | raw `7c7a2a01435cb6bd0fbd5e6788e460627c25cdbbfad43e17967f077590cc4ebb`; sanitized `1a2d0d35173396be0ebec46759d479998f3a8cb0c8dc4200ceb248ee42abf81f` | Acceptance GREEN: 1 scenario and 40 steps passed. |

The RED is evidence-oracle coverage only. It did not execute or expose a failing production behavior and must not be represented as production RED.

## Historical full-run attempt retained

The first post-correction full verification was run before the two-file correction was committed. Its Git HEAD was `440b59ac547902495114cd410254c1ab92033e5d`; its virtual source tree was `a3004014298f88cd77aa66839f0232434aae34b2`, which later became commit `d2a944389e5690740afeb25b79234aceb753d16c` unchanged.

- Raw SHA-256: `ea5f3a7fada9fa03592a6caafb29ac8978f7a25e3ab87147609b3f54f4057f9a`
- Raw extent: 4,504 LF lines and 819,137 bytes
- Result: `BUILD FAILURE`
- REQ-REPO-009 before the failure: 1 scenario and 40 steps passed
- Sole full-run error: `REQ-WEB-020` CDP `Runtime.evaluate` timed out
- Full totals: 171 Cucumber scenarios, with 170 passed and 1 failed; 2,158 steps, with 2,139 passed, 18 skipped, and 1 failed; 15,169 Maven tests, with 0 failures, 1 error, and 14,819 skipped
- Source-GREEN status: **false**, because the full command failed

[`06-prior-full-attempt-bounded-failure.log`](06-prior-full-attempt-bounded-failure.log) preserves the causal ordering and relevant totals while replacing the stack trace and command. It does not conceal this failed attempt.

A same-command working-tree rerun then passed at raw SHA-256 `bc0a12e3858f2a1924325f7211d7b6b9cd0d64050f5ddb831c6fd60d188070b5` (4,436 LF lines, 811,857 bytes): 171 scenarios, 2,158 steps, and 15,169 Maven tests passed with zero failures or errors and 14,819 skipped. That historical rerun suggests intermittence but is not the current committed-source GREEN.

## Fresh exact committed-source rerun

At exact commit `d2a944389e5690740afeb25b79234aceb753d16c` and tree `a3004014298f88cd77aa66839f0232434aae34b2`, the fresh unfiltered full verification passed:

- raw SHA-256 `6a3b10e06bd1772bdb715b802791970feb301b57270aebd1c32de298bf88d390`;
- sanitized SHA-256 `05407be4d29327360c5c67f7ce3f5f9eff992345a96e40d29dbdfe7f0a842c6c`;
- 171 Cucumber scenarios and 2,158 steps passed;
- 15,169 Maven tests, zero failures, zero errors, and 14,819 skipped; and
- `REQ-WEB-020` passed 1 scenario and 27 steps in this exact run.

Only this fresh exact committed-source run is called the current source GREEN.

## Relationship assessment and retained risk

The correction commit changes only `SeparateJvmRepositoryRecoveryHarness.java` and `SeparateJvmRepositoryRecoverySteps.java` under REQ-REPO-009 acceptance glue. The first failed run had already passed REQ-REPO-009; its sole failure site and retained stack were in the separate REQ-WEB-020 CDP browser harness while waiting for `Runtime.evaluate`. There is no direct changed-file, call-stack, or scenario-failure evidence relating that timeout to the two-file filesystem-oracle correction.

That observation is not proof of causal independence. Full-reactor executions share machine scheduling and process resources, so an indirect timing relationship cannot be excluded from these captures. The unresolved risk remains: `INTERMITTENT_REQ_WEB_020_CDP_TIMEOUT`. Two subsequent passes do not erase the historical failure or establish a flake rate or root cause.

No clean command, coverage rerun, source edit, status change, commit, or dataset action occurred while creating V2 evidence.
