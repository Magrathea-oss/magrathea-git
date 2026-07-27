# REQ-GOV-035 Analysis: Fixed Hotfix Interaction Against One Lifecycle Snapshot

## 1. Existing Domain Model (REQ-GOV-016 baseline)

### Current hotfix finish pattern

| Component | Module | Status |
|---|---|---|
| `FinishHotfixUseCase` | `repository-governance-reactive-application` | **Existing** (REQ-GOV-016 vertical slice) |
| `FinishHotfixCommand` | `repository-governance-reactive-application` | **Existing** |
| `FinishHotfixReceipt` | `repository-governance-reactive-application` | **Existing** |
| `HotfixFinishState` | `repository-governance-reactive-repository-application` | **Existing** |
| `HotfixFinishIntent` | `repository-governance-reactive-repository-application` | **Existing** |
| `HotfixFinishCompletion` | `repository-governance-reactive-repository-application` | **Existing** |
| `LocalBareHotfixFinishAdapter` | `repository-governance-reactive-infrastructure` | **Existing** |
| `SqliteHotfixFinishStore` | `repository-governance-reactive-infrastructure` | **Existing** |
| `GitFlowHotfixFinishSteps` | `acceptance-tests` | **Existing** |

### Current interaction/reintegration model (CompiledPolicy.java)

| Domain type | Purpose |
|---|---|
| `LifecycleReintegrationSelector.ACTIVE_RELEASE_ELSE_DEVELOP` | **Dynamic selector**: if exactly one active release matches the declared ref, reintegrate there; otherwise fall back to develop |
| `LifecycleReintegrationDeclaration` | Declares which integration is dynamic, the selector type, fallback target, and active-source class |
| `LifecycleReintegrationFacts` | Carries selector input facts (expected/current snapshot ID, declared active ref, current active refs) |
| `LifecycleReintegrationResolution` | Resolution outcome: either a selected target ref or a diagnostic (STALE, MISSING, MULTIPLE, AMBIGUOUS) |
| `LifecycleCompletionDeclaration` | Declares the full hotfix/finish completion with 2 integrations, reintegration, tag, disposition, atomicity |

### Current interaction capability completeness (NextSchemaCapabilityCompleteness.java)

| Enum value | Role |
|---|---|
| `Decision.BLOCK_WHILE_RELEASE_ACTIVE` | Capability-level decision for `capabilities.releaseHotfixInteraction` |
| `Decision.REINTEGRATE_ACTIVE_RELEASE` | Capability-level decision for `capabilities.releaseHotfixInteraction` |
| `Decision.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` | Capability-level decision for `capabilities.releaseHotfixInteraction` |
| `CanonicalPath.RELEASE_HOTFIX_INTERACTION` | Capability path with allowed decisions `BLOCK_WHILE_RELEASE_ACTIVE`, `REINTEGRATE_ACTIVE_RELEASE`, `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` |
| `CanonicalPath.HOTFIX_FINISH_INTERACTION` | Per-operation presence choice (`lifecycles.hotfix.finish.interaction`) |
| `CanonicalPath.RELEASE_FINISH_INTERACTION` | Per-operation presence choice (`lifecycles.release.finish.interaction`) |

---

## 2. Gap Analysis: What REQ-GOV-035 Adds

### 2.1 Fixed interaction vs. dynamic selector

**Current**: `LifecycleReintegrationSelector.ACTIVE_RELEASE_ELSE_DEVELOP` is a **dynamic selector** that resolves at authorization time based on current active-release state. It can fall back to develop.

**REQ-GOV-035**: The profile **fixes** the interaction at declaration time. The request cannot select another interaction. Three fixed interactions are defined:

| Interaction | Semantics |
|---|---|
| `BLOCK_WHILE_RELEASE_ACTIVE` | **Deny** the entire operation if any release is active. No ref transaction. |
| `REINTEGRATE_ACTIVE_RELEASE` | **Require** exactly one active release. Reintegrate into production AND the active release. Two independent MERGE_COMMITs. Four-ref atomic batch. |
| `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` | **Require** exactly one active release. Reintegrate into production, the active release, AND develop. Three independent MERGE_COMMITs. Five-ref atomic batch. |

Key differences from the current model:
- `BLOCK_WHILE_RELEASE_ACTIVE` has **no current equivalent** — the current model always proceeds unless the selector is ambiguous/stale/missing/multiple.
- `REINTEGRATE_ACTIVE_RELEASE` is close to the current `ACTIVE_RELEASE_ELSE_DEVELOP` but **never falls back to develop** — if no active release exists, it follows a "separately declared no-release target".
- `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` adds a **third integration** (develop) that the current model doesn't support.

