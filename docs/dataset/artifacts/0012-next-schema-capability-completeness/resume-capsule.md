# Resume capsule — 0012-next-schema-capability-completeness

- Current commit / preserved worktree tree: `e69c550346994c53553bc5ebba87b1fb92356130` / `5c2a9e067cf8d473ee472f7bb8e2c5da0b18de3b` (no commit created).
- Requirement/scenario: `REQ-GOV-017` / `Reject publication of an incomplete next-version Git Flow definition` (pure-domain completeness slice only; public publication remains outside this episode).
- Owning agent: `spec-driven`.
- Current behavior: `NextSchemaCapabilityCompleteness` deterministically validates typed canonical next-schema presence/decision facts, emits ordered `GOV-COMPLETE-001..004` diagnostics, and has an exact maximum 48-omission catalogue.
- Production hash: `d2ac8a342a00e9727e6541f0668377945e5dcfb7ad7f1e68767a9b6302a7179a` (20,132 bytes; 436 lines).
- Specification hash: `30ca34177015117e7a53cf7781b068110afefd96ae6e125a4da85e6d8595941f` (11,072 bytes; 201 lines).
- Last verified result: focused JavaSpec 1/1, complete subject 1/1, domain 12/12, Maven domain 12 tests, affected five-project reactor `BUILD SUCCESS`, zero pending generation work, no RefactorKit diagnostics, and diff check passed.
- Last failure/stop: meaningful missing-class no-write RED followed by generated-skeleton missing-member RED; no terminal failure. Wrong-root and default-Java-8 setup attempts were corrected before the authoritative baseline.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `NextSchemaCapabilityCompleteness.java`, `NextSchemaCapabilityCompletenessSpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; public YAML parsing/publication, binding orchestration, feature acceptance, documentation synchronization, and future capability implementations remain excluded.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes and unified governance-domain partition family; product integration returns to the workflow owner.
