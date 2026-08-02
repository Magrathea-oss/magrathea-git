# Evidence summary — CompiledPolicy canonical lifecycle-abandon contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 behavior. Canonical top-level `domain.lifecycle` lifecycle-abandon declaration, facts, authorization, effect plan, explanation, ancestry, gate, commit disposition, pull-request disposition, ref scope, ref-delete effect, ref result, state transition, and shared `LifecycleState` replace 14 `CompiledPolicy` shadows. One new JavaSpec example verifies exact expected-ID source deletion, ACTIVE-to-ABANDONED transition, canonical diagnostics and explanation, stale-source fail-closed behavior, semantic identity, and all 14 shadow absences.

`LifecycleOperation`, `LifecycleInstanceMapping`, and `SourceDisposition` were already canonical and remain unchanged. Nested `CompiledPolicy.LifecycleInstance` is intentionally retained: the canonical abandonment facts and transition use a validated instance `String`, while excluded completion/support roots still own the nested instance type.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `c2c90867cb5122701756e0ea16f54e63e9c932a493e23b6b2bfd6652eefade38` | 4,692,097 |
| `metadata.json` | `35e2b88524c774832d73e1fe3d19cfba160d4cd74ed91ad0ccd2524340d4ad4c` | 2,305 |
| `seal.json` | `8eec5ffe76743ad4997564aaa6d889888ed8e6d03f0d2d2aed1a77b70088b404` | 3,377 |
| authentic `sealed-worktree.patch` | `261a3cc1ded5ab4fdb203888250dff6c060089e5261a7e05a2028be30b73f232` | 49,573 |
| `bounded-behavior.patch` | `261a3cc1ded5ab4fdb203888250dff6c060089e5261a7e05a2028be30b73f232` | 49,573 |

The 748-event hash chain terminates at `09d69ca4052f66bde5a957d223d45a6430fb25b75d3fd53765464496e125ce10`. All 123 structured calls have unique starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Arguments, names, content, details, and error flags match exactly.

## Chronology

1. Sequence 50 records a clean worktree. A root-relative fingerprint attempt exits 127 without writes; the corrected module-scoped sequence 68 records launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b` before baseline.
2. `CompiledPolicy`, `CompiledPolicySpec`, all 13 canonical `LifecycleAbandon*` types, `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, `LifecycleInstanceMapping`, and `SourceDisposition` already exist in the initial tree. This is an existing-subject continuation, so `javaspec describe` and `javaspec run --generate` are correctly not repeated.
3. Broad read-only searches are narrowed to the domain module. RefactorKit later resolves canonical references; one nested-symbol definition form exits 1 without writes.
4. The selected pre-existing lifecycle-abandon baseline passes 1/1 and complete `CompiledPolicySpec` passes 41/41.
5. An all-domain invocation without constructor-policy preservation reaches an interactive stop and exits 1 without production writes. The corrected Java 21 preserve-policy baseline passes 108/108. The Maven domain baseline exits 0, and sequence 386 confirms the worktree remains clean.
6. Sequence 392 binds base commit `5e5a5b3a7ca72f6ed54cf0a113a458ac1fa00a39` and tree `71f4961a6d8178cb743093ee9617f89ddbf65656`. Sequence 416 binds all six eventual changed-path preimages.
7. An exploratory hash probe first uses an unrelated abandonment operation. Before editing, the exact approved `abandon-feature` probe captures `sha256:4884210dd722fdccfccba7ccc22eef0c5733ae868b62d510183bb20948f69004`.
8. Sequence 420 adds exactly one 123-line JavaSpec example. Sequence 428 proves only `CompiledPolicySpec.java` changed before RED.
9. Sequence 434 establishes meaningful structural RED: canonical `LifecycleAbandonDeclaration` cannot satisfy the nested declaration list and canonical `LifecycleAbandonFacts` cannot satisfy the nested authorization signature.
10. Read-only RefactorKit discovery follows RED. Production changes begin only at sequence 474. Bounded edits migrate `CompiledPolicy`, its compiler, semantic normalizer, validators, `LifecycleAbandonPolicy`, and specification references to the existing top-level contract while removing 13 nested abandonment types and nested `LifecycleState`.
11. The first focused GREEN passes 1/1 at sequence 548.
12. A six-path organize-imports request previews actual changes in four files. The STRUCTURAL preview is inspected, then explicitly applied once as transaction `transaction-91d280f0-5951-49e6-91a3-8b814aa54889`. The authentic final patch bounds the retained result.
13. After the transaction, focused JavaSpec passes 1/1, complete `CompiledPolicySpec` passes 42/42, all domain JavaSpec examples pass 109/109, and Maven domain verification exits 0.
14. Module-wide RefactorKit diagnostics report 388 JavaSpec test-support classpath errors. The authoritative production-source diagnostic scope reports `No diagnostics`.
15. The first class-artifact search honestly finds stale pre-edit nested abandonment/state classes. The agent removes only `target/javaspec-classes`, performs a fresh focused compile, and proves all removed shadow artifacts absent.
16. Final broad verification is repeated after the fresh compile: focused 1/1, `CompiledPolicySpec` 42/42, all domain 109/109, clean Maven domain exit 0, and removed shadow artifacts still absent.
17. Final domain searches contain no `CompiledPolicy.LifecycleAbandon*` or `CompiledPolicy.LifecycleState` references. Exactly 13 stale imports across five story-owned downstream files are disclosed. Two separate nested `LifecycleInstance` imports are correctly excluded from that count.
18. Temporary `.refactorkit` transaction metadata is disclosed and removed. Sequence 698 confirms exactly six modified tracked Java paths. Sequence 704 records 239 insertions and 265 deletions with a clean whitespace check; sequence 710 binds all six postimages.
19. Static base/final comparison finds 41 pre-existing and 42 final `it_` methods, exactly one addition, no removal, and no removed assertion call. All 18 canonical/exclusion sources are byte-for-byte unchanged.
20. Sequence 722 records final worktree tree `b34441eab7d9bdbfb3e5b72799a95e6c31e399bc` and patch SHA-256 `261a3cc1ded5ab4fdb203888250dff6c060089e5261a7e05a2028be30b73f232`. Sequence 728 confirms wiki actions did not alter project scope. The final handoff binds provenance, behavior, RED/GREEN, exclusions, hashes, transaction, downstream references, patch, and tree; the process exits 0 and the harness completes the seal.

