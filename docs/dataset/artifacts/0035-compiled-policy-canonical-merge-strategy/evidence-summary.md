# Evidence summary — CompiledPolicy canonical MergeStrategy

- Episode: `0035-compiled-policy-canonical-merge-strategy`
- Trace: `7310711f-6890-4b0f-96ff-de1789119642`
- Capture: `RAW_EVENT_STREAM`, 605 sealed events
- Requirement slice: `ADR-0016-COMPILED-POLICY-CANONICAL-MERGE-STRATEGY`
- Subject: `works.magrathea.git.repository.governance.domain.CompiledPolicy`

## Provenance

The trajectory started from a clean worktree at commit `fa1a3d36f73b6dd3a376afc7e119cfc46ecd292c` and tree `f45a0028d9b06d5861c0344c916a1de8f19933a5`. The implementation contract is `bdd-java-spec-driven-v9`; trajectory metadata records capture-agent prompt `bdd-java-spec-driven-v11`. The workflow tool-registry fingerprint is `e173ee8606117faa8c98e39f2a851f2206b1505f9e1b60cb68e039bd33ad057d`.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-3790931` and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`. One wrong-working-directory call and two profile/constructor-policy corrections failed without production writes. The corrected pre-edit baseline passed `CompiledPolicySpec` 31/31, all domain JavaSpecs 98/98 with zero pending, and the configured Maven module tests.

`CompiledPolicy`, `CompiledPolicySpec`, and the canonical top-level `domain.merge.MergeStrategy` already existed, so this is a continuation slice. Repeating `javaspec describe` or `javaspec run --generate` was neither required nor performed.

## RED / GREEN chronology

Exactly one JavaSpec example was added: `it_exposes_merge_semantics_through_one_canonical_top_level_type`. It passes the canonical top-level merge value through a pull-request merge declaration and facts, assigns the authorized effect output to the same canonical type, and reflects over `CompiledPolicy` to prove no nested `MergeStrategy` remains.

- Pre-RED scope: only `CompiledPolicySpec.java` differed from the clean base.
- Selected RED: exit 1 with three compile-time type incompatibilities between `domain.merge.MergeStrategy` and `CompiledPolicy.MergeStrategy` at declaration, facts, and effect-output boundaries.
- RefactorKit safe-delete and a qualified local rename refused without writes because the nested type was not indexed and the qualified target was not a valid local identifier. No force was used.
- Smallest coherent GREEN: import canonical `domain.merge.MergeStrategy` in `CompiledPolicy`, remove only its nested shadow, migrate `SupportFinishPolicy`, and replace the stale specification import/qualified names. No enum constant or merge rule changed.
- RefactorKit import normalization was previewed/applied as a no-op. A broad format preview was deliberately not applied. After GREEN, a four-occurrence local variable rename was previewed/applied and verified.
- Focused JavaSpec: 1/1 passed before and after the refactor.
- Complete `CompiledPolicySpec`: 32/32 passed before and after the refactor.
- Maven module: 99 tests, 0 failures, 0 errors, 0 skipped; final quiet rerun exited 0.
- Final RefactorKit diagnostics: no diagnostics.
- `git diff --check`: passed.

## Scope and replay

Exactly three pure-domain paths changed:

1. `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
2. `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/SupportFinishPolicy.java`
3. `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The seal-bound patch is complete and byte-identical to `bounded-behavior.patch`, SHA-256 `43c740c3c23dc96c6e135bfbf82a1b10ec0a1b117d797500dfce5e101b2f19ee`. Applying it to the base in an isolated clone reconstructs exact tree `9a1213da10f495c00d010cb74d13a523ceefbd6c` and all final hashes.

The canonical enum file is unchanged at SHA-256 `a91ad3b9c80684303b501b38f85e5e473613c68c4d5a435363296d7b93771654`; values remain `MERGE_COMMIT`, `SQUASH`, `REBASE`, and `FAST_FORWARD_ONLY`.

Thirty-one stale imports remain in non-domain application, repository-application, infrastructure, and acceptance files. They are explicitly handed to `story-driven`; downstream reactor compilation is not claimed by this domain-only episode.

## Dataset status

The immutable raw episode is accepted as `BEHAVIOR_VERIFIED` javaspec evidence. No `*.messages.json` candidate is emitted because the installed agent-contract validator currently fails four parent-owned `AGENTS.md` checks: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement. This policy blocker does not require a clean spec-driven rerun; after parent correction, the same immutable raw episode may be re-delegated for fresh candidate derivation and then independent dataset-curator review. No reward, RL sidecar, preference artifact, evaluation case, or final curation approval was emitted.
