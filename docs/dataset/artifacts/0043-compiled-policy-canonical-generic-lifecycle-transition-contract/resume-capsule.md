# Resume capsule — CompiledPolicy canonical generic lifecycle-transition contract

- Base commit/tree: `288df316101b60606597d814082283b0eec50172` / `8a47a2d37ce217a9911784335234c2711ed09c4e`
- Exact sealed worktree tree: `56c90544eec7b3a8370d21b39bff69c2c9a53117`
- Requirement/slice: `ADR-0016` / `ADR-0016-CANONICAL-GENERIC-LIFECYCLE-TRANSITION`
- Product owner: `spec-driven`
- Current behavior: canonical top-level `domain.lifecycle` operation, source class, transition declaration, facts, authorization, effect plan, transition effect, source disposition, and instance mapping replace nine `CompiledPolicy` shadows. Neutral generic transition authorization preserves origin, approval, check, strategy, source-delete, atomicity, disposition, and semantic-hash behavior.
- Explicit exclusion boundary: completion, start, abandon, and support contract roots remain nested and unchanged in identity; nested `LifecycleSourceDeleteIntent` and `AtomicityRequirement` remain. Three changed completion/support files only consume the shared canonical mapping/disposition leaves.
- `CompiledPolicy.java`: SHA-256 `a5ed1b50d2edc0d258219320aa552895f8eaa9990831022df6b5bf07632f4735`, 77,391 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `95426952996e3fa4e90d25cdf9905f5ffa68003fddda3742da926089b0c105e7`, 11,898 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `cd5f3ecae1a300201d1b198bc9254da06814b00753cc52048cebd74162115d44`, 26,134 bytes.
- `LifecycleTransitionPolicy.java`: SHA-256 `96f7618b3aea5e1f3a104cef88d0eaddf61c58aa39336ae753f6a2081d1e4c36`, 6,828 bytes.
- `SupportFinishPolicy.java`: SHA-256 `8931f7535cad4334e0e5a2d3135abd543bf78e48cc9fd6d2b50ca846b6d9c2a9`, 12,692 bytes.
- `LifecycleCompletionDeclaration.java`: SHA-256 `b7c5143bbd9057750cd579552fb912a470092251ae53849f663e558498d9d4cf`, 3,903 bytes.
- `LifecycleCompletionDeclarations.java`: SHA-256 `bc1dbd4ee8fe6f82ec9aaa80538d1d0b796244368800b1e50b878ba35468e788`, 10,917 bytes.
- `CompiledPolicySpec.java`: SHA-256 `4b98702830d864662f0aa9a42aee0731afcaf4b06e0aaa6cdc1b875c581a2e16`, 213,363 bytes.
- Canonical-source stability: all nine removed-shadow counterparts, `LifecycleSourceDeleteIntent`, and `bootstrap.AtomicityRequirement` are byte-for-byte unchanged.
- Last sealed verification: focused JavaSpec 1/1; complete `CompiledPolicySpec` 40/40; all domain JavaSpec examples 107/107; Maven domain 107/107; zero pending/failures/errors/skips; all 39 baseline examples preserved; clean production-source RefactorKit diagnostics; semantic hash `sha256:969120428d549abf551e81924bd3e7cf92914d02b7ff359c0547aa2140c6489e`; exact eight-path final tree bound.
- Last RED: selected example compilation failed because canonical declaration and facts could not satisfy nested `CompiledPolicy` declaration-list and authorization signatures.
- Last warning/stop: module-wide RefactorKit diagnostics reported 388 JavaSpec test-support classpath errors; narrowed production diagnostics are clean. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and two harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 56 stale imports across 30 application, repository-application, infrastructure, and acceptance Java files without compatibility aliases and perform its own acceptance/integration validation.
4. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.
5. Do not broaden this sealed generic/shared-leaf episode into completion, start, abandon, or support root removal; those roots remain explicit boundaries for separate planner-approved work.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, repository-application, infrastructure, and acceptance consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 56 downstream consumer imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
