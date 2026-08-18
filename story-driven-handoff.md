# Handoff: story-driven → bdd-java-planner

## Status
DELIVERED — backend PR REST slice for REQ-WEB-002 (pull-request listing + detail) implemented as real Cucumber glue + thin REST handler (RED→GREEN). Evidence recorded on branch `javaspec-reqweb005` (HEAD `d881b53`, changes uncommitted). Feature declared status `@not-implemented` preserved (frontend does not yet render the PR surface; backend slice is `implemented-not-e2e-validated`). No dataset/training artifacts created; `datasetRecordingRequested: false`.

## What was delivered this slice
Option B (live PR surface, no deferral). The pull-requests HAL rel advertised on the repository detail now resolves to a real handler, and the fake link-only PR acceptance was replaced with real route evidence.

- `PullRequestRestHandler.java` (new, web-experience-adapter) — thin WebFlux RouterFunction adapter following `extract -> delegate -> response`:
  - `GET /api/repositories/{repositoryId}/pull-requests` lists open PR IDs via `ListOpenPullRequestsPort`, gated by `ResolvePrincipalReadPermissionPort.mayRead`.
  - `GET /api/repositories/{repositoryId}/pull-requests/{pullRequestId}` opens PR detail via `LoadPullRequestPort`, gated by `ResolvePrincipalViewPullRequestPort.mayView`.
  - Stable repository identity resolved via `GroupCatalogService.findRepositoryDetail` BEFORE any authorization decision (REQ-NS-003); reads re-authorized at execution time by the code-review authorization ports; malformed UUID collapses to concealed 404.
  - Detail representation preserves `canonicalPath` + `repositoryId` (repository context) and advertises `code-tree` + `pull-requests` rels so the principal can return to repository code (REQ-WEB-002).
  - Reactive cardinality: `Mono` per 0..1 request; no `block`/`subscribe`/unbounded collect in production chains; blocking JDBC runs on the adapter's dedicated bounded scheduler.
- `PullRequestAccessDeniedException.java` (new, web-experience-adapter) — maps read/view denial to `403 Forbidden`; the adapter relays port denials, performs no policy.
- `LocalAuthenticationConfiguration.java` (modified) — wired `SqlitePullRequestRepositoryAdapter` (bounded-scheduler JDBC), `PullRequestRestHandler`, and `pullRequestRestRoutes` as beans; added both PR routes to the authenticated() security matchers.
- `ReqWeb002AcceptanceTest.java` (new) — Cucumber JUnit-platform runner filtered `@REQ-WEB-002`, glue `works.magrathea.git.repository.browsing.rest.acceptance`.
- `RepositoryBrowsingRestSteps.java` (modified) — REQ-WEB-002 step definitions delegating to the real harness.
- `RepositoryBrowsingRestAcceptanceHarness.java` (modified) — seeds a real SQLite PR store (open PR 42 + read/view permissions), wires the real `PullRequestRestHandler` into the RouterFunction, and replaces the anti-fake `requireCommitsAndPullRequestsSections` (link-presence-only) with real listing + detail route exchanges asserting PR 42 opens.

## RED evidence
- Baseline `./mvnw -q test-compile` → PASS (exit 0, HEAD d881b53, git clean apart from telemetry dirs).
- REQ-WEB-001 baseline: 1 scenario / 9 steps GREEN before changes.
- Active RED (`ReqWeb002AcceptanceTest`, explicit selector): `Expected status 200 but real exchange returned 500` at the pull-requests listing step and again at the PR detail step — the PR routes were absent (no `PullRequestRestHandler`). 1 scenario failed, listing/detail routes both non-200.

## GREEN evidence (verification commands + outcomes)
- `./mvnw -q test-compile` → PASS (exit 0; includes Vite build + copy-dist).
- `./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` → GREEN: **1 scenario / 9 steps passed** (anti-fake PR-section fix included).
- `./mvnw -pl acceptance-tests -am test -Dtest=ReqWeb002AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` → GREEN: **1 scenario / 6 steps passed**.
- `./mvnw -pl acceptance-tests -am test -Dtest=ReqAuth001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false` → GREEN: **1 scenario / 11 steps passed** — full production Spring context assembles with the new beans (no wiring/assembly regression).
- `git diff --check` → clean; `git diff --stat` shows 3 modified files (+239/-8) plus 3 new files.

## Changed files (this slice)
- New: `web-experience-adapter/.../adapter/PullRequestRestHandler.java`
- New: `web-experience-adapter/.../adapter/PullRequestAccessDeniedException.java`
- New: `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb002AcceptanceTest.java`
- Modified: `bootstrap-application/.../bootstrap/LocalAuthenticationConfiguration.java`
- Modified: `acceptance-tests/.../rest/acceptance/RepositoryBrowsingRestSteps.java`
- Modified: `acceptance-tests/.../rest/acceptance/RepositoryBrowsingRestAcceptanceHarness.java`

## Status wording
- Backend PR REST surface: `implemented-not-e2e-validated` (validated at real-RouterFunction acceptance level; full production-boot e2e of the PR routes not yet exercised, though the production context assembles).
- REQ-WEB-002 feature declared status: preserved `@not-implemented` (frontend does not render the PR surface yet).

## Provenance
- `implementationPromptVersion: bdd-java-story-driven-v6`
- `workflowName: bdd-java`
- `toolRegistryFingerprint: UNAVAILABLE (no harness tool registry trace supplied)`
- `captureMode: UNAVAILABLE (no harness raw-event-stream trace variables supplied)`
- `implementationTraceId: unavailable` ; `rawEventStreamLocation: unavailable`
- `baseCommit: d881b536f13fb19a25dfd8b0fab96ce5d03837ca` ; `baseTree: 112f4b7cdb987dbbbab8be90e82499e281169b8b`
- `finalCommit: d881b536f13fb19a25dfd8b0fab96ce5d03837ca` (HEAD unchanged; working tree carries the slice changes, not committed) ; `finalTree: 112f4b7cdb987dbbbab8be90e82499e281169b8b` (tree unchanged at HEAD)
- `redEvidence`: REQ-WEB-002 runner 1 scenario failed, PR listing/detail routes 500/absent
- `greenEvidence`: REQ-WEB-001 1/1 scenario 9/9 steps; REQ-WEB-002 1/1 scenario 6/6 steps; REQ-AUTH-001 1/1 scenario 11/11 steps; reactor test-compile EXIT=0
- `verificationCommands`: see GREEN evidence above
- `preEditHashes` (HEAD): harness `35969602f3868a0d3341100078de46dbf759117f`, steps `af19b5b8bbca75c33e512f359a96693672ff0180`, config `9201f4feeae8864cf0ba733349c7ab59c35bdb6c`
- `postEditHashes` (working tree): harness `6ad0522e74c62c93cf123e784ef6f706b43f8e77`, steps `68b6deb1fb7e0c50f4b0b766eb9b6f208b05a7e6`, config `29f5c1da3bcae90ac449b1a89c0da56f899f803b`, runner `84f09fd079e31359f1c24f7b2368583d6c76e6a0`, handler `5a933d0aa554e68d58e0a4c85026a71a5365fce5`, denied-exc `29b91a507f02378aceb5b41a76f3d290eef1f3cb`
- `datasetRecordingRequested: false` (mandatory for every story-driven handoff)
- `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`

## Next step for planner
- Frontend must render the PR listing/detail surface for REQ-WEB-002 to promote to `@implemented-and-validated`; until then the feature status remains `@not-implemented`.
- Independent `requirements-quality-reviewer` run against baseline `BL-REQWEB-GHFAM-IA-v1` before milestone promotion.
