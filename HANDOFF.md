# Handoff: story-driven → bdd-java-planner

## Status
2 of 3 acceptance test failures resolved. 1 remaining (hash mismatch).

## Resolved Fixes

### ReqGov030 — Policy YAML malformed for supportFinishDeclarations
**File**: `StrictPolicyYamlValidator.java`
**Fix**: Added `resolveInstanceMapping(Node)` helper that handles both scalar enum values and mapping (prefix/pattern) instanceMapping in tag sections.

### ReqGov031 — NullPointerException "publications"
**File**: `SupportFinishSteps.java`
**Fix**: Added `@Before("@REQ-GOV-031")` / `@After("@REQ-GOV-031")` lifecycle methods.

## Unresolved Issue

### ReqPush003/004/005 — Semantic hash mismatch
The workspace refactoring (pre-existing uncommitted changes) converted lifecycle transitions and support finishes to `LifecycleCompletionDeclaration` at YAML parsing time, bypassing domain-level compatibility wrappers. This changes the hash.

- Code produces: `5851f9cbf3927a36fb73b036f581e1249d3c8717929fce18f350d53393da1d8b`  
- Feature file has: `665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d`

Two options:
1. **spec-driven**: Fix `CompiledPolicySemanticFields.normalizedFields` / `CompiledPolicyCompiler.composeSnapshot` to preserve old hash for profiles without lifecycle declarations.
2. **gherkin-writer**: Update feature file parameters to new hash.

## Files Changed
- `repository-governance-reactive-infrastructure/.../StrictPolicyYamlValidator.java`
- `acceptance-tests/.../SupportFinishSteps.java`
- `acceptance-tests/.../ProtectedMainQuarantinedPushAcceptanceHarness.java`
- `acceptance-tests/.../StaleExpectedOldPushAcceptanceHarness.java`

## Provenance
- `implementationPromptVersion: bdd-java-story-driven-v6`
- `workflowName: bdd-java`
- `toolRegistryFingerprint: UNAVAILABLE (no harness trace)`
- `captureMode: UNAVAILABLE`
- `datasetRecordingRequested: false`
- `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`
