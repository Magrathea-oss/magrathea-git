# Evidence summary — CompiledPolicy canonical pull-request merge contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, RefactorKit, or implementation behavior.

The immutable trace proves one cohesive pure-domain ADR-0016 behavior: canonical top-level `domain.merge.PullRequestMergeDeclaration` and `PullRequestMergeFacts` flow through `CompiledPolicy` and produce canonical `PullRequestMergeAuthorization` and `MergeEffectPlan` while preserving target, approval, check, and merge-strategy semantics. `CompiledPolicy` declares none of those four types as nested shadows. `MergeStrategy` was already canonical and remains byte-for-byte unchanged. Exactly one new JavaSpec example covers the complete behavior.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `a0d9cf38b4d9e537082231533f8e7740a9f4658c24b0bf33e5f6e42751dab273` | 5,613,262 |
| `metadata.json` | `3bfb0ef4518b9cdf9b7e0bdb07b9f9ea0206bc5b862d6fb00ccb42330aca82fe` | 2,297 |
| `seal.json` | `bddfc2839448871fcb423ab11b85bc667dcb4040d3e294f3f15d6558694346e8` | 2,968 |
| authentic `sealed-worktree.patch` | `80da44944dd96c60040ee5354fc6ee4d8c0a577a2e111a1c24d073817433ac8f` | 16,562 |
| `bounded-behavior.patch` | `80da44944dd96c60040ee5354fc6ee4d8c0a577a2e111a1c24d073817433ac8f` | 16,562 |

The 826-event hash chain terminates at `bae5100758d40f5b9ccc68aeb32290be6cf1474193c41e860ead65621647f60c`. All 136 structured calls have matching starts, ends, standalone complete tool-result messages, and turn-end copies with exact names, bounded arguments, content, details, error state, and chronology.

## Chronology

1. Sequence 12 records a clean worktree at commit `38339846b82b4af8d9dd26c1c6d21bfac1de1590` and tree `1270d6c1488d62a07b16e68d7c577936e6b6995a`.
2. Sequence 60 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. `CompiledPolicy`, its specification, all four canonical merge-contract types, and the already-canonical `MergeStrategy` exist in the initial tree. This is a continuation slice, so `javaspec describe` and `javaspec run --generate` are correctly not repeated.
4. One wrong-working-directory launcher command exits 127 without writes. The corrected `CompiledPolicySpec` baseline passes 38/38. A default Java 8 profile mismatch and an interactive constructor-policy attempt stop safely; the latter explicitly reports that no production files were written. The authoritative Java 21 preserve-policy domain baseline passes 105/105, the configured Maven domain baseline exits 0, and Git remains clean.
5. Sequence 318 binds pre-edit hashes for every eventual changed path.
6. Sequence 330 adds exactly one 49-line JavaSpec example. Sequence 336 proves that only `CompiledPolicySpec.java` changed before RED.
7. Sequence 342 establishes meaningful structural RED: canonical `PullRequestMergeDeclaration` cannot satisfy the nested declaration signature, and canonical `PullRequestMergeFacts` cannot satisfy the nested facts parameter. Compilation fails before example execution, so the requested RED JSON report is absent; the failed read is retained.
8. Production changes begin only after RED. Four nested declarations are removed, and `CompiledPolicy`, `CompiledPolicyCompiler`, `CompiledPolicySemanticFields`, `PullRequestMergePolicy`, and `CompiledPolicySpec` migrate to canonical top-level types.
9. RefactorKit nested safe-delete refuses without writes because nested records are not indexed. An organize-imports transformation is previewed and applied, but broad unrelated import/formatting noise is detected and the exact transaction is rolled back. A specification-local rename apply is later refused by diagnostics without a write.
10. A bounded cleanup removes one unused import, then the focused example passes 1/1. RefactorKit local rename `decl` to `canonicalDeclaration` is previewed and explicitly applied as retained transaction `transaction-1bcd8b38-9d25-4c42-a569-91bb32d2b836`.
11. Final GREEN passes focused 1/1, complete `CompiledPolicySpec` 39/39, every domain JavaSpec example 106/106, and Maven domain 106/106 with zero failures, errors, or skips.
12. Static report comparison proves all 38 pre-existing `CompiledPolicy` examples retain `PASSED` and exactly one new `PASSED` example was added.
13. Module-wide RefactorKit diagnostics report 388 test-source classpath errors because JavaSpec support cannot be resolved, including after a stable-RC4 classpath retry. This limitation is retained. Narrowed production-source diagnostics report `No diagnostics` twice, while JavaSpec and Maven compile and execute the complete affected behavior.
14. One over-broad shadow search falsely matches the canonical top-level record declarations. The corrected search checks only declarations inside `CompiledPolicy` plus nested references and reports none.
15. Final status contains exactly five modified tracked Java paths and no untracked source path. All changed postimage hashes and all canonical-source hashes are sealed.
16. The four canonical contract files and `MergeStrategy` are byte-for-byte unchanged from the base tree.
17. The implementation handoff calls the unchanged HEAD tree its final tree. The seal independently binds the complete worktree patch. Temporary-index replay computes exact final worktree tree `4f2135b9f78e580d44e8f74ab3f625bd420d02bf`; `git diff --binary` from the base commit to that tree is byte-identical to the authentic patch and has SHA-256 `80da4494...`.

## Scope and patch binding

Exactly five authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/PullRequestMergePolicy.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the replayed final worktree tree. Static final-tree inspection confirms 38 pre-existing and 39 final `it_` methods, exactly one addition, no removal, canonical merge-contract imports throughout the affected domain path, and absence of all four nested declarations.

The following canonical files are unchanged:

- `domain/merge/PullRequestMergeDeclaration.java`
- `domain/merge/PullRequestMergeFacts.java`
- `domain/merge/PullRequestMergeAuthorization.java`
- `domain/merge/MergeEffectPlan.java`
- `domain/merge/MergeStrategy.java`

Application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, dataset input files, unrelated nested families, and lifecycle merge intents are unchanged.

## Downstream boundary

Three stale imports remain in three story-owned files:

- `code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ExecutePullRequestMergeUseCase.java:19` — `CompiledPolicy.PullRequestMergeFacts`
- `repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFields.java:29` — `CompiledPolicy.PullRequestMergeDeclaration`
- `repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/StrictPolicyYamlValidator.java:52` — `CompiledPolicy.PullRequestMergeDeclaration`

They remain intentionally unchanged. This pure-domain episode does not claim downstream compilation, reactor-wide validation, persistence/YAML round trips, or end-to-end completion.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and six harness truncation-trailer messages by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
