# Resume capsule — CompiledPolicy canonical disposable-ref rebuild contract

- Base commit/tree: `a33c855b293f133b981fc0707d63c77362b0c21c` / `e2fc7f2aa1589a01c976cb4ec3cf18203c05c60e`
- Exact sealed worktree tree: `556511daf4b114b949127a092449224c81cb54a3`
- Requirement/slice: `ADR-0016`, `REQ-GOV-033` / `ADR-0016-CANONICAL-DISPOSABLE-REF-REBUILD`
- Product owner: `spec-driven`
- Current behavior: canonical disposable-ref declaration and exact current disposable/base/replacement/review facts authorize one compare-and-swap reset of `refs/heads/scratch/alice-spike` from expected object ID `7777777777777777777777777777777777777777` to replacement tip `8888888888888888888888888888888888888888`; stale disposable, stale base, and unreachable replacement facts deny with empty plans.
- Shadow boundary: all five disposable-rebuild `CompiledPolicy` shadows are absent: `DisposableRefDeclaration`, `RebuildDisposableFacts`, `RebuildDisposableAuthorization`, `RebuildDisposableEffectPlan`, and `DisposableRefResetEffect`.
- `CompiledPolicy.java`: SHA-256 `96960e600540be1d4f2fcd66d8ab158274bdf100d83aa584b242749124e216dd`, 46,191 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `88518cbbc3b39d9f1020b4f29f8486defc23f4cb840085ed69936a9439bdbc3d`, 11,878 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `e898903a4941502ca2f47b999a6c803ec01a0731a6ae3f988098e53c7dfb2826`, 26,213 bytes.
- `CompiledPolicyValidators.java`: SHA-256 `8a379d89428b87e9d3c4bfd6d53f909b501709338c2c0b7bc194b12e8eca5745`, 8,093 bytes.
- `DisposableRebuildPolicy.java`: SHA-256 `9645616e046c6f21c132faa9fc89d78f2f6a0a949e95c49abe6dc9bacd5d7a93`, 5,119 bytes.
- `CompiledPolicySpec.java`: SHA-256 `06990747181387dc14dc18925ed3e2553cda2d459b3547f43541c58b368371ff`, 246,165 bytes.
- Canonical-source stability: all five target top-level lifecycle sources are byte-stable. CompiledPolicy is body-stable after removing the exact five-shadow block and imports; every other changed production source is body-stable after import and nested-qualifier normalization.
- Specification integrity: 43 baseline and 44 final examples; exactly `it_authorizes_disposable_ref_rebuild_through_the_single_canonical_top_level_contract` added; no example removed; all 43 pre-existing method bodies byte-identical.
- Last sealed verification: focused JavaSpec 1/1; `CompiledPolicySpec` 44/44; all domain JavaSpec examples 111/111; Maven domain 111 tests with zero failures/errors/skips; semantic hash `sha256:f93a7112a4cb135e35c28f5e31902bf8c73875fca05a3a1716103bb1ae2a50ef`; production RefactorKit diagnostics clean; zero stale removed-shadow class artifacts after fresh rebuild; exact six-path patch/tree bound.
- Last RED: selected example compilation failed because canonical `DisposableRefDeclaration` could not satisfy the nested declaration list and canonical `RebuildDisposableFacts` could not satisfy the nested authorization signature.
- Last warning/stop: a RefactorKit help-shaped call and a first temporary-index helper failed without source writes; dry-run reported no pending generation but skipped execution at its classloader boundary. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- RefactorKit retained transaction: `transaction-c66ce3f8-d175-432e-85c8-10b969d65db1` after inspected structural/partial-JDT preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate eight stale nested imports across four acceptance/reactive-application files without compatibility aliases and perform its own acceptance/integration validation.
4. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Acceptance and reactive-application consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the eight stale downstream imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
