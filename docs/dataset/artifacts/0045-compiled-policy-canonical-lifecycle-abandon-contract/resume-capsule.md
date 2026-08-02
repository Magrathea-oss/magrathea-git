# Resume capsule — CompiledPolicy canonical lifecycle-abandon contract

- Base commit/tree: `5e5a5b3a7ca72f6ed54cf0a113a458ac1fa00a39` / `71f4961a6d8178cb743093ee9617f89ddbf65656`
- Exact sealed worktree tree: `b34441eab7d9bdbfb3e5b72799a95e6c31e399bc`
- Requirement/slice: `ADR-0016` (`REQ-GOV-029`) / `ADR-0016-CANONICAL-LIFECYCLE-ABANDON`
- Product owner: `spec-driven`
- Current behavior: canonical top-level lifecycle-abandon declaration and ACTIVE facts produce one expected-ID source deletion, an ACTIVE-to-ABANDONED transition, canonical diagnostics and explanation; stale source facts fail closed; all 13 abandonment shadows plus nested `LifecycleState` are absent.
- Explicit exclusion boundary: nested `CompiledPolicy.LifecycleInstance` remains because canonical abandonment facts and transitions carry the validated instance segment as `String`; top-level `LifecycleInstance` remains unchanged. Completion, start, and support roots remain outside this slice.
- `CompiledPolicy.java`: SHA-256 `d529429403e8dbbd85dfa536ab16fbdd3580b2f406d395f10e06a8d598fc526d`, 65,035 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `54336db8989e0544d34ee68616200aa02f96750f587e63ceca9d785a1e4e454b`, 11,888 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `99ddfa73a775c36898cff78e30b9b4fb1d83daa5c94d7c6acb7804c6982be998`, 26,098 bytes.
- `CompiledPolicyValidators.java`: SHA-256 `4e05aefd615fa1d498654558ac14d748547be822c5aeea90c0ee498b663129c1`, 8,098 bytes.
- `LifecycleAbandonPolicy.java`: SHA-256 `5dad1f4da358535f6873587928351c2db2756f3a80a29172ef061439714c2d62`, 8,068 bytes.
- `CompiledPolicySpec.java`: SHA-256 `c319fc0e495ea0e536bbbe4fb9e841b20c12cabda878173f47fdf04fe3f3ffd0`, 226,502 bytes.
- Canonical-source stability: all 13 `LifecycleAbandon*` sources plus `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, `LifecycleInstanceMapping`, and `SourceDisposition` are byte-for-byte unchanged.
- Last sealed verification: focused JavaSpec 1/1; complete `CompiledPolicySpec` 42/42; all domain JavaSpec examples 109/109; clean Maven domain test exit 0; zero pending/failures/broken/skips; all 41 pre-existing `it_` methods retained; production-source RefactorKit diagnostics clean; no stale removed-shadow class artifact after fresh compilation; semantic hash `sha256:4884210dd722fdccfccba7ccc22eef0c5733ae868b62d510183bb20948f69004`; exact six-path final tree bound.
- Last RED: selected example compilation failed because canonical `LifecycleAbandonDeclaration` and `LifecycleAbandonFacts` could not satisfy nested `CompiledPolicy` declaration-list and authorization signatures.
- Last warning/stop: module-wide RefactorKit diagnostics reported 388 JavaSpec test-support classpath errors while narrowed production diagnostics passed. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- RefactorKit retained transaction: `transaction-91d280f0-5951-49e6-91a3-8b814aa54889` after inspected STRUCTURAL preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 13 stale imports across five application, infrastructure, and acceptance Java files without compatibility aliases and perform its own acceptance/integration validation.
4. Two downstream imports of retained nested `LifecycleInstance` are not stale and must not be folded into this abandonment migration without a separate planner-approved boundary.
5. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, infrastructure, and acceptance consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 13 downstream stale imports to story-driven while preserving the two valid `LifecycleInstance` imports. After policy correction, re-delegate this immutable raw episode to dataset-writer for privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
