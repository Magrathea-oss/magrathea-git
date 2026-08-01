# Resume capsule — CompiledPolicy disposable-ref snapshot semantic identity

- Base commit/tree: `520807065f1d26aa611eb53062504f8009b5b916` / `21f19791df54fb54c14787f1dcba03289e0bb603`
- Exact sealed worktree tree: `ba42cb7de830dcc62b3f32eff253c3bd3a4f1158`
- Requirement/slice: `ADR-0016` / `ADR-0016-DISPOSABLE-REF-SNAPSHOT-IDENTITY`
- Product owner: `spec-driven`
- Current behavior: `DisposableRefDeclaration` entries are canonical immutable `CompiledPolicy.Snapshot` content; the convenience accessor and disposable-rebuild authorization read Snapshot; every declaration field participates in semantic identity; otherwise-identical policies with a changed exact base ref have different semantic hashes; policies without declarations retain empty content, the historical hash, and typed denial behavior.
- `CompiledPolicy.java`: SHA-256 `534bb93069d6a9d6cffa588c0e989f7e7080324e95f852e2dcb7c93cc5fc72a1`, 90,328 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `b15118ad5576199b7d1b499d5b5dcfc64310824c128f0345f742496e772f4005`, 11,927 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `a36080874b66b3317bac2f6797da720f8c596ab2c17ebaa8c00c91d28270aab9`, 24,846 bytes.
- `CompiledPolicySpec.java`: SHA-256 `20e9890008c924cc2aac9876183021c9a297ec31a9cdb709563a3a597ac30133`, 196,477 bytes.
- Last sealed verification: focused JavaSpec 1/1, complete `CompiledPolicySpec` 35/35, complete domain JavaSpec 102/102, Maven test and verify 102/102, zero pending, no final RefactorKit diagnostics, clean diff, exact four-path final tree.
- Last RED: selected compilation failed because `CompiledPolicy.Snapshot` lacked `disposableRefDeclarations()`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Application, persistence, infrastructure, acceptance, schemas, codec priority, documentation, and Gherkin validation remain outside this pure-domain slice and must be routed to their owning agents if required.
4. Broader ADR-0016 capability and ontology work remains outside this one behavior.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application/infrastructure/acceptance consumers: story-driven only.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and then re-delegates this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
