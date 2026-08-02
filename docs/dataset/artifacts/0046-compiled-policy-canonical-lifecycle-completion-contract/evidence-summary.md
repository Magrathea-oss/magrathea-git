# Evidence summary — CompiledPolicy canonical lifecycle-completion contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 behavior. Canonical top-level `domain.lifecycle` lifecycle-completion declaration and complete facts produce an ordered development integration, production integration, unsigned annotated tag, and expected-source deletion under required atomicity, with deterministic explanation and unchanged gates and object IDs. Twenty-three `CompiledPolicy` shadows are removed. One new JavaSpec example verifies the complete canonical contract, preserved semantic identity, exact effects, and shadow absence.

REQ-GOV-015 and REQ-GOV-016 remain covered by their two pre-existing JavaSpec examples. Support-finish and the partial lifecycle-completion interaction contract were not promoted: their roots and behavior bodies remain unchanged, with only mechanically required shared-type/import migration.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `7bde78646112907051fe526b1624adf1ac97753a8ac677c33de89d5fc780b24c` | 4,905,022 |
| `metadata.json` | `ab3bb091a242147a6feee90b3d8735ff17354c017b8a87f4d406707521fc2644` | 2,706 |
| `seal.json` | `6b24c777eb7a003495dd7f331bf038e000bbd9f4d92d371dd4773345f16ce5c9` | 5,061 |
| authentic `sealed-worktree.patch` | `41ed02c97a53b5febfa1eff5da1181f1419b410ac16d43a3bcf9bda4886c2d14` | 64,277 |
| `bounded-behavior.patch` | `41ed02c97a53b5febfa1eff5da1181f1419b410ac16d43a3bcf9bda4886c2d14` | 64,277 |

The 980-event hash chain terminates at `94d2911a3285fbe55ba00fb220c6d768107c44f1614e1d33dbbbaa9a2df85844`. All 181 structured calls have unique assistant calls, starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Tool names, bounded arguments, content, and details match. Five failed execution-end envelopes omit `isError=true`; the standalone and turn-end copies preserve the exact failure text and `isError=true`.

## Chronology

