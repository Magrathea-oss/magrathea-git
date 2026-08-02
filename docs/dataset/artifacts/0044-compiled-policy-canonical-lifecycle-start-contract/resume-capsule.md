# Resume capsule — CompiledPolicy canonical lifecycle-start contract

- Base commit/tree: `43ad5f6145851a64e9c87ba7e2364f7d248eccb2` / `5f3d8ce05a478472fc0de134bdba913b4650b401`
- Exact sealed worktree tree: `5fc60d2799b7e32fd1f46f041e98677fb7a858da`
- Requirement/slice: `ADR-0016` / `ADR-0016-CANONICAL-LIFECYCLE-START`
- Product owner: `spec-driven`
- Current behavior: canonical top-level lifecycle-start declaration and current facts produce one canonical expected-zero ref creation plus one canonical ACTIVE snapshot authorization. Instance mapping, review gate, active-instance maximum, origin facts, and semantic identity are preserved; nine `CompiledPolicy` lifecycle-start shadows are absent.
- Explicit exclusion boundary: nested `CompiledPolicy.LifecycleState` remains for untouched lifecycle families, and nested `CompiledPolicy.LifecycleInstance` remains outside lifecycle-start. Top-level `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, and `LifecycleInstanceMapping` are unchanged; the canonical start snapshot uses top-level `LifecycleState.ACTIVE`.
- `CompiledPolicy.java`: SHA-256 `7ccda354c1e7726fcfeeb29e96bfbcb43184fb2e51a868385dfba1e08449f100`, 72,187 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `e534d2f8fe852b2ef7adcf20769a04f3ec23d0fbc964fed148c7f63b515d2ac1`, 11,893 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `d6ca98f4ebcf7e77fe2afee1243fdfe8b05b1e3198ae0d29e402d4cccfa47635`, 26,113 bytes.
- `CompiledPolicyValidators.java`: SHA-256 `10449d875e926228c4e19699a39a99fd8bb4746ca0467da9e858dacaac96bdaf`, 8,178 bytes.
- `LifecycleStartPolicy.java`: SHA-256 `e25017b02a6614d5bef418dd85fd145088a3ccfc8744f9adadb4462f4223e43c`, 5,652 bytes.
- `CompiledPolicySpec.java`: SHA-256 `cbd7a331f078c8640c966d1ecc73dc2f9b2adf1f9ea2f94458a6bc65d7ba6a43`, 216,911 bytes.
- Canonical-source stability: all nine removed-shadow counterparts plus `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, and `LifecycleInstanceMapping` are byte-for-byte unchanged.
- Last sealed verification: focused JavaSpec 1/1; complete `CompiledPolicySpec` 41/41; all domain JavaSpec examples 108/108; clean Maven domain test exit 0; zero pending/failures/broken/skips; all 40 pre-existing `it_` methods retained; production-source RefactorKit diagnostics clean; no stale nested start class artifact; semantic hash `sha256:ac0bb62f8375294492b1640b000519dbbb0deaee5e110384237237e4507f8306`; exact six-path final tree bound.
- Last RED: selected example compilation failed because canonical `LifecycleStartDeclaration` and `LifecycleStartFacts` could not satisfy nested `CompiledPolicy` declaration-list and authorization signatures.
- Last warning/stop: module-wide RefactorKit diagnostics reported 388 JavaSpec test-support classpath errors while narrowed production diagnostics passed. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- RefactorKit retained transaction: `transaction-4b9264f3-5bd1-43a8-af8a-3b7b6c15ec16` after scoped preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and three harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate seven stale imports across four application, infrastructure, and acceptance Java files without compatibility aliases and perform its own acceptance/integration validation.
4. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.
5. Do not broaden this sealed lifecycle-start episode into `LifecycleState` or `LifecycleInstance` shadow removal; those retained types belong to separate planner-approved boundaries.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, infrastructure, and acceptance consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the seven downstream import migrations to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
