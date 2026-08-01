# Evidence summary — CompiledPolicy lifecycle interaction-rule semantic identity

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: every field of a present `LifecycleInteractionRule` (`activeType`, `behavior`, ordered `targetRoles`, and `fallbackRef`) participates in `CompiledPolicy` semantic identity; lifecycle-completion declaration ordering uses the same complete field set; an absent rule preserves its historical hash; and lifecycle evaluation code remains unchanged. Exactly one new JavaSpec example covers that coherent behavior.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `b5178b7b058dc7c93b94fe696e452fabdbfb70bc3299d5be406f0ab7ab59e992` | 2,527,361 |
| `metadata.json` | `88d85ac80b24a82eabd6c15539e39ae2975d069453488131a9a4311cf2b72048` | 2,289 |
| `seal.json` | `4e3e6dc3e06cfb91ccb13ea59fc0b9f864ac4392cb325a84cd779212bc33c035` | 2,212 |
| authentic `sealed-worktree.patch` | `c8b03f0eb4e1fb5db380c558b8ddb8911b2c24d4dc62e6a298ab080604bccaca` | 11,215 |
| `bounded-behavior.patch` | `c8b03f0eb4e1fb5db380c558b8ddb8911b2c24d4dc62e6a298ab080604bccaca` | 11,215 |

The 574-event hash chain terminates at `b1162472fc00e6b5320b1e111fd406d350f9f6a2e7d0bbc0b96e8022044121b3`. All 101 structured calls have matching starts, ends, and complete tool-result messages with exact tool names, arguments, and observable result content.

## Chronology

1. Sequence 21 records a clean worktree at commit `0146a1f9baab51e33ebe8a7cafe77ee7a1093f0a` and tree `04311c5741758c54b000f705e9a9c553e58004c3`.
2. Sequence 33 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. One wrong-working-directory baseline command exits 127 without writes. The corrected subject baseline passes 35/35, the complete Java 21 preserve-constructor domain baseline passes 102/102 with zero pending, Maven test exits 0, and Git remains clean.
4. A first JShell absence-hash probe uses ambiguous imports and produces symbol errors without writes. The corrected explicit-import probe captures historical absent-rule hash `sha256:243d1a964d34943fd46aefedb638cfda387c6889b54fb145bdc2557e91ecd2b0` before editing.
5. Sequence 339 adds exactly one 98-line JavaSpec example. Pre-RED diff evidence shows only `CompiledPolicySpec.java` changed.
6. Sequence 363 establishes meaningful expectation RED: changing each of the four rule fields alone still yields the original semantic hash, producing observed equality results `[true, true, true, true]` where `[false, false, false, false]` was expected.
7. Sequence 381 conditionally normalizes `activeType`, `behavior`, target-role count and ordered positions, and `fallbackRef`. Sequence 405 extends canonical lifecycle-completion ordering with the same complete interaction-rule field set.
8. The focused example passes 1/1, complete `CompiledPolicySpec` passes 36/36, and all domain JavaSpecs pass 103/103 with zero pending. Maven verify exits 0 and RefactorKit reports `No diagnostics`.
9. One zero-content WebSocket transport failure occurs after verification. The process resumes without duplicated or missing tool calls, completes final evidence binding, and exits 0.
10. Final checks bind exactly three changed paths, clean diff, postimage hashes, report hashes, patch SHA-256, and worktree tree `aa6955aad43816ffc42ff0649646cbbbbf870db4`.

## Scope and patch binding

Exactly three authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/lifecycle/LifecycleCompletionDeclarations.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the initial tree to the captured final tree. `CompiledPolicy`, `Snapshot`, `LifecycleCompletionPolicy`, `HotfixReintegrationPolicy`, persistence/YAML, application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, and all other evaluator or downstream paths are unchanged.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology only, and the installed agent-contract validator also fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself has no specification weakening or other defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw tool results retain private machine paths and harness truncation trailers by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.

## Remaining product work

Persistence/YAML, application, infrastructure, acceptance, documentation, Gherkin, codec composition, and broader ADR-0016 work remain outside this single pure-domain behavior.
