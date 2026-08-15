# Handoff: story-driven → bdd-java-planner

## Status
DELIVERED — REQ-WEB-020 management scenario implemented as real Cucumber glue (RED→GREEN). Evidence recorded at commit `99105f0`; feature declared status `@not-implemented` is preserved. No production/backend/domain/persistence/authorization/HAL changes were made.

## What was delivered this slice
After `gherkin-writer` reconciled the REQ-WEB-020 management scenario with the real backend HAL contracts, `story-driven` wrote the live-REST Cucumber glue and acceptance harness driving the REAL SPA + REAL `NamespaceCatalogRestHandler` RouterFunction + REAL SQLite + real local security over one browser origin:

- `ReqWeb020ManagementAcceptanceHarness.java` — an `AutoCloseable` acceptance harness that starts the real `NamespaceCatalogRestHandler` RouterFunction on an empty SQLite database with the real local security layer, serves the packaged SPA (Vite bundle) and the HAL/RFC 9457 API from one browser origin, and drives a headless-Chrome instance over a dependency-free Chrome DevTools Protocol (CDP) client. It drives the create forms, injects the labelled test-only process-memory bearer substitution only into Chrome's served copy of the bundle (production bundle bytes unchanged), logs requests/storage, and asserts the truthful loading/empty/offline/truncated, accessibility, responsive, provenance, memory-only-bearer, no-persistence, reload/close-loss, no-login, and governance-suppression behaviors.
- `ReqWeb020ManagementSteps.java` — Cucumber glue matching the reconciled REQ-WEB-020 management scenario (feature `src/test/resources/features/vanilla-graphical-web.feature`, lines 189-220). Every step delegates to the real harness; no fake fixture, no hard-coded success, no state stored in the step definitions.
- `ReqWeb020PackagedRuntimeSteps.java` — removed **5 orphaned `@Then`** step definitions (`shellPresentsTruthfulStates`, `unsupportedCapabilitiesArePlanned`, `shellIsAccessiblyOperable`, `desktopAndMobileRemainUseful`, `iconsAreLocalAndProvenanceBound`) that duplicated the re-authored management scenario's Then wording and conflicted with the new management glue. A NOTE documents that the old-layout feature scenarios were re-authored away by `gherkin-writer` and the remaining packaged-runtime Given/When steps are orphaned (never matched by a current feature).

## Evidence
- `ReqWeb020AcceptanceTest` → GREEN: **1 scenario / 27 steps passed** (recorded cucumber summary at commit `99105f0`; surefire 198 tests / 0 failures / 0 errors / 197 skipped — only the `@REQ-WEB-020` scenario is active).
- `acceptance-tests/target/req-web-020/management-run.json` — schema `req-web-020-management-evidence-v1`, status `implemented-not-e2e-validated`, 32 checks. Backend identified as `NamespaceCatalogRestHandler RouterFunction + SQLite adapter`, same-origin runtime `http://127.0.0.1:44755`, packaged index/bundle SHA-256 pinned.
- Feature declared status remains `@not-implemented` (per planner instruction; not upgraded by evidence alone).

## Verification evidence
- `./mvnw -q test-compile` → PASS (exit 0).
- REQ-WEB-020 acceptance: `./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb020AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` → GREEN (`tests=198 errors=0 skipped=197 failures=0`; recorded cucumber summary 1 scenario/27 steps passed).
- Evidence JSON `acceptance-tests/target/req-web-020/management-run.json` generated with schema `req-web-020-management-evidence-v1`, status `implemented-not-e2e-validated`.

## Provenance
- `implementationPromptVersion: bdd-java-story-driven-v6`
- `workflowName: bdd-java`
- `toolRegistryFingerprint: UNAVAILABLE (no harness tool registry trace supplied)`
- `captureMode: UNAVAILABLE (no harness raw-event-stream trace variables supplied)`
- `implementationTraceId: unavailable` ; `rawEventStreamLocation: unavailable`
- `baseCommit: db5730c89d10e3a0a0b601881df9bbda7d235a1f` ; `baseTree: d36227d0995240aff2ad8fbc188ce5fab07d3206`
- `finalCommit: 99105f066976e07dfedca794c7b3577a609f4eb8` ; `finalTree: c337ce6aac7a6ecd118b0f82508556555ae16e6d` (delivered Cucumber glue, working tree clean)
- `filesChanged`:
  - `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementAcceptanceHarness.java` (new, 1818 lines)
  - `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementSteps.java` (new, 223 lines)
  - `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020PackagedRuntimeSteps.java` (removed 5 orphaned @Then; 46 lines changed)
- `preEditHashes/postEditHashes` (at commit `99105f0`):
  - `ReqWeb020ManagementAcceptanceHarness.java` post: `800de71e274e15901e255cd60d44c6cf20a8bbed7b2cfa78272a232ee54d5624`
  - `ReqWeb020ManagementSteps.java` post: `bc82636514b607d6bd50c5f940c1664d82fa84803e8b8a9ec06d4f0fc8c7e016`
  - `ReqWeb020PackagedRuntimeSteps.java` pre: `7528bc1903b4dde6229e324c6dd634a44fd793a6dc11906b828f4fc93573738d` ; post: `e53ab27261d2d6bfe7a83fcdb5192aa4cf3977de9069db37da19f22834432f1d`
- `redEvidence`: REQ-WEB-020 management scenario undefined glue (0 matching steps) before glue delivery
- `greenEvidence`: `ReqWeb020AcceptanceTest` 1 scenario/27 steps passed; `management-run.json` schema `req-web-020-management-evidence-v1` status `implemented-not-e2e-validated`
- `verificationCommands`: `./mvnw -q test-compile` (PASS); `./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb020AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` (GREEN)
- `datasetRecordingRequested: false`
- `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`

## Handoff corrections (this review slice)
Per review findings REQWEB020-HANDOFF-001 and REQWEB020-EVIDENCE-001, this handoff was updated from the earlier `SPECIFICATION_AMBIGUITY` STOP text to describe the ACTUAL delivered work at `99105f0`, and the evidence JSONs' baseline was corrected to the authoritative `BL-REQWEB020-SPA-UI-v1` (docs/baseline-reqweb020-spa-ui-continuation-receipt.md, SHA-256 `ed516c79b0c79494eac058014484bb4de3bdb625375d2713e941fd47e42fc848`):
- `acceptance-tests/target/req-web-020/management-run.json` — `baselineId` → `BL-REQWEB020-SPA-UI-v1`, added `baselineSha256`.
- `graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/browser-validation-report.json` — `baselineId` → `BL-REQWEB020-SPA-UI-v1`, added `baselineSha256`.
Check results were not altered. REQ-WEB-020 is NOT claimed `@implemented-and-validated`.
