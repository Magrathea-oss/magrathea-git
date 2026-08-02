# Evidence summary — CompiledPolicy canonical compatible profile-upgrade contract

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Clean spec-driven rerun required for candidacy: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or RefactorKit behavior.

The immutable trace proves one cohesive ADR-0016 and REQ-GOV-007 pure-domain vocabulary behavior. Canonical top-level `domain.lifecycle` `RequiredRef`, `CompatibleUpgradeDeclaration`, `CompatibleUpgradeAcknowledgement`, `CompatibleUpgradeConformanceEvidence`, `CompatibleUpgradeFacts`, `UpgradeBinding`, `CompatibleUpgradeEffectPlan`, and `CompatibleUpgradeAuthorization` values now flow through `CompiledPolicy` construction, snapshots, semantic normalization, and compatible-upgrade authorization. All eight corresponding `CompiledPolicy` shadows are removed without aliases.

Exactly one new JavaSpec example pins canonical type identity, semantic hash `sha256:e4840ec021480d62c8ca78a2749b1046338a9f38e2595dd92fd63cee8243cbf3`, N+1 binding authorization, family and current/candidate hash checks, acknowledgement/conformance binding, required-ref conformance, revision-overflow denial, and shadow absence. The 45 pre-existing examples remain byte-identical. The existing REQ-GOV-007 example and the authoritative implemented-and-validated feature scenario are preserved.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `5504b8bd43f85eacd11500caa5aa21241a62f80c9d30bc84c7f16f8afaaff8a4` | 3,708,327 |
| `metadata.json` | `51dd0e7d2d4fbfedc032c49b4e27e5b9fd3a60207a22e0d2e02b42b0c6076f5a` | 2,035 |
| `seal.json` | `94799f15626e1c704a2af1e8897778d986a0e7722d54415f542685e44db77aa4` | 2,970 |
| authentic `sealed-worktree.patch` | `f8627dd12e6d1a3710a5688048fc14887345a0652e22ae1ce68420b8388e127d` | 34,093 |
| `bounded-behavior.patch` | `f8627dd12e6d1a3710a5688048fc14887345a0652e22ae1ce68420b8388e127d` | 34,093 |

The 821-event chain terminates at `465f19428e309cdf558963656a23a8756efa65afd54fc07fb412c0eb99e372b4`. All 135 structured calls have unique assistant calls, starts, execution ends, standalone tool-result messages, and turn-end copies in strict order. Tool names, real bounded arguments, content, details, and error flags match.

Six tool results are error-flagged and retained: one wrong-directory launcher command; the first subject baseline's missing report directory after 45/45 behavior success; a default-Java-8 all-domain stop; a constructor-policy all-domain stop that explicitly wrote no production files; the required RED compilation failure; and a late read of the intentionally absent compile-failure report. A separate temporary-index helper emits internal localized errors while returning no tree; the immediate corrected helper succeeds. None of these correction paths mutates implementation source before its permitted boundary.

## Chronology

