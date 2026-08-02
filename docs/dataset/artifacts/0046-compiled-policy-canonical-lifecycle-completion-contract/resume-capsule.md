# Resume capsule — CompiledPolicy canonical lifecycle-completion contract

- Base commit/tree: `e34e82c9689dc71cd8a7919c41d634848206def3` / `d35274a9c0778fb206094ed1c935fcffab5bad77`
- Exact sealed worktree tree: `17e9909442ba991f010ead63d1706cdc0f053a3a`
- Requirement/slice: `ADR-0016`, `REQ-GOV-015`, `REQ-GOV-016` / `ADR-0016-CANONICAL-LIFECYCLE-COMPLETION`
- Product owner: `spec-driven`
- Current behavior: canonical lifecycle-completion declaration and complete facts authorize the exact ordered D2 development integration, M1 production integration, unsigned annotated tag, and expected-R1 source deletion under required atomicity, with deterministic explanation and unchanged approval/check gates.
- Shadow boundary: all 23 completion/shared `CompiledPolicy` shadows are absent. The new example also verifies four leaves already canonicalized by an earlier episode remain absent.
- Explicit exclusion boundary: support-finish roots remain present and their policy body is unchanged after qualifier normalization. `LifecycleCompletionInteraction`, `LifecycleInteractionRule`, and `ReintegrationBehavior` are byte-stable; `CompiledPolicy.resolveHotfixFinishEffects(...)` is exactly unchanged. REQ-GOV-035 was not promoted.
- `CompiledPolicy.java`: SHA-256 `996f9c604a10ef7fe76625e7efae926ce52e95767bcbab2210c37be1c40a2cd1`, 49,112 bytes.
- `CompiledPolicyCompiler.java`: SHA-256 `d3c79d3915da8a6eba6cadfc5ec2dcf1513e57f8189e4d2ba7619fcb8c414f38`, 11,883 bytes.
- `CompiledPolicySemanticFields.java`: SHA-256 `ce1bedb0e5a36e1332c75cb8922755e4d832f9324453820ba125fecc37836dc8`, 26,226 bytes.
- `HotfixReintegrationPolicy.java`: SHA-256 `82b276dbfb5763c856668b1c26a79fa49d0e27ce3cb3d72b5770178d3c85889c`, 8,219 bytes.
- `LifecycleCompletionPolicy.java`: SHA-256 `8282128025120b13689c9c7defeaf1a32857ca60294980a25bdf914ce42d002d`, 15,071 bytes.
- `SupportFinishPolicy.java`: SHA-256 `2ff4c17a173918b139e94dd9a0a8eeb55d1d42b23723150e64a70aae243baa4f`, 12,642 bytes.
- `TagSigningPolicy.java`: SHA-256 `de125c1d6328f14652f930fd949f393de0b3346a1795d551cbba24e27d573255`, 5,676 bytes.
- `LifecycleCompletionDeclaration.java`: SHA-256 `771a15d0e4e2a030ffec76d7bba666aed894990fbe00d76ef62b2e6618a3ad46`, 3,376 bytes.
- `LifecycleCompletionDeclarations.java`: SHA-256 `7295876f447fe29b4312647e281b717839e9a6a66cdfa46c49718d0656c7a115`, 10,503 bytes.
- `CompiledPolicySpec.java`: SHA-256 `14255066df55039f600afd4fca6503c58882818999518fd026d81de32d4f0269`, 239,403 bytes.
- Canonical-source stability: all 23 top-level target sources exist in base and final trees; 22 are byte-stable. The changed canonical declaration and its helper have identical non-import bodies after nested-qualifier normalization. Reused operation/mapping/source-class/disposition sources are byte-stable.
- Last sealed verification: focused JavaSpec 1/1; REQ-GOV-015/016 regression 2/2; complete `CompiledPolicySpec` 43/43; all domain JavaSpec examples 110/110; Maven domain 110 tests with zero failures/errors/skips; all 42 pre-existing methods/results retained; no removed assertion; production RefactorKit diagnostics clean; semantic hash `sha256:c143830ce7cc4fdda66293d4eb26bdb7cb9a5c3a346860f2aa44d4c53941538b`; exact ten-path patch/tree bound.
- Last RED: selected example compilation failed because canonical `LifecycleIntegrationDeclaration` could not satisfy nested declaration components and canonical `LifecycleCompletionFacts` could not satisfy the nested authorization signature.
- Last warning/stop: two corrected baseline invocations failed without writes; nested-symbol RefactorKit probes failed closed; dry-run reported no pending generation but one skipped/non-executable example due its classloader boundary. Dataset derivation later stopped on four parent-owned `AGENTS.md` contract failures.
- RefactorKit retained transaction: `transaction-a6e4b36e-6117-4834-9606-db528ee8d055` after inspected JDT-binding preview.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Raw dataset status: `ACCEPTED_RAW`, `BEHAVIOR_VERIFIED`.
- SFT/curator status: no candidate; not ready for independent review.
- Clean spec-driven rerun required for candidate: no.

## Unresolved work

1. `bdd-java-planner` owns correction of four current `AGENTS.md` contract failures through the proper policy owner: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
2. After policy correction, dataset-writer must derive a new privacy-safe SFT candidate from this immutable trace, remove private roots and harness trailers only in the derived view, run the workflow-owned candidate validator, and then request a separate read-only dataset-curator review.
3. Story-driven must migrate 106 stale nested-type references across 20 downstream Java files without compatibility aliases and perform its own acceptance/integration validation.
4. Support-finish and the partial REQ-GOV-035 interaction contract remain outside this behavior and must not be promoted through downstream migration.
5. Documentation and broader ADR-0016 synchronization remain outside this chronology-only dataset pass.

## Allowed next work

- `docs/dataset/**`: dataset-writer may preserve raw evidence and later append a derived candidate/validation record.
- `AGENTS.md`: parent-owned policy correction only; dataset-writer must not edit it.
- Application, repository-application, infrastructure, and acceptance consumers: story-driven only.
- Separate pure-domain vocabulary continuations: spec-driven only after planner approval and a fresh sealed RED/GREEN cycle.
- Product/specification rerun: not required solely for dataset candidacy; do not rewrite this sealed history.

## Next permitted action

The parent corrects the project contract gate and may independently delegate the 106 downstream stale references to story-driven while preserving the support/partial-interaction exclusion. After policy correction, re-delegate this immutable raw episode to dataset-writer for privacy-safe candidate derivation. Do not rerun or rewrite the successful spec-driven trajectory solely to satisfy the current policy gate.
