# Resume capsule — CompiledPolicy lifecycle interaction-rule semantic identity

- Base commit/tree: `0146a1f9baab51e33ebe8a7cafe77ee7a1093f0a` / `04311c5741758c54b000f705e9a9c553e58004c3`
- Exact sealed worktree tree: `aa6955aad43816ffc42ff0649646cbbbbf870db4`
- Requirement/slice: `ADR-0016` / `ADR-0016-LIFECYCLE-INTERACTION-RULE-SEMANTIC-IDENTITY`
- Product owner: `spec-driven`
- Current behavior: every present `LifecycleInteractionRule` field (`activeType`, `behavior`, ordered `targetRoles`, and `fallbackRef`) conditionally participates in `CompiledPolicy` semantic identity; lifecycle-completion declarations are canonically ordered by the same complete field set; absence retains `sha256:243d1a964d34943fd46aefedb638cfda387c6889b54fb145bdc2557e91ecd2b0`; lifecycle evaluation code is unchanged.
- `CompiledPolicySemanticFields.java`: SHA-256 `91763d0755e5486a9ae1bc67af681427d7a3c0c1e57c4bfaab38b674be278292`, 25,984 bytes.
- `LifecycleCompletionDeclarations.java`: SHA-256 `6a7b0a173b00b2af4a8573df82c7d2067787d774689b035d7e919f6cc14f00df`, 11,104 bytes.
- `CompiledPolicySpec.java`: SHA-256 `a859c90906402db8ed4d6bcf46a9f4b441b12a5430fc28c70d335d3c3f40edab`, 202,215 bytes.
- Last sealed verification: focused JavaSpec 1/1, complete `CompiledPolicySpec` 36/36, complete domain JavaSpec 103/103, Maven verify exit 0, zero pending, no RefactorKit diagnostics, clean diff, exact three-path final tree.
- Last RED: selected example observed `[true, true, true, true]` for same-hash comparisons after changing each rule field alone; `[false, false, false, false]` was expected.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Persistence/YAML, application, infrastructure, acceptance, documentation, Gherkin, codec composition, and broader ADR-0016 validation remain outside this pure-domain slice and must be routed to their owning agents if required.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application/infrastructure/acceptance consumers: story-driven only.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and then re-delegates this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
