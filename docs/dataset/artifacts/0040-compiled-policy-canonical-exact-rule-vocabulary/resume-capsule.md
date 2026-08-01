# Resume capsule — CompiledPolicy canonical exact-rule vocabulary

- Base commit/tree: `04dad6987da172cdebc85057ab36db7d1021c13e` / `ea2f5e9791ea9bf9842e86d18695eb3638a6ed28`
- Exact sealed worktree tree: `322196095edd9c43a3a605d3c71a2f9ef0897a80`
- Requirement/slice: `ADR-0016` / `ADR0016-COMPILED-POLICY-CANONICAL-RULES`
- Product owner: `spec-driven`
- Current behavior: canonical `domain.rules` `Rule`, `ExactMatcher`, `RuleEffect`, `InputFacts`, `EffectPlan`, and `Evaluation` flow through `CompiledPolicy` construction, snapshot normalization, and exact-rule evaluation; deny precedence and unmatched-input fail-closed behavior remain unchanged; `CompiledPolicy` declares none of the six nested shadows.
- `CompiledPolicy.java`: SHA-256 `adf7882acfbfe097e58c31f7e5660011f86792caf8a5429db1c6b7e6b77bb49d`, 89,045 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `debc58e3b4a123e1576c0bf4ed134fbcfe44b487456c1f1bf1b154577ed35f09`, 11,917 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `f81a25b5fc6127d70a342c4eccbb887a58bd53c7658defe8797344873a774eca`, 26,051 bytes.
- `ExactRulePolicy.java`: SHA-256 `97bf8fb697139f0c6e0121f221c1b11c726802caf8e101540a5177611a9c99ce`, 1,860 bytes.
- `rules/ExactMatcher.java`: SHA-256 `5ccffab58a828ea212aaa4247f878545810c2dc23dfa85d2d70686a59f13cfe9`, 708 bytes.
- `CompiledPolicySpec.java`: SHA-256 `65dd6c461846a8e8cf2a34c59b625b40d5a143d61cfa627b64aef1275e0a8af0`, 203,929 bytes.
- Last sealed verification: focused JavaSpec 1/1, complete `CompiledPolicySpec` 37/37, configured Maven domain tests 104/104, zero pending/failures/errors/skips, no RefactorKit diagnostics, clean diff, exact six-path final tree.
- Last RED: selected example compilation failed because canonical `rules.Rule`/`rules.InputFacts` were incompatible with the nested `CompiledPolicy` constructor/evaluation types.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 23 stale nested-type imports across 12 application, infrastructure, and acceptance files to the canonical `domain.rules` equivalents without aliases and perform its own acceptance/integration validation.
4. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, infrastructure, and acceptance consumers: story-driven only.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 23 downstream consumer imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
