# Resume capsule — CompiledPolicy canonical compatible profile-upgrade contract

- Base commit/tree: `663f60e730e7a7db3cd174b7faaa052d90197f21` / `5501468bcb315060f96e452d1e8cbe14182b38ea`
- Exact sealed-patch worktree tree: `536512877f003bccc04e5781818e0475a03535cb`
- Requirement/slice: `ADR-0016`, `REQ-GOV-007` / `ADR-0016-CANONICAL-COMPATIBLE-PROFILE-UPGRADE`
- Product owner: `spec-driven`
- Current behavior: canonical compatible-upgrade declaration and exact current/candidate binding facts, acknowledgement, and conformance evidence authorize candidate binding revision N+1; family, current/candidate hash, acknowledgement/conformance binding, required-ref, and revision-overflow mismatches fail closed.
- Shadow boundary: all eight `CompiledPolicy` shadows are absent: `RequiredRef`, `CompatibleUpgradeDeclaration`, `CompatibleUpgradeAcknowledgement`, `CompatibleUpgradeConformanceEvidence`, `CompatibleUpgradeFacts`, `UpgradeBinding`, `CompatibleUpgradeEffectPlan`, and `CompatibleUpgradeAuthorization`.
- `CompatibleUpgradePolicy.java`: SHA-256 `04ffe10e7e7df68123d7b5f2eeb47ec6890ac9038afd3d28725a0616dd9dbbed`, 7,175 bytes.
- `CompiledPolicy.java`: SHA-256 `f066f3466ed3922aed546dc845d61de82fae2ff1937a72be950b03da62b15371`, 39,421 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `1ca17a2aea93fb91c1ecf5168db7cf4cdf8ef6c08fd0d74ee7c4c9f6f6a8f604`, 11,866 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `264d10094432ff34a5d0d50b4cb418871a7c1d4ba6bdba9db27532da690ce5c3`, 26,309 bytes.
- `CompiledPolicySpec.java`: SHA-256 `aa792aa7c1761c7683e361d43eabd4d54926947f07dbde8e53e2673d5a999e6e`, 263,159 bytes.
- Canonical-source stability: all eight top-level `domain.lifecycle` files are byte-stable. CompatibleUpgradePolicy and compiler bodies are stable after import normalization; semantic fields retain behavior after canonical import/qualifier normalization; CompiledPolicy removes only the exact shadow blocks, now-unused delegating validators, and adds canonical imports.
- Specification integrity: 45 baseline and 46 final examples; exactly `it_authorizes_compatible_profile_upgrade_through_the_single_canonical_top_level_contract` added; no example removed; all 45 pre-existing method bodies byte-identical; `shouldEqual` calls increased by ten.
- REQ-GOV-007 preservation: the original exact compatible-upgrade JavaSpec method is byte-identical and passes before/final migration; the unchanged feature retains one `@REQ-GOV-007 @implemented-and-validated` scenario.
- Semantic identity: `sha256:e4840ec021480d62c8ca78a2749b1046338a9f38e2595dd92fd63cee8243cbf3` before editing and in the final passing example.
- Last sealed verification: focused JavaSpec 1/1 after fresh output rebuild; `CompiledPolicySpec` 46/46; all domain JavaSpec 113/113 with zero pending; quiet Maven domain exit 0; production RefactorKit diagnostics clean; canonical bytecode signatures; exact five-path patch/tree bound.
- Last RED: selected example compilation failed on canonical declaration-to-nested-list and canonical facts-to-nested-authorization incompatibilities before any production edit.
- Last warnings/stops: wrong-directory launcher corrected before baseline; report-path baseline exit 70 corrected to 45/45; domain profile/constructor stops wrote no production and were corrected to 112/112 before edit; one temporary-index helper was corrected; absent compile-failure JSON report was disclosed; stale output artifacts were removed before fresh GREEN.
- RefactorKit retained transaction: `transaction-35579c52-128d-48cc-8943-1ed6181478c9`, after an inspected one-affected-file import preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 15 stale nested imports across eight acceptance/reactive-application/reactive-repository-application/reactive-infrastructure files without compatibility aliases and perform its own integration/acceptance validation.
4. Broader ADR-0016 documentation synchronization remains outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Acceptance, application, repository-application, and infrastructure consumers: story-driven only.
- Separate pure-domain behavior continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may separately delegate the 15 stale downstream imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
