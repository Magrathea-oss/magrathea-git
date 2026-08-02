# Evidence summary — CompiledPolicy canonical generic lifecycle-transition contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 behavior. Canonical top-level `domain.lifecycle` operation, source class, declaration, facts, authorization, effect plan, transition effect, source disposition, and instance-mapping leaves replace nine `CompiledPolicy` shadows. A neutral `promote-change` / `change` / `trunk` transition preserves origin, approval, check, strategy, source-disposition, source-delete, atomicity, and semantic-hash behavior. Exactly one new JavaSpec example verifies the generic authorization/effect flow and all nine shadow absences. Pre-existing completion construction continues to exercise canonical `LifecycleInstanceMapping`; completion, start, abandon, and support contract roots remain present and excluded.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `c8b221ae5d45b3e505b15769e29cd1d491456c6fd084573bb44c6e605c40d5b5` | 3,918,729 |
| `metadata.json` | `48eede3b454d1ab10a3ae92fd514e2136ad5431b3113e9c4424614e949e9f719` | 2,526 |
| `seal.json` | `d81ff1b9a05da44165774e29e38af86857e2eb61de10c052a487cc500c4ede7e` | 4,258 |
| authentic `sealed-worktree.patch` | `2a06935dce6f174ef5fee6a19ee8fe5f13b8617a2aaf3b370859c6e3012dabbd` | 39,835 |
| `bounded-behavior.patch` | `2a06935dce6f174ef5fee6a19ee8fe5f13b8617a2aaf3b370859c6e3012dabbd` | 39,835 |

The 1,091-event hash chain terminates at `91d821c99e00767f77d7252b668c6ff62537481da2007e63061982fa66444d3f`. All 180 structured calls have matching starts, ends, standalone complete tool-result messages, and turn-end copies with exact names, bounded arguments, content, details, error state, and chronology.

## Chronology

1. Sequence 27 records a clean worktree at commit `288df316101b60606597d814082283b0eec50172` and tree `8a47a2d37ce217a9911784335234c2711ed09c4e`.
2. Sequence 39 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. `CompiledPolicy`, its specification, all nine canonical generic/shared lifecycle leaves, `LifecycleSourceDeleteIntent`, and `AtomicityRequirement` exist in the initial tree. This is a continuation slice, so `javaspec describe` and `javaspec run --generate` are correctly not repeated.
4. One wrong-working-directory launcher command exits 127 without writes. The corrected selected lifecycle baseline passes 1/1, complete `CompiledPolicySpec` passes 39/39, and the configured Maven domain baseline exits 0.
5. Before editing, the nested-vocabulary semantic probe records `sha256:969120428d549abf551e81924bd3e7cf92914d02b7ff359c0547aa2140c6489e`. Sequence 471 binds every eventual changed-path preimage and every canonical-source hash; sequence 477 confirms the worktree remains clean.
6. Sequence 489 adds exactly one 88-line JavaSpec example. Sequence 501 proves that only `CompiledPolicySpec.java` changed before RED.
7. Sequence 519 establishes meaningful structural RED: canonical `LifecycleTransitionDeclaration` cannot satisfy the nested declaration list, and canonical `LifecycleFacts` cannot satisfy the nested authorization signature. Compilation stops before example execution, so the requested RED report is absent; complete diagnostics remain sealed.
8. Production changes begin only after RED. `CompiledPolicy`, its compiler, semantic normalizer, and `LifecycleTransitionPolicy` migrate to canonical top-level leaves, and all nine nested shadows are removed.
9. `SupportFinishPolicy` changes only its shared `SourceDisposition` import. `LifecycleCompletionDeclaration` and `LifecycleCompletionDeclarations` change only shared `LifecycleInstanceMapping` / `SourceDisposition` references. Static inspection proves that all completion, start, abandon, and support roots remain present.
10. Existing `CompiledPolicySpec` references migrate to canonical leaves. No pre-existing example is removed.
11. The first focused GREEN passes 1/1. A wrong-root RefactorKit command exits 1 without writes; the corrected 20-occurrence local rename is previewed and explicitly applied as transaction `transaction-de14bb07-d6d8-415c-a04d-e53582a2323b`.
12. After the retained transaction, focused JavaSpec passes 1/1 and complete `CompiledPolicySpec` passes 40/40.
13. A default Java 8 all-domain attempt exits 64. A Java 21 interactive constructor-policy attempt exits 1 and explicitly reports that no production files were written. The corrected Java 21 preserve-policy command passes all 107 domain examples.
14. Maven domain verification passes 107 tests with zero failures, errors, or skips. Module-wide RefactorKit diagnostics report 388 JavaSpec test-support classpath errors; narrowed production-source diagnostics report `No diagnostics`.
15. Static report comparison proves all 39 pre-existing `CompiledPolicy` examples retain `PASSED` and exactly one new `PASSED` example was added. The canonical semantic probe reproduces the exact baseline hash.
16. A zero-context added-line scan exposes a pre-existing `feature/nav` literal re-added by broad reference migration. A bounded expectation cleanup replaces the duplicated constants with the explicitly constructed facts fields. A second final scan finds no added Git Flow literal.
17. Two line wraps follow the initial GREEN. Final verification is then repeated: focused 1/1, `CompiledPolicySpec` 40/40, all-domain 107/107, Maven 107/107, production diagnostics clean, all baseline examples preserved, and `git diff --check` clean.
18. Final status contains exactly eight modified tracked Java paths and no untracked implementation path. All postimage hashes are sealed.
19. The nine canonical contract source files, `LifecycleSourceDeleteIntent`, and `bootstrap.AtomicityRequirement` remain byte-for-byte unchanged from the base tree.
20. Temporary-index capture binds exact worktree tree `56c90544eec7b3a8370d21b39bff69c2c9a53117`. `git diff --binary` from the base commit to that tree is byte-identical to the authentic patch and has SHA-256 `2a06935d...`.

