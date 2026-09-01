# REQ-REPO-014 reservation-owner mismatch recovery evidence

## Result

**PASS — `ALREADY_IMPLEMENTED_VALIDATION_ONLY` Story BDD.** The first fully bound semantic execution was immediately GREEN: one scenario, 64 source steps, 65 reported Cucumber executions including the scoped cleanup hook, and zero undefined steps.

The acceptance boundary is commit `2e40cb7303ad9c9271e217a007d6cff8b520e7f6` (tree `f5f089a80500c293ca4dd61b4f1dfd65191a2a2e`). It adds only the dedicated REQ-REPO-014 runner, glue, and production-delegating acceptance harness. Production Java, POMs, schema, configuration, Gherkin, baseline, architecture documentation, and status tags are unchanged. The feature remains intentionally `@not-implemented` pending independent review and promotion.

## Authority boundary

- Baseline SHA-256: `4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2`
- Feature SHA-256: `adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de`
- Canonical 64-step block SHA-256: `4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb`
- Base: `8514c36e341821ea2de27e5af358a3fe4da0369d` / tree `84450ca883a19d985dd67b77dbdf42e2ce503265`

Repository aggregate, stable reservation, direct grants, and current authorization remain current-state authorities. The creation record remains the existing WAL/idempotency/exact-result store. Hosted objects and refs remain Git Repository Service authority. The guarded corruption and repair are acceptance-only fixture controls, never product recovery authority.

## Preserved admission chronology

The initial six-runner baseline failed in existing REQ-REPO-013 at `Cycle 1 did not freshly emit only the canonical key` (SHA-256 `b863174711e3977a60e0651576494970e43278630908ca19a184c189d698a472`). It reported six scenarios, five passed and one failed; 271 source steps; 277 reported executions including hooks; and one Maven failure.

Without a code change, focused REQ-REPO-013 passed (SHA-256 `3f9e97eca8ec739729cbc204b778f8132ab5569ac3dbd3afafa933aae23271f7`), then the exact combined baseline passed twice (SHA-256 `48028a9e120485e1015b3aad3b106702ffdb299a3e28479e4c154b297a44cca4` and `ae626897fc5b0f8d2fa0fb8cfa490c40327a7e09468eca01b9ceb135d8c99210`). Causality is unknown; this evidence makes no independence claim.

The recovered missing-harness compile failure and one pre-semantic glue/fixture compatibility failure are preserved separately. Neither reached the production behavior and neither is classified as semantic RED.

## Semantic behavior

Cycle 1 freshly discovers the exact key, reloads the exact revision-1 intent, obtains `ALLOW, ALLOW`, performs one real UUID-only read-only JGit verification, and subscribes once to the real SQLite completion publisher. The transaction observes the sole exact-parent/name reservation with `(GROUP, distinct UUID)`, raises typed `COMPLETION_EVIDENCE_MISMATCH`, rolls back, emits no READY result, and leaves F1 logically and physically equal to corrupt C0 after quiescence. Bootstrap emits exactly one sanitized `FAILED_SAFELY` outcome.

Acceptance repairs only the reservation tuple during the ordinary terminal-relative `PT3S` delay. Cycle 2 starts no earlier than the complete delay, freshly repeats discovery, intent load, `ALLOW, ALLOW`, and real JGit verification, then atomically advances the same aggregate to READY and the same WAL to COMPLETED/READY revision 2. Cycle 3 starts after another complete delay and emits EMPTY. Context close prevents cycle 4.

Exact totals are three lookups, two intent loads, four ALLOW queries, two real JGit verifications, two SQLite completion subscriptions (one rollback and one commit), one acceptance corruption, one acceptance repair, one READY result, one outer subscription, and maximum in-flight one. Initial outcome timestamps were `06:59:39.073`, `06:59:42.088`, and `06:59:45.090` at `+02:00`, giving 3,015 ms and 3,002 ms deltas.

## Verification

| Scope | Result | Counts | Evidence |
| --- | --- | --- | --- |
| Initial named baseline | Preserved failure in existing REQ-REPO-013 | 6 scenarios; 271 source / 277 reported executions | `01-initial-named-baseline-failure.log` |
| Focused REQ-REPO-013 diagnostic | PASS | 1 scenario; 59 source / 60 reported executions | `02-focused-req-repo-013-diagnostic-pass.log` |
| Exact combined baseline, twice | PASS / PASS | 6 scenarios; 271 source / 277 reported executions each | `03-combined-baseline-pass-1.log`, `04-combined-baseline-pass-2.log` |
| First fully bound REQ-REPO-014 | **INITIAL GREEN** | 1 scenario; 64 source / 65 reported executions | `07-initial-fully-bound-green.log` |
| Post-commit focused REQ-REPO-014 | PASS | 1 scenario; 64 source / 65 reported executions | `08-postcommit-focused.log` |
| Named REQ-REPO-005/008/009/010/011/012/013/014 + REQ-SQLITE-011/013 | PASS | 10 scenarios; 449 source / 459 reported executions | `09-named-recovery-regressions.log` |
| Reactor `test-compile` | PASS | 26 projects | `10-reactor-test-compile.log` |
| Affected reactor `verify` | PASS | 10 scenarios; 449 source / 459 reported executions | `11-affected-reactor-verify.log` |
| Full reactor `verify`, attempt 1 | Preserved failure | Existing REQ-REPO-012 and REQ-REPO-013 timed harnesses | `12-full-reactor-failure-1.log` |
| Full reactor `verify`, attempt 2 | Preserved failure | Existing REQ-REPO-010 timed harness | `13-full-reactor-failure-2.log` |
| Full reactor `verify`, unchanged attempt 3 | PASS | 177 Cucumber scenarios; 2,313 source / 2,490 reported executions; 16,502 Maven executions, 16,325 skipped | `14-full-reactor-pass.log` |

The two failed full runs and final unchanged PASS are all retained. Different pre-existing timed harnesses failed across attempts. Causality remains unknown and no independence claim is made.

RefactorKit scanned the Java project and located the production completion seam. Whole-project diagnostics retain known generated-javaspec/cross-module JDT noise; Maven compilation and the semantic gates passed. An unbounded organize-imports preview was rejected and not applied.

## Residual risks and exclusions

The acceptance repair must complete inside the ordinary `PT3S` delay, so a heavily stalled host can cause timing-only harness failure. This slice validates exactly one composite reservation-owner mismatch; it does not prove the wider mismatch, storage-failure, crash, corruption, backup, deployment, HA, public-interface, security, or ADR-0017 completion matrix.

Aggregate coverage was not run by `story-driven`; it remains a planner handoff to `java-coverage-tool`.

Story execution is not a training target: `datasetRecordingRequested: false`, `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`, and no raw event-stream trajectory exists.
