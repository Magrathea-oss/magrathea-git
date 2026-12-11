# Browse pull requests in the development web

**REQ-WEB-047 and REQ-ARCH-004 are implemented-and-validated.** An operator can open the Pull requests tab, follow a page of open reviews, inspect a review, and use Back to recover the previous page. The open-development installation resolves the operator through its existing admission mechanism. A new repository still requires a Code Review grant before the browser can list reviews. The story creates its review and grant fixtures directly in SQLite. The later development opening flow creates reviews. Operators can enable a browser-created repository from the stopped-service launcher. [Development review enablement](development-review-enablement.md). [Browser story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature).

## Who owns the read

| Boundary | Responsibility |
| --- | --- |
| Namespace Catalog | Resolves the current principal's authorized repository context by UUID. The bootstrap adapter translates catalog decisions into the Code Review application contract. The canonical path supplies display text. |
| Code Review application | Resolves that context for each subscription, then checks the current repository list grant or the grant to view the requested PR. It checks the repository identity on both results and the review ID on detail. An empty or denied permission decision stops the read before storage. A dependency failure terminates that request. |
| Code Review storage | The existing SQLite current-state repository owns review rows and grants. The adapter initializes its schema and paging index before first use on its bounded database scheduler. Existing rows and permissions retain their identities. |
| Web Experience | The handler extracts the principal, UUID, cursor or review ID and presents the application result. Each successful read response disables caching. The client follows the collection's advertised next link and exposes a first-page destination on continued pages. |

