# Resume capsule — CompiledPolicy canonical MergeStrategy

- Commit/base tree: `fa1a3d36f73b6dd3a376afc7e119cfc46ecd292c` / `f45a0028d9b06d5861c0344c916a1de8f19933a5`
- Exact uncommitted worktree tree: `9a1213da10f495c00d010cb74d13a523ceefbd6c`
- Requirement/slice: `ADR-0016` / `ADR-0016-COMPILED-POLICY-CANONICAL-MERGE-STRATEGY`
- Owner: `spec-driven`
- Current behavior: every `CompiledPolicy` merge declaration, fact, and effect uses top-level `works.magrathea.git.repository.governance.domain.merge.MergeStrategy`; `CompiledPolicy.MergeStrategy` is absent.
- `CompiledPolicy.java`: SHA-256 `0cc3927a92a198c1cf27a6f0434c8c2d383a1112c04c4f989757e2fb118fc8d3`, 88,766 bytes.
- `SupportFinishPolicy.java`: SHA-256 `f24920b6600dacee1e81f9f04e4e53c57016557705d617021af4ce1550a1b631`, 12,705 bytes.
- `CompiledPolicySpec.java`: SHA-256 `24f0ef625aa8c40f8f56fb0bb0febf39c99543232375a07854b12d97b11fcb2f`, 188,308 bytes.
- Unchanged canonical enum: SHA-256 `a91ad3b9c80684303b501b38f85e5e473613c68c4d5a435363296d7b93771654`, 143 bytes; values `MERGE_COMMIT`, `SQUASH`, `REBASE`, `FAST_FORWARD_ONLY`.
- Last verified result: focused JavaSpec 1/1, complete subject 32/32, Maven module 99/99 with no failure/error/skip, zero pending, clean final RefactorKit diagnostics, and exact patch replay.
- Last RED: three compile-time incompatibilities between canonical `domain.merge.MergeStrategy` and nested `CompiledPolicy.MergeStrategy` at declaration, facts, and effect output.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`; no SFT candidate emitted.

## Unresolved work

1. `bdd-java-planner` owns correction of the four current `AGENTS.md` contract failures reported by the installed validator: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. `story-driven` owns migration and verification of the 31 stale non-domain `CompiledPolicy.MergeStrategy` imports.
3. Broader ADR-0016 vocabulary decomposition remains outside this one behavior.
4. After the parent policy correction, `dataset-writer` may derive a fresh privacy-safe candidate from this immutable raw trace; independent `dataset-curator` review is required afterward.

## Next permitted action

The parent corrects `AGENTS.md` through the proper owner, then re-delegates this exact raw episode to `dataset-writer` for candidate derivation. A clean spec-driven rerun is not required by the recorded behavior evidence. Dataset-writer must not alter product or specification files.