1. Sequence 19 records a clean worktree at commit `663f60e730e7a7db3cd174b7faaa052d90197f21` and tree `5501468bcb315060f96e452d1e8cbe14182b38ea`.
2. Sequence 31 tries `../bin/javaspec` from the wrong directory and exits 127. Sequence 37 immediately records authoritative launcher `1.0.0-RC4-dev-3790931`, the exact selected Maven JAR path, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, before baseline.
3. `CompiledPolicy`, `CompiledPolicySpec`, `CompatibleUpgradePolicy`, and all eight canonical lifecycle sources already exist in the initial tree. This is an existing-subject continuation; `javaspec describe` and `javaspec run --generate` are correctly not repeated.
4. Discovery reads ADR-0016, the implemented-and-validated REQ-GOV-007 scenario, canonical sources, affected production code, and the accumulated specification. Broad discovery is read-only.
5. The first complete-subject baseline executes all 45 examples successfully but exits 70 because its requested report directory does not exist. The immediate corrected command passes 45/45.
6. A default-profile all-domain attempt stops because Java 8 cannot represent record subjects. Its Java 21 retry reaches a constructor-update prompt and explicitly reports `No production files were written`. The corrected Java 21 preserve-policy command passes 112/112 before editing. Quiet Maven domain exits 0; no aggregate Maven total is inferred. The existing REQ-GOV-007 JavaSpec example passes 1/1.
7. Sequences 325 and 331 bind all five eventual changed-path preimages and the eight canonical-source hashes. Sequence 337 probes semantic hash `sha256:e4840ec021480d62c8ca78a2749b1046338a9f38e2595dd92fd63cee8243cbf3` before the specification edit.
8. Sequence 343 adds exactly one 180-line JavaSpec method. Sequences 355 and 361 prove only `CompiledPolicySpec.java` changed before RED.
9. Sequence 367 establishes meaningful structural RED: canonical `CompatibleUpgradeDeclaration` cannot satisfy the nested declaration list, and canonical `CompatibleUpgradeFacts` cannot satisfy the nested authorization method reference. The command exits 1 before example execution.
10. RefactorKit inspection follows RED. The canonical declaration definition/reference is found; the nested source-style symbol is not indexed. Production editing starts only at sequence 409.
11. Bounded edits remove the eight nested declarations and now-unused delegating validators from `CompiledPolicy`, migrate `CompatibleUpgradePolicy`, compiler, semantic fields, and accumulated specification references to canonical lifecycle types, and leave all eight canonical source files untouched.
12. The first focused GREEN passes 1/1. A five-input RefactorKit organize-imports preview reports only `CompiledPolicySpec.java` affected, is read, and is explicitly applied as `transaction-35579c52-128d-48cc-8943-1ed6181478c9`. Static comparison proves the transaction changed no existing example body.
13. After all retained edits, focused JavaSpec passes 1/1, `CompiledPolicySpec` passes 46/46, and all domain JavaSpec passes 113/113 with zero failures, broken, skipped, or pending examples. Quiet Maven domain exits 0. Production RefactorKit diagnostics report `No diagnostics`.
14. Incremental output initially contains eight stale pre-edit nested class files. The trace removes `target/javaspec-classes`, recompiles the focused example from source, passes 1/1, and confirms zero removed-shadow artifacts. Full final verification follows that fresh compile.
15. Final static checks report exactly five changed tracked Java paths, `214 insertions(+), 142 deletions(-)`, clean `git diff --check`, all eight canonical files unchanged, and zero stale nested target reference inside domain production/specification.
16. A first temporary-index helper assumes `.git` is a directory and fails internally without a source change. The corrected helper records exact worktree tree `536512877f003bccc04e5781818e0475a03535cb`.
17. The final compiled API exposes canonical lifecycle types for `withCompatibleUpgrades`, `authorizeCompatibleUpgrade`, and `Snapshot.compatibleUpgradeDeclarations`.
18. Exactly 15 stale nested imports across eight story-owned downstream Java files are sealed as an explicit handoff boundary.
19. The process exits 0 and the harness completes the seal.

## Patch and tree binding

