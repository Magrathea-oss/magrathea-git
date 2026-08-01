# Evidence summary — CompiledPolicy disposable-ref snapshot semantic identity

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: `DisposableRefDeclaration` entries are canonical immutable content of `CompiledPolicy.Snapshot`, the convenience accessor and disposable-rebuild authorization read that snapshot, a changed behavior-affecting field changes semantic policy identity, and the former mutable/post-construction side field is absent. Exactly one new JavaSpec example covers that coherent behavior.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `a8a0801e3a71354ca8d6bdfed7ec0a3ede83afc34a5203028c9574b2c4b0271b` | 2,619,239 |
| `metadata.json` | `b27ad0e27a9af030b9cac090e45053ffaca5938d3d78886f3ffd07af33210b8a` | 2,299 |
| `seal.json` | `24e52aaff4bcf3d1a77746b86bb1cc6673f4eb1fe871a1350acf8d4e9e803fb7` | 2,563 |
| authentic `sealed-worktree.patch` | `2000e0b5ed237aec3ec64ef1f61bd4f0f4a7cf7411c3da9a3a46ece9c2376324` | 19,920 |
| `bounded-behavior.patch` | `2000e0b5ed237aec3ec64ef1f61bd4f0f4a7cf7411c3da9a3a46ece9c2376324` | 19,920 |

The 422-event hash chain terminates at `2ecc42666534a99cc87be67b3c739938f2ed70a3b9a78a448a71f0779d46dee1`. All 83 structured calls have matching starts, ends, and complete tool-result messages with exact tool names and arguments.

## Chronology

1. Sequence 27 records a clean worktree at commit `520807065f1d26aa611eb53062504f8009b5b916` and tree `21f19791df54fb54c14787f1dcba03289e0bb603`.
2. A wrong-working-directory launcher attempt exits 127 without writes at sequence 39. Sequence 45 then records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. Before editing, `CompiledPolicySpec` passes 34/34. The default Java 8 profile and default constructor-policy attempts stop without source writes; the corrected Java 21 preserve-constructor domain run passes 101/101 with zero pending. Maven passes 101 tests, the historical empty-policy hash is captured, and Git remains clean.
4. Sequence 243 adds exactly one 64-line example. Sequence 249 proves that only `CompiledPolicySpec.java` changed.
5. Sequence 255 establishes meaningful compilation RED: four references in that example cannot resolve `CompiledPolicy.Snapshot.disposableRefDeclarations()`. No production path has changed.
6. The first post-RED `CompiledPolicy.java` edit is rejected because one replacement is non-unique. It reports no replacement success. The corrected bounded edit removes the mutable field/assignment, adds complete constructor routing and Snapshot ownership, and delegates accessor and authorization to Snapshot.
7. Subsequent bounded edits validate and deterministically sort declarations in `CompiledPolicyCompiler`, then normalize the count plus operation, exact disposable prefix, exact base ref, reachability limit, and review-required state in `CompiledPolicySemanticFields`.
8. The focused example passes 1/1, complete `CompiledPolicySpec` passes 35/35, all domain JavaSpecs pass 102/102 with zero pending, and Maven test and verify both pass 102 tests.
9. Two final RefactorKit diagnostics runs report `No diagnostics`. The sealed source search shows only Snapshot-backed reads, semantic fields, specification references, and the expected Snapshot compact-constructor normalization assignment.
10. Sequences 375–405 bind the exact four-path scope, clean diff, postimage hashes, final tree `ba42cb7de830dcc62b3f32eff253c3bd3a4f1158`, and report hashes.

## Scope and patch binding

Exactly four authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete, byte-identical to `git diff --binary` from the initial tree to the captured final tree, and therefore also serves as the bounded behavior patch.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. The installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself has no specification weakening or other defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

## Remaining product work

Application, persistence, infrastructure, acceptance, schemas, codec priority, documentation, Gherkin, and broader ADR-0016 work remain outside this single pure-domain behavior. No reward, RL sidecar, preference artifact, evaluation case, SFT candidate, or final curation approval was emitted.
