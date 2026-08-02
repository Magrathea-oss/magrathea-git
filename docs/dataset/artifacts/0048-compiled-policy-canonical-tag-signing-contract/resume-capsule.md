# Resume capsule — CompiledPolicy canonical tag-signing contract

- Base commit/tree: `8613768919b4210296bcb4cb3236c474808f084c` / `b2c5881f2bd3afe8b9b3ff09a64041dc88609d73`
- Exact sealed-patch worktree tree: `bcaf98272b29ebdc1b753ded82217f7fbbb8e39d`
- Requirement/slice: `ADR-0016` / `ADR-0016-TAG-SIGNING-CANONICAL-001`
- REQ-GOV-034 status: `NOT_PROMOTED`; all eight authoritative feature scenarios remain `@not-implemented`.
- Product owner: `spec-driven`
- Current behavior: canonical profile tag mode and canonical provider-availability facts produce canonical authorization and pinned provider/trust evidence; UNSIGNED permits without evidence; missing compatible provider and no-downgrade cases deny with stable diagnostics.
- Payload boundary: canonical `TagEvidencePayload` retains exact tag ref, tag name, direct commit target, tagger, message, and operation fingerprint values. No signing backend consumes it in this slice.
- Shadow boundary: all five `CompiledPolicy` shadows are absent: `TagSigningMode`, `TagSigningFacts`, `TagEvidencePayload`, `TagDecisionEvidence`, and `TagSigningAuthorization`.
- `CompiledPolicy.java`: SHA-256 `d339b81b465c8eda6fd978c016351562f2ecc4b23274025ac9f5fd6f7000484b`, 44,124 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `85fab4815c36cf48e6637d54055f37ee61dfece2e23225036ba4918a22455edd`, 11,871 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `4125fdec26e11cff7d34e170aa295518a797c775f4ecf437809afd6a60d29925`, 26,278 bytes.
- `TagSigningPolicy.java`: SHA-256 `679082a1d6294fbea9acc1b6c3db8e5ca33d56e0da6bbb4e185547c5603fc15d`, 5,648 bytes.
- `CompiledPolicySpec.java`: SHA-256 `801236d2a9ad262eeb58663c36d2a5e7973deea429d58cc7ff03e7ceab144e06`, 251,747 bytes.
- Canonical-source stability: all five top-level `domain.signing` files are byte-stable. CompiledPolicy is body-stable after removing the exact five-shadow block and imports; compiler and TagSigningPolicy bodies are stable after import normalization; semantic fields are stable after import and nested-qualifier normalization.
- Specification integrity: 44 baseline and 45 final examples; exactly `it_authorizes_tag_signing_through_the_single_canonical_top_level_contract` added; no example removed; all 44 pre-existing method bodies byte-identical; `shouldEqual` calls increased by ten.
- Semantic identity: UNSIGNED `sha256:db6f6897f181d30c224b89608bfdc2a2f3905cf4d5b1f9548e9b38d60fb8e92b`; SIGNED_REQUIRED `sha256:67451422ca10dc964172f84c0430dcb453220a9c1f7c6649d930423317d95743`.
- Last sealed verification: focused JavaSpec 1/1; `CompiledPolicySpec` 45/45; Maven domain 112 tests with zero failures/errors/skips and BUILD SUCCESS; production RefactorKit diagnostics clean; exact five-path patch/tree bound; final selected report SHA-256 `83e451ba40816bc6617946455806d0b66f4e119b6abde93fc70422fb5a399f01`.
- Last RED: selected example compilation failed on five canonical-to-nested type incompatibilities before any production edit.
- Last warnings/stops: the first subject baseline passed 44/44 but its missing report directory caused exit 70 before an immediate corrected 44/44 run; direct all-domain JavaSpec attempts stopped on profile/constructor boundaries without writes; module-wide diagnostics had generated-test-support classpath errors before production-only diagnostics passed; one provider WebSocket failure was retried with no missing tool event.
- RefactorKit retained transactions: `transaction-4c05a309-1833-4b0a-a71c-f9c5feeb1d33` and `transaction-67fb8c88-f396-4666-af3a-f656425ccc67`, each after one-file JDT-binding preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 14 stale nested imports across eight acceptance/reactive-application/reactive-repository-application/reactive-infrastructure files without compatibility aliases and perform its own acceptance/integration validation.
4. REQ-GOV-034 remains not implemented at the living-documentation level. Signing backend, signature exchange, key custody, current signer/scope authorization, trust administration, provider administration, application orchestration, persistence, and acceptance evidence remain outside this slice.
5. Broader ADR-0016 documentation synchronization remains outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Acceptance, application, repository-application, and infrastructure consumers: story-driven only.
- Separate pure-domain behavior continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 14 stale downstream imports to story-driven. After policy correction, re-delegate this immutable raw episode to dataset-writer for privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
