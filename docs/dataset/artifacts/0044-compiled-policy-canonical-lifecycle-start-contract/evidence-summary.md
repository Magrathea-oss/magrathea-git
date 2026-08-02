# Evidence summary — CompiledPolicy canonical lifecycle-start contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 behavior. Canonical top-level `domain.lifecycle` lifecycle-start declaration, facts, authorization, effect plan, ref-create effect, snapshot plan, ref expectation, review gate, and active-instance maximum replace nine `CompiledPolicy` shadows. One new JavaSpec example verifies the exact one-ref-create/ACTIVE-snapshot authorization, instance mapping, review gate, active-instance maximum, expected-zero semantics, origin facts, semantic identity, and all nine shadow absences.

`LifecycleOperation` and `LifecycleInstanceMapping` were already canonical and remain unchanged. Top-level `LifecycleState` supplies `ACTIVE` to the canonical start snapshot, while nested `CompiledPolicy.LifecycleState` remains for untouched lifecycle families. `LifecycleInstance` is not part of lifecycle-start; both its top-level source and retained nested declaration remain unchanged.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `b26744f673afa69f25ec635964ed2da30b80cc25af0cacf0c76c523da361f4d1` | 3,883,598 |
| `metadata.json` | `4357dff29ad2dd4055d906dc31e976511d63b3d15c6ff90c3499c09b22f2fdaa` | 2,412 |
| `seal.json` | `f6c76aeece5b4ba664e940f12e8809dd9e2d0ca702c86659137d71ca6ef2598b` | 3,373 |
| authentic `sealed-worktree.patch` | `a1cc0de923bd6e03b9a2ea93364e1ec10474de04ab4d1feacd7249dc7d5b7222` | 24,935 |
| `bounded-behavior.patch` | `a1cc0de923bd6e03b9a2ea93364e1ec10474de04ab4d1feacd7249dc7d5b7222` | 24,935 |

The 760-event hash chain terminates at `363c864107fcdbfa310cdfbdee883eede522545373305e0319c53ead17b12f8e`. All 125 structured calls have unique starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Arguments, names, content, and details match. Seven failed observations carry `isError: true` identically in their standalone and turn-end copies; their execution-end envelopes omit that flag but preserve the complete nonzero/ENOENT result text. This harness-envelope asymmetry is retained as a warning rather than rewritten.

## Chronology

