# Resume capsule — CompiledPolicy canonical bootstrap vocabulary

- Base commit/tree: `00817fbac3d3cb4b10aa1b3aa3228f375dd805b2` / `74f100a57c49b8c0319c888a43760c8bcee06a03`
- Exact sealed worktree tree: `ab3762ed570e45970e5fbf154bc9de4e7460423c`
- Requirement/slice: `ADR-0016` / `ADR-0016-COMPILED-POLICY-CANONICAL-BOOTSTRAP`
- Product owner: `spec-driven`
- Current behavior: canonical `domain.bootstrap` declaration, operation, candidate snapshot, ref transition, conformance, and violation types flow through `CompiledPolicy` construction and bootstrap evaluation; canonical candidates retain deterministic transitions and violations; `CompiledPolicy` declares none of the six bootstrap-specific nested shadows.
- Explicit exclusions: nested `CompiledPolicy.AtomicityRequirement` remains because it is shared by lifecycle families, although bootstrap behavior uses canonical `domain.bootstrap.AtomicityRequirement`; nested `CompiledPolicy.RequiredRef` remains because canonical `domain.lifecycle.RequiredRef` belongs to compatible-upgrade conformance.
- `BootstrapPolicy.java`: SHA-256 `736403b1f1cc303c576c60d270a9fb0109276a28bee22aaaec5db55d940a25a3`, 2,404 bytes.
- `CompiledPolicy.java`: SHA-256 `c5edaf4cba52ebb7e8728728a350359901d01667cc1abea0ceb7c5352e7840d5`, 86,335 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `4c87cc438a4378c539bfe665a1f96df05994bd8021b91ca58100281944795683`, 11,912 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `029e19fc8d2b0ff9f4c19edb2c60ce7cfdc4c7996403c3e63e7e2a1edbd3eeba`, 26,124 bytes.
- `CompiledPolicySpec.java`: SHA-256 `d7246f5db875d1e0fa2c95efb6d84f594d36525d7bb61f8321b244a13fe69c0a`, 206,690 bytes.
- Last sealed verification: focused JavaSpec 1/1; complete `CompiledPolicySpec` 38/38; clean Maven domain tests 105/105; zero pending/failures/errors/skips; clean production-source RefactorKit diagnostics; semantic hash preserved; exact five-path final tree bound; compiled bootstrap shadow artifacts zero.
- Last RED: selected example compilation failed at three canonical-to-nested signature boundaries before example execution.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 24 stale imports across 12 application, repository-application, infrastructure, and acceptance files to canonical bootstrap equivalents without aliases and perform its own acceptance/integration validation.
4. Shared nested `AtomicityRequirement` and compatible-upgrade `RequiredRef` canonicalization, if approved, require separate pure-domain slices; do not broaden or rewrite this bootstrap episode.
5. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, repository-application, infrastructure, and acceptance consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 24 downstream consumer imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for fresh privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
