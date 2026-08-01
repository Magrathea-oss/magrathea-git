# Resume capsule — CompiledPolicy canonical Decision

- Commit/base tree: `09c2c3025daa593dd2cfed1a523456f4c12ef3f4` / `f8cc9de220a5232ac9f9c3e542b4a54c8250fa10`
- Exact uncommitted worktree tree: `758d7f57ec92d6f5013987e9637f375950fce726`
- Requirement/slice: `ADR-0016` / `ADR-0016-CANONICAL-GOVERNANCE-DECISION`
- Owner: `spec-driven`
- Current behavior: `CompiledPolicy` evaluation and authorization expose top-level `works.magrathea.git.repository.governance.domain.policy.Decision`; `CompiledPolicy.Decision` is absent.
- `CompiledPolicy.java`: SHA-256 `0fbc5a22351931dfaf495cd8a9791fd69ea561b04f2c468aa950a194512331d8`, 88,772 bytes.
- Canonical `policy/Decision.java`: SHA-256 `8d8e1ab6a624b9c1983f0ee2c057e34e1b36ed56a227b2dcae2637311589356d`, 103 bytes.
- `CompiledPolicySpec.java`: SHA-256 `1d7a155321f497b383ba9ab1ebec95c33c08fd9c3ca23c8437d23ffc324ebb69`, 187,193 bytes.
- Deleted legacy path: `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/Decision.java`.
- Last verified result: focused JavaSpec 1/1, complete subject 31/31, complete domain 98/98 with pending 0, clean Maven module 98/98, one canonical compiled Decision class, canonical accessor signature, and clean final RefactorKit diagnostics.
- Last RED: after the top-level move, `CompiledPolicy.Decision` could not be converted to `domain.policy.Decision`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`; no SFT candidate emitted.

## Unresolved work

1. `bdd-java-planner` owns correction of the four current `AGENTS.md` contract failures reported by the installed validator: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement gate.
2. Planner must decide whether the temporary byte-identical specification suspension around the RefactorKit move requires a clean rerun. Dataset history must not be rewritten to hide it.
3. Planner must confirm that the current clarified slice excludes the unrelated `NextSchemaCapabilityCompleteness.Decision`; a literal repository-wide simple-name interpretation would require a separately approved behavior.
4. `story-driven` owns the 33 downstream stale references across 31 non-domain files and consumer compilation.
5. The capture framework omitted the untracked canonical file from the seal-bound patch; the complete bounded patch reconstructs the exact tree, but the framework gap remains disclosed.
6. Independent dataset-curator review is not permitted until a mechanically valid candidate is separately derived after the blockers are resolved.

## Next permitted action

The parent resolves the project-policy gate and the two semantic/trajectory review decisions. If a clean rerun is required, delegate it to `spec-driven` from the original clean base; do not alter this immutable raw record. Otherwise re-delegate this exact raw/seal/bounded-patch evidence to `dataset-writer` for a fresh candidate-derivation run. Product or specification repair is never performed by `dataset-writer`.
