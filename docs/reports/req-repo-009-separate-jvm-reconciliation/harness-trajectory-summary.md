# REQ-REPO-009 validation harness trajectory summary

## Boundary

This is a compact, sanitized summary of validation-harness evolution. It is not a raw event stream, training trajectory, product log, or production RED record. No `clean` command was run during the current evidence task, and the pre-existing raw target-log bytes were hash-inventoried before any rerun.

Story-driven work has no persistent event-stream trajectory here:

- `captureMode`: `UNAVAILABLE`
- `implementationTraceId`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `rawEventStreamLocation`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `datasetRecordingRequested`: `false`
- `datasetWriterStatus`: `NOT_APPLICABLE_STORY_DRIVEN`

## Pre-existing raw-log hash inventory

These hashes bind the pre-existing ignored raw logs by stable basename. The raw bytes are not copied into this bundle.

| Sequence | Stable basename | SHA-256 |
|---:|---|---|
| 00 | `00-preedit-test-compile.log` | `26c4564106652791de473be2c5e6d426b85de72d283da323bf7fa475d001cba3` |
| 01 | `01-preedit-related-5-scenarios.log` | `3408fba41082ece9e97b3d0837ee05317d8c482e366161fb57003568b47f7391` |
| 02 | `02-initial-binding-test-compile.log` | `be9e6abe927baf2c671bff97873039a36eb2b59dcd746d4fbd0f5bdcc10c95dc` |
| 03 | `03-dry-run.log` | `e8928294bb0b8463cbb5ea91fcd32dc502816a85e62b210c4901259c5e432dae` |
| 04 | `04-dry-run-zero-undefined.log` | `e4b2557244fa9cca73539c0af8df8b2e63b2feb24a7f8a92a6a47cc01da16ff1` |
| 05 | `05-focused-first-process-run.log` | `8e165d3cf0178b3bd3a72524c26716edfda93a875caa523712ad1e27c3c20346` |
| 06 | `06-focused-process-run.log` | `df6862811809db5d3b19b066df2161c92c58bb17eb5a9bc46beac4619ed08a82` |
| 07 | `07-focused-process-run.log` | `5cf9512bb644e356c218ba35286984bd01d0bbc5ddc86ec455e459bf44a9d402` |
| 08 | `08-focused-final-process-run.log` | `ef3469c721c30bcff141ed2aaaacd46ec2a5fe0a165fcaa4c9a77c439cfad7cd` |
| 09 | `09-related-regression.log` | `e6d00304925754da46a60129c111373ae1ae1a5cea2297ebce54822576ee8aeb` |
| 10 | `10-final-test-compile.log` | `ac415d0d7f26d7fd551bbf4bb25b13906c1908cc3949afe598cd65f0a7d1f4a0` |
| 11 | `11-affected-reactor-verify.log` | `5e2c1a1e5fe34a400ccbdf757c90e5ae323f6feebd0841daa56f0ccd84e87817` |
| 12 | `12-focused-final.log` | `33a835ce06c5b872e8655bc7691c536809082e3f3841ab82f21c642c3e78dfa8` |

## Honest classification of historical checkpoints

| Sequence | Observation | Classification |
|---:|---|---|
| 00 | Reactor `test-compile` passed. | Baseline compile evidence. |
| 01 | Five related scenarios and 128 steps passed. | Baseline semantic evidence. |
| 02 | Initial binding `test-compile` passed. | Binding compilation evidence. |
| 03 | One scenario was undefined: 40 steps comprised 37 passed, two skipped, and one undefined. | `BINDING_FAILURE`; missing/incorrect glue binding, never production RED. |
| 04 | The bound scenario passed 1 scenario and 40 steps. | Binding GREEN checkpoint, not final process reconciliation evidence by itself. |
| 05 | Child A launch was rejected because the harness admitted an unavailable classpath entry: six steps passed, one failed, and 33 skipped. | `CLASSPATH_ADMISSION_FAILURE`; test infrastructure, never production RED. |
| 06 | The process-identity oracle rejected the B-later/non-overlap comparison after 21 passed steps; one step failed and 18 skipped. | `TEST_ORACLE_FAILURE`; evidence-comparison logic, never production RED. |
| 07 | Focused scenario passed 1/40. | Harness GREEN checkpoint. |
| 08 | Focused scenario passed 1/40 with expanded process output. | Evidence-format checkpoint; later oracle wording tightened. |
| 09 | Five related scenarios and 128 steps passed. | Related regression GREEN. |
| 10 | Reactor `test-compile` passed. | Final compile GREEN for the producer slice. |
| 11 | Six affected scenarios and 168 steps passed. | Affected verification GREEN. |
| 12 | Focused scenario passed 1/40 with the final producer process-evidence format. | Producer focused GREEN. |

No checkpoint established a production defect. The production capability was already implemented through REQ-REPO-008, so no synthetic or artificial production RED was required or created.

## Current clean-HEAD reconciliation rerun

| Sequence | Evidence | Raw SHA-256 | Sanitized SHA-256 | Cucumber scenarios / steps | Maven tests / failures / errors / skipped |
|---:|---|---|---|---:|---:|
| 1 | Focused REQ-REPO-009 | `bff6d0a6a4ee9af645e1843f736fce21d4635ea43bc4235329ad201e07c21294` | `5059dcc61b1c7a27ea3e57df2fef3ea1371057355c981776e7073d89870fd777` | 1 / 40 | 135 / 0 / 0 / 134 |
| 2 | Combined related regression | `f3ae4f2f48829548c0b7cceb51d1ef2201a22a2860cb005e38f26c93e0a27c9c` | `0301b0961261d2435ddc99cab0e83a6d22b98d72cef0ea6c2fa5ba48405ecd92` | 6 / 168 | 810 / 0 / 0 / 804 |
| 3 | Reactor `test-compile` | `e4951d9cfbfd04a90b0aa9831af13c65b8913f81f2e22e2f89e81a9d15a7a938` | `793fc3ab8401bbb45b9db84941c77688d97d9a29ff6623e87fcd496e9571b406` | 0 / 0 | 0 / 0 / 0 / 0 |
| 4 | Full unfiltered reactor `verify` | `70ab035f1523d7fd244a69ab2607f479e6721d0263aae69538a95966aaa06b79` | `0700b9c679eca674ea5fabc3d3513790f6d49447249f60d588b23bcaafea3679` | 171 / 2,158 | 15,169 / 0 / 0 / 14,819 |

The focused `PROCESS_EVIDENCE` line is parsed only into [`process-receipt.json`](process-receipt.json). That receipt is derived evidence and is explicitly not product recovery authority.
