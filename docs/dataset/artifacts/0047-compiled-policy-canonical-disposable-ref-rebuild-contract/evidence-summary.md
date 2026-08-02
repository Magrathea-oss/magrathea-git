# Evidence summary — CompiledPolicy canonical disposable-ref rebuild contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 and REQ-GOV-033 behavior. The canonical top-level lifecycle `DisposableRefDeclaration`, `RebuildDisposableFacts`, `RebuildDisposableAuthorization`, `RebuildDisposableEffectPlan`, and `DisposableRefResetEffect` types now flow through `CompiledPolicy` compilation, snapshot construction, semantic normalization, validation, and disposable-rebuild authorization. Exact current facts authorize one expected-old-object-ID compare-and-swap reset; stale disposable, stale base, and unreachable replacement facts deny with empty plans. All five corresponding `CompiledPolicy` shadows are removed without aliases.

Exactly one new JavaSpec example verifies the canonical contract, semantic hash `sha256:f93a7112a4cb135e35c28f5e31902bf8c73875fca05a3a1716103bb1ae2a50ef`, exact reset, three fail-closed results, and shadow absence. All 43 pre-existing examples remain byte-identical, including the original REQ-GOV-033 behavior example.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `1f1a5adf7cb7cf5ea0a636b84305314ecea3f92992c7f692eef2dad2fd024129` | 3,438,031 |
| `metadata.json` | `cee5fb9d3569c147dbf77bdcd00877abb1222b4ae2926900937230f5d4b35fc3` | 1,886 |
| `seal.json` | `39017a344f58c40f0fa3a5fb08862b0cac6b5c043e9595cbf909566ed7e572f7` | 3,379 |
| authentic `sealed-worktree.patch` | `b2922f4f0208346fdfea7e7ed9f1c00a15e4276a514485cf9a54e8287b503306` | 32,066 |
| `bounded-behavior.patch` | `b2922f4f0208346fdfea7e7ed9f1c00a15e4276a514485cf9a54e8287b503306` | 32,066 |

The 713-event hash chain terminates at `50dd442f6d5393aa98e7815190b9e84d3aaa56b27c71c88fdcf708d412ee5185`. All 117 structured calls have unique assistant calls, starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Tool names, bounded arguments, content, details, and error flags match. The three failed calls consistently retain `isError=true` and complete output.

## Chronology

