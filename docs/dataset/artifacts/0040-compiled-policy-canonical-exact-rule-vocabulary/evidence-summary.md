# Evidence summary — CompiledPolicy canonical exact-rule vocabulary

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: `CompiledPolicy` exact-rule construction, canonical snapshot normalization, and evaluation use the existing top-level `domain.rules` `Rule`, `ExactMatcher`, `RuleEffect`, `InputFacts`, `EffectPlan`, and `Evaluation` vocabulary end-to-end. Deny precedence and unmatched-input fail-closed semantics are preserved, and `CompiledPolicy` declares none of the six nested shadows. Exactly one new JavaSpec example covers the cohesive behavior.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `e266fd6c8f40cda7243d1c63237feafe973504148bdf4cd9a586a6640568701a` | 2,999,353 |
| `metadata.json` | `c024d62174a9a4706237c46d5bd25396dd7f1196aae66f61f093ffd71a612230` | 2,431 |
| `seal.json` | `13160fa2f9c3ef3cba0fa655209e61bf947907e8e94289b788c7b024a361c626` | 3,351 |
| authentic `sealed-worktree.patch` | `7c407edfee365e3f3ed99da197b8106a1b34fb0caf52b4e0ca743f54ba748760` | 16,106 |
| `bounded-behavior.patch` | `7c407edfee365e3f3ed99da197b8106a1b34fb0caf52b4e0ca743f54ba748760` | 16,106 |

The 623-event hash chain terminates at `4851480578e9e4344ef7aa33e02514e7a559eba5e7195f5e29252f858cf6b491`. All 102 structured calls have matching starts, ends, and complete tool-result messages with exact names, bounded arguments, content, details, error state, and chronological ordering.

## Chronology

1. Sequence 21 records a clean worktree at commit `04dad6987da172cdebc85057ab36db7d1021c13e` and tree `ea2f5e9791ea9bf9842e86d18695eb3638a6ed28`.
2. Sequence 33 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. One wrong-working-directory selected baseline exits 127 without writes. The corrected selected baseline passes 1/1 and complete `CompiledPolicySpec` passes 36/36.
4. A default-profile all-domain launcher attempt stops on Java 17 record compatibility. The Java 21 retry stops at an interactive constructor-update prompt and explicitly writes no production file or report. The configured Maven domain baseline then passes 103/103, and Git remains clean.
5. Sequence 351 adds exactly one 43-line JavaSpec example. Pre-RED diff evidence shows only `CompiledPolicySpec.java` changed.
6. Sequence 363 establishes meaningful structural RED: canonical `rules.Rule` cannot satisfy the nested `CompiledPolicy.Rule` constructor signature, and canonical `rules.InputFacts` cannot satisfy nested `CompiledPolicy.InputFacts` evaluation signatures. No RED report is written because compilation does not reach example execution.
7. RefactorKit identifies both canonical and nested symbols. Nested `safe-delete` is unsupported and refuses without writing. A specification import preview is retained but not applied.
8. Production changes begin only after RED. The six nested declarations are removed; constructor/snapshot/evaluate, compiler, semantic normalization, evaluator, matcher access, and specification imports migrate to `domain.rules`. The new example is reformatted from fully qualified names to equivalent canonical imports without weakening assertions.
9. RefactorKit previews and applies JDT-bound import organization as transaction `transaction-726c5f8d-cf61-4f20-8027-14d996d779bb`; the output retains a `PREVIEW` header but ends with an explicit `Applied` receipt.
10. Final domain searches find no stale nested rule-vocabulary reference and no nested declaration in `CompiledPolicy`.
11. The focused example passes 1/1, complete `CompiledPolicySpec` passes 37/37, and configured Maven domain tests pass 104/104 with no failure, error, or skip. RefactorKit reports `No diagnostics`.
12. Local `.refactorkit` transaction metadata is removed. Final status binds exactly six Java paths, report hashes, postimage hashes, patch SHA-256, and worktree tree `322196095edd9c43a3a605d3c71a2f9ef0897a80`.

## Scope and patch binding

Exactly six authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/ExactRulePolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/rules/ExactMatcher.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final tree. Static final-tree inspection confirms one added `it_` method, no removed example, all six canonical imports, and no six nested declarations. Decision, Diagnostic, MergeStrategy, other nested families, application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, and dataset input files are unchanged.

An early assistant note described only `CompiledPolicy.java` and `CompiledPolicySpec.java` as editable. Pre-edit source discovery then identified the compiler, semantic normalizer, evaluator, and matcher as direct domain references required by the governing migration task. This rationale correction is retained as a warning; the final six-path scope is authorized and sealed.

## Downstream boundary

The trace identifies 23 stale nested-type imports across 12 story-owned application, infrastructure, and acceptance files. They remain intentionally unchanged. This pure-domain episode does not claim downstream compilation or end-to-end completion; `story-driven` owns that migration without aliases.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no specification weakening or other defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and three harness truncation-trailer events by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