The page, catalog context and detail are immutable request-scoped projections. Review identity is the pair of repository UUID and repository-local textual ID. Numeric-looking historical IDs such as `42` remain valid. The change adds a read service and ports within the existing context. Review lifecycle and Git ref ownership remain at their established boundaries. [Application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [catalog translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogReviewRepositoryContext.java) and [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).

## What happens between pages

SQLite orders open reviews by creation timestamp and textual ID within one repository. Each page reads at most 51 rows from the indexed open list, returns up to 50 IDs, and publishes a next link only when another row exists. The continuation resolves its anchor and queries the following rows in one read transaction. A closed anchor retains its position. An unknown anchor and an anchor found only in another repository both yield HTTP 404. The existing lifecycle listing method still reads the whole collection for its legacy caller. The web path uses the bounded port. [Page contract](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/OpenPullRequestPagePort.java) and [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

Each page reflects the open reviews at the time of its query. If every following review closes, the browser offers **First page** and reports that there are no further open reviews. Reviews sorting before the cursor can be seen by returning to the first page. Counts derived from a continued or truncated page describe only the displayed page. The client checks the next link's origin, collection path and final visible ID. [Continuation validation](../../graphical-web-frontend/src/app/pull-request-page.js), [router](../../graphical-web-frontend/src/app/router.js) and [view](../../graphical-web-frontend/src/app/views/repositories.js).

## Review experience

The repository tab keeps the list and selected PR in one section. The list identifies reviews by ID. The detail shows the title, status and repository, and pairs each source and target ref with its recorded commit ID. The recorded IDs come from the authorized review snapshot and can differ from the current branch tips. Both values remain readable at the tested 390-pixel viewport. [Review view](../../graphical-web-frontend/src/app/views/repositories.js) and [layout](../../graphical-web-frontend/style.css).

GitHub gives a reviewer dedicated conversation, commit history, check and file-diff tabs. Magrathea currently supports finding and inspecting a PR, but a reviewer still needs another surface to discuss the change, inspect its diff or assess its checks. The subsequent [conversation increment](pull-request-conversation.md) adds reading the existing discussion. [GitHub’s pull request reference](https://docs.github.com/en/pull-requests/reference/pull-requests).

## Verification

The first architecture run found direct catalog and repository-port dependencies in the HTTP handler. The first browser run received HTTP 500 on a fresh database when a missing grant should have returned 403. A later browser run found an exhausted continuation claiming that the repository had no open PRs. The corrected story traverses two pages of 53 reviews with tied timestamps, a cursor containing reserved characters, a closed anchor, and an empty second page with 49 earlier open reviews. The initial detail view omitted both refs and tips even though the API returned them. Desktop and mobile Chromium now check their visible labels, exact pairing, viewport fit, keyboard navigation, reload and Back. Catalog revocation and the two independent review grants are tested through the production HTTP routes. Restarting on the populated pre-index schema verifies retained rows and grants and an indexed query plan. The architecture cases inject wrong repository and review identities, empty decisions and failing dependencies. [Browser and SQLite fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java) and [application boundary probes](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb047AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqPr001AcceptanceTest,ReqPr002AcceptanceTest,ReqPr003AcceptanceTest,ReqWeb002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb047AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused Maven run passed 31 executed cases, including 25 architecture cases. Vitest passed 333 tests across 32 files. Structurizr exported the revised workspace to JSON. [C4 workspace](../c4/workspace.dsl).

The full reactor passed all 27 projects in 05:40 min. Its console results and 191 Surefire XML reports agree on 437 executed tests, including 243 acceptance cases. All passed. The Gherkin inventory contains 181 distinct requirements, each with a corresponding anchor in the requirements appendix.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-review-reads-red.log` | `e9bac03084b76e9e8d15b7969204b3aa1467b9dfc261035812f6c949059168bb` |
| `magrathea-review-reads-empty-red.log` | `3a153b5d3ca9ee8aeec319754d4beba8c8e85b1976f9c5a6889e2c84e6ece6a1` |
| `magrathea-review-detail-refs-red.log` | `3fe1052d825a61f24954a9ccf372cdfbdfe8ac17239d9aca18725e71cebc011d` |
| `magrathea-review-detail-refs-green.log` | `0aac4c6f3f4dc0b12d0af196a26844ae6816a0cd513236d98a51dcc80b26dc2b` |
| `magrathea-review-detail-refs-frontend.log` | `b03c085d5c068e3e187754845288fb1f5b74c115ee5c0ef028bd708e9cf59372` |
| `magrathea-review-detail-refs-reactor.log` | `240ef2509e799fc9f7ae86ea4027d461b63a29bd4145dec2bfeb307a6182e330` |

The subsequent conversation increment adds reading comments. Later reports track review writes, diffs, approvals and check results. [Collaboration delivery sequence](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Retry a busy collection page

`REQ-WEB-110` is `implemented-and-validated` for the open pull request collection in the development web. The existing SQLite current-state store owns the reviews and their grants. Its bounded scheduler reads the collection grant and the ordered page. A SQLite busy or locked result on either read maps through the Code Review application to the sanitized `review-collection-unavailable` HTTP 503. The adapter presents the declared application failure.

The browser clears the earlier review rows and links before displaying the new state. **Try again** follows the failed request URI for the same repository and continuation. The request resolves current catalog context and the current collection grant again. A denial clears the retry and the listing. A separate individual view grant can still admit review detail. The existing no-login setup hint is available for the corresponding denied collection.

- The canonical RED reached the production HTTP handler with an exclusive SQLite lock on the disposable Code Review database and received a generic 500. Log SHA-256 `b15cc21821484a76d7c384880872c93b2f58072b5e615226d9febdd35461f8af`.
- The first isolated GREEN passed one scenario and nine executions. The packaged review then showed the generic failure label in both the selected tab and its collection panel. The expanded browser check reproduced the duplicate label. Log SHA-256 `fded3ae6ec8e0e64d345eef91bc9d3810549d90f64d330ea3bac03ddce9398c5`.
- The final isolated GREEN passed one scenario and nine executions. Chromium preserves the literal continuation containing reserved characters, shows the temporary status in the collection panel, recovers by keyboard and receives a 403 when the collection grant is revoked. The individual view remains readable. The API check verifies the 503 type and sanitized body. Log SHA-256 `a3d30b173c21440dd7cd239659b966d38ef909f79b3146a762a5625f1fa0fd55`.
- The frontend passed 385 tests in 41 files and the production build passed the asset and path checks. Test log SHA-256 `9405e36d3e85dfb43150e4a21818d6ad16cf7c3b2c8015982ffc6ee37e2df3e6`. Build log SHA-256 `c19c7b16af8b45e4572074217dd5351673c57ef2ed66cdc23d1785dc8d7ebd89`.
- The standard Maven JAR contains the 20 verified web assets byte-for-byte. The executable passed on Java 21.0.11 and Chromium 151.0.7922.34 in open development desktop and authenticated LOCAL mobile. Each browser sees a real SQLite lock surface as 503 and uses the same continuation after the lock releases. Archive SHA-256 `723f34eeb3dfbcb5c11c621c7c13e52d88cca490f74392d0d4e1bd114eb18c90`. Runtime log SHA-256 `f5a2fdf05ef77e3b6b4a2a1fcb023aadec589c37a08ca52a84d0e645c7cdd921`. [No-login desktop](pull-request-read-boundary/review-retry-desktop.png), [LOCAL mobile](pull-request-read-boundary/review-retry-mobile.png).
- The final isolated Maven reactor passed 27 modules and 55 selected acceptance cases across nine suites in 2 minutes 54 seconds. The console and Surefire reports agree on the executed cases, including 47 architecture cases. The tested sources match the working files for the feature, application and adapter changes. Log SHA-256 `aca9680bec22256e57390b909f1f5209c7512b84b01d3c907b92f3255b64ea41`.
- During the preceding unfiltered verification, the migration audit traversed the isolated copy under `target` and found a duplicate legacy-source file. The isolated build evidence now lives beside the project. The subsequent regular Maven reactor passed the unchanged migration scenario with 61 executions and the review recovery scenario with nine executions. Log SHA-256 `0751151eb468427a00d5466f58379c59fe56107b0f11af26c4fb6c684c184abd`.
- The unfiltered rerun passed all 27 modules in 20 minutes 44 seconds. Maven reported 557 executed Java tests in 264 suites, including 345 acceptance cases, with zero failures or errors. Log SHA-256 `7c32ae9d8af28beed1b171d1927bf5c60223ada0db07c192caf20f079913fac2`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb110AcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb057AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb050AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb109AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSqlite013AcceptanceTest,ReqWeb110AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
```

## Find an unexpected collection error in the server log

If an unexpected error interrupts an open pull request page in the no-login development web, the collection clears its prior results and shows **Error reference**. The operator can copy it and find the exact `instance=` record in the server log. **Try again** follows the same advertised page and cursor. A newly denied retry clears the reference and rows while an independently granted PR stays viewable.

Web Experience reuses the validated internal response reference, local log guidance and keyboard controls from the review detail. Code Review still owns the collection page and its admission. SQLite supplies the authoritative current list grant and rows. The browser binds its retry to the current relation, route and cursor.

`REQ-WEB-120` is implemented-and-validated. The initial Cucumber run received a real HTTP 500 and found the reference missing. The final run passed one scenario and nine steps. It matched the visible reference to the log, recovered the exact advertised continuation without adding a history entry, and checked current list denial and independent detail access. The affected reactor passed all 27 modules and 54 selected acceptance cases. The frontend build and 386 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb120AcceptanceTest,ReqWeb119AcceptanceTest,ReqWeb118AcceptanceTest,ReqWeb117AcceptanceTest,ReqWeb113AcceptanceTest,ReqWeb110AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The focused reactor log SHA-256 is `d967dea66aa86801f58d5fe52b8af2736d3e20cda95af9ccaa84045d18db3e7c`. The direct check on promoted Gherkin has SHA-256 `4cb78c0e73b4355de6ac19f609e138e395a1933993f66d939ab2317236adb66f`.

The executable JAR contained 20 frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified the matching log reference, keyboard copy and exact retry at 1440 and 390 pixels. Archive SHA-256 `849fef521f7a631df87796bb6a76a7c2f97a34fb3b8aff003b93b1d60d082c04`. Runtime log SHA-256 `dfc14a291c32a7cff1fdfca5194c634ec54b173d2ce29d7f5d270ed51bd2a11e`. [Desktop](pull-request-read-boundary/error-reference-desktop.png), [mobile](pull-request-read-boundary/error-reference-mobile.png).

[Canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java), [router](../../graphical-web-frontend/src/app/router.js) and [collection view](../../graphical-web-frontend/src/app/views/repositories.js).

## Keep the first page failure visible

`REQ-WEB-149` is `implemented-and-validated` in the no-login development web. A direct first-page entry makes one collection GET. If that read fails, the page remains available to copy the original logged reference even after storage recovers. **Try again** makes one GET to the same relation with no cursor, keeps the location and history, and focuses the first restored review. A currently denied list read removes the old reference, retry and rows. A separately granted review can still be read.

Web Experience owns the result envelope for the displayed collection. Its identity is the active repository page and advertised collection relation, with the optional cursor defining the page. The route stays bound to that projection until the operator retries or navigates away. Code Review owns the current list grant and review page in its SQLite current-state repository. Namespace Catalog owns current repository admission. A retry follows the existing application contract for those checks. The browser still opens the collection for an unborn Git repository through the existing fallback.

The canonical RED used a populated bare Git repository and a real HTTP 500 from a disposable SQLite fixture. Chromium observed two collection GETs before any explicit retry. The focused GREEN passed one scenario and all 11 steps, including matching and copying the log reference, recovering the 50-row first page and removing it on current denial. Log SHA-256 values are `1b6427a981e3d17cb5f00beae953499cc062a93e82b3ef0fe426e080041de410` for RED and `73b1e64c8c68444fc7c43e7af155ac64ad4289b430c23385f391c088363ff430` for GREEN.

The executable JAR contained 20 frontend resources matching the production build. Java 21.0.11 with Chromium 151.0.7922.34 and Firefox 148.0.2 exercised direct entry at 1440 and 390 pixels. The harness restored the SQLite table before delivering the genuine failed response to the page. It matched the displayed reference to the server log and verified that the exact GET was sent again only after keyboard activation. [Desktop Firefox](pull-request-read-boundary/first-page-error-desktop.png), [mobile Chromium](pull-request-read-boundary/first-page-error-mobile.png).

The [repository error acceptance evidence](repository-read-recovery.md#check-error-recovery-in-the-packaged-development-web) records the package identity, related regression and test commands.

## Temporary collection admission recovery in the G01 candidate

The current candidate distinguishes a temporary Code Review store failure from a definitive collection denial when projecting an already-admitted repository. Only the temporary result advertises recovery relations. They do not grant list access: the existing collection query checks the current repository and collection permissions on every request. An empty decision continues to deny navigation. For a known continuation, the browser checks the recovery URI's origin and repository scope, retains the selected state, query and cursor, and reports a typed temporary error without stale rows. After a successful retry it reloads the repository representation and restores collection navigation only if the current authorized relation matches the same collection. A denial conceals rows and removes retry. The full affected reactor and image remain independent verification gates.

The focused Java 21 reactor passed REQ-WEB-048, 056, 062, 110, 120, 155, 157 and 278 plus 87 REQ-ARCH-001 cases: 95 executed, no failures, with 4,303 repeated-discovery skips. Its SHA-256 is `3a659704d1a54ca5526de0a3b8f3bedbecc9b2a6ab369d79926ea83dcf4cb1a4`. The frontend run passed 526 tests, including malformed, foreign-origin and wrong-repository recovery links; SHA-256 `63629a2f2bde08a7053bb8b20b9e1663ed118b8990237d08a49dcd43aed87816`. The prior open-only candidate passed REQ-WEB-110 but failed REQ-WEB-155, 157 and 278 during temporary collection recovery; its reactor digest is `45a7e62dbc885ec7b95184cad6b05c9a6e91dd5cd2320db263680c1a8f2bdb12`. An intermediate closed-state attempt reached retry but failed to restore navigation; the new candidate rechecks the current collection relation. G01's full reactor and image qualification remain open.