## Scope and patch binding

Exactly six pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyValidators.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/LifecycleAbandonPolicy.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final worktree tree. Static replay gives 239 insertions and 265 deletions. No application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, prior dataset artifact, compatibility alias, or unrelated lifecycle family changed.

Canonical-source stability covers all 13 `LifecycleAbandon*` types plus `LifecycleState`, `LifecycleInstance`, `LifecycleOperation`, `LifecycleInstanceMapping`, and `SourceDisposition`. All 18 files are byte-for-byte unchanged between base and final trees.

## Explicit exclusion

The final `CompiledPolicy` still declares nested `LifecycleInstance` and no longer declares nested `LifecycleState`. Canonical abandonment facts and transitions carry the validated lifecycle instance segment as `String`, so `LifecycleInstance` is outside this behavior. Its top-level source and retained nested declaration are unchanged. Completion, start, and support roots are not removed or behaviorally edited by this episode.

## Downstream boundary

Exactly 13 stale imports remain across five story-owned Java files:

- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/LifecycleAbandonAcceptanceHarness.java`: `LifecycleAbandonAncestry`, `LifecycleAbandonCommitDisposition`, `LifecycleAbandonGate`, `LifecycleAbandonPullRequestDisposition`, `LifecycleAbandonRefScope`, `LifecycleState`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFields.java`: `LifecycleAbandonDeclaration`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/AbandonLifecycleCommand.java`: `LifecycleState`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/AbandonLifecycleUseCase.java`: `LifecycleAbandonAuthorization`, `LifecycleAbandonFacts`, `LifecycleAbandonRefResult`, `LifecycleState`
- `repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/StrictNextSchemaYamlParser.java`: `LifecycleAbandonDeclaration`

`AbandonLifecycleCommand` and `LifecycleAbandonAcceptanceHarness` each also import retained nested `LifecycleInstance`; those imports are not stale and are excluded from the count. This pure-domain episode does not claim downstream compilation, acceptance behavior, persistence/YAML round trips, or reactor-wide completion.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may select and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and four harness full-output trailers by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
