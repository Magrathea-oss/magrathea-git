# Handoff: story-driven → bdd-java-planner

## Status
STOP — `SPECIFICATION_AMBIGUITY` (REQ-WEB-020 scenario is not executable against the real backend HAL; no glue written, no fake fixture).

## What was done this slice
- Confirmed the RED baseline for the re-authored REQ-WEB-020 management scenario: `ReqWeb020AcceptanceTest` runs **198 tests / 1 error / 197 skipped** — all 25 scenario steps are **undefined** (0 matching glue). The existing `ReqWeb020PackagedRuntimeSteps` glue targets the OLD layout-only scenario text and no longer matches.
- Investigated whether the re-authored scenario can be driven against the REAL NamespaceCatalogRestHandler + real Sqlite persistence + real SPA (the task's requirement), reading the real handler and frontend source.
- Deleted the temporary non-compiling probe `ReqWeb020HalProbe.java` (it was untracked and broke `test-compile`); restoring `test-compile` GREEN.
- Determined the scenario is internally inconsistent AND inconsistent with the real backend HAL contracts, so writing glue that "passes" would require weakening Gherkin or changing off-limits backend HAL. Per story-driven discipline, returned `SPECIFICATION_AMBIGUITY` instead of fabricating progress.

## Concrete contradictions (feature src/test/resources/features/vanilla-graphical-web.feature)

1. **Group detail HAL (lines 182-183)** assert the `engineering` GROUP representation advertises `urn:magrathea-git:rel:create-repository` and `urn:magrathea-git:rel:repositories-navigation`. The real `NamespaceCatalogRestHandler.groupRepresentation` (web-experience-adapter/.../NamespaceCatalogRestHandler.java) advertises only `self` + `child-groups-navigation` + `create-subgroup`. `create-repository` and `repositories-navigation` are advertised only on the repository LISTING page and repository DETAIL (REQ-WEB-021/028, @implemented-and-validated). So these Given steps cannot pass against the real backend.

2. **Repository `kind` (line 184)** asserts repository `engineering/platform/road-runner` has kind `VANILLA`. The real backend repository representations (listing summary + detail) expose NO `kind` field, so the VANILLA suppression and kind rendering cannot be driven from real HAL.

3. **Given seeds vs Then creates (internal contradiction)**: Given (lines 182-184) establishes `engineering` group and `engineering/platform/road-runner` repository as current state, while Then (lines 188-190) submits create forms that "create root group `engineering`", "create subgroup `engineering/platform`", and "create repository `engineering/platform/road-runner`" — each guaranteed to 409 sibling-conflict because the items already exist. Even the charitable "start-empty" reading fails at create-repository (see #1).

Also: the frontend `router.goGroup` derives `create.repository` from the GROUP representation (`advertisedHref(group, CREATE_REPOSITORY_REL)`), which the real backend never advertises; the repository create form would not render against the real backend without a frontend change to read it from the repository-listing representation.

## Recommendation
Delegate `gherkin-writer` to reconcile the REQ-WEB-020 scenario with the real HAL contracts before any browser glue:
- Re-word lines 182-183 to place `create-repository` / `repositories-navigation` on the repository listing/detail representation (consistent with REQ-WEB-021/028), or declare them on the group's repository-listing surface explicitly.
- Resolve the create-vs-seeded conflict: either start the catalog empty and create engineering → platform → road-runner sequentially, or create distinct items.
- Add `kind` to the backend repository representation (backend/domain change, currently off-limits per planner) OR drop the `kind`/VANILLA steps from REQ-WEB-020 if kind is not part of the backend contract.
- Frontend: `goGroup` should derive the repository create form affordance from the repository-listing representation (where the real backend advertises create-repository), not from the group representation.

After gherkin-writer reconciliation, re-delegate `story-driven` to write the live-REST glue + harness (real SPA + real NamespaceCatalogRestHandler + memory bearer + CDP) and re-run RED→GREEN.

## Verification evidence
- `./mvnw -q test-compile` → **PASS** (exit 0) after deleting the probe.
- REQ-WEB-020 acceptance: `./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb020AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` → **RED**, `tests=198 errors=1 skipped=197 failures=0`; scenario steps all undefined (25 steps, 0 matching glue).

## Provenance
- `implementationPromptVersion: bdd-java-story-driven-v6`
- `workflowName: bdd-java`
- `toolRegistryFingerprint: UNAVAILABLE (no harness tool registry trace supplied)`
- `captureMode: UNAVAILABLE (no harness raw-event-stream trace variables supplied)`
- `implementationTraceId: unavailable` ; `rawEventStreamLocation: unavailable`
- `baseCommit: 130ce9be1002b1c430d7f739aea788940a90a2b3` ; `baseTree: 82cb4e524aee5fc05bf45affaf37d0a716a641b0`
- `finalCommit: 130ce9be1002b1c430d7f739aea788940a90a2b3` ; `finalTree: 82cb4e524aee5fc05bf45affaf37d0a716a641b0` (working tree clean; no production/glue changes)
- `filesChanged: none (probe ReqWeb020HalProbe.java deleted; it was untracked)` ; `preEditHashes/postEditHashes: none`
- `redEvidence: ReqWeb020AcceptanceTest tests=198 errors=1 skipped=197, scenario steps 0/25 matched`
- `greenEvidence: none — scenario not executable as written against real backend`
- `verificationCommands: ./mvnw -q test-compile (PASS); ./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb020AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false (RED)`
- `datasetRecordingRequested: false`
- `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`
