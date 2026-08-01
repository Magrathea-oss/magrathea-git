# Evidence summary — CompiledPolicy canonical bootstrap vocabulary

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, JShell, RefactorKit, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: `CompiledPolicy` bootstrap construction, candidate evaluation, conformance, transitions, and violations use the existing top-level `domain.bootstrap` vocabulary end-to-end. Exactly six bootstrap-specific nested shadows are absent: `BootstrapDeclaration`, `BootstrapOperation`, `CandidateBootstrapRefSnapshot`, `BootstrapRefTransition`, `BootstrapViolation`, and `BootstrapConformance`. Exactly one new JavaSpec example covers the cohesive behavior.

`domain.bootstrap.AtomicityRequirement` is a canonical dependency of the behavior, but removal of the shared nested `CompiledPolicy.AtomicityRequirement` is explicitly excluded. `RequiredRef` is also excluded because the canonical `domain.lifecycle.RequiredRef` belongs to compatible-upgrade conformance, not bootstrap semantics.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `9f37a39b2fe59baaf5f5a93d8f916f0f3d3a081f651e6a3bda549987b1b23119` | 4,839,574 |
| `metadata.json` | `a8fed013fb2bee78fec77b6f3aaadfcaae266c34b1a7545acc3d9311c31147a1` | 2,453 |
| `seal.json` | `8a49be9d8829deb01869b4d6e807980bb4a35d581f67763b4a3cbe17968eebeb` | 2,955 |
| authentic `sealed-worktree.patch` | `9a4e65ef9c696d1f250e96da42dbdf83d3c33c1d6445f70111cf1901b5c1203f` | 16,966 |
| `bounded-behavior.patch` | `9a4e65ef9c696d1f250e96da42dbdf83d3c33c1d6445f70111cf1901b5c1203f` | 16,966 |

The 1,101-event hash chain terminates at `662d5d7db38a61747a2c71cd4a0f267b0f878d8fadbfb3e838524ce3aa66cdb2`. All 180 structured calls have matching starts, ends, and complete tool-result messages with exact names, bounded arguments, content, details, error state, and chronological ordering.

## Chronology

1. Sequence 46 records a clean worktree at commit `00817fbac3d3cb4b10aa1b3aa3228f375dd805b2` and tree `74f100a57c49b8c0319c888a43760c8bcee06a03`.
2. Sequence 58 records the authoritative pre-baseline launcher `1.0.0-RC4-dev-3790931`, exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. `CompiledPolicy`, its specification, and all canonical bootstrap types already exist in the initial tree. This is a continuation slice, so `javaspec describe` and `javaspec run --generate` are correctly not repeated.
4. One wrong-working-directory selected baseline exits 127 without writes. The corrected selected baseline passes 1/1, complete `CompiledPolicySpec` passes 37/37, the quiet Maven domain baseline exits 0, and Git remains clean.
5. Pre-edit inventory proves that `RequiredRef` belongs to compatible upgrades. The trace therefore limits bootstrap shadow removal to six types and leaves shared nested `AtomicityRequirement` for a separate cross-family slice.
6. Sequence 352 adds exactly one 62-line JavaSpec example. Pre-RED diff evidence shows only `CompiledPolicySpec.java` changed.
7. Sequence 376 establishes meaningful structural RED at three call sites: canonical `BootstrapDeclaration` and canonical `CandidateBootstrapRefSnapshot` cannot satisfy the nested `CompiledPolicy` bootstrap signatures. Compilation fails before example execution, so the requested RED JSON report is not emitted; the failed report read is retained.
8. Production changes begin only after RED. Six nested declarations are removed, and `CompiledPolicy`, `BootstrapPolicy`, `CompiledPolicyCompiler`, `CompiledPolicySemanticFields`, and the specification migrate to canonical top-level bootstrap types.
9. RefactorKit previews and applies organize-imports as transaction `transaction-29766597-da5b-4c17-82e8-cb3bfe527f5f`. The operation also proposes unrelated import ordering and broad specification formatting. After an initial GREEN, bounded post-GREEN cleanup restores unrelated lines and leaves only the required migration plus the one example.
10. The final focused example passes 1/1, complete `CompiledPolicySpec` passes 38/38, and clean Maven domain verification reports 105 tests with zero failures, errors, or skips. Production-source RefactorKit diagnostics report `No diagnostics`.
11. Module-wide RefactorKit diagnostics cannot resolve unrelated JavaSpec support classes and report test-source errors. This is retained as a warning; JavaSpec and Maven compile and execute the affected source successfully, and narrowed production diagnostics are clean.
12. The representative bootstrap semantic hash is `sha256:b334fa395c9e0af86fb96965e064b7ad8f87ac416b1740c25a045c60f05a0195` in both an archived clean-base build and the final build.
13. Static base/final comparison finds 37 pre-existing and 38 final `it_` methods, exactly one addition, and no removal. All seven canonical top-level bootstrap source files remain byte-identical.
14. Two zero-content provider retries occur after final source cleanup: one WebSocket failure and one terminated response. No call is lost or duplicated, and final Maven, focused JavaSpec, subject JavaSpec, report hashes, compiled-shadow checks, patch hash, and tree binding are repeated before exit 0.
15. The final five-path patch has SHA-256 `9a4e65ef...` and binds exact worktree tree `ab3762ed570e45970e5fbf154bc9de4e7460423c`.

## Scope and patch binding

Exactly five authorized pure-domain paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/BootstrapPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The authentic seal patch is complete and byte-identical to `git diff --binary` from the base commit to the captured final tree. Static final-tree inspection confirms one added `it_` method, no removed example, canonical bootstrap imports throughout the affected domain path, absence of all six bootstrap-specific nested declarations, and continued presence of the two explicitly excluded nested types.

Application, repository-application, infrastructure, acceptance, documentation, Gherkin, Maven configuration, dataset input files, other nested families, and all canonical top-level bootstrap source files are unchanged.

## Downstream boundary

The trace identifies 24 stale imports of removed nested bootstrap types across 12 story-owned application, repository-application, infrastructure, and acceptance files:

- `BootstrapDeclaration`: 12
- `BootstrapOperation`: 6
- `CandidateBootstrapRefSnapshot`: 4
- `BootstrapRefTransition`: 0
- `BootstrapViolation`: 1
- `BootstrapConformance`: 1

They remain intentionally unchanged. Eight of those downstream files also import shared nested `CompiledPolicy.AtomicityRequirement`; that type must not be conflated with this bootstrap-only migration. This pure-domain episode does not claim downstream compilation, reactor-wide validation, or end-to-end completion.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested chronology validation only, and the installed agent-contract validator fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may create and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence retains private machine paths and two harness truncation-trailer messages by design; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