### 2.2 No-release target

The scenario says: *"when no release is active, the operation follows its separately declared no-release target instead of inventing an active-release ref"*.

The current `resolveReintegration` falls back to `reintegration.fallbackTargetRef()` (develop) when no active release exists. REQ-GOV-035 requires a **separate no-release target** declared in the declaration, not an automatic fallback. This is a new field in the declaration.

### 2.3 Integration counts vary by interaction

| Interaction | Integrations | Atomic ref batch size |
|---|---|---|
| `BLOCK_WHILE_RELEASE_ACTIVE` | 0 (denied) | 0 |
| `REINTEGRATE_ACTIVE_RELEASE` | 2 (production + active release) | 4 (update production, update release, create tag, delete source) |
| `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` | 3 (production + active release + develop) | 5 (update production, update release, update develop, create tag, delete source) |

The current `LifecycleCompletionDeclaration` **requires exactly 2 integrations**. REQ-GOV-035 needs variable integration counts.

### 2.4 "Stale, missing, multiple, or ambiguous active-release state denies the complete operation"

The current model has diagnostics for these conditions (GOV-LIFECYCLE-026..028) but they are **per-operation denials** — they deny the authorization and produce no effect plan. REQ-GOV-035 confirms this behavior but adds a nuance: for `BLOCK_WHILE_RELEASE_ACTIVE`, even a valid active release should deny the operation (it's not a selector error — it's the intended behavior).

### 2.5 Tag directly targets production commit

The scenario says: *"an allowed tag directly targets the resulting production commit"*. The current model already does this (`tagTargetObjectId().equals(main.newObjectId())` in `validateGitResult`). This is already satisfied.

---

## 3. Required New Domain Model Elements

### 3.1 `HotfixFinishInteraction` enum (or similar)

A new domain enum needs to be introduced. It should NOT reuse `NextSchemaCapabilityCompleteness.Decision` because that enum has different semantics (ENABLED, DISABLED, etc.) and is for capability completeness, not domain interaction.

**Suggested location**: `CompiledPolicy.java` (domain module) as a top-level enum or inner enum.

**Suggested name**: `LifecycleCompletionInteraction` or `HotfixFinishInteraction`

**Values**: `BLOCK_WHILE_RELEASE_ACTIVE`, `REINTEGRATE_ACTIVE_RELEASE`, `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP`

### 3.2 Modified `LifecycleReintegrationDeclaration`

Current record:
```java
public record LifecycleReintegrationDeclaration(
    LifecycleIntegrationId integration,
    LifecycleReintegrationSelector selector,   // always ACTIVE_RELEASE_ELSE_DEVELOP
    String fallbackTargetRef,
    LifecycleSourceClass activeSourceClass)
```

Changes needed for REQ-GOV-035:
- Replace `selector` with `interaction` of type `LifecycleCompletionInteraction`
- Add `String noReleaseTargetRef` (the separately declared no-release target)
- The `fallbackTargetRef` is no longer a fallback — it becomes the **no-release target**

The `LifecycleReintegrationSelector` enum can remain but will have a single value `ACTIVE_RELEASE_ELSE_DEVELOP` for the current REQ-GOV-016 path. REQ-GOV-035 uses `interaction` instead.

### 3.3 Modified `LifecycleCompletionDeclaration`

Current constraint: `integrations.size() == 2`

Changes needed:
- Allow 2 or 3 integrations depending on interaction
- Validate integration count against interaction:
  - `BLOCK_WHILE_RELEASE_ACTIVE`: integrations can still be 2 (the denial happens at authorization, not declaration)
  - `REINTEGRATE_ACTIVE_RELEASE`: 2 integrations
  - `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP`: 3 integrations (production, active release, develop)

### 3.4 New `resolveReintegration` logic for fixed interactions

Current `resolveReintegration` handles `ACTIVE_RELEASE_ELSE_DEVELOP`:
- If no active refs → fallback to `fallbackTargetRef`
- If exactly one matching active ref → select that ref
- Otherwise → diagnostic

New logic needs three branches:

**BLOCK_WHILE_RELEASE_ACTIVE**:
- If any active refs exist → diagnostic: `GOV-LIFECYCLE-029` (new) — "Cannot finish hotfix while release is active"
- If no active refs → select `noReleaseTargetRef`

**REINTEGRATE_ACTIVE_RELEASE**:
- If exactly one matching active ref → select that ref
- If no active refs → select `noReleaseTargetRef`
- If multiple/ambiguous → diagnostic as current

**REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP**:
- Same as REINTEGRATE_ACTIVE_RELEASE for the active-release integration
- Plus a second integration for develop (always present)
- The effect plan includes 3 integrations instead of 2

### 3.5 New diagnostics

| Code | Description |
|---|---|
| `GOV-LIFECYCLE-029` | `Lifecycle completion is blocked while a release is active.` |
| `GOV-LIFECYCLE-030` | `Lifecycle completion interaction requires an active release but none is present and no-release target is not declared.` |

### 3.6 Modified effect plan for variable integrations

The `LifecycleCompletionEffectPlan` currently builds effects from `declaration.integrations()` — always 2 integrations + 1 tag + 1 delete = 4 effects.

For `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP`, the effect plan needs 5 effects (3 integrations + 1 tag + 1 delete). The effect plan structure (`List<LifecycleCompletionEffect>`) already supports variable counts — the constraint is in `LifecycleCompletionDeclaration` and the authorization logic.

### 3.7 Modified `FinishHotfixCommand`

The command already carries `acceptedDeclaredActiveReleaseRef`, `acceptedCurrentActiveReleaseRefs`, `acceptedActiveReleaseObjectId`, `acceptedMainObjectId`, `acceptedDevelopObjectId`. For REQ-GOV-035:

- Add `acceptedInteraction` — the fixed interaction value that the profile declares
- Add `acceptedNoReleaseTargetRef` — the declared no-release target

### 3.8 Modified `HotfixFinishState`

The state already carries `declaredActiveReleaseRef`, `currentActiveReleaseRefs`, `expectedActiveReleaseObjectId`. For REQ-GOV-035:

- No structural changes needed — the state already captures the active-release snapshot

### 3.9 Modified `FinishHotfixUseCase`

The use case needs changes to:
1. Read the fixed interaction from the compiled policy declaration (not from the command/state)
2. Route to interaction-specific logic instead of the generic `ACTIVE_RELEASE_ELSE_DEVELOP` selector
3. For `BLOCK_WHILE_RELEASE_ACTIVE`: deny immediately if any active release ref is present
4. For `REINTEGRATE_ACTIVE_RELEASE`: validate exactly one active release, no develop integration
5. For `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP`: validate exactly one active release, add develop integration
6. Handle the "no-release target" for each interaction

### 3.10 Modified `GitFlowHotfixFinishSteps`

The acceptance steps need new scenarios for:
- `BLOCK_WHILE_RELEASE_ACTIVE` denial
- `REINTEGRATE_ACTIVE_RELEASE` with exactly one active release
- `REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP` with develop integration
- No-release target fallback when no active release exists

---

## 4. Schema/Compiler Changes

### 4.1 `StrictNextSchemaYamlParser`

The YAML schema needs to accept the interaction value in the `lifecycleCompletions` declaration and in `reintegration`:

```yaml
lifecycleCompletions:
  - operation: finish-hotfix
    reintegration:
      interaction: REINTEGRATE_ACTIVE_RELEASE
      noReleaseTarget: refs/heads/main
```

The current parser has `choice("interaction", CanonicalPath.HOTFIX_FINISH_INTERACTION)` as a **presence** choice (checks that the field exists). REQ-GOV-035 needs to parse the **value** of interaction and pass it to the compiled policy.

### 4.2 `NextSchemaCapabilityCompleteness`

The capability completeness validation already validates `capabilities.releaseHotfixInteraction` as a global decision and `lifecycles.hotfix.finish.interaction` as a presence choice. REQ-GOV-035 adds no new completeness constraints — the capability model already covers the three interaction values.

---

## 5. Relationship with Existing Patterns

### 5.1 REQ-GOV-016 (existing hotfix finish)

REQ-GOV-035 builds on the REQ-GOV-016 vertical slice:
- Same ports (`BeginHotfixFinishPort`, `ExecuteValidatedHotfixFinishPort`, etc.)
- Same infrastructure (`LocalBareHotfixFinishAdapter`, `SqliteHotfixFinishStore`)
- Same durable intent pattern
- Same idempotency/replay mechanism
- Same atomic ref batch pattern

**Key difference**: REQ-GOV-016 uses the generic `ACTIVE_RELEASE_ELSE_DEVELOP` selector. REQ-GOV-035 uses **fixed interactions** that change the behavior at authorization time.

### 5.2 REQ-GOV-028..034 (other Git Flow variants)

