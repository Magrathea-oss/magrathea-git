# Page through repository ref name matches

When the initial ref catalog is truncated, **Find a branch or tag** searches the admitted names. **Next** and **Previous** traverse branch and tag matches in bounded windows. Each result shows the captured target for its ref. Selecting a branch or commit tag opens that commit even if its ref subsequently moves.

Git Repository owns the matching names, symbolic HEAD, ref target IDs and reftable update indexes. Every page resolves catalog context and checks current READ permission by UUID. Hosted Git binds each continuation to that UUID, the exact query, both window sizes, symbolic HEAD and the matching ref state. It checks the generation before continuing and captures the evidence again before returning. A changed scope or ref generation produces a typed 409 without ref content. The browser clears the old results and asks the operator to submit the search again.

The cursor is an immutable application protocol document carrying a bounded page index and a SHA-256 generation. It expires when the scoped ref evidence changes. The bounded read projection carries that identity separately from the existing Git ref snapshot. The server advertises continuation links for a name search. Both lists advance independently at their configured limits on the same page. An exhausted list can be empty while the other list continues. Neither the cursor nor a HAL link grants read access.

The admitted ceiling remains 1,024 total refs. The browser requests 64 branches and 64 tags at a time. Each response returns ordered windows without totals. Search pages stay in the current view, and the selected commit gets a canonical Code link. Administration and deployment evidence are separate.

## Verification

The RED story returned a truncated first search result without a next link. The log SHA-256 is `af2bc7e359f84e923f913da93360b9171b29030b883adfecbe103408ffa3e63f`. An intermediate regression caught an addition to the established Git ref snapshot. The final page envelope retains the snapshot's original four components.

The story verifies asymmetric window limits, complete traversal in both directions, a terminal page, stale and malformed cursors, repository and query scope, and current grant revocation. Chromium changes a matching ref between requests, observes the conflict, restarts the search, then opens a commit found only on the last page. The controlled architecture example also verifies identity containment and repeated authorization on the continuation.

The related run passed 48 acceptance cases, including 41 architecture cases and the existing unfiltered Git and HAL ref-discovery contracts. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.

The executable JAR with SHA-256 `44dba152acdc77a1720fe92f05d87c3933ef011acb13e115830fd21591744bb4` passed with Temurin 21.0.13+9 and Chromium 151.0.7922.34 on an isolated no-login desktop and LOCAL mobile installation. The browser visited both pages in both directions, retained keyboard focus, disabled a blob tag, and selected the exact later branch. A package check confirmed that an unrelated ref addition preserved the cursor. Moving a matching branch away and back invalidated it. [Desktop without login](repository-ref-search-pagination/desktop.png), [LOCAL mobile](repository-ref-search-pagination/mobile.png).

An asymmetric package check followed a third page with tag matches after the last branch. A graceful Java 21 process restart over the same unchanged installation returned the same page using the existing continuation.

