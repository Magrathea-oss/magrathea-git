# Search commit history and follow a branch feed

In the single-operator development web UI, open **Commits** and choose **Search history**. To select another branch or tag, choose its revision first. Applying filters captures that revision's full commit ID in the address. It survives reload, browser Back and a later branch move. In the same Commits view, **Branch feed** opens the RSS 2.0 address for an explicitly selected local branch. A reader polling that address observes the current branch head on each authorized request.

[Desktop capture](repository-commit-search/desktop.png) and [mobile capture](repository-commit-search/mobile.png).

## Search semantics

Author matches the recorded author name. Message matches the full Git commit message, including its body. Both accept literal, case-insensitive substrings up to 128 Unicode code points. Date bounds include each selected UTC committer day. Populated filters combine with AND. The browser rejects malformed dates, unsupported keys, repeated filters and invalid continuations. The API rejects unknown parameters, duplicate values, ref expressions and noncanonical object IDs. The result contains bounded display metadata and omits author and committer email fields.

The Git Repository application owns the read criteria and the immutable result projection. The stable read service resolves the repository context, obtains current permission and checks the returned UUID and query. Git owns the graph. The JGit adapter traverses every parent, schedules each OID once, and orders the available commits by descending committer time with the object ID as a tie-breaker. It uses no durable search index, mutable ref cursor or new aggregate.

A page emits up to 16 matching commits after at most 128 new visits. A cursor binds the repository, captured tip, exact filters and traversal position by SHA-256. It is a continuation, with no authority to read a repository. The bounded walk replays the captured graph for each request. Limits are 2,048 visited commits, 4,096 followed parent edges, 8 MiB of admitted commit data and 64 KiB per commit. A sparse page can have zero matches and a continuation. Exhaustion and the hard work ceiling have different outcomes. A user can open a narrower search at another pinned tip.

## RSS semantics

On the same Commits page, the selected branch survives the arrival of history and other repository details. The control rebuilds its URL from the currently advertised endpoint and the available branch choices.

Each poll requires an exact direct local branch. The adapter captures its OID, reads the first bounded unfiltered window, and checks the ref again before emitting. An incomplete read caused by a work ceiling returns a problem response. The RSS handler serializes XML with escaped text and replaces characters outside the XML 1.0 repertoire. Channel and item links use the configured public origin. Items have stable commit permalinks, titles and commit dates where metadata exists. Each successful response instructs readers not to cache it. Feed URLs carry the selected branch and no credentials. A separately configured reader needs current access to the installation.

The development browser exercises branch discovery and the feed URL on the same origin. The verification reads and parses the RSS document over HTTP. Poller scheduling, delivery guarantees, external reader configuration and OAuth integrations are outside this read surface.

## Executable verification

The first search scenario failed on the missing authorized search relation. The native Git oracle then verified the ordered OIDs across a merge while the visible branch advanced between pages. A second graph has 2,049 commits with its only match beyond the visit ceiling. The first 15 empty pages permit continuation and the sixteenth reports the hard limit. Additional checks cover oversized objects, invalid inputs, an exchanged cursor, foreign objects, denied reads, mobile width and keyboard submission. A separate UI regression required the Commits tab to stay active on the search page.

The new RSS scenario first failed on the missing feed relation. It parses two responses to the same URL across an actual ref advance, checks the new head and the 15 retained item identities, verifies XML escaping, and exercises invalid, foreign and revoked branches. The architecture matrix checks cold subscriptions, already-revoked admission, identity mismatch, returned branch/query mismatch and failure propagation.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused group passed 25 executed cases. The full Maven reactor passed all 26 projects with 421 executed Java tests, including 227 acceptance executions. Vitest passed 320 tests in 29 files. The executable JAR contains the traversal and RSS representation.

## Implementation paths

