# Find pull requests by title

In the no-login development web, open **Pull requests**, enter text in **Search titles** and choose **Search**. The result uses the selected **Open** or **Closed** collection. Switching tabs keeps the submitted text and starts at the first matching page. **Clear search** restores the selected collection. **Next page** continues after the last visible match. A copied location, Back, reload and **Try again** preserve the exact submitted text, lifecycle and cursor.

## Ownership and matching

Code Review owns the current review title and lifecycle. Namespace Catalog supplies the current repository READ decision for the stable repository UUID. Code Review repeats collection admission before reading. Its SQLite current-state repository joins the collection and individual view grants and applies the title and lifecycle criteria in the same snapshot as cursor validation. The ordinary Closed collection and title search share the SQLite keyset read. The unfiltered Open collection keeps its existing ID list.

The query carries up to 128 Unicode characters. Matching uses a literal substring after NFC normalization and locale-independent lowercase conversion. The characters `%` and `_` are literal. The read walks the selected repository collection in creation-time and review-ID order and returns up to 50 visible matches. A continuation requires an exact review ID that is currently visible and matches the selected title and lifecycle. A revoked, foreign or nonmatching anchor returns 404. The application verifies the returned repository, criteria, cursor and rows before projecting them to Web Experience. The browser follows the advertised template and validates the advertised continuation.

The search projection lives for one admitted read. The SQLite adapter uses the existing current-state tables and paging indexes. Title matching scans candidates within the selected repository and lifecycle. The 50-row bound applies to returned results.

## Verification

The canonical story initially failed because the repository lacked a title-search affordance. It seeds 52 visible terminal matches with tied creation times, one open match, hidden matches, a different repository and a viewable wildcard-looking nonmatch. It checks a two-page Closed result, the distinct Open result and action, and literal Unicode matching. The mobile browser exercises tab selection, review detail, Back, reload and an exact retry after SQLite contention. Revoking the anchor hides its result and refuses the continuation. Catalog revocation clears the visible rows.

Vitest passed 408 tests in 43 files. The new tests cover exact URL encoding and rejection of a continuation that changes the submitted text or lifecycle.

The executable JAR with SHA-256 `1610057ec26b698d57fa2dced2f16c65a877e77f9ff5e1e8fc1c98f821871cf6` embeds 20 resources matching the frontend build. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels passed keyboard search, switching collections, both pages, detail navigation, Back, reload and clear. A second JVM reopened the same data and retained the exact continuation until its anchor grant was withdrawn. Structurizr exported the updated C4 workspace with the existing hosted theme warning. [Desktop Firefox](pull-request-title-search/desktop.png), [mobile Chromium](pull-request-title-search/mobile.png).

The affected Maven reactor passed 60 acceptance cases in 12 suites across 27 modules. This includes 49 architecture cases and regressions for the unfiltered Open and Closed collections, opening and closing a review, and review read recovery. The canonical inventory contains 301 requirements and 440 concrete cases.

| Evidence | Run file | SHA-256 |
| --- | --- | --- |
| Story RED | `red.log` | `8b986b5f94645bbee282ec305ca95f58aa3f59f8cd190bfdc5c10927929dbd83` |
| Focused reactor | `focused.log` | `34fc8e0644143c106958db8952d21b0e98c6980643033fcc5232058f4c0efd7f` |
| Final affected reactor | `final-reactor.log` | `4e754d00bd7a11351cf6a28ecbe705401fbf1175254e09dc8babc315248d2a74` |
| Vitest | `frontend.log` | `8f622ef5fa65d28715a0b9adec5b87e54ffbe6c6630cb31e15a8cf5ac76a10cd` |
| Executable package run | `package/run.log` | `4e2f5d8009ec6547649fc363733a4f55e93dd1f9b663a6ee82696a68aaaee9ad` |
| C4 JSON export | `c4-json/workspace.json` | `48d9aaa10dbb0749fe5984233273b413abb0149fa0bfd392c423ad9ead288117` |

```sh
run=$(cat target/web157-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb157AcceptanceTest,ReqWeb155AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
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

- [Code Review read boundary](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [title page port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ReviewTitlePagePort.java), [SQLite reader](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteViewableReviewPages.java) and [repository adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).
- [Catalog affordance](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [search representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser continuation](../../graphical-web-frontend/src/app/pull-request-page.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js) and [search view](../../graphical-web-frontend/src/app/views/repositories.js).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [architecture scenario](../../src/test/resources/features/domain-driven-architecture.feature) and [browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java).
