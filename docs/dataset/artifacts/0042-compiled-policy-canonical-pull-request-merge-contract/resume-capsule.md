# Resume capsule — CompiledPolicy canonical pull-request merge contract

- Base commit/tree: `38339846b82b4af8d9dd26c1c6d21bfac1de1590` / `1270d6c1488d62a07b16e68d7c577936e6b6995a`
- Exact sealed worktree tree: `4f2135b9f78e580d44e8f74ab3f625bd420d02bf`
- Requirement/slice: `ADR-0016` / `ADR-0016-CANONICAL-PULL-REQUEST-MERGE-CONTRACT`
- Product owner: `spec-driven`
- Current behavior: canonical top-level `domain.merge.PullRequestMergeDeclaration` and `PullRequestMergeFacts` flow through `CompiledPolicy` construction and authorization and produce canonical `PullRequestMergeAuthorization` and `MergeEffectPlan`; target, approval, check, and strategy semantics are preserved; `CompiledPolicy` declares none of those four nested shadows.
- Explicit stability boundary: canonical `domain.merge.MergeStrategy` was already migrated and remains byte-for-byte unchanged; lifecycle merge intents and unrelated nested families remain excluded.
- `CompiledPolicy.java`: SHA-256 `8d8764f96843fad63288b445cd9d925a91131a1f1c4f73558d20d35a5851d59c`, 82,935 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `7c545ce722f2ec8da4a15b2041ebf04dfc736b26995ece08601f9abecf8f8db6`, 11,903 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `fffee625dbb0248c88ac7cfec14f6ed664eb6c614968b475ad1c221df085a160`, 26,200 bytes.
- `PullRequestMergePolicy.java`: SHA-256 `0056f94d83fa890aa0df456346251fbb0eab92c9dc2e55cc6da5e80706624a14`, 3,843 bytes.
- `CompiledPolicySpec.java`: SHA-256 `53c26d1539c55fef5bcc8879b15f0b075105b3dafb3416d320b779b486599c7e`, 209,004 bytes.
- Unchanged `MergeStrategy.java`: SHA-256 `a91ad3b9c80684303b501b38f85e5e473613c68c4d5a435363296d7b93771654`, 143 bytes.
- Last sealed verification: focused JavaSpec 1/1; complete `CompiledPolicySpec` 39/39; all domain JavaSpec examples 106/106; Maven domain 106/106; zero pending/failures/errors/skips; all 38 baseline examples preserved; clean production-source RefactorKit diagnostics; exact five-path final tree bound.
- Last RED: selected example compilation failed because canonical declaration and facts could not satisfy nested `CompiledPolicy` declaration/facts signatures.
- Last warning/stop: module-wide RefactorKit diagnostics reported 388 JavaSpec test-support classpath errors; narrowed production diagnostics are clean. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate three stale imports without aliases and perform its own acceptance/integration validation:
   - `ExecutePullRequestMergeUseCase.java:19` — nested `PullRequestMergeFacts`;
   - `CompiledPolicyPersistenceFields.java:29` — nested `PullRequestMergeDeclaration`;
   - `StrictPolicyYamlValidator.java:52` — nested `PullRequestMergeDeclaration`.
4. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.
5. Do not reinterpret the handoff's unchanged HEAD tree as the worktree postimage; use exact sealed worktree tree `4f2135b9f78e580d44e8f74ab3f625bd420d02bf` derived from the seal-bound patch.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application and infrastructure consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the three downstream consumer imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