- [Search and RSS scenarios](../../src/test/resources/features/repository-commit-search.feature), [native Git, HTTP and browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [architecture regression story](../../src/test/resources/features/domain-driven-architecture.feature)
- [Application admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [query and projections](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted Git port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java)
- [Bounded Git traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [branch capture](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [commit object admission](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- [HTTP routing and representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [published relations](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [RSS document](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/BranchFeedXml.java)
- [Browser navigation](../../graphical-web-frontend/src/app/router.js), [canonical addresses](../../graphical-web-frontend/src/app/route-codec.js), [search and feed controls](../../graphical-web-frontend/src/app/views/commit-search.js)

## Local verification logs

| Log | SHA-256 |
| --- | --- |
| `magr-search-red.log` | `ac6dd1268faac0eb7f475d56f9ee21a6932ad39d2c922e0383cba5e93974219c` |
| `magr-search-feed-red.log` | `69a33d1e09d73954e4db6c38853eed96dbc057011e5245ac6cfcdbfbab3ca9b1` |
| `magr-search-limits-red.log` | `3094b4dc95d31314006f366a69eda993fda73ab44f8200059848ac8e2921fa2b` |
| `magr-search-navigation-red.log` | `bb191526b57cbdeae8ba2d9b8c661eeb52d3285b47c8a6dab488f2329f9c8644` |
| `magr-search-gate.log` | `17576ee480245e6961b1879d80948dfb4a7c27b04b72440915730baec235194c` |
| `magr-search-final-front.log` | `4837ff7053a7a6e19d6a0fe90450cf7d2b876aed0dd17d2a0375c1fab2f758ba` |
| `magr-search-verify.log` | `9fab86611137886c47bb37d3a46a27fa8fe54cecbac0526c749c86f8a6bc7f83` |

## Recover a failed search window

**Try again** repeats the same repository UUID, captured tip, author, literal message, UTC date bounds and page cursor after a typed transient failure. The retry stays in the current document and does not add to browser history. The filters remain available to submit a new query. A successful keyboard retry moves focus to the first matching commit when the retry owned focus. A denied read leaves the submitted filters visible and clears commit results and continuation links. Each attempt uses the current grant and the same bounded application read.

The first browser run observed a real commit-search `503` and failed on the missing explanation and retry. Its log SHA-256 is `e48b4a0d7d53f39071ea2d428aaa02068f956d160db28cf3bd15d15f44c62850`. The passing story checks the recovered continuation and its exact request after the selected branch moves. A controlled browser delay holds a successful response while the operator submits different filters, then verifies that the new result stays visible after the original reply arrives. A real permission revocation produces `403` on retry and removes history.

The related run passed 44 acceptance cases, including 38 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the updated C4 workspace to JSON.

The executable JAR with SHA-256 `2afcb5ed6adde655931cc752a88e94efb7f4beb7fad42cd97e54dd5fb4a004f5` ran on two loopback installations. Chrome for Testing `151.0.7922.34` exercised a real `503` for the second window, an exact retry and a recovered commit matching native Git. The desktop check used no-login development mode and keyboard input. The mobile check used LOCAL authentication and a pointer. [No-login desktop](repository-commit-search/recovery-desktop.png), [LOCAL mobile](repository-commit-search/recovery-mobile.png).

The full reactor passed in 12 min 16 s. The Maven log and Surefire XML agree on 516 executed tests across 234 suites and 27 modules, including 304 acceptance cases and 212 other cases, with zero failures or errors. The verified log SHA-256 is `0e240d8129dbbcc319c5d079ead965df3013e637c74044bbf418a263fab4625a`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb078AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb078AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Manual screen-reader coverage and performance measurements on large installations remain open. [HAL response handling](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [search view](../../graphical-web-frontend/src/app/views/commit-search.js), [Gherkin](../../src/test/resources/features/repository-commit-search.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb078AcceptanceTest.java).

## Find an unexpected commit search error in the server log

An unexpected no-login **Search history** failure shows **Error reference** for the corresponding `instance=` in the server log. The result area clears old commits and paging links. **Try again** repeats the selected tip, submitted author, literal message, UTC dates and continuation. It stays in the same browser document and returns keyboard focus to the first matching commit. A fresh READ denial keeps the filters visible and clears the reference, commits and previous paging actions.

Stable Repository Browsing obtains current READ and uses Git Repository's bounded search at the captured commit. Web Experience holds the validated problem instance with the current request and uses the shared copy control. A new search supersedes the previous request state. [Browser view](../../graphical-web-frontend/src/app/views/commit-search.js), [router](../../graphical-web-frontend/src/app/router.js) and [canonical feature](../../src/test/resources/features/repository-commit-search.feature).

`REQ-WEB-137` is `implemented-and-validated`. The RED observed a genuine logged HTTP 500 on the original filtered continuation after temporarily renaming the grant table in an isolated SQLite fixture. The GREEN passed eight executions. It matched the log reference, advanced the branch and recovered the exact ordered commit IDs and focus. A later revoked retry received HTTP 403 with the submitted filters still visible and the reference cleared. RED SHA-256 `f374f6a94f0dd18dd23e129ab65bb498d5ca174837d923d80c0187e52934478a`. GREEN SHA-256 `4360a3e3a5c32767ae9cac85d7a71f6c81f7b53a73bb0fe2e01771ea4727770a`.

The guarded build and all 386 frontend tests across 41 files passed. Build log SHA-256 `e5b77fe9f687d5a6f2e210240d940a8f7341be63ccfaf82383474a2844efad5a`. Test log SHA-256 `87c606ad2f6c52471c6cfa3138ef98f273e34e2fb6e7527111747a22a70a888e`. Structurizr exported the workspace JSON with SHA-256 `e192cbeecee8aebfb76a9ee19598a7702ccd85e85ec39a47c319ce315dd76389`.

The affected Maven reactor passed 60 acceptance cases across 27 modules, including 47 architecture regressions, the two promoted scenarios and the existing browser search and retry cases. The reactor log SHA-256 is `bc5022692f7433fb118bd3aacffa16e4c2a4311c5a1b11d4846c6abfd9b8bc96`.

The executable JAR contains all 20 frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified both no-login searches at 1440 and 390 pixels. The browser copied each exact logged instance and recovered the original request and keyboard focus. Archive SHA-256 `2b8bff9989985ecb425dba9b3a994dd2e8505704a20f926dd3650d0e191bf209`. Runtime log SHA-256 `c0ea6036544e1f938441570508015ab8356f499d52b4cf70550370468f112241`. [Desktop](repository-commit-search/commit-error-reference-desktop.png) and [mobile](repository-commit-search/commit-error-reference-mobile.png).

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=SearchReadReferenceAcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb078AcceptanceTest,FileInspectionReferenceAcceptanceTest,FileReadReferenceAcceptanceTest,CodeHistoryReadReferenceAcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```

## Follow the first parent through merges

In the no-login development web, open **Commits → Search history**. Choose **First parent** under **History traversal** and apply the filters. The search follows the first recorded parent at every commit. A merge can appear as a result with its complete parent list. The URL preserves the captured commit, traversal, author, message, dates and continuation.

`REQ-WEB-176` is `implemented-and-validated`. Git Repository owns the immutable search query and bounded Git walk. Stable Repository Browsing checks current Catalog READ for the stable repository UUID on each request and rejects a returned query with a different traversal. The application passes the exact tip and traversal to the hosted reader. Web Experience advertises the mode in the search template, validates the returned selection and serves search windows with `Cache-Control: no-store`. The two traversal modes have distinct cursors, and existing all-parent cursor identities are preserved.

The RED failed because the authorized endpoint rejected first-parent traversal. Its log SHA-256 is `59dfdcd82e0fda1395980abf7211e8804d5accc4136c227bb8df868c2cac5c00`. The passing story compares every filtered page with native `git log --first-parent` while moving the branch between windows. It tests exchanged cursors, duplicate or invalid traversal values, mobile selection and reload, and current permission revocation.

A separate Java 21 process ran the executable JAR with SHA-256 `523cf82a87fb3ea9c69276fa65258d6786e33bb2741268ae2b808c4a914a6074`. The 20 packaged frontend resources matched the production build. Native Git created a two-parent merge and advanced its branch with a second push over SSH. Firefox at 1440 pixels and Chromium at 390 pixels used the keyboard to select first-parent traversal and continued to the second page at the original commit. Both windows matched the ordered 22-commit native Git result across reload.

```sh
run=$(cat target/first-parent-search-location)
bash "$run/verify.sh" red ReqWeb176AcceptanceTest
bash "$run/verify.sh" green ReqWeb176AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 61 Cucumber scenarios, including all 49 architecture cases, with zero failures or errors. The reactor log SHA-256 is `fb84229791098520a976e691e46a2234ba8371b335c3097a91dfa620472fc7f0`.

The runner selection was `ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb106AcceptanceTest,ReqWeb154AcceptanceTest,ReqWeb176AcceptanceTest,SearchReadReferenceAcceptanceTest`. The frontend passed 425 tests in 45 files. Structurizr exported the updated C4 workspace to JSON.

Each page returns up to 16 commits and can examine up to 128 new visits. The bounded walk can stop before the root. Large-installation latency and manual screen-reader checks remain open.

[Canonical Story BDD](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb176AcceptanceTest.java), [shared glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), and [architecture regression](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

[Application criteria](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [Git walk](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [HAL affordance](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), and [search handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java).

[HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [search view](../../graphical-web-frontend/src/app/views/commit-search.js), [stylesheet](../../graphical-web-frontend/style.css), and [mismatched response regression](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js).

## Search the history of a file or directory

`REQ-WEB-221` adds a literal file or directory filter to **Search history** and a **History** link from an authorized directory. The search operates at the captured Git commit. A typed path can find commits for a file that was already deleted at that revision. The directory shortcut starts with the exact path in the search form. The result links open the recorded commit objects.

The Git Repository application accepts an optional repository-relative UTF-8 path of up to 1,024 bytes as part of the immutable search query. Current Catalog READ for the stable repository UUID precedes every hosted read. The application and browser check the full returned query, and the cursor binds the selected tip, path, traversal, text and date filters and window. There is no new persistent state.

The hosted adapter uses `git --literal-pathspecs log <commit> -- <path>` for candidate order and history simplification. It adds `--first-parent` when selected. Directory descendants are included according to Git's path history. Brackets and other pathspec metacharacters are treated literally. The existing text and date predicates apply to the selected candidates, and each result carries the full parent list from the Git object. [Git log history simplification](https://git-scm.com/docs/git-log#_history_simplification).

The native read runs on the bounded Git scheduler in a private, configuration-isolated bare repository with the admitted Git object directory. Initialization and selection share a six-second wall deadline. The path cursor advances over at most 2,048 selected candidates, up to 128 per page and 16 displayed results. The native selector reads only the needed candidate prefix and one lookahead. Time, process resource and commit metadata ceilings use the existing work-limit projection. Search without a path retains the existing graph walk and cursor format.

The semantic RED reached the live search endpoint and received HTTP 400 for a valid literal path. The passing story compares the full two-page result with native Git, tests the first-parent merge and message filter and checks the history of a deleted file. Mobile Chromium opens History from the directory, reloads the captured second page after the branch moves, opens an exact commit and submits a separate literal file filter. The story checks invalid paths, cursor isolation and current READ denial in both HTTP and the browser. The DDD regressions reject a path substituted by the hosted port.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb221AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb078AcceptanceTest,SearchReadReferenceAcceptanceTest,ReqWeb062AcceptanceTest,ReqWeb182AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The 26-project affected reactor passed 65 selected scenarios and 337 steps on Java 21 with Git 2.56.1 and Chromium. All 456 frontend tests passed in 46 files. Structurizr exported the C4 workspace to JSON. A separate probe started the executable JAR twice in sequential JVMs using the same isolated development fixture. Both processes reproduced the 19 ordered Git results, first-parent selection, deleted-file history and cursor isolation. The tested JAR SHA-256 was `e38006ed82c2a28d7456714cca9efc9be75efa34aa8655241b2feb6dc5958698`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `c3f6976c3753a14653e884fd5a7386ba0ca557f5eb375fffbc21515fe48f2d95` |
| `affected-verify.log` | `d08815081f45076ddd137ede1451aa1683b220c5ca91d51b9e7a97c8023f2288` |
| `frontend.log` | `dc7ea67de04c70dc734829dc84cd617bbca7f0343d8850da598e1913dd75314a` |
| `package/probe.log` | `02500c4a1ce96d240b10ceb457ac280206d5d58bb03a0f701a1ef2302624809e` |

### Changed paths for literal path search

- [Story](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb221AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java) and [application boundary probes](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- [Application query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [Git search](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java).
- [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [search form](../../graphical-web-frontend/src/app/views/commit-search.js), [directory link](../../graphical-web-frontend/src/app/views/repositories.js), [codec tests](../../graphical-web-frontend/src/app/route-codec.test.js) and [response tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements table](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Find when literal text changed

`REQ-WEB-225` adds **Changed text (case-sensitive)** to **Search history**. It returns commits where the number of occurrences of a literal changed in a file. It uses native `git log -S` behavior for equal-count rewrites, binary blobs, root commits and merges. The reader can combine it with the existing path, first-parent, author, message and UTC date selections. [Git occurrence-count selection](https://git-scm.com/docs/git-log).

The optional `changedText` criterion accepts a nonempty UTF-8 literal of up to 128 characters without control characters. Space-only input and significant spaces are preserved. The browser uses the advertised template and keeps the term in the address. The immutable application selection and cursor bind that term to the same repository UUID, captured tip, traversal, path, filters and page position. Each request checks current Catalog READ, and the result must reproduce the exact query.

Git Repository reuses the bounded native history reader. It passes the literal in a single `-S` argument to Git in a private configuration-isolated repository with the admitted object directory. The reader disables external diffs and text conversion and uses the existing six-second deadline, process and output limits. Native Git selects a bounded prefix with one lookahead. The hosted worker admits at most 128 candidates and returns up to 16 results per page, with a 2,048-candidate continuation ceiling. The existing author, message and date predicates apply after candidate selection. The results include their actual Git parent IDs.

The semantic RED reached the authorized search endpoint and received HTTP 400 for the new literal filter. The accepted story uses a Unicode term starting with a dash and containing pathspec metacharacters. It verifies additions, removals, a case-folding control, a message-only mention, a count-preserving rewrite, binary data and different merge traversal. Native Git confirms both ordered pages. Chromium submits the filter on mobile, advances the branch, reloads the captured continuation and conceals it after READ is revoked. Architecture and frontend checks reject a substituted term. The HAL test verifies literal spaces on the wire.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb225AcceptanceTest,ReqWeb221AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb078AcceptanceTest,SearchReadReferenceAcceptanceTest,ReqWeb030AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The affected Maven reactor passed 67 selected scenarios and 364 steps on Java 21 with Git 2.56.1 and Chromium. Vitest passed 462 tests in 47 files. Structurizr exported the C4 workspace to JSON. Two separate JVM runs of the executable JAR reproduced all 20 ordered native matches after branch movement, verified first-parent selection and rejected an exchanged cursor. The tested executable SHA-256 was `61d90cb73f26c935d68204cf467ba9ce0bcd5e692011b8e2bdd2cb6336b9fe24`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `dc1e32755146b7fb671e9c01ebbb788ab9757658941008c845c63c923c40f9d3` |
| `affected-verify.log` | `6ac55cc8c47668940f7e972df35f83fd5a01ae5dc1b28f1b449ecab921b1a8f9` |
| `frontend.log` | `2c340fa0f8db94643a43aa17e4c43018fd75095e5952468eaae0f523b133ff48` |
| `package/probe.log` | `350f0522a28dd3f74ac22d1043bbd0ec29a3f6c77cbf4aa2adcf4b12677e59d3` |

### Changed paths for changed-text search

- [Cucumber requirement](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb225AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java) and [controlled DDD reads](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- [Application query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [Git history selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java).
- [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [search form](../../graphical-web-frontend/src/app/views/commit-search.js), [HAL tests](../../graphical-web-frontend/src/app/hal-client.test.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js) and [response tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements table](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Find changes by added or removed lines

`REQ-WEB-252` is `implemented-and-validated` in the acknowledged no-login development web. **Changed lines (Git regex)** selects commits where an added or removed line matches the pattern. A rewrite that preserves the number of occurrences can match. The reader can combine the pattern with a pinned commit, literal path, parent traversal and the existing metadata filters. Each search uses one change filter.

The Git Repository application query carries the exact pattern, and its cursor binds the selected change filter. Stable Repository Browsing checks current Namespace Catalog READ for the repository UUID and rejects results for a different query. On the bounded scheduler, the hosted adapter validates the expression with native Git against a fixed private file. This gives a syntax outcome even when a path has no diffs. It then supplies the pattern as one `-G` argument to Git with isolated configuration and disabled external diffs and text conversion. Validation and selection share the existing process deadline and output limits. The web adapter converts a syntax failure into a typed `400` problem with a fixed explanation. The browser retains the pattern for correction.

The Story BDD RED reached the authorized endpoint and received HTTP 400 for the valid new query. The final story compares the ordered pages with native `git log -G` for a pattern containing a leading dash, escaped punctuation and a non-ASCII character. It verifies scoped and unscoped history, first-parent selection, message filtering, spaces and a count-preserving rewrite. The Git binary fixture distinguishes changed-line selection from occurrence-count selection. Chromium corrects the malformed pattern, opens the continuation and restores it after the branch advances. The story also covers syntax errors for an absent path, conflicting change filters, replaced patterns, exchanged cursors and current READ denial. The application and browser reject a substituted result pattern.

The focused run passed one ten-step story and 62 architecture cases. The affected reactor passed 73 scenarios and 441 steps across 11 suites. RED log SHA-256 `8224162735bbfb0951ce2ccd0ed485a1dade3c97ae0a3c75ef4cdb79c9eb6f1c`. Affected log SHA-256 `d3f977e074203c4fc57f6af6b82f7f696828fa6ebd1b678e9f1924c58b5b97c3`.

The no-login JAR with SHA-256 `3b40aec71270ee4d421a05a475673d8ad82314a7b2b83b6e8d5fe51d6898024b` contained 21 matching frontend assets. Chromium at 390 pixels and Firefox at 1440 pixels independently corrected a malformed pattern, matched both displayed pages with Git, and restored the captured query on reload and direct open. All 472 frontend tests passed. The production and visual preview builds passed. Structurizr exported the updated C4 workspace with its existing hosted theme warning.

```bash
run=$(cat target/commit-patch-pattern-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb221AcceptanceTest,ReqWeb225AcceptanceTest,ReqWeb237AcceptanceTest,ReqWeb252AcceptanceTest,SearchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb252AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

- **Git Repository** · [Commit search query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed outcome](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [native selection and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [hosted dispatch](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [problem admission](../../graphical-web-frontend/src/app/repository-read-problem.js), [search controls](../../graphical-web-frontend/src/app/views/commit-search.js), [HAL tests](../../graphical-web-frontend/src/app/hal-client.test.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-commit-search.feature), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb252AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [application boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-252), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)

## Find an exact Git object in history

`REQ-WEB-253` is `implemented-and-validated` in the acknowledged no-login development web. **Changed object ID** accepts a full lowercase Git object ID and uses native `git log --find-object`. It can find changes involving binary blobs, trees and recorded submodule targets. In a submodule view, **Find this object in history** supplies the recorded target ID and captured superproject commit. The Git result can include a gitlink whose target commit is absent from that repository.

Git Repository owns the exact object identities recorded in committed trees. The query treats the ID as one change filter, and the application verifies the returned repository and full query after current Namespace Catalog READ. The hosted adapter supplies a single `--find-object` argument inside the bounded, configuration-isolated native read. The query can include the existing literal path, traversal and metadata criteria. The object ID participates in the continuation digest and in the browser address.

The Story BDD RED reached the authorized search and received HTTP 400 for the valid object filter. The final fixture compares native Git results for a binary blob across an unchanged-content rename, repeated occurrences, a literal directory containing brackets and a non-ASCII character, and a merge. It also compares a historical tree ID and verifies an absent submodule target against the native object inventory. Chromium opens the submodule shortcut and restores a scoped blob continuation after the branch advances. The tests check an empty unmatched query, rejected ref expressions and abbreviated IDs, competing change filters, exchanged cursors and revoked READ. The architecture and browser checks reject a substituted object criterion.

The focused run passed 65 Cucumber scenarios, including the ten-step object history story and 64 architecture cases. The follow-up verification passed both the configured submodule view and the new object history story after placing their actions together. The no-login JAR with SHA-256 `81aa0d123c0e654068fe80ec06d95435768f6bb06082e12f1a5942dc640ca3ac` contained 21 matching frontend assets. Chromium at 390 pixels and Firefox at 1440 pixels independently matched native Git for the shortcut and both blob pages, then restored the captured search on reload and direct open. All 474 frontend tests passed. The production and visual preview builds passed. Structurizr exported the C4 workspace with its existing hosted theme warning.

The affected reactor passed 77 scenarios and 468 steps across 13 suites. RED log SHA-256 `4c4b8d7c7fd351202db2d40af22073ad15d02240a445808c36533b45ad4e72aa`. Affected log SHA-256 `bc30fa6e7e488fe9a68d8d04da892131a24fdf1aefac78bd546e03eb163f4d22`.

```bash
run=$(cat target/commit-object-search-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb221AcceptanceTest,ReqWeb225AcceptanceTest,ReqWeb237AcceptanceTest,ReqWeb252AcceptanceTest,ReqWeb253AcceptanceTest,SearchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb253AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
bash "$run/verify.sh" browser-controls ReqWeb173AcceptanceTest,ReqWeb253AcceptanceTest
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

- **Git Repository** · [Commit search query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [native selection and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [hosted dispatch](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [search form](../../graphical-web-frontend/src/app/views/commit-search.js), [submodule actions](../../graphical-web-frontend/src/app/views/submodule.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-commit-search.feature), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb253AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [application boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-253), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)

## Recover a history search with an unavailable Git object

`REQ-WEB-237` is `implemented-and-validated` for the acknowledged no-login development web under ORV-036 and ORV-041. Native Git 2.56.1 supplies the reference order for the literal path and changed-text history. With a required older blob withheld, `git log -S` writes an earlier matching commit before reporting the unreadable blob and exiting with failure. The web search withholds that incomplete candidate list. [Git log](https://git-scm.com/docs/git-log).

Git Repository validates the supplied commit before loading the required history inputs. The bounded metadata search reads only the selected traversal's commits. It shares that graph reader with branch RSS. Path and changed-text selection run bounded native Git and corroborate recognized missing commit, tree or blob diagnostics against the authorized object reader. The typed `snapshot-object-unavailable` response contains no partial records or object details. Stable Repository Browsing obtains current Catalog READ by repository UUID. Web Experience retries the exact captured revision, path, text and cursor. An unknown or wrong-type supplied commit still yields HTTP 404. First-parent metadata remains readable with a missing untraversed side parent. Path-only search remains readable when the trees are intact and a source blob is missing.

The semantic RED received HTTP 404 for a missing traversed merge parent. Focused GREEN passed one scenario and eleven executions including the hook. The scenario withholds that parent, a historical subtree, and the blob used in an older changed-text comparison. Chromium at 390 px opens a continuation from the healthy first page and shows the failure without stale rows or paging actions. Keyboard retry restores the exact URI, result order and focus after the branch advances. The authorized feed withholds its affected window, and a fresh READ denial conceals the history failure. Native `git rev-list --objects --missing=print` confirms withheld inputs, and `git fsck --strict --no-dangling` checks the restored repository.

The affected 27-module reactor passed 71 Cucumber cases and 375 executions, including 60 Repository Browsing architecture cases. The executable JAR passed loopback HTTP checks against a copy of the Git fixture for all three object faults, independent selections, the required feed parent and the exact restored continuation. Its SHA-256 is `0f55494098a157fe2e4a5f63adc40eae2485789da1efafd2815e07d6241beef7`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model with its existing default cloud theme warning. Fault evidence covers loose Git objects and the diagnostics emitted by Git 2.56.1 in this fixture. Packed-object corruption and diagnostic variants from other Git versions remain unverified.

```bash
run=$(cat target/commit-search-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb237AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

### History search recovery paths

- **Git Repository** · [Bounded history search and native selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-commit-search.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb237AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Open object history from a file

`REQ-WEB-254` is `implemented-and-validated` in the acknowledged no-login development web. In Code, **Find this object in history** opens the existing search at the file's captured commit. It supplies the blob ID from the committed tree and leaves the path filter empty so Git can find the same object under earlier filenames. The shortcut works for bounded previews, binary files, and files above the preview limit. A link to a line in a larger text file can use the admitted Raw representation and preserve the same blob identity.

Git Repository owns the association of the stable repository ID, captured commit, literal path, and full Git blob ID. `FileBlobIdentity` is an immutable protocol value scoped to that read. The hosted Git adapter creates it from the selected tree entry and returns it with the bounded snapshot or in a typed preview-limit outcome. The application checks the returned scope after current Namespace Catalog READ. Web Experience maps the preview-limit outcome to the existing no-store `413` problem with an additional `file` member containing the identity. The browser verifies the scope and the advertised search relation before offering the shortcut. An ordinary preview-limit view can open the history without making a Raw or download request.

The Story BDD RED reached the file preview in the no-login runtime and failed because the response lacked the native blob ID. The GREEN fixture verifies `git rev-parse <commit>:<path>` for a binary file and a text file above the 4,096-byte preview limit, then compares every displayed commit with `git log --find-object`. Both files have earlier names, and the branch later moves to different blob IDs. The story checks the pinned line, keyboard activation, reload, and READ revocation. The DDD boundary suite exercises successful and mismatched preview-limit identities. Frontend tests reject scope and ID substitutions.

The affected reactor passed 79 Cucumber scenarios and 474 steps across 15 suites, including 64 architecture scenarios. Vitest passed 479 tests. The production and visual preview builds passed. A separate loopback run of the executable JAR with SHA-256 `0a149aca2f1c12af7ef0500c1550471133c3a05c73209e469ec6ea4ad97b3b7c` matched all 21 packaged frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels passed the three file entry points, keyboard activation, reload and direct navigation. `git fsck --strict --no-dangling` passed on the isolated hosted fixture. The official Gherkin inventory reported 398 requirements, 4,544 source steps and 553 concrete cases. The C4 export passed with the existing hosted theme warning. The verified deployment scope is the loopback development installation.

RED log SHA-256 `8a4eb1b48957dc32ee88bde4c6a54fa5dd9a114099cf86bbde19ee1963613df7`. Affected log SHA-256 `bcf339e9f222f8c7347f209c1d4bc783ed1d9ccf5bfa69db5666bdd0abea8354`.

```bash
run=$(cat target/file-blob-history-link-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb208AcceptanceTest,ReqWeb211AcceptanceTest,ReqWeb226AcceptanceTest,ReqWeb229AcceptanceTest,ReqWeb230AcceptanceTest,ReqWeb247AcceptanceTest,ReqWeb253AcceptanceTest,ReqWeb254AcceptanceTest
bash "$run/verify.sh" narrow-green ReqWeb254AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [File identity and snapshot](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed limit](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [admission and scope check](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted Git read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [File projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [problem mapping](../../graphical-web-frontend/src/app/repository-read-problem.js), [browser scope check](../../graphical-web-frontend/src/app/router.js), [file action](../../graphical-web-frontend/src/app/views/repositories.js), [navigation coverage](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb254AcceptanceTest.java), [development journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlobHistoryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture coverage](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-254), [feature inventory](../../src/test/resources/features/README.md)

## Filter history by commit type

`REQ-WEB-290` is `implemented-and-validated` in the no-login development web under ORV-041. In **Commits → Search history → Commit type**, **Merge commits** selects commits with at least two recorded parents and **Non-merge commits** selects commits with zero or one. **All commits** is the default. Git applies the filter at the captured full commit ID alongside the selected traversal and literal path. The browser preserves those choices in the search URL and starts at the first page when the type changes. [Git log options](https://git-scm.com/docs/git-log#Documentation/git-log.txt---merges).

Git Repository owns `CommitTypeFilter` as a value in the immutable `CommitSearchQuery`. The bounded native history adapter applies `--merges` or `--no-merges` and preserves the original parent IDs. `CommitSearchPage` checks the parent counts against the requested type. The stable browsing application authorizes current Namespace Catalog READ using the repository UUID and verifies the exact query returned by the adapter. The continuation digest binds an active type and retains its previous format for **All commits**. Web Experience maps the query through HAL and verifies the returned scope before rendering.

The Story BDD RED reached the native Git fixture and received HTTP 400 for `commitType=merges`. Focused GREEN passed 88 Cucumber scenarios and 392 step executions, including the 87 architecture scenarios. The new scenario compares complete paginated results and parent lists with Git 2.56.1 for both types, both traversal modes, and unscoped and literal-directory searches. It checks invalid and repeated parameters, continuation reuse across types, READ revocation, and reopening the exact page after a branch advances.

The main affected reactor passed 101 scenarios and 597 step executions across 15 Cucumber runners. The separate `SearchReadReferenceAcceptanceTest` run passed the two search error and recovery scenarios for REQ-WEB-136 and REQ-WEB-137 with 17 step executions. Vitest passed 514 tests in 48 files. A separate executable JAR probe matched 21 packaged frontend resources, pushed a native Git merge over the development SSH service, compared live API results with Git, and reopened pinned searches after a branch advance in Chromium at 390 pixels and Firefox at 1440 pixels. ARC42 rendered and Structurizr exported the C4 model with its existing hosted theme warning. The packaged verification covered the loopback development runtime.

The RED log SHA-256 is `7d8ac8e7ad0ac014128151111e90dc64913285c2f0ac18a9de39315e08f514f5`. The focused GREEN log SHA-256 is `636dcee01462c57de2c6cf5aca12f785780ba30131ae26ea9e0c74aca6ee5489`. The main affected log SHA-256 is `9890bd363dbbbe0e49b4689ada5a5f74a27f3d7f118d79205edbc770176e757d`. The search error and recovery log SHA-256 is `41f9f51a5754cdecd6a11b0fc993fbbf9d4ad2ac4e45f708d90d82400329de55`. The tested JAR SHA-256 is `bfefa4a7420f3c89f43c004d76838b520bf9842a1581aea141679f4b30eca3ca`. The packaged probe log SHA-256 is `4706c65a81a01fd1bf978487f9bfbf13e46e814dd49a13ddbd6bf85c7ac788cf`.

```bash
run=$(cat target/history-commit-type-location)
bash "$run/verify.sh" red ReqWeb290AcceptanceTest
bash "$run/verify.sh" green ReqWeb290AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" search-errors SearchReadReferenceAcceptanceTest
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Query and page invariants](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable browsing boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [native Git selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java), [hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [Search relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical URL](../../graphical-web-frontend/src/app/route-codec.js), [page validation](../../graphical-web-frontend/src/app/router.js), [search view](../../graphical-web-frontend/src/app/views/commit-search.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb290AcceptanceTest.java), [Git and browser acceptance fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture boundary checks](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-290), [C4 model](../c4/workspace.dsl)

## Exclude the history of an exact Git commit

`REQ-WEB-291` is `implemented-and-validated` for the no-login development web under ORV-041. In **Commits → Search history**, **Exclude history through commit** accepts a full lowercase 40-character Git commit ID. Search uses the same ordered selection as native `git log base..tip`. Git keeps commits reachable from the selected tip after excluding the history reachable from the baseline. Both commits may belong to divergent branches. Identical endpoints produce an empty range. The search link carries both IDs alongside any path, traversal, commit type and cursor. [Git revision ranges](https://git-scm.com/docs/gitrevisions#_the_em_two_dot_em_range_notation).

Git Repository owns the immutable search query. The stable application rechecks current Namespace Catalog READ by repository UUID and validates the returned criteria. After that admission the hosted reader validates both endpoint objects as commits and passes one two-dot range as a native Git argument under the existing bounded search worker. The application page rejects a row for the excluded endpoint. The cursor digest includes the excluded commit when selected and keeps the previous format otherwise. The browser checks the echoed endpoints, retains both through navigation and retry, and resets to page one when the baseline changes.

The semantic RED observed HTTP 400 `invalid-request-shape` for an otherwise valid Git range. Focused GREEN passed 88 scenarios and 392 step executions, including all 87 repository browsing architecture cases. The range story compares complete ordered pages with Git 2.56.1 for divergent, ancestor and equal endpoints, all-parent and first-parent traversal, and the combined non-merge and literal Unicode directory filters. It checks that malformed, missing and wrong-type baselines, mismatched continuations and revoked READ disclose no history. The narrow browser restores its second page after both refs advance.

The affected 27-module reactor passed 105 scenarios and 634 step executions across 18 Cucumber runners. Vitest passed 514 tests in 48 files. A separate packaged loopback probe matched all 21 embedded frontend assets, populated the repository through native SSH, checked live Git parity including the equal-endpoint empty result, and exercised input validation and exact reload in Chromium at 390 pixels and Firefox at 1440 pixels. The probe used one ref per push as specified by the current VANILLA transport contract. [VANILLA SSH requirements](../../src/test/resources/features/vanilla-git-over-ssh.feature).

ARC42 rendered all 17 documents and Structurizr exported the C4 model with the existing hosted theme warning. The Gherkin inventory reconciled 60 features, 436 requirements, 4,890 source steps and 614 cases.

The semantic RED log SHA-256 is `4548fda5b539edb490a71e0bfbc4f901e004f7ab980650f7ba8f5d5e01d5a17a`. The focused GREEN log SHA-256 is `5e8bb863a96c3d5579cccf10c1b5932faf36c2e3b7499af8533ecb4ddc4664ae`. The affected reactor log SHA-256 is `1adcd2cda385eb7ee2b35b3392081f8de57f96fc850c83803b2563072a50f02f`. The tested executable SHA-256 is `56e7284666db57f1e19efe146c6dee70ff91e21381bfa64faf87241dc62858e2`. The passing packaged probe log SHA-256 is `65546e0e2e2030eb6021554b5beff84a510c78f7bb4b15d5ca9abfed7b3b6b56`.

```bash
run=$(cat target/history-commit-range-location)
bash "$run/verify.sh" red-semantic ReqWeb291AcceptanceTest
bash "$run/verify.sh" green ReqWeb291AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Search query and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [native range and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java)
- **Web Experience** · [HAL relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical URL](../../graphical-web-frontend/src/app/route-codec.js), [result scope](../../graphical-web-frontend/src/app/router.js), [search form](../../graphical-web-frontend/src/app/views/commit-search.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb291AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture verification](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-291), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [C4 model](../c4/workspace.dsl)

## Search full Git path history

`REQ-WEB-294` is `implemented-and-validated` for the no-login development web under ORV-041. In **Commits → Search history**, enter a literal file or directory and choose **Path history → Full history**. Git selects the history using `git log --full-history` at the captured commit. A merge that kept one side’s path contents can still expose path changes on the other side. The selected traversal continues to apply, including **First parent**. **Simplified** is the default, and clearing the path resets the history mode. [Git history simplification](https://git-scm.com/docs/git-log#_history_simplification).

Git Repository owns the immutable search criteria and the `PathHistoryMode` value. The authorized read requires a literal path for full mode. The hosted worker adds the fixed native flag to the same bounded search and retains the original parent lists of returned commits. The application checks the repository UUID, current READ and the full returned query. The cursor binds full mode when selected and preserves the previous digest for default searches. The browser adds the mode to the canonical search address and verifies the echoed scope on each page.

The semantic RED reached a native merge fixture and received HTTP 400 `invalid-request-shape` for the full history query. The focused GREEN passed 88 scenarios and 392 step executions, including 87 architecture scenarios. The native fixture walks the complete result across pages for a literal Unicode directory and checks file scope, **First parent**, non-merge selection and the two-dot range. It rejects invalid mode requests and exchanged continuations. Withholding an internal commit from the side that the default path walk prunes reports an unavailable required object for full mode. The default path query remains readable, and restoring the object restores the exact full continuation. Current READ revocation conceals that window.

The affected reactor passed 106 scenarios and 644 step executions across 19 Cucumber runners and 27 Maven modules. Vitest passed 514 tests across 48 files. A separate loopback run of the executable JAR matched 21 packaged frontend assets and published a native merge via SSH. The live API matched simplified and full Git output with both traversal selections. Chromium at 390 pixels and Firefox at 1440 pixels verified the pinned path search after a branch advance and cleared its mode when the path was removed. The unavailable-object evidence covers a withheld loose commit in the tested Git 2.56.1 fixture.

ARC42 rendered all 17 documents, and Structurizr exported C4 with its existing hosted theme warning. The Gherkin inventory reconciles 60 features, 439 requirements, 4,916 source steps and 617 executable cases.

The semantic RED log SHA-256 is `622671f7df8b052f87c9498fa907b8030bd390ad677ea550f430aec12bd40ec9`. The focused GREEN log SHA-256 is `8383b0d0b0e340a7748d00db710926d6d5cb16bc4553d8d44359d6e49d9e5d3b`. The affected reactor log SHA-256 is `c0c5f0b6ebd87d98c96f674e4ee1c5804240a0992b944feea3ff056ae5c0b5ab`. The tested executable SHA-256 is `dffd70f62c2e750a924aad207943b9b0efed7cbd2598fa9d0785a4275942c492`. The packaged probe log SHA-256 is `968c02280603611355f26dee15e95f8506d3d60db96f24d8b2bac8607870edd7`.

```bash
run=$(cat target/search-full-path-history-location)
bash "$run/verify.sh" red ReqWeb294AcceptanceTest
bash "$run/verify.sh" green ReqWeb294AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Immutable query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [native query and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java)
- **Web Experience** · [HAL advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical URL](../../graphical-web-frontend/src/app/route-codec.js), [page validation](../../graphical-web-frontend/src/app/router.js), [Search history form](../../graphical-web-frontend/src/app/views/commit-search.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-commit-search.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb294AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture assertions](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-294), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [C4](../c4/workspace.dsl)

## Follow the Git ancestry path

**REQ-WEB-296 is implemented and validated in the no-login development web.** Enter a full commit ID in **Exclude history through commit**, select **Only descendants of this commit**, and apply the filters. This uses `git log --ancestry-path base..tip`. A merge can bring commits into the ordinary range from a branch that split before the excluded commit. The ancestry filter prunes those commits. The option composes with other native history selections. [Git log documentation](https://git-scm.com/docs/git-log)

Git Repository owns the immutable query and requires an exact excluded commit before accepting ancestry mode. The same attempt resolves both commit objects in the authorized repository. The bounded hosted adapter delegates selection and ordering to native Git. The cursor binds the ancestry choice and exact endpoints, and each read checks current repository READ. Web Experience advertises the option through HAL and preserves it in the address. Clearing the excluded commit clears the option and starts from the first page. The browser verifies that the returned page echoes the admitted selection before presenting rows.

```sh
run=$(cat target/commit-ancestry-path-location)
bash "$run/verify.sh" semantic-red-local ReqWeb296AcceptanceTest
bash "$run/verify.sh" green-keyboard ReqWeb296AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqWeb296AcceptanceTest
(cd graphical-web-frontend && npm test)
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with the isolated browser and Java temporary directories. The semantic RED observed the missing advertised query through the running application (`8b4ab66ccd44c6a9970382af38a0fd63b134b46e93311435bff5dfa57a0d7ad7`). Focused GREEN passed one scenario and ten step executions (`d7adb275d4f949af40151819ad6ffc569f9cc407d772b36075d79cd398c67d38`). Its native comparison includes merged side ancestry, an empty range, first-parent and non-merge selection, literal full path history, and a merge-only selection. The story also checks invalid inputs, both directions of cursor exchange, and current READ revocation. The affected reactor passed all 27 modules and 20 Cucumber suites with 107 scenarios and 654 step executions, including 87 architecture scenarios (`72693a88d978a365e9209201f6f59cc202ef0204c5097957ddaaa05cd6e039c2`). Vitest passed 514 tests in 48 files (`38335c84d19fb6d76b13f222f47d2ba60d2443be93d8147fd08fae77d896f147`). Digests are log SHA-256 values.

The executable JAR contained 21 frontend resources matching the built files (JAR SHA-256 `c486159d28523c1182e47e79ce7d70679803e35d169eefd1a99152eac5e5a0c6`). Native Git 2.56.1 cloned the repository and pushed both branches in separate SSH requests. The HTTP pages returned all 21 commit IDs in native order. Chromium at 390 pixels and Firefox at 1440 pixels restored the exact second page after both branches moved, accepted the keyboard interaction, and kept the form in the viewport. The probe log SHA-256 is `c6a3eb0f04af462bf0949005f8a46cab0e8597e9a1e9051873090df80a0310cc`. The initial combined push was rejected by the current one-ref-per-push rule tracked under [R-66](../arc42/11-risks-and-technical-debt.adoc).

The focused scenario passed again after promotion. The Gherkin inventory reconciled to 442 requirements and 620 cases. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 workspace, and all 15 local report links resolved.

- **Git Repository** · [Immutable query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [native adapter and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitSearch.java)
- **Web Experience** · [HAL](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST translation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [form](../../graphical-web-frontend/src/app/views/commit-search.js), [styles](../../graphical-web-frontend/style.css)
- **Acceptance** · [Gherkin](../../src/test/resources/features/repository-commit-search.feature), [focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb296AcceptanceTest.java), [bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native and browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java), [architecture checks](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
