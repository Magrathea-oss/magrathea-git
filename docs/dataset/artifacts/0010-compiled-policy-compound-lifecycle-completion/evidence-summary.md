# Evidence summary — 0010-compiled-policy-compound-lifecycle-completion

- **Target:** `spec-driven` pure-domain JavaSpec existing-subject extension for partial `REQ-GOV-015` support.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `5f325b9f-37e4-4ee5-b818-9b69932eef7d`, 370 events, complete hash chain.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- **Boundary:** `CompiledPolicy` and its JavaSpec already existed; generation is `NOT_APPLICABLE_EXISTING_SUBJECT`, so no repeated `describe` or `run --generate` was required.
- **RED:** after one complete specification edit, focused JavaSpec compilation failed with 100 missing-production-member errors covering the approved lifecycle-completion types, `DELETE` disposition, snapshot member, factory, and authorization behavior.
- **Behavior:** one canonical compound completion derives exact source/tag refs from an opaque single-segment instance; validates origin ancestry, gates, current IDs, absent tag, exact integrations, and atomic capability; then emits ordered target-first/source-second merge intents, an unsigned annotated tag intent, and expected-source deletion under required atomicity. Mismatches fail closed with stable `GOV-LIFECYCLE-010..023` diagnostics and no effects.
- **GREEN:** focused JavaSpec 1/1, complete `CompiledPolicy` 7/7, full domain 10/10, module 10 tests, and all 26 reactor modules passed; dry-run reported no pending generation/update work.
- **Scope:** exactly two modified product files: `CompiledPolicy.java` +644/-5 and `CompiledPolicySpec.java` +322/-0. Final hashes and bounded patch agree; product-only candidate tree is `68e8727e7c2fd0167cf869fb78852b7f3f89a5be`.
- **Preservation:** twelve documentation files and one feature file were already modified before the trace and remained unchanged by `spec-driven`; they are excluded from `seal.changedFiles` and the bounded behavior patch.
- **Replay:** dataset-writer re-fingerprinted the sealed JAR, replayed focused JavaSpec 1/1, repeated module verification successfully, and passed installed agent-contract validation.
- **Coverage:** partial pure-domain support only; Git object materialization, YAML, application, persistence, family dispatch/SemVer, and broader `REQ-GOV-016`, `REQ-GOV-028`, `REQ-GOV-031..034`, and `REQ-GOV-039` work remain excluded.
- **Curation:** `CURATED_SFT_CANDIDATE` only. Independent read-only dataset-curator approval of exact hashes is required for `CURATED_SFT`.