1. Sequence 21 records a clean worktree. Sequence 27 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
2. Sequence 75 binds base commit `43ad5f6145851a64e9c87ba7e2364f7d248eccb2` and tree `5f3d8ce05a478472fc0de134bdba913b4650b401`.
3. `CompiledPolicy`, `CompiledPolicySpec`, all nine canonical lifecycle-start types, `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, and `LifecycleInstanceMapping` already exist in the initial tree. This is an existing-subject continuation, so `javaspec describe` and `javaspec run --generate` are correctly not repeated.
4. Two exploratory RefactorKit nested-symbol definition forms exit 1 without writes. Canonical top-level definition and reference discovery succeeds.
5. The selected pre-existing lifecycle-start baseline passes 1/1 and complete `CompiledPolicySpec` passes 40/40.
6. A default Java 8 all-domain invocation exits 64, then a Java 21 invocation reaches an interactive constructor-policy stop and explicitly reports that no production files were written. The authoritative Java 21 `--constructor-policy preserve` baseline passes 107/107. The configured Maven domain baseline exits 0, and sequence 417 confirms the worktree is still clean.
7. Sequence 423 binds all six eventual changed-path preimages plus all canonical and exclusion-source hashes. Sequence 429 captures the pre-edit lifecycle-start semantic hash `sha256:ac0bb62f8375294492b1640b000519dbbb0deaee5e110384237237e4507f8306`.
8. Sequence 435 adds exactly one 70-line JavaSpec example. Sequence 441 proves that only `CompiledPolicySpec.java` changed before RED.
9. Sequence 447 establishes meaningful structural RED: canonical `LifecycleStartDeclaration` cannot satisfy the nested declaration list, and canonical `LifecycleStartFacts` cannot satisfy the nested authorization parameter. Compilation stops before example execution, so the requested RED report is absent; sequence 453 records the honest ENOENT receipt.
10. Production changes begin only after RED. Bounded edits migrate `CompiledPolicy`, its compiler, semantic normalizer, validators, `LifecycleStartPolicy`, and specification references to the existing top-level contract while removing exactly nine nested start shadows.
11. A broad six-file RefactorKit organize-imports preview is rejected without writes. A scoped one-file JDT-binding preview is inspected, then explicitly applied as transaction `transaction-4b9264f3-5bd1-43a8-af8a-3b7b6c15ec16`. Static patch comparison shows the retained transaction removes two proven-unused imports from `CompiledPolicy.java`; temporary `.refactorkit` transaction files are later removed before sealing.
12. Final domain searches find no nested lifecycle-start references or declarations in domain production/specification sources.
13. The first selected GREEN passes 1/1; complete `CompiledPolicySpec` passes 41/41; all domain JavaSpec examples pass 108/108; Maven domain verification exits 0.
14. Module-wide RefactorKit diagnostics report 388 unrelated JavaSpec test-support classpath errors. The authoritative production-source diagnostic scope reports `No diagnostics`.
15. The exact source patch is inspected, and seven stale imports across four story-owned downstream files are disclosed without modification.
16. A clean Maven domain test exits 0, no stale `CompiledPolicy$LifecycleStart*.class` files remain, and final JavaSpec verification is repeated: selected 1/1, `CompiledPolicySpec` 41/41, and all domain 108/108 with zero failed, broken, skipped, or pending examples.
17. Sequence 675 binds all six postimages and proves all 13 canonical/exclusion sources remain byte-for-byte unchanged. Static base/final comparison finds 40 pre-existing and 41 final `it_` methods, exactly one addition, and no removal.
18. Final `javap` evidence shows canonical lifecycle-start types in the factories, snapshot, and authorization signatures. Sequence 729 records the authentic patch hash, sequence 747 records final worktree tree `5fc60d2799b7e32fd1f46f041e98677fb7a858da`, and sequence 753 confirms exactly six modified tracked Java paths with a clean whitespace check.
19. The final handoff binds prompt versions, JavaSpec provenance, behavior, RED/GREEN evidence, hashes, exclusions, transaction, downstream references, patch, and tree. The process exits 0 and the harness completes the seal.

## Scope and patch binding

Exactly six pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyValidators.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/LifecycleStartPolicy.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final worktree tree. Static replay gives 99 insertions and 148 deletions. No application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, prior dataset artifact, compatibility alias, or unrelated lifecycle family changed.

Canonical source stability covers the nine lifecycle-start contract types plus `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, and `LifecycleInstanceMapping`. All 13 files are byte-for-byte unchanged between base and final trees.

## Explicit exclusions

The final `CompiledPolicy` still declares nested `LifecycleState` and nested `LifecycleInstance`. They are not in the nine-shadow removal set. Top-level `LifecycleState.java` and `LifecycleInstance.java` are also unchanged. The only existing-example migration involving state points lifecycle-start snapshot construction at the canonical top-level `LifecycleState.ACTIVE`; no abandonment, completion, support, or generic-transition root is removed or behaviorally edited.

## Downstream boundary

Exactly seven stale imports remain across four story-owned Java files:

- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/LifecycleStartAcceptanceHarness.java`: `LifecycleStartActiveInstanceMaximum`, `LifecycleStartReviewGate`
- `repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/StrictNextSchemaYamlParser.java`: `LifecycleStartDeclaration`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFields.java`: `LifecycleStartDeclaration`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/StartLifecycleUseCase.java`: `LifecycleStartAuthorization`, `LifecycleStartFacts`, `LifecycleStartRefExpectation`

They remain intentionally unchanged. This pure-domain episode does not claim downstream compilation, acceptance behavior, persistence/YAML round trips, or reactor-wide completion.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and three harness-truncated tool observations by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
