# Evidence summary — CompiledPolicy canonical tag-signing contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive ADR-0016 pure-domain vocabulary behavior. Canonical top-level `domain.signing` `TagSigningMode`, `TagSigningFacts`, `TagEvidencePayload`, `TagDecisionEvidence`, and `TagSigningAuthorization` values now flow through `CompiledPolicy` construction, snapshots, semantic normalization, and tag-signing authorization. All five corresponding `CompiledPolicy` shadows are removed without aliases.

Exactly one new JavaSpec example pins canonical class identity, UNSIGNED and SIGNED_REQUIRED semantic hashes, provider/trust evidence, trust-version normalization, payload values, UNSIGNED allow, missing-provider denial, no-downgrade denial, and shadow absence. All 44 pre-existing examples remain byte-identical. This is vocabulary consolidation only: it does not implement a signing backend, signature exchange, key custody, trust administration, provider administration, application/infrastructure orchestration, or acceptance behavior, and it does not promote REQ-GOV-034.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `12a9ebf1787590a6e0a2eb392a261b81a389d1dd8d18a8e7b9ee5b1c6a6b81d9` | 3,051,347 |
| `metadata.json` | `13ae67345eaa58768e1f6b3aa4765fa1619405d81cd00125c3acbec07765f7f3` | 1,900 |
| `seal.json` | `a360627bac273aacbfe7e1769facc85adea4e6af4b82392d2d2f8d450d4c7b6c` | 2,956 |
| authentic `sealed-worktree.patch` | `8562456bed8ef1c7a7cbdd508a73e53bbd00f1624c0da3baa32b3677251319a6` | 17,177 |
| `bounded-behavior.patch` | `8562456bed8ef1c7a7cbdd508a73e53bbd00f1624c0da3baa32b3677251319a6` | 17,177 |

The 706-event chain terminates at `fdbd7bfa68529488287913eecc37e8403e967e99ce96fed4495dd94a9562f547`. All 117 structured calls have unique assistant calls, starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Tool names, bounded arguments, content, details, and error flags match.

The six error-flagged tool results are retained and explained: the first subject baseline passes 44/44 but cannot write a missing report directory; the required RED fails compilation; an absence search returns `rg` exit 1; two direct all-domain runner attempts stop on profile/constructor-policy boundaries without writes; and module-wide diagnostics expose test-support classpath errors before corrected production-only diagnostics pass.

## Chronology

