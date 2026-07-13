# Evidence summary — 0009-compiled-policy-compatible-upgrade

- **Target:** `spec-driven` pure-domain JavaSpec existing-subject extension for partial `REQ-GOV-007` support.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `9dc6bc47-bcba-40ba-abd8-27839127d89b`, 205 events, complete hash chain.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- **Boundary:** clean initial Git state; `CompiledPolicy` and its JavaSpec already existed, so generation is `NOT_APPLICABLE_EXISTING_SUBJECT` and no repeated `describe` or `run --generate` is required.
- **RED:** after one complete specification edit, focused compilation failed on the absent compatible-upgrade declaration, facts, acknowledgement, conformance, authorization, effect, typed-ref, and snapshot members.
- **Behavior:** direct exact same-family declarations are canonical and hash-significant; exact revision/current/candidate-bound acknowledgement and conformance evidence authorize one N+1 candidate binding, while stable `GOV-UPGRADE-001..013` diagnostics deny mismatches, missing refs, and overflow.
- **GREEN:** focused JavaSpec 1/1, complete `CompiledPolicy` 6/6, full domain 9/9, module 9 tests, and all 26 reactor modules passed; dry-run reported no pending generation/update work.
- **Scope:** exactly two modified authorized files, 473 insertions and 6 deletions, final candidate tree `f9d3965e46f268819249b10cfb9d15e457de03c2`, exact hashes and bounded patch verified.
- **Replay:** dataset-writer replayed focused JavaSpec 1/1 with the sealed JAR, repeated module verification successfully, and passed installed agent-contract validation.
- **Coverage:** partial pure-domain support only; YAML, application orchestration, persistence, audit, general conformance, `REQ-GOV-022`, and `REQ-GOV-040` remain excluded.
- **Curation:** `CURATED_SFT_CANDIDATE` only. Independent read-only dataset-curator approval of exact hashes is required for `CURATED_SFT`.
