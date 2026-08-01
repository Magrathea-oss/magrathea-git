# Resume capsule — CompiledPolicy cross-repository snapshot semantic identity

- Base commit/tree: `8460a60f5c296db8dc498feb0ce4c8c895253bf6` / `8b2207bf71de0c4d749ab4dac9ffcf2805bb8091`
- Exact sealed worktree tree: `a27d70aebe9731b20d689d4db73bc237b0a6a968`
- Requirement/slice: `ADR-0016` / `ADR-0016-CROSS-REPOSITORY-SNAPSHOT-SEMANTIC-IDENTITY`
- Product owner: `spec-driven`
- Current behavior: `CrossRepositoryIntegrationDeclaration` is optional immutable `CompiledPolicy.Snapshot` content; the convenience accessor delegates to snapshot; all declaration fields participate in semantic identity when present; otherwise-identical policies with a changed allowed strategy have different semantic hashes; policies without the capability retain empty snapshot content and prior normalized identity.
- `CompiledPolicy.java`: SHA-256 `737d527886c2bc91147daff76e726006835bf5191bb039281cacf0004de91bbe`, 90,460 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `2625201e2c85a45a6bc44817b1b805399f1ff376dd268152568a35b3c4ec5195`, 10,917 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `b980d87ee9fc897d65b8508c752a7ed46c44826a15ced59444306959b644b2f5`, 23,327 bytes.
- `CompiledPolicySpec.java`: SHA-256 `8bc11ff75dccb4c809e35f9ba527b878dcaf41f33d420368141c2d3ad54644a2`, 192,977 bytes.
- Unchanged `CrossRepositoryIntegrationDeclaration.java`: SHA-256 `b03a245973ced67560319709dc8d45639b1b8edc7e2de611a5789138b9b23353`, 1,798 bytes.
- Last sealed verification: focused JavaSpec 1/1, complete `CompiledPolicySpec` 34/34, complete domain JavaSpec 101/101, Maven module 101/101, zero pending, no final RefactorKit diagnostics, clean diff, exact four-path final tree.
- Last RED: selected compilation failed because `CompiledPolicy.Snapshot` lacked `crossRepositoryIntegrationDeclaration()`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. `story-driven` owns downstream application/infrastructure compilation and persistence/YAML snapshot-hash round-trip validation.
4. Broader ADR-0016 capability and ontology work remains outside this one behavior.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application/infrastructure consumer modules: story-driven only.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and then re-delegates this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