## Scope and patch binding

Exactly eight pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/LifecycleTransitionPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/SupportFinishPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/LifecycleCompletionDeclaration.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/LifecycleCompletionDeclarations.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final worktree tree. Static base/final inspection confirms 39 pre-existing and 40 final `it_` methods, exactly one addition, no removal, canonical lifecycle imports throughout the affected domain paths, and absence of all nine nested declarations.

Canonical source stability covers:

- `LifecycleTransitionDeclaration`
- `LifecycleSourceClass`
- `LifecycleInstanceMapping`
- `LifecycleFacts`
- `LifecycleAuthorization`
- `LifecycleEffectPlan`
- `LifecycleTransitionEffect`
- `SourceDisposition`
- `LifecycleOperation`
- `LifecycleSourceDeleteIntent`
- `bootstrap.AtomicityRequirement`

No application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, prior dataset input, compatibility alias, or unrelated root declaration changed.

## Explicit exclusions

The final `CompiledPolicy` still declares all captured completion, start, abandon, and support roots. In particular, completion/start/abandon/support declaration, facts, authorization, and effect-plan roots remain; nested `LifecycleSourceDeleteIntent` and `AtomicityRequirement` also remain. The completion/support files in the patch are mechanically required consumers of the removed shared `LifecycleInstanceMapping` and `SourceDisposition` shadows, not separate root migrations.

## Downstream boundary

Exactly 56 stale nested imports remain across 30 story-owned Java files:

- `LifecycleTransitionDeclaration`: 2 references / 2 files
- `LifecycleSourceClass`: 5 / 5
- `LifecycleInstanceMapping`: 8 / 8
- `LifecycleFacts`: 1 / 1
- `LifecycleAuthorization`: 0 / 0
- `LifecycleEffectPlan`: 0 / 0
- `LifecycleTransitionEffect`: 0 / 0
- `SourceDisposition`: 27 / 27
- `LifecycleOperation`: 13 / 13

They remain intentionally unchanged. This pure-domain episode does not claim downstream compilation, acceptance behavior, persistence/YAML round trips, or reactor-wide completion.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and two harness truncation-trailer messages by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
