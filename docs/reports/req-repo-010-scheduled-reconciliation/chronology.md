# REQ-REPO-010 RED-to-GREEN and committed-source chronology

This chronology binds the two meaningful production RED histories, the intervening requirement clarification, the final source design, and the fresh committed-source validation. It is not a raw event stream, a training trajectory, or recovery authority.

## Source and requirement chronology

| Sequence | Boundary | Commit / tree | Evidence classification |
|---:|---|---|---|
| 1 | Approved bounded baseline | `56c30c12494213c7280243bb57f05bcffd507851` / `a937b46841148754e1777b1c351460d4f2fc43d7` | The baseline selected one serial single-candidate schedule and already required bounded cycle duration, bounded timing resources, and bounded acceptance waits. |
| 2 | Unrelated frontend ancestry | `2da9a07a88a9766bb0b29fd8f26d7d49505f7c99` / `3ad4715764d4045b2065f3947243d1ee0570b9f1` | Concurrent dark-chrome frontend work. It is ancestry only, out of REQ-REPO-010 scope, and not evidence for this requirement. |
| 3 | Initial architecture framing | `1aa461b8a7c582f6496d2b81f764d693332eb29c` / `04a07347840bf2f9e4c3195259e234f846b92aa9` | EARLY architecture context. |
| 4 | Initial scheduled-retry Gherkin | `66d933e1d2a821b57d832dd04637fd25fabe2a10` / `5be290530c6a5be5b8a4283cd70a218b3af28f2c` | One source-declared `@not-implemented` scenario. |
| 5 | Initial ARC42 synchronization | `d8d4be4bd90f66613293f872d071d0b1df697b92` / `8f71724f8bb3d3f88f69c16cde016845c1c99eda` | Requirement architecture indexed before production work. |
| 6 | First fully bound production RED | HEAD remained `d8d4be4...` / `8f71724...` | Thirty-seven expressions bound with zero undefined. Against unchanged one-shot production, the real controlled first cycle completed safely but delayed cycle 2 never started. Raw SHA-256 `5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed`; sanitized log [`01-scheduled-retry-red.log`](01-scheduled-retry-red.log); receipt [`scheduled-retry-red-receipt.json`](scheduled-retry-red-receipt.json). |
| 7 | Controlled-error scheduled GREEN | uncommitted over `d8d4be4...` | Serial fixed-delay cycles proved controlled failure, delayed success, and later empty completion. Producer focused raw SHA-256 `459206c592b8005804b3111d2bcc7db256f3ea422ebeb5177f726d609cd319bd`; producer acceptance receipt SHA-256 `117724717c248f9dd176afa0c953ba5f3073e8d5e3508f183f112bbfedd58ca3`. This GREEN did not yet prove a cycle deadline. |
| 8 | Baseline/domain review | HEAD remained `d8d4be4...` | Review found that the baseline's bounded-cycle requirement was not implemented. A plain timeout would cancel an observer but would not prove that blocking source work had quiesced; starting another cycle could overlap residual work. This was a promotion blocker, not permission to weaken the baseline. |
| 9 | Deadline/draining Gherkin refinement | `3571ed51a21657e6f2697225f604e1032a62c54d` / `eb9166cb87087136fc1d04f6ef608ca20ac0a14c` | The same canonical scenario was refined first to require a positive finite maximum duration, a held real cycle-4 source, one timed-out-draining outcome, cancellation-versus-quiescence separation, and recurrence only after actual quiescence plus the full ordinary delay. |
| 10 | Deadline/draining ARC42/C4 refinement | `e5412563f4959aeac60cc37ef968c52f736b87ea` / `26a24791cd13db4ee1a0888f7113c7f969d80c19` | Architecture was synchronized before deadline production correction. |
| 11 | Second fully bound production RED | HEAD remained `e5412563...` / `26a2479...` | Fifty-five expressions bound with zero undefined. Cycles 1-3 remained GREEN; held cycle 4 had one real source subscription and stayed solely in flight beyond the maximum, but production emitted no deadline outcome. Raw SHA-256 `6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c`; producer receipt SHA-256 `825e82a942315862e17ac19f4457d9adfb468acf3e5a3cbf3a8114971ad595db`; sanitized log [`02-deadline-draining-red.log`](02-deadline-draining-red.log); receipt [`deadline-draining-red-receipt.json`](deadline-draining-red-receipt.json). |
| 12 | Safe cache/quiescence GREEN | uncommitted over `e5412563...` | A fresh per-repeat `Mono.defer` constructs one materialized `Mono.cache` terminal. The timeout outcome subscriber and actual-source-quiescence subscriber share it; timeout detaches only the outcome observer; `Mono.when` keeps the recurrence fence closed until actual terminal; only then is the ordinary fixed delay composed. Producer focused raw SHA-256 `9ad8376f33fa2860ef399f357f634e6513052044c1ccaa0b8b418fea73011db3`; producer acceptance receipt SHA-256 `e1aae440c350acdd3ba4814d6495c06acaddab3a9219948ca63b535591a75b28`. |
| 13 | Final production and acceptance source | `34469f462026482d50455bc308692820f1154885` / `7439246336096c149a0398113cd873fdc7d1e181` | The bounded serial schedule, deadline/draining fence, production configuration, glue, and acceptance harness were committed together. |