1. Sequence 27 records a clean worktree at commit `e34e82c9689dc71cd8a7919c41d634848206def3` and tree `d35274a9c0778fb206094ed1c935fcffab5bad77`. Sequence 39 records launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b` before baseline.
2. `CompiledPolicy`, `CompiledPolicySpec`, all 23 canonical completion/shared target types, the canonicalization helper, and reused canonical `LifecycleOperation`, `LifecycleInstanceMapping`, `LifecycleSourceClass`, and `SourceDisposition` already exist in the initial tree. This is an existing-subject continuation; `javaspec describe` and `javaspec run --generate` are correctly not repeated.
3. Discovery reads the requirement, prior lifecycle episodes, existing canonical types, nested shadows, policy helpers, and the full specification before any edit. One broad search includes downstream and historical dataset material and is harness-bounded; it makes no writes.
4. The pre-existing compound completion example passes 1/1 and complete `CompiledPolicySpec` passes 42/42.
5. A default Java 8 all-domain invocation exits 64 because records require Java 17. A Java 21 invocation without constructor preservation reaches the constructor prompt and exits 1 without production writes. The authoritative Java 21 preserve-policy baseline passes 109/109. Maven domain baseline passes 109 tests, and sequence 318 confirms the worktree remains clean.
6. Before editing, a JShell probe captures semantic hash `sha256:c143830ce7cc4fdda66293d4eb26bdb7cb9a5c3a346860f2aa44d4c53941538b`. Sequence 396 binds all ten eventual changed-path preimages.
7. Sequence 402 adds exactly one 192-line JavaSpec method (193 inserted diff lines including layout). Sequences 408–426 prove only `CompiledPolicySpec.java` changed before RED.
8. Sequence 432 establishes meaningful structural RED: canonical `LifecycleIntegrationDeclaration` cannot satisfy nested declaration components and canonical `LifecycleCompletionFacts` cannot satisfy the nested authorization signature.
9. RefactorKit scan and reference discovery follow RED. Unsupported nested-symbol definition and safe-delete forms fail closed without writes. Production editing begins only at sequence 486.
10. Bounded edits migrate the canonical declaration/helper dependencies, remove the 23 nested declarations from `CompiledPolicy`, migrate compiler/semantic/evaluator imports, and update specification references. Non-import bodies of the eight changed support/helper consumers are identical after canonical qualifier normalization.
11. The first focused GREEN passes 1/1 at sequence 756.
12. A one-file RefactorKit organize-imports transaction is previewed, inspected, and explicitly applied as `transaction-a6e4b36e-6117-4834-9606-db528ee8d055`. The retained change only reorders exact imports in `CompiledPolicyCompiler.java`.
13. After every retained edit, focused JavaSpec passes 1/1, complete `CompiledPolicySpec` passes 43/43, all domain JavaSpec examples pass 110/110, Maven domain passes 110 tests with zero failures/errors/skips, and production RefactorKit diagnostics report `No diagnostics`.
14. Static report comparison records 42 baseline methods, 43 final methods, all 42 prior results preserved, exactly one added method, no removed method, and no changed status. Independent source comparison finds 42 pre-existing and 43 final `it_` methods, no removed assertion, and identical pre-existing method bodies after canonical qualifier normalization.
15. Final domain searches contain no stale references to any of the 23 removed `CompiledPolicy` shadows. The final `CompiledPolicy` declares none of them. The new example also verifies absence of four shared leaves already canonicalized by an earlier episode.
16. Both dry-run invocations report no pending generation/update work. They also report one skipped/non-executable example because the dry-run classloader lacks the compiled specification; these commands are generation-boundary evidence only, not behavior verification.
17. Final explicit REQ-GOV-015/016 regression verification passes 2/2. The new passing example asserts the pre-edit semantic hash, exact D2/M1 target object IDs, expected R1 source object ID, target-first/source-second parent order, exact tag, delete disposition, gates, deterministic explanation, and `AtomicityRequirement.REQUIRED`.
18. Sequence 918 records final tree `17e9909442ba991f010ead63d1706cdc0f053a3a`; sequence 924 records patch SHA-256 `41ed02c97a53b5febfa1eff5da1181f1419b410ac16d43a3bcf9bda4886c2d14`. Static Git object comparison proves the authentic patch is byte-identical to the base-commit-to-final-tree binary diff.
19. Sequence 954 confirms exactly ten modified tracked Java paths and no untracked implementation file. Wiki writes do not alter project scope; sequence 972 repeats the same ten-path status. The process exits 0 and the harness completes the seal.

## Scope and patch binding

Exactly ten pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/HotfixReintegrationPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/LifecycleCompletionPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/SupportFinishPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/TagSigningPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/LifecycleCompletionDeclaration.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/LifecycleCompletionDeclarations.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final tree. Static replay gives 283 insertions and 473 deletions. No application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, prior dataset artifact, compatibility alias, or unrelated lifecycle root changed.

## Canonical and exclusion boundaries

The newly removed shadow set contains 23 types:

`AtomicityRequirement`, `ExplanationFact`, `LifecycleAnnotatedTagIntent`, `LifecycleCompletionAuthorization`, `LifecycleCompletionDeclaration`, `LifecycleCompletionEffect`, `LifecycleCompletionEffectPlan`, `LifecycleCompletionExplanation`, `LifecycleCompletionFacts`, `LifecycleInstance`, `LifecycleIntegrationDeclaration`, `LifecycleIntegrationId`, `LifecycleIntegrationIntent`, `LifecycleIntegrationState`, `LifecycleOriginAncestry`, `LifecycleParentOrder`, `LifecycleReintegrationDeclaration`, `LifecycleReintegrationFacts`, `LifecycleReintegrationSelector`, `LifecycleSourceDeleteIntent`, `LifecycleTagDeclaration`, `LifecycleTagForm`, and `LifecycleTagSigning`.

All 23 canonical top-level source types exist in both trees. Twenty-two are byte-for-byte unchanged. `LifecycleCompletionDeclaration.java` changes only nested-to-canonical dependencies; after import removal and `CompiledPolicy.` qualifier normalization, its non-import body is identical. `LifecycleCompletionDeclarations.java` has the same normalized-body property. Reused canonical `LifecycleOperation`, `LifecycleInstanceMapping`, `LifecycleSourceClass`, and `SourceDisposition` are byte-for-byte unchanged.

Support-finish nested roots remain declared in both trees, and `SupportFinishPolicy` has an identical normalized non-import body. `LifecycleCompletionInteraction`, `LifecycleInteractionRule`, and `ReintegrationBehavior` are byte-for-byte unchanged. `CompiledPolicy.resolveHotfixFinishEffects(...)` is exactly unchanged. Therefore the partial REQ-GOV-035 interaction behavior is neither promoted nor redesigned.

## Downstream boundary

Exactly 106 stale nested-type references remain across 20 story-owned Java files. They span acceptance steps, application use cases and persistence fields, repository-application execution ports, and infrastructure adapters/validation. Dataset-writer made no downstream edits and claims no reactor-wide, acceptance, persistence, YAML, or Git-adapter completion. Those references require a separate story-driven migration without compatibility aliases.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested chronology validation only, and the installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may select and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence intentionally retains private machine paths and three harness full-output trailers; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
