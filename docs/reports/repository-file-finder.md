# Find a file in a selected Git commit

Open **Go to file** from **Code** or a directory. Enter a filename or part of a path and press Enter. Press Down from the search field to focus the first match, use Up and Down to move between results, and press Enter to open the selected file, symbolic link, or submodule. Escape returns to Code at the selected commit. Search URLs retain the query and commit, including after the branch advances. Back restores the search.

[Desktop](repository-file-finder/desktop.png) · [Mobile](repository-file-finder/mobile.png)

## Scope and ownership

Search matches the filename or relative path case-insensitively. Exact names and paths come first, followed by prefixes and other substring matches. Git order breaks ties. The result links regular files, executable files, symbolic links and submodules whose paths can be opened in the browser. The search returns up to 50 paths. It distinguishes an exhaustive empty result, additional matches and an incomplete traversal.

Git Repository owns the commit, traversal and result projection. The browsing application obtains the current grant for the stable repository UUID through Namespace Catalog before reading Git. The hosted reader bounds work at 10,000 tree entries, 1 MiB per commit or tree object, 32 MiB of tree data, 64 levels, and 4,096 path bytes. It closes Git resources before returning the result. Web Experience owns the form and links. The search traverses immutable Git objects on demand. For browsing by hierarchy, open [File tree](repository-file-tree.md).

## Verification

The first Cucumber run failed because a readable commit had no file-search action. The passing story uses native Git to check a nested path containing spaces, an accent and a literal hash. Chromium opens the result using the keyboard, restores it after branch movement, distinguishes empty and limited results, and verifies that newly opened search requests require current access. Application boundary scenarios check admission, authorization on each subscription, mismatched results and unsafe paths.

An independent run on the executable JAR compared three matching paths with native Git after the branch advanced. A fresh mobile Chromium instance opened the same search by URL and selected the older file from the keyboard.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb068AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb066AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The focused run passed 35 acceptance cases, including 32 architecture cases. The frontend passed 376 tests in 40 files. [Search view](../../graphical-web-frontend/src/app/views/file-finder.js), [executable story](../../src/test/resources/features/repository-revision-selection.feature), [hosted traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileSearch.java).