The requirement remained source-declared `@not-implemented`. Coverage, LATE documentation synchronization, independent reviews, and any status decision were intentionally not folded into the implementation commit or this evidence task.

## Intermediate checkpoints that are not production RED

Only sequence 6 and sequence 11 above are admitted as meaningful production RED. Earlier or later failures do not gain that classification merely because Maven or Cucumber was red.

| Stable producer capture | SHA-256 | Honest classification |
|---|---|---|
| `red-attempt-1.raw.log` | `2ea66f178a767be1af4be808c05831c1e893cb5ce07cc8d37b126d75a3ebff51` | Acceptance fact/oracle mismatch before the meaningful boundary; not production RED. |
| `red-attempt-2.raw.log` | `ee7dbab132a198f05a4839a0a09d4c004bc83b915f561916761358139cfe7ac5` | Acceptance fact/oracle mismatch; not production RED. |
| `red-attempt-3.raw.log` | `50d6a83721ca19c44464fa53487c7f694a90e57b42db82eb8ac71f1e2f950e75` | Acceptance latch/observation failure; not production RED. |
| `green-focused-attempt-1.raw.log` | `aecf8637a9823680505e55f8cbec3981380be6397c05db19e1c98c34810e6c22` | Pre-ready acceptance latch failure; not production RED. |
| `green-focused-attempt-2.raw.log` | `27320ea1934ee30889c365c649019fe9b940714d76284abe78f1bfa2ac661fc4` | Acceptance context-configuration failure; not production RED. |
| `green-focused-attempt-3.raw.log` | `b159496c5176b504f193ba9c17773d855a97efadde9d8c073e5967d0cb4bd063` | Shutdown observation/oracle failure; not production RED. |
| Any undefined-step or dry-run checkpoint | bound by producer history, not promoted here | Binding evidence or missing glue is never production RED. |
| `deadline-green-focused-attempt-1.raw.log` | `7c3d1f885fc5e799913baf528e391cd62ed5651c6d7b69a6836a748b4ca51cc6` | Post-RED GREEN implementation checkpoint: the cache was initially outside the repeated defer and replayed cycle 1. It drove the smallest production correction but is not the required pre-correction deadline RED. |
| `deadline-green-focused-attempt-2.raw.log` | `dad92819eb6154d1a461134876db33dc25113a6533424010d9f474130a087948` | Acceptance timestamp/oracle boundary failure after the production fence worked; not production RED. |
| `deadline-green-combined.raw.log` | `3187f11fa60c5f97bbebbf407f75d2cd5a6e7118ab0fef3bf0bdd1e24242d6f6` | Acceptance observation/oracle failure during combined validation; not production RED. |

No intermediate binding, latch, configuration, or test-oracle failure is presented as production behavior evidence.

## Fresh committed-source validation chronology

No `clean` command, source edit, status edit, or commit occurred between these runs.

1. Focused REQ-REPO-010 passed: 1 scenario / 56 reported steps; Maven 136 / 0 failures / 0 errors / 135 skipped.
2. Combined REQ-REPO-005/007/008/009/010 plus REQ-SQLITE-011/012 passed: 7 scenarios / 224 steps; Maven 952 / 0 / 0 / 945 skipped.
3. The 26-module reactor `test-compile` passed without executing tests.
4. The affected `bootstrap-application` upstream reactor verify passed 179 Maven executions with zero failures, errors, or skips.
5. Full unfiltered attempt 1 retained REQ-REPO-010 GREEN but an unrelated REQ-SSH-SVC-006 listener setup encountered an address-in-use environment condition: 171 of 172 scenarios passed; 2,195 of 2,214 steps passed, 18 skipped, one failed; Maven 15,416 / 0 failures / 1 error / 15,065 skipped.
6. Without source edit or clean, full attempt 2 retained REQ-REPO-010 GREEN but unrelated REQ-WEB-020 browser protocol evaluation timed out: 171/172 scenarios; 2,204/2,214 steps, nine skipped, one failed; Maven 15,416 / 0 / 1 / 15,065.
7. Without source edit or clean, full attempt 3 retained REQ-REPO-010 GREEN but unrelated REQ-WEB-003 browser cleanup observed a missing ephemeral cache entry: 171/172 scenarios; 2,213/2,214 steps, one failed; Maven 15,416 / 0 / 1 / 15,065.
8. Without source edit or clean, full unfiltered attempt 4 passed: 172 scenarios / 2,214 steps; Maven 15,416 / 0 failures / 0 errors / 15,065 skipped. The 351 non-skipped executions comprise 179 javaspec examples plus 172 Cucumber scenario executions.

The three retained full-suite failures are environmental/browser-harness observations outside REQ-REPO-010. They are not production RED and are not hidden; their complete sanitized logs precede the final passing log in causal order.

## Training boundary

- `captureMode`: `UNAVAILABLE`
- `implementationTraceId`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `rawEventStreamLocation`: `UNAVAILABLE_STORY_DRIVEN_NO_PERSISTENT_EVENT_STREAM`
- `datasetRecordingRequested`: `false`
- `datasetWriterStatus`: `NOT_APPLICABLE_STORY_DRIVEN`
