# Evidence summary — CompiledPolicy cross-repository snapshot semantic identity

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: `CrossRepositoryIntegrationDeclaration` is optional immutable content of `CompiledPolicy.Snapshot`, the convenience accessor reads that snapshot, a changed behavior-affecting field changes semantic policy identity, and the former mutable/post-construction side field is absent. Exactly one new JavaSpec example covers that coherent behavior.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `bffd2a9204db3a94ffc630d5b55ecd3d6928a4568f3384ac544f3dd641c39a0b` | 3,663,484 |
| `metadata.json` | `c9d4109a32419ba39e7dc6ba5c637fb9a52a6cbe71dd3ba823d3277e9eadbab5` | 2,530 |
| `seal.json` | `18d7f797f0a5ed8ac81dff837e5ed6afcfb2226f6c5932ad40b3fe8645c82f3b` | 2,563 |
| authentic `sealed-worktree.patch` | `7edae1f4070144bc958d9890c4f1cb8e8ea5e0b3ae3c9636615f93bc67a5b95d` | 17,937 |
| `bounded-behavior.patch` | `7edae1f4070144bc958d9890c4f1cb8e8ea5e0b3ae3c9636615f93bc67a5b95d` | 17,937 |

The 575-event hash chain terminates at `65cc37df99a96f6e5cc519d5e72b9d6097f9f6d76380fd46c8b583808a2650bd`. All 94 structured calls have matching starts, ends, and complete tool-result messages with exact tool names and arguments.

## Chronology

1. Sequence 22 records a clean worktree at commit `8460a60f5c296db8dc498feb0ce4c8c895253bf6` and tree `8b2207bf71de0c4d749ab4dac9ffcf2805bb8091`.
2. Sequence 34 records the exact pre-baseline JavaSpec JAR path, launcher `1.0.0-RC4-dev-3790931`, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. Before editing, `CompiledPolicySpec` passes 33/33, the corrected authoritative Java 21 preserve-constructor domain run passes 100/100 with zero pending, Maven passes 100 tests, and Git remains clean. The earlier Java 8/profile and constructor-policy stops are retained and make no source write.
4. Sequence 247 adds exactly one example. Sequence 262 proves that only `CompiledPolicySpec.java` changed.
5. Sequence 274 establishes meaningful compilation RED: `CompiledPolicy.Snapshot` has no `crossRepositoryIntegrationDeclaration()` member. No production path has changed.
6. The first post-RED `CompiledPolicy.java` edit is rejected because one replacement is not unique. It reports no replacement success. The corrected bounded edit then removes the mutable field/assignment, adds complete constructor routing, and delegates the public accessor to snapshot.
7. Subsequent bounded edits pass the optional declaration through `CompiledPolicyCompiler` and add all declaration fields, ordered check counts, and ordered check values to semantic normalization only when the declaration is present.
8. The focused example passes 1/1, complete `CompiledPolicySpec` passes 34/34, all domain JavaSpecs pass 101/101 with zero pending, and Maven passes 101 tests.
9. RefactorKit initially lacks JavaSpec support on its analysis classpath. After the exact fingerprinted JAR is expanded into ignored `target/test-classes`, two diagnostics runs report `No diagnostics`; no product or specification file is changed by this recovery.
10. Sealed source and bytecode checks show no cross-repository side field on `CompiledPolicy`, and show a final optional field plus accessor on `Snapshot`.
11. Sequences 484–532 bind the exact four-path scope, clean diff, postimage hashes, report summaries, no diagnostics, and final tree `a27d70aebe9731b20d689d4db73bc237b0a6a968`.

## Scope and patch binding

Exactly four authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

`CrossRepositoryIntegrationDeclaration.java` is unchanged and already defensively copies its lists. The authentic seal patch is complete, byte-identical to `git diff --binary` from the initial tree to the captured final tree, and therefore also serves as the bounded behavior patch.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. The installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. This chronology itself has no specification weakening or other trace defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

## Remaining product work

Story-driven owns downstream application/infrastructure compilation and persistence/YAML snapshot-hash round-trip coverage. Broader ADR-0016 decomposition remains outside this single behavior. No reward, RL sidecar, preference artifact, evaluation case, SFT candidate, or final curation approval was emitted.