Exactly five pure-domain production/specification paths changed:

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompatibleUpgradePolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicyCompiler.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicySemanticFields.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java`

The seal's `finalGit.tree` is the unchanged HEAD tree because the implementation is uncommitted; it is not a dirty-worktree snapshot. Applying the complete authentic patch to the sealed base tree yields exact worktree tree `536512877f003bccc04e5781818e0475a03535cb`. `git diff --binary` from the base tree to that tree is byte-identical to the 34,093-byte authentic patch.

No canonical lifecycle source, downstream, documentation, Gherkin, Maven configuration, existing dataset artifact, compatibility alias, or unrelated domain family changed.

## Changed-path hashes

| Path | Base SHA-256 | Final SHA-256 | Final bytes |
|---|---|---|---:|
| `CompatibleUpgradePolicy.java` | `0170c7700e9f3690bd52751b787d34eed8ff5c2bd1e413328685fea67169156a` | `04ffe10e7e7df68123d7b5f2eeb47ec6890ac9038afd3d28725a0616dd9dbbed` | 7,175 |
| `CompiledPolicy.java` | `d339b81b465c8eda6fd978c016351562f2ecc4b23274025ac9f5fd6f7000484b` | `f066f3466ed3922aed546dc845d61de82fae2ff1937a72be950b03da62b15371` | 39,421 |
| `CompiledPolicyCompiler.java` | `85fab4815c36cf48e6637d54055f37ee61dfece2e23225036ba4918a22455edd` | `1ca17a2aea93fb91c1ecf5168db7cf4cdf8ef6c08fd0d74ee7c4c9f6f6a8f604` | 11,866 |
| `CompiledPolicySemanticFields.java` | `4125fdec26e11cff7d34e170aa295518a797c775f4ecf437809afd6a60d29925` | `264d10094432ff34a5d0d50b4cb418871a7c1d4ba6bdba9db27532da690ce5c3` | 26,309 |
| `CompiledPolicySpec.java` | `801236d2a9ad262eeb58663c36d2a5e7973deea429d58cc7ff03e7ceab144e06` | `aa792aa7c1761c7683e361d43eabd4d54926947f07dbde8e53e2673d5a999e6e` | 263,159 |

Every current worktree postimage is byte-identical to the corresponding reconstructed final-tree blob.

## Canonical-source and specification boundaries

The eight canonical top-level files remain byte-stable:

| Type | SHA-256 | Bytes |
|---|---|---:|
| `RequiredRef` | `41af5c68f5a7f87bedb8aa08bc224aeb48ef6ceb9cf4a35390d96fecc92efcc5` | 510 |
| `CompatibleUpgradeDeclaration` | `70ba5b2249983bc8cf3af5beeda74b9edc9909e0cc4b23a6e57a82873f834fec` | 806 |
| `CompatibleUpgradeAcknowledgement` | `fcf1645f1751f7bce6dc132ea4a6a776d3fede6b1022d2a63d8ad473842677cc` | 688 |
| `CompatibleUpgradeConformanceEvidence` | `c0b23ec80554b0414e818a383ae710b1e51724aca407e2446980911514d1297e` | 1,037 |
| `CompatibleUpgradeFacts` | `62852832859c4c4333ab7b418879123e618b5a345e5e0f52fb5c533292f2404e` | 1,144 |
| `UpgradeBinding` | `88e3b08a053765afa2f06f0b6bebec5621ca23ddf302208116ad568860eabd08` | 524 |
| `CompatibleUpgradeEffectPlan` | `b3a508695539ed447888cea6b53ea1d8c4c6b68d9cd6bc80a9d2f2f09983b3ed` | 548 |
| `CompatibleUpgradeAuthorization` | `15abde5b25289b9fb2e8616ca57a1d05c5041267a835279a4b9b5c71c1c04075` | 952 |

Static comparison proves:

- baseline/final specification method counts are 45/46;
- exactly `it_authorizes_compatible_profile_upgrade_through_the_single_canonical_top_level_contract` was added;
- no method was removed;
- all 45 pre-existing method bodies are byte-identical;
- `shouldEqual` calls increase from 364 to 374;
- the original `it_authorizes_only_an_exact_bound_direct_compatible_upgrade_and_pins_revision_n_plus_one` method remains byte-identical;
- base `CompiledPolicy` declares each target shadow exactly once, while final `CompiledPolicy` declares none;
- final domain production/specification contains zero `CompiledPolicy.<target>` references.

## REQ-GOV-007 boundary

The unchanged feature retains exactly one `@REQ-GOV-007 @implemented-and-validated` scenario, `Activate an explicit conformant upgrade within the lifetime family`. The pre-existing exact compatible-upgrade JavaSpec example passes before editing, remains byte-identical, and is included in final 46/46 and 113/113 verification. The vocabulary migration therefore preserves the existing requirement evidence; it does not claim new application, persistence, infrastructure, audit, or acceptance behavior.

## Downstream boundary

Exactly 15 stale nested imports remain across eight story-owned files:

- two in `acceptance-tests/.../CompatibleProfileUpgradeSteps.java`;
- two in `CompiledPolicyPersistenceFields.java`;
- four in `ConfirmProfileUpgradeUseCase.java`;
- two in `LocalBareHostedCompatibleUpgradeConformanceAdapter.java`;
- two in `StrictPolicyYamlValidator.java`;
- one in `CompatibleUpgradeConformanceRequest.java`;
- one in `InspectCompatibleUpgradeConformancePort.java`;
- one in `PublishedProfileVersion.java`.

Dataset-writer made no downstream edits and claims no downstream reactor, persistence, infrastructure, or acceptance completion. Those imports require a separate story-driven migration without compatibility aliases.

## Training-view gate

The raw episode is accepted and behavior-verified, but no SFT messages candidate is emitted. This delegation requested raw chronology validation only, and the installed agent-contract validator currently fails four parent-owned `AGENTS.md` policies:

1. natural reactive cardinality;
2. persistence-pattern distinction;
3. aggregate-root Java shape;
4. behavior-preserving replacement.

Dataset-writer cannot repair `AGENTS.md`. The sealed behavior chronology itself contains no defect requiring a clean spec-driven rerun. After the parent corrects the policy gate, a fresh dataset-writer derivation from this immutable trace may select and mechanically validate a privacy-safe candidate. Only then can an independent `dataset-curator` review it.

Raw evidence intentionally retains private machine paths and three unique harness full-output trailers; no derived view was emitted or privacy-certified. No reward, RL sidecar, preference artifact, evaluation case, candidate, or final curation approval was emitted.
