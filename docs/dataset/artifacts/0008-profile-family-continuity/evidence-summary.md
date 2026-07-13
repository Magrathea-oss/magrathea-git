# Evidence summary — 0008-profile-family-continuity

- **Target:** `spec-driven` pure-domain JavaSpec new subject for partial `REQ-GOV-006` support.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `6f55069f-aad3-4761-981a-520391814029`, 478 events, complete hash chain.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-e62cb32`, JAR SHA-256 `61ac841b8d2e6d83b0db84e084a81a44b640440541d03224bb3e63c618cc42d6`, captured before baseline.
- **Boundary:** initial Git clean; subject/spec absent; `describe` generated only the specification; production remained absent through the first specification edits and dry-run.
- **Generation:** tool call `call_CYU8KA6Z1FU9COv671jHgdHv|fc_02b79a376c63d737016a55350646348191be0be4c7fb67be5f` first created production and reported exactly `Generated record skeleton: src/main/java/works/magrathea/git/repository/governance/domain/ProfileFamilyContinuity.java`.
- **RED:** the generated two-component record lacked `authorized()`, `decisionCode()`, and `explanation()`; compilation failed before the production implementation edit.
- **Behavior:** same-family candidates are authorized with stable continuity diagnostics; different-family candidates are denied with stable R1 remediation; blank/null family state is rejected.
- **GREEN:** focused JavaSpec 1/1, full domain JavaSpec 8/8, module 8/8, and full reactor `BUILD SUCCESS`; zero pending.
- **Scope:** exactly two new authorized files, 77 lines, final candidate tree `9ca6311ea57dfc9c234e06643cefabd7832dcbe5`, exact hashes and bounded patch verified.
- **Replay:** dataset-writer replayed focused JavaSpec 1/1 with the sealed JAR; installed agent-contract validation passed.
- **Curation:** `CURATED_SFT_CANDIDATE` only. Independent read-only dataset-curator approval of exact hashes is required for `CURATED_SFT`.
