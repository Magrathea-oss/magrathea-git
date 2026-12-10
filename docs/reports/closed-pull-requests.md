# Browse closed and merged pull requests

In the no-login development web, open **Pull requests → Closed** to find authorized closed and merged reviews. Each row links to the exact review and displays its recorded title and status. **Next page** continues after the last visible review. **First page** returns to the start of Closed. Browser Back, reload and **Try again** preserve the filter and cursor. The Open tab remains the default destination.

## Ownership and current access

Code Review owns the repository-scoped review identity and its lifecycle. Namespace Catalog supplies the stable repository UUID and current READ authorization through the existing application contract. Code Review checks the collection grant for each request. Its current-state SQLite repository reads the collection grant, individual view grants, cursor and terminal rows within one bounded read transaction. A partial index supports the ordered scan by creation time and review ID. The API returns up to 50 rows and checks for a further visible row before advertising the continuation.

A valid cursor identifies a visible CLOSED or MERGED review in the same repository. The read returns 404 for an unknown, open, foreign or newly concealed cursor. An authorized direct review remains readable after collection access is withdrawn. Catalog denial conceals the repository. The application translates the storage result to the immutable `ClosedReview` and `ClosedListing` projections. Each page is scoped to the stable repository UUID and its rows refer to exact review IDs. The projections live for one admitted read. The HTTP adapter serializes the projection and the browser follows its continuation.

## Verification

The canonical Cucumber story initially failed because the repository did not advertise Closed. Its database fixture contains 52 visible terminal rows with tied creation times, plus hidden, open and foreign reviews. The story checks exact titles and status, a cursor containing spaces and reserved characters, invalid filters, two pages, keyboard navigation, Back and reload. An exclusive SQLite lock exercises temporary unavailability and exact retry with focus restoration. Revocation checks cover the anchor, collection and repository grants.

The compiled architecture regression exposed a reference from HTTP to the Code Review repository port. The application now projects the terminal rows and all 48 architecture cases pass. The verified scope is the no-login development route and the current Code Review read boundary.

The desktop visual check caught an available Closed page labeled Unavailable by the navigation projection. The regression now checks the derived availability in the browser and the terminal row IDs in Vitest. Vitest passed 404 tests in 42 files.

The executable JAR with SHA-256 `4981647ae2d38e0095a9d98372c831399991b5d258c048efd3d3dc012a469844` embeds 20 resources that match the frontend build. Chromium and Firefox passed keyboard navigation, exact detail, Back and reload at 1440 and 390 CSS pixels. A second JVM reopened the same test installation. Both browsers restored the selected page, and a subsequent grant revocation concealed its cursor. The fixture uses an unborn Git repository to exercise the review independently of the default ref. Structurizr exported the C4 workspace with the existing hosted theme warning. [Desktop Firefox](closed-pull-requests/desktop.png), [mobile Chromium](closed-pull-requests/mobile.png).

The final affected Maven reactor passed 60 acceptance cases in 13 suites across 27 modules, including the 48 architecture cases. The inventory contains 299 requirements and 437 concrete cases.

| Evidence | Run file | SHA-256 |
| --- | --- | --- |
| Story RED | `red.log` | `cb6d334907f71d11298b12170631dc93a1b2e77a4e163257161d6f4652286bb3` |
| Navigation projection RED | `closed-navigation-red.log` | `16b10d6f23d330b30155cdd86c3cca623de30725af360f434adda78fd27954f8` |
| Final affected reactor | `final-reactor.log` | `1ee8320310e547d5ee72de6fe5f6879bc034601b9e62942bc1eccb9698732974` |
| Vitest suite | `frontend.log` | `80db0fed9691d945f3d2d4ebe6be304bba616b371c9202b6b1d88e5dec43d5ec` |
| Packaged browser run | `package/run.log` | `55aff47bd2baa354a70573f83dd762fc6339c6e58c92fd3b755678076e8c1562` |
| C4 JSON export | `c4-json/workspace.json` | `c7864a7bca192edd187c9d03fa3e19480926ff500fd0e8c58193a65841329160` |