REQ-GOV-035 is part of the `full-git-flow-and-bounded-workflow-variants.feature` alongside:
- REQ-GOV-028: lifecycle start
- REQ-GOV-029: lifecycle abandonment (already implemented)
- REQ-GOV-030: maintenance/support lines
- REQ-GOV-031: alternative merge topology
- REQ-GOV-032: source disposition
- REQ-GOV-033: controlled disposable-ref rebuild
- REQ-GOV-034: signed-tag trust
- REQ-GOV-036: cross-repository integration
- REQ-GOV-037: semantic parity
- REQ-GOV-038: conformance/legal actions
- REQ-GOV-039: deterministic explanations
- REQ-GOV-040: migration

### 5.3 REQ-GOV-030 (support finish)

The `SupportFinishDeclaration` and `SupportFinishFacts` in CompiledPolicy already model a related but simpler pattern (single integration, DISABLED reintegration). REQ-GOV-035's hotfix finish is structurally similar but has 2-3 integrations, a dynamic reintegration target, and variable interaction.

---

## 6. Implementation Strategy

### Recommended order

1. **Domain model first** (spec-driven, JavaSpec):
   - Add `LifecycleCompletionInteraction` enum to `CompiledPolicy.java`
   - Modify `LifecycleReintegrationDeclaration` to hold `interaction` and `noReleaseTargetRef`
   - Modify `LifecycleCompletionDeclaration` to allow 2-3 integrations
   - Modify `resolveReintegration` to handle three interactions
   - Modify `authorizeLifecycleCompletion` to build variable-size effect plans
   - Add new diagnostics (`GOV-LIFECYCLE-029`, `GOV-LIFECYCLE-030`)
   - Write JavaSpec tests covering all three interactions + no-release target

2. **Schema/compiler** (spec-driven):
   - Modify `StrictNextSchemaYamlParser` to parse interaction value
   - Modify `CompiledPolicyPersistenceFields` to encode/decode interaction
   - Add YAML validation for interaction values

3. **Application orchestration** (story-driven, Cucumber):
   - Modify `FinishHotfixCommand` to carry accepted interaction
   - Modify `FinishHotfixUseCase` to route on interaction
   - Add acceptance tests for each interaction variant

4. **Infrastructure** (story-driven):
   - No changes expected to `LocalBareHotfixFinishAdapter` or `SqliteHotfixFinishStore`
   - The Git execution port already supports variable integrations

### Risks

| Risk | Mitigation |
|---|---|
| `LifecycleCompletionDeclaration` requires exactly 2 integrations — changing this breaks existing REQ-GOV-016 tests | Add a factory method or constructor that enforces 2 for the legacy path; the new path allows 2-3 |
| `resolveReintegration` currently returns a resolution with either a target ref or a diagnostic — BLOCK_WHILE_RELEASE_ACTIVE denial is not a selector diagnostic | Add a new diagnostic code and handle it at the authorization level, not inside the resolution |
| The `FinishHotfixUseCase` currently validates 4 effects exactly (`validateExactPlan`) — this breaks for 5-effect plans | Parameterize the expected effect count by interaction |
| `selectorCandidate` in `FinishHotfixUseCase` always prefers active release over develop — BLOCK_WHILE_RELEASE_ACTIVE needs the opposite | Add interaction-aware selector logic |
| The acceptance steps `GitFlowHotfixFinishSteps` are tightly coupled to REQ-GOV-016's specific setup — adding REQ-GOV-035 scenarios needs careful parameterization | Add a new test class or extend the existing one with parameterized setup methods |

---

## 7. Summary

| Aspect | Current state (REQ-GOV-016) | Required for REQ-GOV-035 |
|---|---|---|
| Interaction model | `LifecycleReintegrationSelector.ACTIVE_RELEASE_ELSE_DEVELOP` (dynamic) | `LifecycleCompletionInteraction` enum (fixed, 3 values) |
| Integration count | Exactly 2 | 0, 2, or 3 depending on interaction |
| No-release behavior | Fallback to `fallbackTargetRef` (develop) | Separate `noReleaseTargetRef` declared in profile |
| BLOCK_WHILE_RELEASE_ACTIVE | Not supported — always proceeds | Deny with stable diagnostic if any release active |
| Effect plan size | Always 4 effects | 0 (denial), 4 (REINTEGRATE_ACTIVE_RELEASE), or 5 (REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP) |
| Domain enum for interaction | None (capability-completeness `Decision` enum exists but is not a domain model) | New `LifecycleCompletionInteraction` in `CompiledPolicy.java` |
| YAML schema | Parses `interaction` as presence choice only | Needs to parse interaction value |
| Acceptance tests | REQ-GOV-016 scenarios only | New REQ-GOV-035 scenarios for all three interactions + no-release target |