The first full run found that the existing Code workspace story still expected a planned control. The current `REQ-WEB-003` keeps the desktop toolbar positions and validates a native **Go to file** link. Narrow layouts place the live action above the planned controls so it stays visible and meets the 44-pixel target requirement. Both the workspace and file finder stories passed with the 32 architecture cases in the follow-up run.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am   -Dtest=ReqWeb003AcceptanceTest,ReqWeb068AcceptanceTest,ReqArch001AcceptanceTest   -Dsurefire.failIfNoSpecifiedTests=false test
```

An intermediate run stopped with process code 143 during repository reconciliation without recording a test failure. The final full reactor passed all 27 modules in 11 minutes 45 seconds. Its build log and 224 Surefire reports agree on 500 executed Java tests, including 288 acceptance cases, with zero failures and zero errors. The verified log SHA-256 is `7706c8ef1f596f3aec10302da98e584356ac5bef80f59c4449e523a82579a85b`.

## Recover a failed search

**Try again** repeats a failed search when the application reports temporary Git storage unavailability or a ref conflict. It uses the already submitted term and the same repository UUID and commit without reloading the document or adding a history entry. The search field receives focus after the reply so Down can reach the first match. A denied read displays an explanation while keeping the query visible. An exhaustive empty search retains its own message. Stable Repository Browsing still checks the current READ grant and validates the exact result. The browser holds only the presentation and current navigation state.

The meaningful RED observed a real `503` and failed because the browser had no storage explanation or retry. Its log SHA-256 is `f44111a0b991539c81dbf496a813e50fdfa948269254d32ac344171fc493c843`. The browser story checks recovery of the original file after the branch advances, request equality with the failed attempt, current permission after revocation, and no stale results. A controlled delay holds a successful retry from the real server while a newer search completes with no matches. Delivering the held reply preserves the newer query and result.

The related run passed 43 acceptance cases, including 38 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the updated C4 workspace to JSON.

The executable JAR with SHA-256 `df81df399185a458445df73a015914fa21a40ae1be352e7a8076f6b8e24b2b37` ran on two isolated loopback installations. Chrome for Testing `151.0.7922.34` verified a real storage `503` and an exact in-document retry on no-login desktop and authenticated LOCAL mobile. Desktop used the keyboard. Mobile used a pointer and retained the current bearer in memory. The LOCAL run also checked a real `404` for a missing commit and the resulting explanation with no search results or retry action. [No-login desktop](repository-file-finder/recovery-desktop.png), [LOCAL mobile](repository-file-finder/recovery-mobile.png).

The full reactor passed in 12 min 15 s. The Maven log and Surefire XML agree on 515 executed tests across 233 suites and 27 modules, including 303 acceptance cases and 212 other cases, with zero failures or errors. The verified log SHA-256 is `52f79241754e2965493ef0330f8336b375f3567464d4f0b05a2d8d32f5758262`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb077AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb077AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb076AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Manual screen-reader coverage and broader production load remain open. The later [search capacity evidence](repository-search-capacity.md) measures a bounded workload. [HAL response handling](../../graphical-web-frontend/src/app/hal-client.js), [route and read retry](../../graphical-web-frontend/src/app/router.js), [file finder](../../graphical-web-frontend/src/app/views/file-finder.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js), [requirement](../../src/test/resources/features/repository-revision-selection.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb077AcceptanceTest.java).

## Find an unexpected file search error in the server log

When a submitted **Go to file** search fails unexpectedly in the no-login development web, it shows a copyable **Error reference** for the matching `instance=` in the server log. The previous filenames disappear and the submitted term stays visible. **Try again** reissues the original search at the captured Git commit. It preserves the URL and history, returns keyboard focus to the search field and allows Down to reach the restored result. A rejected retry clears the reference and continues to conceal filenames.

Stable Repository Browsing obtains current catalog READ for the repository UUID. Git Repository owns filename matching and the bounded search projection. Web Experience keeps the validated operator reference with the failed search and repeats the current advertised file search relation. [Browser view](../../graphical-web-frontend/src/app/views/file-finder.js), [router](../../graphical-web-frontend/src/app/router.js) and [canonical feature](../../src/test/resources/features/repository-revision-selection.feature).

`REQ-WEB-136` is `implemented-and-validated`. The RED produced a logged HTTP 500 with a temporarily unavailable grant table in the isolated SQLite fixture. The browser displayed the failed result without the reference. The seven passing executions checked the reference against the log, advanced the branch, restored the exact matching path for the original term and verified a current READ denial on a later retry. RED SHA-256 `753a89a9e4719df6d7bd9b113437e10c06f18c222ba205833284a16c267fb435`. GREEN SHA-256 `45167f1417f98557bb3f74d4de4793699d5603006182985be09459b9f975ff2c`.

The packaged app recovered the exact search, keyboard focus and clipboard value on desktop and mobile. [Desktop](repository-file-finder/file-error-reference-desktop.png), [mobile](repository-file-finder/file-error-reference-mobile.png) and [shared verification commands and results](repository-commit-search.md#find-an-unexpected-commit-search-error-in-the-server-log).

## Find a symbolic link or submodule

`REQ-WEB-175` is `implemented-and-validated` in the no-login development web. The finder labels symbolic links and submodules and opens their own detail views. A path and its kind belong to the repository UUID and selected commit. Git Repository reads the kind from the committed tree. Stable Repository Browsing rechecks current Namespace Catalog READ and validates the query and result paths. Web Experience advertises and checks the same concrete entry relations as directory browsing. The response uses `Cache-Control: no-store`.

Native `git ls-tree` confirmed modes `120000`, `160000` and `100644` for ranked exact, prefix and substring matches. The story replaces the symlink with an ordinary file and removes the gitlink in a later commit. Keyboard navigation from the older search opens the recorded symlink target and submodule commit. Withdrawing READ conceals the results. The regular-file story verifies the encoded filename, limits, and exclusion of directory rows.

The first RED failed at the shared ranking assertion because the finder returned only ordinary files. The RED log SHA-256 is `a5553f3fce3ec127c1fa323e2115d0b3e9f075a474087316d680cefce9570176`. The first affected run caught an older expectation that all symbolic links were excluded. The original ordinary-file journey now queries its literal filename and retains an explicit check for directory exclusion. The focused two-story verification passed after the correction.

A separate Java 21 process ran the executable JAR with SHA-256 `be736c7e3c0fe0c4d5eaf4f925ebb87058c5f18eedc7cc3833d1614a7397ad44`. Its 20 packaged frontend resources matched the production build. The probe used native Git to clone and push two revisions over SSH to a loopback installation. Firefox at 1440 pixels and Chromium at 390 pixels opened both historical entry types by keyboard after the branch advanced.

```sh
run=$(cat target/typed-file-finder-location)
bash "$run/verify.sh" red ReqWeb175AcceptanceTest
bash "$run/verify.sh" regular-and-typed ReqWeb068AcceptanceTest,ReqWeb175AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 60 Cucumber scenarios, including all 49 architecture cases, with zero failures or errors. The reactor log SHA-256 is `d55a242ca2d61ec67719fa99025e70f8eaaf61493633c804a2e201a884b3840b`.

