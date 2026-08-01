# Resume capsule — CompiledPolicy canonical Diagnostic

- Base commit/tree: `8ea429f92924af9ab9348e2ab6d9d25c8936df6e` / `eec2799f1f3e7e886af0e8fbead4b3256111ce8e`
- Exact sealed worktree tree: `a8658c94c36f3fd9fae446cc9d9ed22b2b46c466`
- Requirement/slice: `ADR-0016` / `ADR-0016-COMPILED-POLICY-CANONICAL-DIAGNOSTIC`
- Product owner: `spec-driven`
- Current behavior: all ten diagnostics-bearing `CompiledPolicy` evaluation/authorization result records expose top-level `works.magrathea.git.repository.governance.domain.policy.Diagnostic`; `domain.lifecycle.Diagnostic` and `CompiledPolicy.Diagnostic` are absent.
- `CompiledPolicy.java`: SHA-256 `9509ef7377564faeee3131bc5c3f950045ef35b874685806239398b1ed111689`, 88,652 bytes.
- Canonical `policy/Diagnostic.java`: SHA-256 `0738f4d09795e4e0a457f497d2c0fc84815a39481b995780bada2e4fbd44eaff`, 363 bytes.
- `CompiledPolicySpec.java`: SHA-256 `eb875dfd80bb6a2481954fd384efa55c7c89aa4aea45bae445077a7662bc2c4d`, 190,654 bytes.
- Legacy `lifecycle/Diagnostic.java`: deleted; preimage SHA-256 `f258511c01582e4b49de0858b29def35aee040ae81931ba62c45efa9b22da7aa`, 392 bytes.
- Unchanged `policy/Decision.java`: SHA-256 `8d8e1ab6a624b9c1983f0ee2c057e34e1b36ed56a227b2dcae2637311589356d`, 103 bytes.
- Unchanged `merge/MergeStrategy.java`: SHA-256 `a91ad3b9c80684303b501b38f85e5e473613c68c4d5a435363296d7b93771654`, 143 bytes.
- Last sealed verification: focused JavaSpec 1/1, complete `CompiledPolicySpec` 33/33, clean module Maven 100/100, zero pending, canonical class present, nested class absent, and no RefactorKit diagnostics.
- Last RED: initial selected compilation failed at three absent canonical-type references; the later runtime RED reported `[false, false, false]`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.

## Unresolved work

1. A clean `spec-driven` rerun is required for candidacy because the sealed chronology temporarily weakened direct canonical typing to `List<?>` plus reflective lookup before the production move.
2. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
3. `story-driven` owns migration and verification of thirteen stale references in twelve non-domain acceptance/application files.
4. The automatic seal patch omitted the untracked canonical file; immutable evidence is preserved, while the separate bounded patch closes the exact final tree.
5. Broader ADR-0016 vocabulary work remains outside this one behavior.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve or supersede evidence append-only.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- `repository-governance-domain/**`: spec-driven only for a clean rerun from the recorded base.
- Non-domain consumer modules: story-driven only.

## Next permitted action

The parent corrects the project contract gate and, if an SFT candidate is required, delegates a clean spec-driven rerun from the recorded base that keeps the direct canonical JavaSpec expectation active throughout production changes. Do not rewrite this sealed trace or its accepted raw episode. Dataset-writer must not modify product or specification files.