```sh
run=$(cat target/web155-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb155AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Implementation paths

- [Code Review application reads](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [closed page port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ClosedPullRequestPagePort.java), [SQLite query](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteViewableReviewPages.java) and [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).
- [Application wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [catalog link](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java) and [review HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).
- [Browser router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [continuation](../../graphical-web-frontend/src/app/pull-request-page.js), [navigation projection](../../graphical-web-frontend/src/app/repository-widget-projection.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js) and [styles](../../graphical-web-frontend/style.css).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [architecture regression](../../src/test/resources/features/domain-driven-architecture.feature) [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb155AcceptanceTest.java), [browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java) and [controlled application boundary](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java).

## Find only merged pull requests

`REQ-WEB-278` is `implemented-and-validated` in the no-login development web under `ORV-046`. Choose **Pull requests → Merged** to browse viewable reviews with a recorded merge. **Search titles** keeps that lifecycle scope. The browser preserves the title and exact page through detail navigation, Back, reload and retry. **Closed** still includes all viewable terminal reviews.

Code Review owns the recorded lifecycle and the current-state review repository. `ReviewCollection` is an immutable query selection with Open, Closed and Merged scopes. It has no independent identity, lifecycle or persistence. Namespace Catalog admits current repository READ by stable UUID. Code Review checks the collection grant, then the SQLite reader checks the current collection and individual grants while applying the scope and optional title in one snapshot. It pages the resulting rows in creation-time and review-ID order. A cursor is an exact visible review ID that must still match the query. The application checks the returned identities, scope and rows before Web Experience renders links or results. Commit objects and Git refs remain owned by Git Repository.

The Story first failed because authorized detail did not advertise the Merged relation. A subsequent architecture run found a repository-port enum in the HTTP dependency graph. The application now exposes the collection through its own projection. The four-suite focused run passed 88 scenarios and 404 steps. The final focused access check passed one scenario and ten steps. The test fixture contains both terminal states with identical recorded Git tips and tied creation times. The Story checks exact 50+3 merged rows, a 50+2 title result with literal wildcard characters, out-of-scope cursors and individual and collection revocation. A collection denial still permits a separately viewable detail. The architecture Story verifies fresh authorization and rejects a closed row or mismatched title query in the Merged projection.

The affected Maven reactor passed 108 Cucumber scenarios and 720 steps across 24 suites and 27 modules. The standalone executable contained 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px verified keyboard paging, detail navigation, Back and reload at the exact search. The isolated SQLite check found the same durable review statuses and titles after browsing and verified that revoking the cursor's individual grant concealed its continuation. A second packaged check used the isolated data from a real governed merge. Native Git confirmed that the audited result is the published target tip and has the submitted source as an ancestor. Merged returned that exact review. Vitest passed 514 tests in 48 files. The visual preview and C4 JSON export passed. Structurizr emitted its hosted theme advisory.

```bash
run=$(cat target/merged-collection-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb278AcceptanceTest
bash "$run/verify.sh" focused-boundary ReqWeb278AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb155AcceptanceTest,ReqWeb157AcceptanceTest
bash "$run/verify.sh" focused-access ReqWeb278AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend test
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
python3 "$run/package/probe-published-merge.py" "$(cat "$run/package/merge-fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/merged-collection.qNDI324i`. Maven log SHA-256 values are `5fc281a46faa066cdac2a77245c1f7dee2a45eb82a6f159e80ccb0c5036be60e` for `semantic-red.log`, `48c8125d746eaa82aec19842dd9c1037eb1e32fa4bc4573da1120afb78299670` for `focused-boundary.log`, `14c3c1ffd2bd7ed2524af15195d81d80bc135e214f63754b5b489f128867aef0` for `focused-access.log`, and `f5ccc592386d21bb3e9a181a558e0029c5469af9262cb2a54fab3b1d8ee41a58` for `affected.log`. Packaged checks are in `package/probe.log` and `package/probe-published-merge.log`.

- [Product Story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb278AcceptanceTest.java), [fixture and browser tests](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java), [Story steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [boundary Story](../../src/test/resources/features/domain-driven-architecture.feature), [boundary steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java)
- [Collection scope](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ReviewCollection.java), [terminal read port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ClosedPullRequestPagePort.java), [title read port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ReviewTitlePagePort.java), [application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [current-state adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [SQLite pages](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteViewableReviewPages.java)
- [Catalog relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser route](../../graphical-web-frontend/src/app/route-codec.js), [continuation validation](../../graphical-web-frontend/src/app/pull-request-page.js), [router](../../graphical-web-frontend/src/app/router.js), [collection view](../../graphical-web-frontend/src/app/views/repositories.js)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-278), [feature inventory](../../src/test/resources/features/README.md)