The runner selection was `ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb107AcceptanceTest,SearchReadReferenceAcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb174AcceptanceTest,ReqWeb175AcceptanceTest`. Structurizr exported the C4 workspace to JSON. The frontend passed 424 tests in 45 files.

The search continues to have a shared 50-result ceiling and bounded tree traversal. The later [search capacity evidence](repository-search-capacity.md) measures both limits under a synthetic workload. Manual screen-reader compatibility remains open.

[Canonical requirements](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb175AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [typed Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileSearchTypesJourney.java), [ordinary-file regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [stable read boundary regression](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [application result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [Git traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileSearch.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser router](../../graphical-web-frontend/src/app/router.js), [view](../../graphical-web-frontend/src/app/views/file-finder.js), and [stylesheet](../../graphical-web-frontend/style.css).

## Search code at the selected commit

`REQ-WEB-178` is `implemented-and-validated` in the no-login development web. Open **Search code** in Code or a directory and enter exact, case-sensitive text. Each result carries its literal path, one-based line number and a text preview. Arrow keys move from the input to the results. Enter opens the exact line at the captured commit. Back or reload restores the submitted term and selection.

Git Repository owns the literal query and request-scoped result. Stable Repository Browsing obtains current Catalog READ for the same repository UUID and validates the returned query and unique source locations. The hosted worker reads the selected Git tree on the bounded read scheduler. It searches regular and executable blobs that the existing source view can decode as UTF-8 text. The matching semantics are fixed strings, with one result per line. The read uses committed blob bytes without attribute-driven conversions or traversal of symbolic links or submodules. With the read admitted, Web Experience advertises the search, sends the response with `Cache-Control: no-store` and opens the existing pinned source destination.

The path and source searches share a bounded tree traversal in Git order. The walk admits a 1 MiB commit or tree object, 32 MiB of trees, 10,000 entries, 64 levels and 4,096 path bytes. Code search reads up to 1 MiB per source blob and 16 MiB per request. It returns up to 50 lines, each with a preview of up to 256 code points. Oversized blobs or exhausted work limits produce a partial result. An observed 51st match produces a result cap when the work remains complete up to that match. An exhaustive search can report zero matches. A file exceeding the ordinary preview can still open a matching line through the authorized raw-text read.

The meaningful RED reached the authorized repository and failed because the code search GET was absent. The RED log SHA-256 is `c4b907e48168ac837f8625215f3888d44c1413e4ac5333dd25b81c1a81451b98`. The passing story validates path and line order against native `git grep -I -n -z -F --no-textconv` on a fixture with a binary blob, a tracked symbolic link, a regular file with CRLF lines and an executable file. It checks literal punctuation, case sensitivity, one result per line, a bounded preview of a long line, a pinned raw-text read after branch movement and concealment after permission revocation. It also distinguishes invalid request shapes from a rejected mutable ref and tests empty, match-cap and oversized-blob results.

The executable JAR has SHA-256 `df5f0474ac1a362aba4536f5dc0b0f68f0105c3af5d76492d26eb14f5776836e`. All 20 packaged frontend resources matched the production build. A separate Java 21 process served the development installation over loopback. A native Git clone and two SSH pushes established the original and advanced branch. Firefox at 1440 pixels and Chromium at 390 pixels restored the original search and opened line 121 by keyboard. The result and preview matched native Git.

```sh
run=$(cat target/code-search-location)
bash "$run/verify.sh" red ReqWeb178AcceptanceTest
bash "$run/verify.sh" verified-focused ReqArch001AcceptanceTest,ReqWeb178AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 66 scenarios, including all 51 architecture cases, with zero failures or errors. Its log SHA-256 is `bfd6a32206e4f72086cf218c071faf5c035171c9eee950daa3cf44895bb0478a`.

The runner selection was `ReqArch001AcceptanceTest,ReqSec002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb166AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb178AcceptanceTest,SearchReadReferenceAcceptanceTest`. The frontend passed 425 tests in 45 files. Structurizr exported the updated C4 workspace to JSON.

The later REQ-WEB-207 measures filename and code search under a bounded workload across eight fixture repositories. [Search capacity evidence](repository-search-capacity.md). Broader installation load and manual screen-reader acceptance remain open.

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb178AcceptanceTest.java), [Cucumber glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CodeSearchJourney.java), and [architecture cases](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

[Application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [query and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [literal search](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCodeSearch.java), [shared tree traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSearchTree.java), and [filename search](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileSearch.java).

[HAL capability](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [development admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), and [LOCAL admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).

[Browser router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [repository actions](../../graphical-web-frontend/src/app/views/repositories.js), [search view](../../graphical-web-frontend/src/app/views/file-finder.js), and [stylesheet](../../graphical-web-frontend/style.css).

## Search a literal Git path

`REQ-WEB-248` is `implemented-and-validated` in the acknowledged no-login development web. **Search this folder** and **Search this file** carry the captured Git commit and path into the fixed-string search. The result opens the corresponding source line. **Search entire repository** keeps the term and commit while clearing the path, and Back restores the earlier search.

The optional path belongs to the immutable Git Repository application query. An exact file selects that path, and a directory selects its descendants at the captured commit. Stable Repository Browsing checks current Namespace Catalog READ for the repository UUID and validates the returned query and match coordinates. The hosted walk examines only the relevant subtree objects and source blobs within the existing bounded tree and UTF-8 search. Web Experience follows the advertised HAL `path` parameter, validates returned scope and constructs the pinned source link. A literal path absent from the captured tree yields an exhaustive empty result if the lookup completes within its bounds.

The story failed before implementation because the scoped request did not produce a search result. It now compares a path containing spaces, brackets and a hash with `git --literal-pathspecs grep -I -n -z -F --no-textconv`. The directory contains nested matches and has a same-prefix sibling. An unrelated oversized blob exercises the different work outcomes of scoped and repository-wide reads. The browser checks directory and file entry points, reload and a new reader after the branch advances. The admission checks cover malformed or duplicate scope, current READ revocation and concealment of the matches on reload. The architecture harness also rejects an inconsistent returned scope and a match in a same-prefix sibling before content reaches HTTP.

The first integrated run restored the selected line but timed out on revocation because the test navigated to its already active address. The corrected step reloads that address. The focused run passed 61 Cucumber scenarios including the architecture suite, with 11 steps in the new browser story. The affected reactor passed 73 scenarios and 461 steps across 14 suites, including the existing search capacity, object recovery and 60 architecture scenarios. The semantic RED and affected reactor logs have SHA-256 `45e35d82f9037c4084c929e5d4725c69d57ce19c5f35755a24ed6c3d6feb12a2` and `4b17a3256b26948ed87c741244e567f318c9edf111c0ba5ae3553161de0a2ae0`.

The executable JAR with SHA-256 `a14df3bc9bf24100db54c1e1d3007ad0f69fda83ec0340831a05e4d0674616b2` served 21 matching frontend assets. Chromium at 390 pixels and Firefox at 1440 pixels matched native Git results, switched to repository-wide search, restored the scope through Back and reload, and opened the original selected line through a fresh tab. The 465 frontend tests passed. The production and visual preview builds passed, and Structurizr exported the updated C4 model with its existing hosted theme warning.

```bash
run=$(cat target/scoped-code-search-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb178AcceptanceTest,ReqWeb207AcceptanceTest,ReqWeb221AcceptanceTest,ReqWeb236AcceptanceTest,ReqWeb247AcceptanceTest,ReqWeb248AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb248AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Query and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [application admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [bounded tree walk](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSearchTree.java), [content search](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCodeSearch.java)
- **Web Experience** · [Search endpoint](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [advertised relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [search form](../../graphical-web-frontend/src/app/views/file-finder.js), [file and directory actions](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb248AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CodeSearchJourney.java), [DDD boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-248), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)

## Recover a search with an unavailable Git object

`REQ-WEB-236` is `implemented-and-validated` for the acknowledged no-login development web under ORV-026 and ORV-036. Native Git 2.56.1 supplies the healthy paths and line locations. With a source blob removed, `git ls-tree -rz --name-only` still lists its path and `git grep -I -n -z -F` reports the unreadable blob while returning an earlier match. The web content search withholds that incomplete result. Both searches require the trees they inspect. [Git ls-tree](https://git-scm.com/docs/git-ls-tree), [Git grep](https://git-scm.com/docs/git-grep).

Git Repository distinguishes validation of the supplied commit from traversal of the admitted tree. The shared bounded walker raises the existing `snapshot-object-unavailable` outcome when a required tree or source blob is missing, of the wrong type, or reported corrupt by the object reader. Filename search reads committed paths and modes. Code search also reads bounded regular and executable blobs. Stable Repository Browsing checks current Catalog READ by repository UUID on each request. The existing browser search views project the uncached HTTP 503 and retry the same term and commit. A healthy exhaustive search may return an empty result, and an unknown or wrong-type selected commit returns the ordinary HTTP 404.

The semantic RED received HTTP 404 while an admitted subtree was missing. Focused GREEN passes one scenario and ten executions including the hook. Chromium at 390 px clears partial matches, keeps the exact search address after `main` advances, and restores focus to the input so the recovered matches are reachable by keyboard. The real fault fixtures check an unavailable subtree, a source blob needed by the content query, the unaffected filename results, and current READ denial. Native `git rev-list --objects --missing=print` confirms the missing objects, and `git fsck --strict --no-dangling` checks the restored repository.

The affected 27-module reactor passed 69 Cucumber cases and 350 executions, including 60 Repository Browsing architecture cases and the committed search workload checks. The executable JAR passed loopback HTTP fault checks against a copy of the Git fixture. Its SHA-256 is `059977a3f5232f8ed9c9629499591fdcf5ba126b78486d70c7d3c1fb7c2eb6c6`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model with its existing default cloud theme warning. The fault matrix covers removal and restoration of loose Git objects in the development installation. Packed-object corruption and manual screen-reader acceptance remain unverified for this search path.

```bash
run=$(cat target/search-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb236AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Search object recovery paths

- **Git Repository** · [Shared search tree](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSearchTree.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb236AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CodeSearchJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Find filenames in a literal directory

`REQ-WEB-264` is `implemented-and-validated` in the acknowledged no-login development web. **Go to file** from an open directory starts in that literal folder and its descendants at the captured commit. The finder displays the current scope. **Search entire repository** widens the same search at the same commit and with the same term. A reloaded address restores the selected scope and results.

Git Repository owns the current request's immutable `FileSearchQuery` and the bounded match projection. The selection binds the commit, term and optional literal repository path. It has no separate identity or persistent state. Stable Repository Browsing obtains current Namespace Catalog READ for the stable repository UUID and checks both the echoed scope and every result's membership. The hosted adapter reuses the scoped tree walk from code search. It accounts for inspected ancestor tree entries within the existing work limits and opens the descendant trees that belong to the scope. Filename matches retain their existing rank and the 50-entry result ceiling. Web Experience follows the advertised HAL parameters and validates the returned scope and links before opening a Git entry.

The semantic RED reached the authorized hosted repository and failed on admission of the literal search path. The first focused run matched native paths and then found a fixture object ID with a trailing newline. The test now extracts exact IDs and imports the fault fixture as loose objects. The next run reached the browser and found that a broad `.txt` term filled the global result window before the intended sibling path. The browser journey now uses a specific literal path fragment for its widening check. The focused repeat passed 81 Cucumber scenarios and 359 steps, including 80 architecture scenarios.

The native path baseline uses `git --literal-pathspecs ls-tree -r --name-only` for the folder and one exact file. A matching sibling with the same path prefix stays outside the selected folder. Withholding an unrelated subtree makes the global search fail while the scoped search returns its complete match window. Withholding a required subtree produces an unavailable-object response with no partial paths. The browser opens the old file by keyboard after the branch records a move, then widens the search and finds the sibling at the same commit. Invalid or duplicate scopes and current READ revocation conceal the results.

The Java 21 reactor passed 103 Cucumber scenarios and 618 steps across 21 suites, including all 80 architecture scenarios, scoped and global search, typed file links, capacity, and recovery regressions.

The executable JAR with SHA-256 `d7f4d3d60c4dabca7fbce4f87b53c58a0f57fb91fdca3cea11d5c1600a9cadaa` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels verified the literal scope, native filename results, keyboard opening of the captured file and widening without changing the term or revision. `git fsck --strict --no-dangling` passed on the copied Git repository. Vitest passed 510 tests and the visual preview build passed. The official Gherkin inventory reported 408 requirements and 579 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `5965c2bf820c3222756decc521ef4c9f18d4db4989645b9187caacd29a91c5a2` |
| `narrow-green.log` | `5084832fb7c758388e9cbc1632c75475b53a3ff9f22426f8d2a666a7e5d7d290` |
| `narrow-final.log` | `e18587cf8ce781502f5d5a34e1f56a8142437577d9d25a687f697ec0b67dec71` |
| `narrow-verified.log` | `566781c292d6e8219b890a17a7ecdf6da0aa1d3092ffb1dbe87511ac41f887ca` |
| `affected-reactor.log` | `8b1a91669beb3984987c3815dd10c5216a3bdb82c15cf80a3a9188599a4fdfd1` |
| `vitest.log` | `3dae3002065f76c4a576983b57e652edca9e2a7518a44e5f4ed1917b64c4734e` |
| `package/probe.log` | `1f61559743a0f037cbe910fef900ee33b3faec839946d50753a8cd1a2f991174` |

```bash
run=$(cat target/scoped-filename-search-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-verified ReqWeb264AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Query and match projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable authorization boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [filename matching](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileSearch.java), [shared bounded walk](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSearchTree.java)
- **Web Experience** · [HAL advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request admission and projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [directory view](../../graphical-web-frontend/src/app/views/repositories.js), [finder view](../../graphical-web-frontend/src/app/views/file-finder.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb264AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CodeSearchJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-264)

## Page through ranked filename results

`REQ-WEB-265` is `implemented-and-validated` in the acknowledged no-login development web. **Next matches** and **Previous matches** browse up to 50 paths per page. Each address records the exact repository, commit, term, optional literal path and page. Widening a scoped search or submitting a term starts on the first page. Later pages show their matching range and preserve the exact file links.

Git Repository owns the immutable search selection and its ranked page projection. The optional page advances through exact, prefix and substring ranks in that order, retaining Git tree order within each rank. A page has no separate identity or persistent state. The application checks current Namespace Catalog READ and rejects a returned query or page that differs from the selection. The HTTP representation advertises adjacent pages whose positions are supported by the result.

The first read keeps the existing single bounded traversal and retains at most 50 candidates for each rank. A continuation first counts all matches per rank within the same bounds. It then walks the same immutable tree to collect only the positions needed for that page and verifies the count. The original 10,000-entry work limit bounds each traversal and permits at most 200 page positions. A first page can show a partial preview with an explicit work-limit status. Later pages require a complete ranking and return an unavailable-page problem when the requested window is outside that ranking. Required object failures still withhold partial paths.

The semantic RED reached the admitted tree and failed on the missing filename page representation. The focused GREEN passed 84 scenarios and 376 steps, including 82 architecture scenarios. Native `git --literal-pathspecs ls-tree -r --name-only` supplies the 117 fixture paths for the three ranked windows. The browser opens the first match on the last page after a branch moves, returns through both previous links, and conceals paths after READ revocation. The existing limit story now verifies the available continuation for a complete ranking and the absence of a continuation for a 10,020-entry tree that exceeds its work limit.

The Java 21 reactor passed 106 Cucumber scenarios and 635 steps across 22 suites, including all 82 architecture cases and the filename, code search, capacity and recovery regressions.

The executable JAR with SHA-256 `28bf7e2f756b0d706f28fe96d0ecee74ea22e7bc9c0afb50a6fd5e95c27a5e63` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels verified scoped and global pages against Git order, the original file after a ref update, and pagination reset when scope or term changes. `git fsck --strict --no-dangling` passed on the copied Git repository. Vitest passed 511 tests and the visual preview build passed. The official Gherkin inventory reported 409 requirements and 582 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `0e4ee36b2672a8b9b96dd2844ea24455adca03a532c8db2f4a919af0a2e30855` |
| `narrow-green.log` | `eaaa81cb45e8dbc7f3b2db7a01b6bad140d3cdd2bcbe1c2e60442a8ed00e51b0` |
| `affected-reactor.log` | `5656be02c4f6d29d758dca9b7ff765c834ffede857fc231b06b5344b009e735c` |
| `vitest.log` | `aa593954e26fbe3e26b050258daeb4947a911f777e6b7a959392e43f2d2085ff` |
| `package/probe.log` | `2b2282f71790074e32afd6065eece62ac9e85ba2ce218d078730302310fbf188` |

```bash
run=$(cat target/filename-search-pages-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb265AcceptanceTest,ReqWeb068AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Query and page projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed failure](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [bounded ranking](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileSearch.java), [hosted adapter admission](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [HAL advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request admission and projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [problem handling](../../graphical-web-frontend/src/app/repository-read-problem.js), [finder view](../../graphical-web-frontend/src/app/views/file-finder.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb265AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileFinderPagingJourney.java), [work-limit regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-265)

## Search Git whole words

`REQ-WEB-267` is `implemented-and-validated` in the acknowledged no-login development web. **Whole word** finds a case-sensitive literal term at the word boundaries of `git grep -F -w` in the C locale. Letters A–Z and a–z, digits and underscore are word characters. The query keeps the exact repository UUID, commit, term and optional literal file or directory path. Substring matching remains the default. Results open the historical Git line and the optional mode remains in the search address through reload and Back.

Git Repository owns the immutable `CodeSearchQuery`. The query selects a mode over the current bounded walk of readable UTF-8 blobs in the captured Git tree. The Git adapter uses the same traversal, source-byte and result limits as the existing code search. Stable Repository Browsing verifies the entire query after obtaining current Catalog READ. Web Experience advertises `match=whole-word` and checks the returned mode before displaying a result. A draft term, checkbox state and keyboard focus survive an update of repository context on the same search page.

The Story BDD RED ran the native Git oracle and reached the application, which rejected the added mode. A second RED held a successful namespace response and reproduced the draft reset. The final story compares exact file and directory matches with Git 2.56.1 for an identifier and a literal containing punctuation. It covers rejected ASCII word neighbours, a valid match later on the same line, UTF-8 word boundaries, case sensitivity, binary exclusion and the 50-line cap. The browser checks draft preservation, ref movement, reload, source line navigation, Back and current READ. A separate differential check compared the boundary predicate with native Git for 84 patterns and 5,460 lines per pattern.

The focused run passed 83 scenarios and 367 steps, including 82 architecture cases. The standalone executable JAR with SHA-256 `15f44fb1b443c8833ceeb35b08e4d14641986722fad871024a19768d2ae5df71` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels both matched native Git for the same whole-word and default queries. Each browser held a namespace read, checked draft and focus restoration, then exercised reload and the exact source link on the advanced-branch fixture. The isolated fixture passed `git fsck --strict --no-dangling`. Vitest passed 514 tests in 48 files, and the visual preview build passed. C4 exported to JSON with a hosted default theme warning. Verification used local Linux and the development profile.

The affected reactor passed 96 scenarios and 545 steps across 14 suites and 27 Maven projects, including the existing bounded search capacity and recovery stories. The missing-mode RED log SHA-256 is `5317c40024a5cc41dd952b19f168efb49f9289ab47635f425b6162c934769bff`. The draft-reset RED log SHA-256 is `b18eb4b658a3ca47a2fe43a50acc8c44dc8a1a37658da3024a7e47c1bdedb808`. The final affected log SHA-256 is `0adae7249ae48d8b95c770101bbb683829c679e1edccec3ff8dc82792de663b7`.

```bash
run=$(cat target/whole-word-search-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb178AcceptanceTest,ReqWeb207AcceptanceTest,ReqWeb236AcceptanceTest,ReqWeb248AcceptanceTest,ReqWeb264AcceptanceTest,ReqWeb265AcceptanceTest,ReqWeb267AcceptanceTest,SearchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb267AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb267AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Search query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [bounded matcher](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCodeSearch.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [route codec and tests](../../graphical-web-frontend/src/app/route-codec.js), [round-trip case](../../graphical-web-frontend/src/app/route-codec.test.js), [search form](../../graphical-web-frontend/src/app/views/file-finder.js), [same-route draft restoration](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb267AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CodeSearchJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [application boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-267), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)