1. Sequence 51 records a clean worktree at commit `a33c855b293f133b981fc0707d63c77362b0c21c` and tree `e2fc7f2aa1589a01c976cb4ec3cf18203c05c60e`. Sequence 57 records launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b` before baseline.
2. `CompiledPolicy`, `CompiledPolicySpec`, and all five canonical disposable-rebuild sources already exist in the initial tree. This is an existing-subject continuation; `javaspec describe` and `javaspec run --generate` are correctly not repeated.
3. Discovery reads ADR-0016, the REQ-GOV-033 feature, canonical records, all affected production sources, and the complete accumulated specification before editing. It also reads prior dataset evidence and command-shaped historical events; those reads are contextual only and do not substitute for this trajectory's verification.
4. The pre-existing REQ-GOV-033 example passes 1/1, complete `CompiledPolicySpec` passes 43/43, and all domain JavaSpec examples pass 110/110. Maven domain exits 0, its 22 reports total 110 tests with no failures, errors, or skips, and sequence 303 confirms the worktree remains clean.
5. Before editing, a JShell probe captures semantic hash `sha256:f93a7112a4cb135e35c28f5e31902bf8c73875fca05a3a1716103bb1ae2a50ef`. Sequence 315 binds all six eventual changed-path preimages and all five unchanged canonical-source hashes.
6. Sequence 319 adds exactly one 110-line JavaSpec method. Sequence 327 proves only `CompiledPolicySpec.java` changed before RED.
7. Sequence 333 establishes meaningful structural RED: canonical `DisposableRefDeclaration` cannot satisfy the nested declaration list, and canonical `RebuildDisposableFacts` cannot satisfy the nested authorization signature. Compilation exits 1 before example execution; no RED report is fabricated.
8. RefactorKit scan and canonical reference discovery follow RED. Production editing begins only at sequence 391.
9. Bounded edits remove the five nested declarations from `CompiledPolicy`, migrate compiler/semantic/validator/evaluator references to canonical imports, and migrate accumulated specification imports. After imports and nested qualifiers are normalized, every changed production body outside the exact removed shadow block is identical.
10. The first focused GREEN passes 1/1 at sequence 465.
11. A malformed RefactorKit help-shaped invocation exits 2 without writes. A six-input organize-imports operation then previews four changed files with structural and partial JDT-binding evidence. The preview is read and its patch lines inspected before transaction `transaction-c66ce3f8-d175-432e-85c8-10b969d65db1` is explicitly applied. The retained transaction changes imports only.
12. After the retained transaction, focused JavaSpec passes 1/1, complete `CompiledPolicySpec` passes 44/44, all domain JavaSpec examples pass 111/111, Maven exits 0, and production RefactorKit diagnostics report `No diagnostics`.
13. Incremental JavaSpec output still contains five pre-edit nested class files. The agent discloses them, removes only generated `target/javaspec-classes`, recompiles from source, passes the selected behavior 1/1, and proves zero removed-shadow class artifacts remain.
14. Final repeated verification passes `CompiledPolicySpec` 44/44, all domain JavaSpec 111/111, Maven 111 tests with zero failures/errors/skips, and production diagnostics clean.
15. The JavaSpec dry-run reports `NO_CHANGES`, zero pending generation work, and zero pending stubs. Its runtime example is skipped because the dry-run classloader lacks the compiled specification, so the dry-run is generation-boundary evidence only.
16. Static source comparison records 43 baseline and 44 final `it_` methods, one added method, no removed method, and all 43 pre-existing method bodies byte-identical. Assertion-like calls increase from 346 to 354.
17. Final domain searches contain no stale reference to any removed `CompiledPolicy` shadow. The final `CompiledPolicy` declares none of the five types. All five canonical top-level sources are byte-for-byte unchanged.
18. Sequence 687 records final tree `556511daf4b114b949127a092449224c81cb54a3`, patch SHA-256 `b2922f4f0208346fdfea7e7ed9f1c00a15e4276a514485cf9a54e8287b503306`, and 32,066 patch bytes. Static Git object comparison proves the authentic patch is byte-identical to the base-commit-to-final-tree binary diff.
19. Sequence 705 confirms exactly six modified tracked Java paths, unchanged HEAD/base tree, and the same patch hash. The process exits 0 and the harness completes the seal.

## Scope and patch binding

Exactly six pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyValidators.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/DisposableRebuildPolicy.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final tree. Static replay gives 155 insertions and 114 deletions. No application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, prior dataset artifact, compatibility alias, or unrelated domain family changed.

## Canonical and REQ-GOV-033 boundaries

The five top-level canonical sources are unchanged:

| Type | SHA-256 |
|---|---|
| `DisposableRefDeclaration` | `bf8b7a60f375e34608990c4568499671951c388153ee068e63932bedb1adf62f` |
| `RebuildDisposableFacts` | `37e88c9b229bfb366aea82261d148427590193cef52c4ac61d4b789c2d01bc77` |
| `RebuildDisposableAuthorization` | `03c53ab67210e551596d58e64b4c2d3827c7524f57f4dd96cc3b28da8d2759ac` |
| `RebuildDisposableEffectPlan` | `2ce886afa1ef25d8e3dcbb17b5f7068b7d642b0300b0a7697a7cccdbfe945e5a` |
| `DisposableRefResetEffect` | `e012419b80a7a7a057696f86681e10caeaec84dec0ca7f6a5e1faef8a7f3a8ca` |

The new example uses exact disposable object ID `7777777777777777777777777777777777777777`, base object ID `1111111111111111111111111111111111111111`, and replacement tip `8888888888888888888888888888888888888888`. It verifies the one-ref CAS reset and stable diagnostics `GOV-DISPOSABLE-REBUILD-005`, `006`, `007`, and `008`. The unchanged feature retains all six REQ-GOV-033 scenarios and their `implemented-and-validated` tags. No Gherkin completion claim is derived from this domain-only patch.

## Downstream boundary

Exactly eight stale nested-type imports remain across four story-owned files:

- two in `acceptance-tests/.../DisposableRebuildSteps.java`;
- one in `CompiledPolicyPersistenceFields.java`;
- four in `RebuildDisposableUseCase.java`;
- one in `CompiledPolicyPersistenceFieldsSpec.java`.

Dataset-writer made no downstream edits and claims no reactor-wide, acceptance, persistence, or adapter completion. Those imports require a separate story-driven migration without compatibility aliases.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested chronology validation only, and the installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may select and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence intentionally retains private machine paths and two unique harness full-output trailers; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
