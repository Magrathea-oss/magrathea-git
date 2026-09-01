# REQ-REPO-015 creator PUSH-principal mismatch evidence

## Verdict

**REVIEW_REQUIRED.** REQ-REPO-015 remains `ALREADY_IMPLEMENTED_VALIDATION_ONLY` and declared `@not-implemented`. Its corrected first completed semantic run passed 1 scenario and 65/65 executions against unchanged production, and REQ-REPO-015 again passed 65/65 inside the current canonical named run.

The exactly-once canonical nine-runner suite nevertheless failed in existing `ReqRepo014AcceptanceTest` at `Cycle 1 did not freshly emit only the canonical key`. It reported 9 scenarios (8 passed, 1 failed), 423 executions (378 passed, 44 skipped, 1 failed), and Maven totals 1,278 run / 1 failure / 0 errors / 1,269 skipped. Causality is unknown; this bundle makes no independence or flakiness claim.

Per the delegated stop rule, the suite was not retried. Full `./mvnw -B -ntp -Dstyle.color=never test`, official Gherkin inventory, coverage, and the evidence commit were not run or created.

## Immutable boundaries

- Validation admission: `5c1a9b1714da0fb7281b17039fe194c3480e06af`, tree `afbbd4210758b82be059966df4582a06065c7236`, clean before evidence writes.
- Acceptance implementation base: `bb5d31ccc5ae52a971e5b1c6d2b41c39195fa6b9`, tree `f159382ba3a21d14eed7c2cf920ef76dba0b027a`.
- Baseline SHA-256: `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`.
- Containing feature SHA-256: `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`.
- Unique 64-step REQ-REPO-015 block SHA-256: `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`.
- Preserved story-driven handoff SHA-256: `287a08b302cf85695fb2f0f26dd84dd5e417e0cd56f94a9771af0fa5f9165bfe`.
- The implementation diff adds only the dedicated runner, glue, and acceptance harness. Production, POM, schema, configuration, baseline, Gherkin, and documentation were unchanged.
- This task changed no Java or Gherkin and no documentation outside this report directory.

All 12 pre-existing `target/req-repo-015/**` files were copied to a read-only preservation snapshot before verification. Their original-byte manifest SHA-256 is `769bb2a1b6961d7c178a48bec40fa2a100997a95e63f8f4789f92c2851df957c`; comparison after the canonical run remained byte-identical. The canonical failure raw capture SHA-256 is `ef779d793333f702a68c087e30e58dfa64edbf3bbd08ac1245493e1af315f9ab`.

## Failure chronology

1. The focused authoring attempt stopped at source step 30 with `The declared F1 preservation matrix changed`. Production had already demonstrated typed `COMPLETION_EVIDENCE_MISMATCH`, rollback, zero READY, and `FAILED_SAFELY`. This is `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`.
2. One stale acceptance-only label was corrected from `creator direct Repository grants` to `direct Repository grants`; no production or requirement source changed.
3. The first completed semantic REQ-REPO-015 run passed 1 scenario and 65/65 executions.
4. The nearest REQ-REPO-014 regression then passed once at 65/65.
5. At the clean acceptance commit, the canonical nine-runner suite ran exactly once. REQ-REPO-015 passed 65/65, but REQ-REPO-014 failed at its cycle-1 discovery observer. The run was preserved and verification stopped.

See `chronology.json` for timestamped, hash-bound details.

## Exact runtime binding

The passing REQ-REPO-015 execution binds the production Spring application, a private real file-backed SQLite catalog, the current exact-parent authorization boundary, and real UUID-only read-only JGit verification. Acceptance performs exactly one guarded creator-PUSH principal substitution and one guarded inverse repair; production performs zero direct-grant writes.

Cycle 1 freshly discovers and loads the exact plan, receives `ALLOW, ALLOW`, performs real JGit verification, enters real SQLite completion, raises the generic typed `COMPLETION_EVIDENCE_MISMATCH`, rolls back, preserves the corrupt plan, emits zero READY, and reports sanitized `FAILED_SAFELY`. Acceptance independently establishes the one-field provenance. After the complete terminal-relative `PT3S` delay and inverse repair, cycle 2 receives `ALLOW, ALLOW`, repeats real JGit verification, and atomically commits the same aggregate and WAL identity to READY. After another complete delay, cycle 3 observes EMPTY.

Exact totals are 3 fresh lookups, 2 intent loads, 4 current authorization queries, 2 JGit verifications, 2 SQLite completion subscriptions (1 rollback, 1 commit), 1 corruption, 1 repair, 0 production grant writes, 1 READY result, outcomes `FAILED_SAFELY`, `READY`, `EMPTY`, 1 outer subscription, and maximum in-flight 1.

## Evidence map

- `technical-runtime-receipt.json` — runtime binding, exact totals, verification results, provenance, stop state, and exclusions.
- `chronology.json` — immutable ordered authoring, GREEN, regression, and current failure chronology.
- `source-hashes.json` — baseline/feature/block pins, raw source hashes, one-line correction proof, and allowed-diff proof.
- `sanitization-report.json` — original-byte to transformed-derivative mappings and redaction counts.
- `diff-checks.json` — source boundary, target-byte preservation, and report-only write checks.
- `01`–`13` — private-path-safe derivatives. They are not represented as original bytes; raw and derived hashes are recorded separately.
- `manifest.json` — exact payload SHA-256, byte, and LF-line inventory.
- `validate-manifest.py` — self-contained integrity and semantic-evidence validator.

## Pending and excluded

Coverage is pending and was not run. Full reactor test, official inventory, status promotion, ARC42/C4 reconciliation, and independent requirements-quality review are also pending.

This evidence does not prove broader grant variants, authorization denial, Git or SQLite failure variants, crash/restart/corruption recovery, deployment, HA, public interfaces, broader security, SLOs, ADR-0017 completion, release, or project completion.

Story execution is not a training target: `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`.
