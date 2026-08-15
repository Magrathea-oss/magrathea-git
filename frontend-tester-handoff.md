# Handoff: frontend-tester → bdd-java-planner

## Status
DONE — deployed `magrathea-git:0.1.0-reqweb020` (fecbcca2d5e2) as a fresh LOCAL-auth container on Docker host .161 and ran a real browser E2E for REQ-WEB-020. **BROWSER_E2E_PASS** (22/22 checks). REQ-WEB-020 remains `@not-implemented` until the final `requirements-quality-reviewer` PASS.

## Changed paths
- `graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/browser-e2e.mjs` — dependency-free CDP browser E2E runner for the deployed container (untracked new).
- `graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/browser-validation-report.json` — evidence, schema `req-web-020-management-evidence-v1`, status `implemented-not-e2e-validated`, 22 checks.
- `graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/*.png` — screenshots: empty, engineering-group, repository, planned-capabilities, responsive desktop, mobile 390x844, offline-fresh, truncated.
- No production/backend/domain/persistence/authorization/HAL changes; feature declared status untouched. Working tree otherwise clean at 99105f0.

## Docker deploy command + outcome
Built image already present on .161 from HEAD 99105f0 (prior run): `magrathea-git:0.1.0-reqweb020` id `sha256:fecbcca2d5e27ba...`.

Provision admin on fresh empty data dir (local-admin offline):
```
printf '<secret>' | docker run --rm -i --entrypoint java -v /var/lib/magrathea-git-reqweb020:/var/lib/magrathea-git magrathea-git:0.1.0-reqweb020 -jar /opt/magrathea-git/application.jar local-admin init --data-dir /var/lib/magrathea-git --username admin --secret-stdin
```
→ `Local administrator initialized.` (EXIT=0).

Run container (LOCAL auth, provisioned admin, empty catalog):
```
docker run -d --name magrathea-git-reqweb020 \
  -v /var/lib/magrathea-git-reqweb020:/var/lib/magrathea-git -p 8082:8080 \
  -e SPRING_PROFILES_INCLUDE=container \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_ENABLED=true \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_MODE=LOCAL \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_PUBLIC_ORIGIN=http://192.168.5.161:8082 \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_DATA_DIRECTORY=/var/lib/magrathea-git \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_INSTALLATION_ID=<uuid> \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_SQLITE_THREAD_CAP=2 -e MAGRATHEA_LOCAL_AUTHENTICATION_SQLITE_QUEUE_CAP=16 \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_CREDENTIAL_VERIFICATION_THREAD_CAP=1 -e MAGRATHEA_LOCAL_AUTHENTICATION_CREDENTIAL_VERIFICATION_QUEUE_CAP=16 \
  -e MAGRATHEA_LOCAL_AUTHENTICATION_SIGNING_THREAD_CAP=1 -e MAGRATHEA_LOCAL_AUTHENTICATION_SIGNING_QUEUE_CAP=8 \
  magrathea-git:0.1.0-reqweb020
```
Outcome: container Up, `0.0.0.0:8082->8080/tcp`; `GET /` 200 (SPA), `GET /api` 200 HAL discovery advertising `urn:magrathea-git:rel:local-credential-exchange`. Hosted deploy `magrathea-git` (old 0.1.0, 2222/8081) untouched.

## Browser E2E evidence (exact commands + pass/fail)
Real admin JWT obtained via deployed LOCAL credential-exchange `POST /_internal/local-credential-exchange` (200, Bearer, expires_in 900), then injected as memory-only bearer by rewriting the served bundle copy (CDP Fetch, marker `var e=null;function t(){return e}` → real bearer). Same-origin preserved: browser origin == configured public-origin `http://192.168.5.161:8082`.

```
cd graphical-web-frontend && npm test                       # GREEN 9 files / 47 tests
npm run build                                             # Vite PASS
cd /home/paperboy/workspace/projects/magrathea/git && ./mvnw -q test-compile   # PASS (exit 0)
node graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/browser-e2e.mjs \
  --base-url http://192.168.5.161:8082 --output ... --chrome /usr/bin/google-chrome-stable \
  --admin-username admin --admin-secret <secret>
# → BROWSER_E2E_PASS (apiRequestCount=32)
```
22 checks all PASS: emptyCatalog, createdRootGroup, engineeringForms, createdSubgroup, createdRepository, followsLinksOneLevel, advertisedSubmissions, liveReload, liveListingsFromHal, loadingState, plannedCapabilities, accessibility, responsiveLayouts, memoryBearer, noCredentialPersistence, securityProbe, noAlternateAuthentication, governanceSuppression, offlineState, reloadAndCloseLoss, truncatedState, assetProvenance. Browser Chrome/151.0.7922.108; screenshots captured.

## Ad-hoc origin
REQ-WEB-020's browser E2E is REST-based (SPA create-* affordances → real backend), so **no git push/clone was performed and no git remote was created or modified**. The project repo has one remote `test-repository` (`ssh://git@192.168.5.161:2222/~/engineering/platform/magrathea-git.git`), the existing ad-hoc test remote; no remote named `origin` exists, and it was left untouched. A git push/clone ad-hoc-origin test belongs to the SSH-git slices (REQ-SSH/REQ-REPO), not REQ-WEB-020.

## Unresolved risks
- `reverent_kalam` container on .161 runs the new image `0.1.0-reqweb020` with unpublished ports (2222/8080), Up 7h — a stray container not created by this slice; left untouched (not removed). Recommend planner/host review.
- Evidence status stays `implemented-not-e2e-validated`; promotion to `@implemented-and-validated` requires `requirements-quality-reviewer` PASS.
- Network to .161 was intermittently flaky during the session (transient timeouts); the final E2E ran stable with retries.
- Accessibility/no-login checks measured via CDP snapshot; no-login/governance verified on a fresh no-injection offline browser (no create forms), matching the Cucumber harness.

## Provenance
- `implementationPromptVersion: bdd-java-frontend-tester` (deployed-container browser E2E slice)
- `workflowName: bdd-java` ; branch `javaspec-reqweb005`
- `baseCommit: 99105f0` ; working tree clean except untracked `graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/` and this handoff file
- `datasetRecordingRequested: false`
- `datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN`