1. Sequence 19 records a clean worktree at commit `8613768919b4210296bcb4cb3236c474808f084c` and tree `b2c5881f2bd3afe8b9b3ff09a64041dc88609d73`. Sequence 31 records launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b` before baseline.
2. `CompiledPolicy`, `CompiledPolicySpec`, `TagSigningPolicy`, and all five canonical signing sources already exist in the initial tree. This is an existing-subject continuation; `javaspec describe` and `javaspec run --generate` are correctly not repeated.
3. Discovery reads ADR-0016, the canonical sources, affected production code, accumulated `CompiledPolicySpec`, and the pre-existing REQ-GOV-034 analysis. Broad discovery is read-only.
4. The first complete-subject baseline executes all 44 examples successfully but exits 70 only because `target/javaspec-reports` does not yet exist. The immediate corrected command passes `CompiledPolicySpec` 44/44. Maven domain exits 0, and sequence 241 confirms the worktree remains clean. The quiet Maven baseline does not expose a total, so no unstated baseline count is inferred.
5. Sequence 259 binds all five eventual changed-path preimages and all five canonical-source hashes. Sequence 265 probes the pre-edit semantic hashes: UNSIGNED is `sha256:db6f6897f181d30c224b89608bfdc2a2f3905cf4d5b1f9548e9b38d60fb8e92b`; SIGNED_REQUIRED is `sha256:67451422ca10dc964172f84c0430dcb453220a9c1f7c6649d930423317d95743`.
6. Sequence 271 adds exactly one JavaSpec method. Sequence 283 proves only `CompiledPolicySpec.java` changed before RED, with a 94-line insertion.
7. Sequence 295 establishes meaningful structural RED: five canonical-to-nested compilation incompatibilities prevent example execution. Canonical `TagSigningMode` cannot satisfy nested construction, canonical `TagSigningFacts` cannot satisfy nested authorization, and the failures cover signed, missing-provider, and downgrade paths.
8. RefactorKit inspection follows RED. Nested symbol forms are not indexed as references, while the symbol inventory exposes the canonical signing records and existing authorization methods. Production editing starts only at sequence 325.
9. Bounded edits remove the five nested declarations from `CompiledPolicy`, migrate compiler and semantic-field mode references, migrate `TagSigningPolicy` facts/mode/evidence/authorization imports, and migrate accumulated specification imports. The five canonical source files remain untouched.
10. A broad three-file organize-imports preview is captured, inspected, and rejected without apply because it proposes broad accumulated specification import ordering. The compiler import change is separately previewed and applied as `transaction-4c05a309-1833-4b0a-a71c-f9c5feeb1d33`.
11. The first focused GREEN passes 1/1. `TagSigningPolicy` import ordering is then separately previewed and applied as `transaction-67fb8c88-f396-4666-af3a-f656425ccc67`.
12. After every retained edit, focused JavaSpec passes 1/1 and complete `CompiledPolicySpec` passes 45/45.
13. An unprofiled all-domain JavaSpec invocation stops because Java 8 cannot represent record subjects. Its Java 21 retry stops at a constructor-update prompt and explicitly reports `No production files were written`. Neither is claimed as GREEN. Maven then compiles the module under release 21 and passes all 112 domain JavaSpec tests with zero failures, errors, or skips and `BUILD SUCCESS`.
14. Module-wide RefactorKit diagnostics expose generated JavaSpec support/classpath errors in test sources. The corrected production-source command reports `No diagnostics`.
15. Final static checks report no stale nested signing reference inside the domain, exactly five changed tracked Java paths, `109 insertions(+), 73 deletions(-)`, clean `git diff --check`, and no temporary RefactorKit artifact.
16. Sequence 637 records a provider WebSocket transport failure after the full final diff was already observed. The runtime restarts the same agent loop at sequence 639; no tool action or source mutation is missing.
17. The resumed loop records exactly 14 stale nested imports across eight story-owned downstream files, all five final changed-file hashes, and patch SHA-256 `8562456b...`.
18. A final ignored JavaSpec JSON report records the selected example as 1/1 passed and has SHA-256 `83e451ba40816bc6617946455806d0b66f4e119b6abde93fc70422fb5a399f01`.
19. The process exits 0 and the harness completes the seal.

## Patch and tree binding

Exactly five pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/TagSigningPolicy.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The seal's `finalGit.tree` is the unchanged HEAD tree because the implementation is uncommitted; it is not a dirty-worktree snapshot. Applying the complete authentic seal patch to the sealed base tree in a temporary index yields exact worktree tree `bcaf98272b29ebdc1b753ded82217f7fbbb8e39d`. `git diff --binary` from the base tree to that tree is byte-identical to the 17,177-byte authentic patch.

No canonical signing source, downstream, documentation, Gherkin, Maven configuration, existing dataset artifact, compatibility alias, signing backend, trust administration, or unrelated domain family changed.

## Canonical-source and specification boundaries

The five canonical top-level sources are unchanged:

| Type | SHA-256 | Bytes |
|---|---|---:|
| `TagSigningMode` | `fc31bc1a05e9a8d86395f98a5d198e65ac8fd8724c7fb83677203f0119b751b1` | 132 |
| `TagSigningFacts` | `313142cf597bd418da4292f7bb49773141ab085a9716993a370df277b9668a84` | 292 |
| `TagEvidencePayload` | `fae3708eaaa26c568200f7d5dbcdee1658d50673b2186824915d136b79ee4e05` | 866 |
| `TagDecisionEvidence` | `2425449961999da0b710b47892b1a36e497e906d604f71be6e07ece21f28da6e` | 916 |
| `TagSigningAuthorization` | `33c0bb4e85215de765460b1facacbdb8fc7995867114c5248994398a4bbea12c` | 956 |

Static normalization proves:

- `CompiledPolicy` is unchanged outside canonical imports and the exact five-shadow block removal;
- `CompiledPolicyCompiler` is body-identical after import normalization;
- `CompiledPolicySemanticFields` is body-identical after import and `CompiledPolicy.TagSigningMode` qualifier normalization;
- `TagSigningPolicy` is body-identical after import normalization;
- baseline/final specification method counts are 44/45;
- exactly `it_authorizes_tag_signing_through_the_single_canonical_top_level_contract` was added;
- no method was removed;
- all 44 pre-existing method bodies are byte-identical;
- `shouldEqual` calls increase from 354 to 364.

## REQ-GOV-034 boundary

The authoritative feature retains eight REQ-GOV-034 scenarios, each still tagged `@not-implemented`. The new domain example proves only the bounded canonical vocabulary and the already-present pure decision semantics. It does not establish publication, repository binding, transition preflight, backend integration, real signature production/verification, current signer authorization, key custody, network/trust behavior, credential secrecy, application orchestration, infrastructure persistence, or acceptance behavior. REQ-GOV-034 is therefore not promoted.

## Downstream boundary

Exactly 14 stale nested-type imports remain across eight story-owned files:

- two in `acceptance-tests/.../TagSigningSteps.java`;
- four in `EvaluateTagSigningUseCase.java`;
- one in `TagSigningCommand.java`;
- two in `TagSigningReceipt.java`;
- two in `SqliteTagSigningStore.java`;
- one in `LoadCurrentTagSigningStatePort.java`;
- one in `TagSigningCompletion.java`;
- one in `TagSigningIntent.java`.

Dataset-writer made no downstream edits and claims no reactor-wide, acceptance, persistence, signing-provider, or adapter completion. Those imports require a separate story-driven migration without compatibility aliases.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may select and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence intentionally retains private machine paths and two unique harness full-output trailers; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