The full Maven reactor passed in 13 minutes and 12 seconds across 27 modules. The reactor log and Surefire XML account for 527 executed tests, including 315 acceptance cases and 212 other tests. The reactor log SHA-256 is `c82abea977a379d8a0ddaad4843544cf1d165c48e963477e9d82c028905fa515`.

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export CHROME_BIN
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb086AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb086AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb085AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Requirement](../../src/test/resources/features/repository-revision-selection.feature), [architecture story](../../src/test/resources/features/domain-driven-architecture.feature), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb086AcceptanceTest.java), [browser and HTTP steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

[Continuation document](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RefSearchCursor.java), [read projections](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java).

[Browser view](../../graphical-web-frontend/src/app/views/repositories.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [navigation](../../graphical-web-frontend/src/app/router.js), [styles](../../graphical-web-frontend/style.css). The existing [HAL harness](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java), [browsing journey](../../acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/acceptance/RepositoryBrowsingProductionJourney.java) and [discovery journey](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo006/acceptance/RepositoryRefDiscoveryProductionJourney.java) forward the page request.

## Recover the same branch and tag search window

`REQ-WEB-139` is `implemented-and-validated` for a failed continuation of **Find a branch or tag** in the no-login development web. An unexpected server error replaces previous matches and paging controls with **Error reference**, **Copy reference** and **Try again**. A typed Git storage outage shows its own explanation and admits the same retry. Recovery requests the submitted term and advertised cursor, clears the error and moves keyboard focus to the page status without adding a browser history entry.

Git Repository owns the combined ref window and cursor validity. Stable Repository Ref Discovery resolves the stable UUID and rechecks the current Namespace Catalog READ grant on each attempt. Web Experience retains the exact request and validated error instance in the current view. A changed matching ref requires a new search. Denial discards search results and the earlier revision suggestions from the same endpoint. In both cases the search field keeps its submitted term.

The fixture explicitly reloads Code after seeding refs. The first setup attempt used an unchanged route and timed out waiting for the search control. The meaningful RED then reached a genuine logged HTTP 500 after temporarily renaming the grant table in the isolated test installation. It failed on the missing operator reference. After the browser first recovered page two, the test expectation was corrected to include the tag's existing lightweight label. The final GREEN passed one scenario and eleven executions. It verifies exact HTTP requests, log and clipboard matching, typed storage recovery, HTTP 409 after ref movement, and HTTP 404 after current READ revocation.

| Evidence | SHA-256 |
| --- | --- |
| Setup attempt | `45960e614e7751f75c78d3427b29068cfb7e2f731ab12c269050aec61a915ac0` |
| Meaningful RED | `5072b10789ca745edc25c9e5bfceea7d41316332238d6a62c5dc9bad9e1f4466` |
| First browser recovery with tag assertion mismatch | `dbdfdf84aed47fe4e9a79493191187fc4708414ee90dcc4f7fcb7940127fc535` |
| Passing Cucumber story | `7caf955e40d5fbc2f57865265a69a1ed37b7e7ecd7ea11ea188497b44560a6ac` |
| Passing story after status promotion | `3da787b5ab22dc6e9d319662ca259ef95db79a803757f0203a9fc26f4b5a3544` |
| Affected Maven reactor | `0f0b591a319087849852871ee59210d8f80276c5b41f65b144ebd9c6f8b466ec` |
| Frontend build | `38a82b5d5abf381b55daba72eb786502cb5b64a10dfb248dddcd652246e058fd` |
| Frontend suite | `d5b5da91608fc61ea2410c4c0ac145c6ad4a59f7d06a5f605c8c324f22d1a36e` |
| C4 JSON export | `a8e4230c0fea05e69ff89039826c82cbbc63d93aaa93f918f127182f121b7bf8` |

The Maven reactor passed 58 executed acceptance cases, including 47 architecture cases, across 27 modules. The frontend build and 386 tests in 41 files passed. Structurizr exported the C4 model with a warning about the hosted default theme.

The executable JAR with SHA-256 `08efa90421f043a1c508ee0fc4747c513608875c5a1878c8cd6cca160e9a3d10` contains all 20 built frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34, the stand-alone no-login installation matched the log and clipboard and restored the exact page and focus in both mounted views.

- [Code at 1440 pixels](repository-ref-search-pagination/code-error-reference-desktop.png)
- [Pinned directory at 390 pixels](repository-ref-search-pagination/directory-error-reference-mobile.png)

The selector's initial window has its own recovery. [Initial revision recovery](repository-read-recovery.md#recover-the-initial-revision-selector). `ORV-066` remains open for repository-wide read failures and broader manual acceptance.

```sh
run="$PWD/target/web139.GgB9cgrM"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export TMPDIR=$(cat "$run/chromium-tmp-location")
runners=ReqWeb139AcceptanceTest,ReqWeb138AcceptanceTest,ReqWeb096AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb139AcceptanceTest.java), [browser steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [router](../../graphical-web-frontend/src/app/router.js), [view](../../graphical-web-frontend/src/app/views/repositories.js).
