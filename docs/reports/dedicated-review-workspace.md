# A dedicated pull request page in the development web

Open a review from the **Pull requests** list or paste its URL into the acknowledged local development web. The page starts with the title, source and target branches, lifecycle state and merge requirements. The full review ID, repository, refs and recorded commits remain available below the actions. **Pull requests** in the repository navigation opens the first list page. Browser Back restores the previous list cursor. [Executable story REQ-WEB-056](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

| Browser journey | Verified outcome |
| --- | --- |
| Open review 052 directly in a repository with 53 open reviews | The individual endpoint is read. The list, project document, tree, history, language and statistics reads are absent. The review title, lifecycle and requirements are visible with the evidence panel collapsed. |
| Start on page two and select a review | Back restores the three remaining entries. Forward reads the same review. Keyboard activation of the parent tab returns to page one. |
| Delay delivery of the real repository ref response until the review opens | The operator can expand **Review status** while the header is loading. Resolving the Git ref updates the header and preserves the open panel and keyboard focus. |
| Revoke list permission while individual review access is still granted | The mobile browser reloads the review successfully. Opening the collection shows its access outcome. Back reopens the authorized review. |
| Revoke individual permission and reload | The selected title, evidence, actions and collection setup are absent from the denial view. |

## Appearance and interaction

The captures show the top of the initial viewport in Chromium against the executable JAR. The governed fixture requires two approvals and the named checks `build` and `security`. Both missing checks are visible on arrival, including on mobile. The [earlier requirements screenshots](review-merge-requirements.md) centered the summary further down the combined page.

| Desktop at 1440 × 900 | Mobile at 390 × 844 |
| --- | --- |
| [Desktop screenshot](dedicated-review-workspace/desktop.png) | [Mobile screenshot](dedicated-review-workspace/mobile.png) |

These captures document the initial review workspace. The current workspace has shared navigation across Overview, Conversation, Commits and Files changed, with the review requirements on Overview. [Current review workspace](review-workspace-navigation.md).

## Ownership and implementation

Web Experience owns the route and presentation of the request-scoped projection. The stable identity is the repository UUID plus its local review ID. Namespace Catalog admits the repository read, Code Review admits the individual or list operation, and Git Repository supplies the header ref independently. Opening the list repeats collection admission. No aggregate, persistence schema or authorization rule changed. The merge requirements retain the authority and scope described in the [evidence report](review-merge-requirements.md).

- [Route loading and navigation](../../graphical-web-frontend/src/app/router.js), [browser composition](../../graphical-web-frontend/src/app/browser-app.js), [repository views](../../graphical-web-frontend/src/app/views/repositories.js) and [responsive title](../../graphical-web-frontend/style.css).
- [Journey assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb056AcceptanceTest.java).
- The [repository navigation regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003RepositoryFirstAcceptanceHarness.java) checks the linked parent section on the individual route. It still verifies the repository identity, current ref, selected PR and lifecycle.

## Verification

The first behavioral RED found collection and sidebar content on the individual page. A second RED held the real ref response until after keyboard activation and found that the rendered panel lost its open state or focus. The browser scenarios exercise both changes against the local application. The packaged check uses an isolated installation and verifies ordinary vanilla and governed PRs, including returning to the collection.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb056AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb055AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb056AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

## Results

All 27 Maven projects passed in 07:48 min. The reactor and 207 Surefire XML suites agree on 476 executed Java tests with zero failures or errors, including 264 acceptance cases. The architecture regression contributed 26 passing scenarios. The final focused rerun passed all 13 executed steps. The frontend passed 353 tests across 37 files. The Gherkin parser counted 194 unique requirements and 310 concrete cases. The C4 workspace exported successfully.

The reactor logged 13 SSH shutdown warnings in 13 fixtures. The dedicated review scenario closed cleanly. The packaged launcher stopped gracefully.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-dedicated-review-red.log | `48849fe66efda2eef64443ef4ec61ebc5e57cc9fb21466aa07c281a8d4b497a7` |
| magrathea-dedicated-review-focus-red.log | `a374c5ea6ba730b4091cfee78fee42cc90202001af87d33a5d6d695e489bb5a9` |
| magrathea-dedicated-review-focus-green.log | `9b1ea02b69ef9b1af9e7ae35f8ef225e4f06db7803ef926294e23d3624f2710d` |
| magrathea-dedicated-review-final-focused.log | `b4128c8551c22277c235903c3cb8e3eb436770d21cc0b0ae934337fe85373b9b` |
| magrathea-dedicated-review-ui.log | `a80e62256bfbec0438ff55e0f1befbf21c6d89fbf4ea21b5b492d0aa4e5b6ca3` |
| magrathea-dedicated-review-jar.log | `ffc8b87729432e87e6bdb32e5f3c3475d8276a60562dc10252167ac564bad081` |
| magrathea-dedicated-review-inventory.log | `503a1496b0139d7b967529d47eaaab5a92aff7092a164e07b5eb0b330bfcbf50` |
| magrathea-dedicated-review-c4.log | `45144df84904cb823a1e690d495e275350bbd1059365d27b7baa647524bfb9fa` |
| magrathea-dedicated-review-reactor.log | `58733467a1119913f98897daaacc8e5f2987ad7678a7f2830897c50185520bb6` |

## Retry the selected review

`REQ-WEB-113` is `implemented-and-validated` in the no-login development web. The repository UUID and local pull request ID identify the review throughout the read. The browser handles the existing Code Review `review-read-unavailable` problem at the selected workspace. **Try again** repeats the individual detail request under current repository and review admission. It keeps the current URL, browser history and independent Git header context.

The workspace clears the earlier title, branches, requirements and actions while reading. An independent Git ref response updates the header without moving keyboard focus from the retry button. Successful retry returns focus to the workspace. A response held until another review opens leaves the newer review and its focus intact. Revocation before retry returns 403 and conceals the selected review.

The frontend change is in the [router](../../graphical-web-frontend/src/app/router.js) and [repository views](../../graphical-web-frontend/src/app/views/repositories.js). Browser verification uses the [canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb113AcceptanceTest.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [review journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java).

- The real SQLite lock produced HTTP 503 at the baseline. The workspace did not provide a retry. The final Cucumber scenario passed 12 executions with real contention, isolated browser navigation and independent revocation. RED log SHA-256 `f16662fc35b4db539faf04f31c2fcf778bfb2bd9bcea5934f82a1105d6bbf333`. GREEN log SHA-256 `2bfef02a1e16ba20a2e489b261641864250d0648d8c292303f3c9b720801086f`.
- The focused Maven reactor passed all 27 modules and 55 executed acceptance cases in nine suites, including 47 architecture cases and the 61-step stable Group grant migration scenario. The source snapshot retained access to the local Git object database in read-only mode. Reactor log SHA-256 `0c2bd8cae51dc6ccd25f26f7a4fd0d8aa176824f3e08f77187f16d3f4256de32`. Vitest passed 385 tests in 41 files. Test log SHA-256 `9e0c8451552330056f9fdf29c16fef3c3356786caed9311d2b1ecf3cf7b3faa7`.
- All 20 built frontend resources match the executable archive. Chromium 151.0.7922.34 on Java 21.0.11 exercised a disposable governed sample with real SQLite contention, recovered the exact review and verified its current requirements and keyboard focus at both widths. Archive SHA-256 `51d716115866b649d72d1b0564383d278a6cca1832ba7205c5dcf5ab9c8f1f93`. Runtime log SHA-256 `d9e01da7220adb50d3597ae35be0c75cc215ec59bc4262c9fb77a070e3565abd`. [Desktop](dedicated-review-workspace/review-retry-desktop.png), [Mobile](dedicated-review-workspace/review-retry-mobile.png).
- Structurizr exported the declared retry relation. Workspace JSON SHA-256 `9fc81930705e99982bc1e188029ee2fade4166abdab631b92cc785f2da473288`. [C4 source](../c4/workspace.dsl).
- The queue exited after the conversation reactor was stopped. The shared unfiltered rerun uses disk-backed temporary storage and covers the conversation, review detail and subsequent evidence changes.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb113AcceptanceTest,ReqWeb056AcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb055AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb111AcceptanceTest,ReqWeb112AcceptanceTest,ReqArch001AcceptanceTest,ReqSqlite013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
git diff --check
```

## Find an unexpected pull request error in the server log

In the no-login development web, **Error reference** identifies one unexpected read failure on the selected PR. Choose **Copy reference** and search the log output of the terminal that started `scripts/dev-web.sh`. The matching record contains `instance=` followed by the copied text. **Try again** reads the same selected PR under current permissions. If another unexpected failure occurs, the browser shows the new reference. Known temporary failures give their existing retry, while lost access follows the normal denial state.

The Web Experience adapter uses the existing `InternalFailureRecord` and RFC 9457 response. The browser accepts an instance only from an `application/problem+json` response with matching HTTP and body status 500, the exact `internal-error` type, and a canonical `urn:uuid:` value. The view draws its own text and copies only that value. Code Review and Namespace Catalog still own admission for the selected repository and PR. The reference identifies a single response and its operational log record.

`REQ-WEB-119` is implemented-and-validated. The RED case received a real 500 from the review read and found the operator reference missing. The promoted source passed one scenario and eleven steps. Chromium copied the exact reference recorded by the server and obtained a different reference on a second failed read. It verified current access, focus after recovery, and omission during real SQLite contention and denial. The focused reactor passed all 27 modules and 56 selected acceptance cases, including API correlation and 47 architecture cases. The frontend passed 386 tests across 41 files, including mismatched media and status, malformed instances and discard of server detail text.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb119AcceptanceTest,ReqWeb118AcceptanceTest,ReqWeb117AcceptanceTest,ReqWeb116AcceptanceTest,ReqWeb115AcceptanceTest,ReqWeb114AcceptanceTest,ReqWeb113AcceptanceTest,ReqWeb112AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The focused reactor log SHA-256 is `81c6742cc67c4f737bcc357412b00bf2fa7ea467f820ee9575686222a03f4a6d`. A direct Cucumber run verified the final scenario status tag and behavior. Its log SHA-256 is `28c3d40200d83433a572df2be97282f8d9f55042747ef928e17937ce81cad792`.

The executable JAR contained the 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 exercised the matching reference, copy confirmation and keyboard retry at 1440 and 390 pixels. Archive SHA-256 `625a33bc8d0f2662b961f6137c6b41b2855edea27e9a302617f822c1935ed2a3`. Runtime log SHA-256 `4b922c997e0ca701303df3fedc7a68833563a70a1d7e615483e8e294ab380f5c`. [Desktop](dedicated-review-workspace/error-reference-desktop.png), [mobile](dedicated-review-workspace/error-reference-mobile.png).

The unfiltered run on this increment passed `REQ-WEB-117` and received `SIGTERM` while running `REQ-WEB-118`, before the final reactor summary. Its log SHA-256 is `af3ec3c099b9be3c5e65acc373920b5f49d00f045155802f6c63c6452c46497e`. The focused reactor above includes both requirements and the new reference scenario.

[Canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java), [problem parser](../../graphical-web-frontend/src/app/repository-read-problem.js), [router](../../graphical-web-frontend/src/app/router.js) and [review workspace](../../graphical-web-frontend/src/app/views/repositories.js).
