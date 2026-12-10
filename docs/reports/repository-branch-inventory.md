# Browse the repository's branches

Open **Branches** from Code to see the repository's current local branches. The page identifies the actual symbolic default, shows the exact commit ID on each row, and records when Git captured the page. Search matches a literal, case-sensitive part of the branch name. **Next** and **Previous** use server-provided links and return at most 64 branches per browser request.

A branch opens the Code root at its captured commit. **Compare** opens the existing bounded comparison with the captured default as base and the selected branch tip as head. Ahead and behind counts also appear in the inventory when the graph read completes. [Inline branch distances](#inline-distances-from-the-default).

Git Repository owns refs and objects. Namespace Catalog supplies the authorized UUID context and current READ decision. The existing discovery application boundary delegates a branch-only projection to the bounded hosted reader. The cursor reuses the ref continuation protocol and binds the branch-only scope, UUID, name fragment, window limit, symbolic HEAD and current matching branch state. The reader checks the generation and recaptures the proof before returning. The HTTP adapter advertises links only through authorized repository detail and maps the branch projection. The browser drops pending or stale content and accepts current pages for the selected repository and query.

An old continuation returns a typed conflict when the relevant Git refs change. The canonical Branches route reloads the first window. A repository with an unborn default can present an empty list and the actual branch name. External status remains open. The route is read-only.

## Inline distances from the default

`REQ-WEB-091` shows the commits exclusive to each branch tip and to the captured default. Git Repository owns both IDs and the parent graph. The reader produces an immutable distance projection for each distinct tip before rechecking the captured refs. All rows that share a tip reuse its result. Every page uses the stable UUID and current READ authorization. The Compare link opens the same pair of pinned commits.

Distances reuse the parent-graph traversal behind Compare. Within an inventory, each distinct tip can use up to 256 commit visits and a 1,024-parent-edge allowance. A page has a shared limit of 2,048 visits and 8,192 parent edges. Git admits only the parents of headers within the applicable allowance. The result includes exact counts for unrelated histories when both sides fit the bounds. Missing ancestry and exhausted graph limits each have a distinct status. A search with a smaller window has its own budget.

- The Cucumber RED captured the correct default and compared the requested branch against native Git. It failed on absent branch distance data. Its log SHA-256 is `40a7665c55fe7798704b3376e0531e54346f2bb260930f36f8a8f6004244e0e4`.
- The related package run passed 50 executed cases, including 43 architecture cases. The branch story checks ahead-only, behind-only, diverged, same-tip and unrelated counts against `git rev-list --left-right --count`. An over-budget branch at the beginning of the window leaves later short comparisons available. Chromium verifies mobile rows, an exact Compare link and READ revocation.
- The executable JAR with SHA-256 `546d157bd7806a90121ad2b5b04581786196586a4a17f43d78acfb64e7113277` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34 in no-login desktop and LOCAL mobile. The package also validated missing-parent isolation, exact graph counts with two best common ancestors, a shared page limit, reuse of an earlier result at the same tip and a successful filtered retry at a fresh budget. [No-login desktop](repository-branch-inventory/distances-desktop.png), [LOCAL mobile](repository-branch-inventory/distances-mobile.png).
- An isolated reftable check moved a branch away and back after the graph capture. The read emitted zero pages, released its resources and returned the correct counts on a fresh request.
- A native fixture with 1,100 distinct parents hit its per-tip parent-edge limit. A short branch later in the same window still returned exact counts.
- In both package modes, Compare returned 321 ahead and zero behind for the same pair that hit the inventory's per-tip limit. An unborn symbolic default allowed the branch rows to load with their captured tip IDs and omitted the distance projection.
- The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.
- The full Maven reactor passed in 13 minutes and 7 seconds across 27 projects. Surefire recorded 534 executed tests across 245 suites, including 322 acceptance cases, with zero failures and errors. The reactor log SHA-256 is `a83221004696f2c5016c55083df6c615275c1ef349acefb7830fea61106675bf`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb091AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb091AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqRepo006AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Read projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [Git reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [shared graph traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [HAL adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser projection](../../graphical-web-frontend/src/app/repository-revisions.js), [Branches view](../../graphical-web-frontend/src/app/views/repository-branches.js), [styles](../../graphical-web-frontend/style.css).

[Gherkin](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb091AcceptanceTest.java), [native graph fixture and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchDistanceJourney.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture fixture](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

## Open pull requests at the captured tip

Choose **Pull requests** on a branch. The panel lists reviews that are currently open and visible to the operator and that recorded the exact source ref and commit shown on the row. A branch advance produces a new capture with its own results. A selected review opens the existing detail view. Inventory search, pagination and navigation replace the panel along with the old window.

Git Repository owns the branch snapshot. Code Review owns pull request identity, recorded source, lifecycle and review grants. The Namespace Catalog application contract supplies the current authorized context for the repository UUID. The existing Code Review collection READ decision precedes the branch query. Its SQLite current-state adapter uses an indexed open-review query, checks individual VIEW before selecting up to 50 rows in creation-time and stable-ID order, and verifies the continuation anchor in the same read transaction. The anchor must remain viewable at the same recorded source. HTTP maps application projections to HAL and the browser discards responses for superseded selections. There is no new aggregate or durable authority.

- The meaningful RED failed when the live Branches response had no Code Review relation. The log SHA-256 is `88827607d623b9b7bab49f4f0720943913305a10cc6e0e82dae2e88198694970`.
- The related run passed 49 acceptance scenarios, including 44 architecture cases. The first implementation had crossed from HTTP into Code Review repository types. The final architecture run passes with the adapter depending on the application contract. The branch story verifies tied creation times, pages of 50 and 3, a branch name containing an apostrophe, source and target distinctions, closed reviews, cursors from another tip or repository, current permissions and mobile navigation. The related log SHA-256 is `d0c82e2ec9e27574a96d77f328da4efd4290c5f58291cf3df5da63ba079035c0`.
- The executable JAR SHA-256 is `ed9c1bac2824543a2894ef4fa521b435791a38eb885f4b54003980a059a8797f`. With Temurin 21.0.13+9 and Chromium 151.0.7922.34, isolated no-login desktop and LOCAL mobile installations both passed exact review association, detail navigation with keyboard focus retained, response discard after a new search, and a real branch advance. Each existing review database acquired the index and preserved its review and grant rows exactly. LOCAL also refused the same API request before credential exchange. The package log SHA-256 is `0e9e13fbec311a20b78decfd12d97ea9244369159637d802670f4604d5fee3f3`. [No-login desktop](repository-branch-inventory/reviews-desktop.png), [LOCAL mobile](repository-branch-inventory/reviews-mobile.png).
- The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON. A SQLite query-plan probe confirmed the branch index and the existing individual grant primary key for both page reads, with a keyset seek on continuation.
- The full Maven reactor passed all 27 projects in 16 minutes and 10 seconds. The Surefire reports confirm 536 executed tests across 246 suites, including 324 acceptance cases, with zero failures or errors. The reactor log SHA-256 is `5ca9de6307412a4eaec7bfc37c34c9d59034daaf8f7e2444384319b2ba9a2761`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb092AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb092AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb091AcceptanceTest,ReqWeb002AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

External check status remains unresolved for `ORV-017`. The validation uses loopback no-login and LOCAL installations and Chromium with the current assets.

[Gherkin](../../src/test/resources/features/repository-revision-selection.feature), [browser and HTTP journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchReviewJourney.java), [application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [read port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/BranchReviewPagePort.java), [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser projection](../../graphical-web-frontend/src/app/branch-pull-requests.js).

[Inventory HAL relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [application wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [no-login admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LOCAL admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java), [browser request transport](../../graphical-web-frontend/src/app/hal-client.js), [browser routing](../../graphical-web-frontend/src/app/router.js), [branch controls](../../graphical-web-frontend/src/app/views/repository-branches.js), [focus restoration](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css).

[Architecture story](../../src/test/resources/features/domain-driven-architecture.feature), [controlled application-port fixture](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java), [branch review runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb092AcceptanceTest.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

## Retry a branch review page

`REQ-WEB-117` is implemented-and-validated for related reviews in the no-login Branches view. If Code Review is temporarily busy, the expanded branch clears earlier review rows and offers **Try again**. Retry returns to the same ref, full captured source commit and cursor even after Git advances the ref. Opening a new branch window uses the new capture. When the operator uses the retry from the keyboard, focus returns to the branch results after the read.

Code Review owns the current-state page and its admission. Namespace Catalog supplies the current authorized context for the stable repository UUID. The Code Review application checks the collection grant and reads the bounded page. The SQLite adapter classifies busy or locked results from the branch query, and the application maps store contention during admission or the page read to the existing collection problem. The HTTP boundary returns 503 with type `urn:magrathea-git:problem:review-collection-unavailable`. If the cursor has lost its individual view grant, the page returns the concealed 404 and the browser keeps the branch inventory visible with the affected review rows cleared.

The RED Cucumber run held an exclusive SQLite lock and received HTTP 500. The final GREEN run passed one scenario and eleven steps. It checked the typed retry response, the exact no-login continuation, a real Git ref advance, focus and concealment after view revocation. The selected reactor passed 52 acceptance cases across 27 modules, including 47 architecture cases. The frontend build and 385 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb117AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb116AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The focused reactor log SHA-256 is `53344edd1e599b3cab18ec43e08aaf32cd0b8fe4947bd687b9bcf265c850c6c8`. The exact source status was updated after the first GREEN run and rerun in Cucumber. The promoted-source log SHA-256 is `ae59c2da3130f2f907097e509653271e044dcb8172cf68756fb6da5d490776a3`.

The executable JAR embeds all 20 frontend resources byte-for-byte. A disposable sample with 53 branch reviews ran on Java 21.0.11 and Chromium 151.0.7922.34. The no-login browser recovered the same three reviews on page two with keyboard focus at 1440 and 390 pixels. Archive SHA-256 `8e3d83e55dcf41facb4072b00382d926bc43bfcfec824ddbf6dc829f92d4e54d`. Runtime log SHA-256 `1a5bc1dc5fa36d541f2b785ef3979b8754c1f900b9f76c06089b0b5acc180e57`. [Desktop](repository-branch-inventory/reviews-retry-desktop.png), [mobile](repository-branch-inventory/reviews-retry-mobile.png).

## Inspect current branch protection

**Protected** means the current governed profile blocks direct push to that branch. **Branch rules** exposes the verified direct-push decision and, where the policy declares that branch as a pull request target, its merge strategies and counts of required approvals and checks. The status describes the policy decision. Execution depends on the current writer grant, quarantine and operation safeguards.

The interaction follows the familiar GitHub discovery path from the branch list to the rules for a specific branch. Magrathea displays the rule summary inline. [GitHub's documented ruleset navigation](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/managing-rulesets-for-a-repository#viewing-rulesets-for-a-repository).

Git Repository validates the captured ref window before requesting rules for the exact local names. Repository Governance resolves the currently authorized classification through Namespace Catalog. For governed branches it reads one pinned binding from its existing private Git authority, checks the exact profile source against the persisted compiled semantics and uses the same evaluator as governed receive-pack. The bootstrap translation publishes immutable policy summaries. Branches that share an object ID can have different rules because the policy matches names. A Git cursor preserves its window across a policy-only change, and each response reads current governed rules. Missing or inconsistent authority keeps authorized branch rows visible and withholds the policy summaries. When catalog READ is denied, both the refs and their rules are withheld. The selector retains its UUID-and-path context and never requests protection.

The meaningful RED reached a real governed repository with a verified profile and failed because its Branches response had no policy summary. Its log SHA-256 is `5870f1214070c064d93ba9f5120dd75815c018c5b816a939f50c275ba3863aa5`.

The focused package run passed 60 acceptance scenarios, including 44 architecture cases. It exercised a policy-only binding change, a missing authority, inconsistent source and manifest semantics, revocation after Git admission, and browser disclosure. The first integration widened the selector's catalog context and failed the existing `REQ-WEB-030` contract. The corrected branch-specific query passes the original selector checks, protected push and governance integrity regressions. The log SHA-256 is `3d3d056b5ae885438e50e65a8c29aec8060f485a40d95d052237618f319a4a33`.

The executable JAR SHA-256 is `38cb89cd48a96a5a01f222d4c6d4104aea9b970a58e9a8459bfeeeed2633146a`. On Temurin 21.0.13+9 and Chromium 151.0.7922.34, the shipped development sample passed with desktop no-login and mobile LOCAL. Both modes verified the protected `main` and its merge rules, the feature branch's different decision, keyboard access, the no-store header, and loss and restoration of the policy authority. LOCAL returned 401 before credential exchange. The package log SHA-256 is `279209ccf4b9e4e263443f831c441d847abaac58cbae9a896898d7078124abdb`. [No-login desktop](repository-branch-inventory/protection-desktop.png), [LOCAL mobile](repository-branch-inventory/protection-mobile.png).

The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON. Separate force and delete controls, rule administration and external status remain roadmap work.

The full Maven reactor passed all 27 projects in 14 minutes and 17 seconds. The Surefire reports confirm 537 executed tests across 247 suites, including 325 acceptance cases, with zero failures or errors. The reactor log SHA-256 is `909b6c0f2879263e9585a104eb16b4d069654074701592fe78ab6d689e7f990f`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb093AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb093AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb093AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb056AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb091AcceptanceTest,ReqWeb092AcceptanceTest,ReqPush002AcceptanceTest,ReqPush003AcceptanceTest,ReqPush004AcceptanceTest,ReqPush005AcceptanceTest,ReqGov013AcceptanceTest,ReqGov020AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Story](../../src/test/resources/features/repository-revision-selection.feature), [browser and policy fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [governance use case](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ReadRefProtection.java), [profile verification](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/VerifiedProfilePolicy.java), [shared evaluator](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/DirectPushPolicy.java), [Git application port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RefProtectionPort.java), [bootstrap translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernanceRefProtectionAcl.java), [Branch view](../../graphical-web-frontend/src/app/views/repository-branches.js).

[Git ref orchestration](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [receive-pack regression boundary](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java), [bootstrap wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [HAL adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser projection](../../graphical-web-frontend/src/app/repository-revisions.js), [browser styles](../../graphical-web-frontend/style.css), [architecture fixture](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [selector contract fixture](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java).

Repository Settings also shows these exact rules and distinguishes the availability of admitted merged web deletion. [Settings evidence](repository-branch-rules-settings.md).

## Filter branch activity

**Active** and **Stale** combine with branch-name search. Activity describes the committer date recorded at the captured tip. The cutoff is inclusive at midnight UTC three calendar months before the first request's UTC date. The Active view orders newest first and Stale oldest first. Full ref names break ties. Both filtered views omit the symbolic default. All retains full-ref order and shows when a commit date is unavailable. This follows GitHub's documented activity-view model with Magrathea's existing name-search and pagination behavior. [GitHub branch views](https://docs.github.com/en/enterprise-server%403.21/repositories/configuring-branches-and-merges-in-your-repository/managing-branches-in-your-repository/viewing-branches-in-your-repository).

Git Repository owns the immutable activity projection. The hosted reader samples the committer header for each distinct relevant Git tip behind its bounded scheduler. It examines the returned window in All and the bounded matching refs before slicing a filtered page. The maximum admitted scope is 1,024 refs and 64 KiB per inspected commit. Unreadable, oversized or future-dated activity stays unavailable. The cursor binds the UTC date, filter, repository UUID, literal name query, window size and matching ref generation to the filtered order. A continuation recomputes the ref proof and uses the original date, with current repository READ required on every page. Code, Compare, Code Review and policy links use the same captured rows.

The meaningful RED reached a populated Git repository and failed because the authorized inventory advertised no activity filter. The log SHA-256 is `037a4173d72fc7d4cc501ecbf2007b532a3b45e411de6a5259e734c39ed507cf`.

The focused package run passed 55 acceptance scenarios, including 44 architecture cases. The activity scenario covers the inclusive UTC cutoff, committer rather than author date, a symbolic default, future and oversized tip data, order ties, bounded keyboard paging, mismatched continuation scopes, an actual ref move and repository revocation. The application fixture rejects activity attributed to a foreign tip or a class inconsistent with its captured date. The combined selector and existing inventory regressions pass. The log SHA-256 is `df100ea7b6c9f5b480810731dc7cebc6469e2e0467677d0c2454a863e972e266`.

The executable JAR SHA-256 is `0410a7d760c40fa7474a32741fdb19d7a7cae2c1f43cee48f2787fddcf5d67e7`. With Temurin 21.0.13+9 and Chromium 151.0.7922.34, isolated no-login desktop and LOCAL mobile runs verified native Git committer dates, both filters and the exact Code links. A delayed real Active reply could not replace the newer Stale results. LOCAL refused access before credential exchange. The no-login installation paged 1,020 matching branches in a repository holding 1,024 refs. Adding another ref returned the typed 422 bound refusal. The package log SHA-256 is `3585b0fecfe36bf72376ea7ce6157bd3f16f633ef1ae81f58da38cc6479c0c41`. [No-login desktop](repository-branch-inventory/activity-desktop.png), [LOCAL mobile](repository-branch-inventory/activity-mobile.png).

The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON. External check status remains open in `ORV-017`.

The full Maven reactor passed all 27 projects in 15 minutes and 15 seconds. The Surefire reports confirm 538 executed tests across 248 suites, including 326 acceptance cases, with zero failures or errors. The reactor log SHA-256 is `eadaf172fc29d9694d9284324775c1e8568d5d46d0efa9dd1a4a7daa29b7e257`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb094AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb094AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb094AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb091AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb093AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Story](../../src/test/resources/features/repository-revision-selection.feature), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchActivityJourney.java), [Git application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/BranchActivity.java), [bounded Git metadata reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitBranchActivityReader.java), [Git window capture](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).

[Application orchestration](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [hosted Git port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [HAL application adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser transport](../../graphical-web-frontend/src/app/hal-client.js), [browser navigation](../../graphical-web-frontend/src/app/router.js), [browser projection](../../graphical-web-frontend/src/app/repository-revisions.js), [branch inventory](../../graphical-web-frontend/src/app/views/repository-branches.js).

[Authorized inventory relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [immutable ref page](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [browser focus restoration](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb094AcceptanceTest.java), [architecture fixture](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

## Verification

The RED story failed to find an authorized Branches relation. Its log SHA-256 is `1448cb15691d41ecd0cee821c6081f9369c8c3502a420e9b0139576cb9f6fa2c`. The initial pagination fixture expected three trailing branches and actually contained four. The final story checks all four names in order. Chromium checks the live toolbar link, page-bound cursor, the advertised repository default, the captured Code links and real comparison counts. Revocation prevents subsequent reads. The architecture case checks the shared stable-ID application boundary.

The Code workspace story now verifies a live Branches affordance in its existing toolbar slot and continues to measure the original layout and the remaining inert controls. The browser check also verifies that the Branches destination omits availability markers for Code sections it has not fetched.

The related run passed 49 cases, including 42 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.

The final executable JAR with SHA-256 `a4696ce112ba2fc6f6ae5546e6f100b9aeb806c356c1fd489a476a769b7a89a8` passed with Temurin 21.0.13+9 and Chromium 151.0.7922.34 on isolated no-login desktop and LOCAL mobile installations. It used a non-main default, paged from 64 initial branches, and opened the pinned comparison between diverging commits. The exact comparison reported one ahead and one behind. Native Git rewrote one branch after capture and the old continuation returned 409. [No-login desktop](repository-branch-inventory/desktop.png), [LOCAL mobile](repository-branch-inventory/mobile.png).

An additional package test created an empty repository, verified the unborn default and checked that the browser displayed no branch or Compare link. It also rejected a branch cursor transplanted to the combined branch-and-tag search.

A scoped package check updated only a tag and reused the branch continuation. Changing symbolic HEAD invalidated that continuation. A new request captured the new default for comparisons.

The full Maven reactor passed in 11 minutes and 54 seconds across 27 projects. Surefire recorded 529 executed tests, including 317 acceptance cases, with zero failures and errors. The reactor log SHA-256 is `b55f304cb13470d1909494e8f9e67254d3d98a3ad4c002fd193cf92a7a628c4a`.

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export CHROME_BIN
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb087AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb087AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb086AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Requirements](../../src/test/resources/features/repository-revision-selection.feature), [architecture story](../../src/test/resources/features/domain-driven-architecture.feature), [Code workspace story](../../src/test/resources/features/github-familiar-original-web-navigation.feature), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb087AcceptanceTest.java), [browser and HTTP steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [workspace assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003V8BrowserAssertions.java), [architecture assertions](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

[Read projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read service](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [branch HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [repository detail](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [development security](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [authenticated security](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).

[Branch view](../../graphical-web-frontend/src/app/views/repository-branches.js), [Code view](../../graphical-web-frontend/src/app/views/repositories.js), [navigation](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [ref projection](../../graphical-web-frontend/src/app/repository-revisions.js), [styles](../../graphical-web-frontend/style.css). The [HAL test harness](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java), [browsing fixture](../../acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/acceptance/RepositoryBrowsingProductionJourney.java) and [discovery fixture](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo006/acceptance/RepositoryRefDiscoveryProductionJourney.java) forward the hosted branch mode.

## Find an unexpected branch review error in the server log

An unexpected failure on the selected branch review page clears the older review rows and shows **Error reference**. Copy it to locate the corresponding `instance=` in the server log. **Try again** uses the original branch ref, full captured commit and cursor even if the Git branch has moved. A newly denied cursor clears the reference and rows while the branch inventory remains available.

The Web Experience view uses the existing validated internal problem reference and retry state from the branch review read. Code Review owns the authorized page and Namespace Catalog supplies its current repository context. A temporary Code Review storage failure retains its busy message and retry. The new support guidance applies to the matching internal HTTP 500.

`REQ-WEB-122` is implemented-and-validated. The RED run showed a real 500 without a reference. The promoted scenario passed eleven steps and matched the visible reference with the server log, moved the real Git ref, restored the captured page by keyboard and verified current cursor denial. The shared reactor passed 55 selected acceptance cases across 27 modules. The frontend build and 386 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb122AcceptanceTest,ReqWeb123AcceptanceTest,ReqWeb117AcceptanceTest,ReqWeb118AcceptanceTest,ReqWeb119AcceptanceTest,ReqWeb120AcceptanceTest,ReqWeb121AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The selected reactor log SHA-256 is `8e29d62ffc607d907abe6a3754db21c44891a69f687e5c9842d191b1da4b778d`. The direct run from the promoted feature has SHA-256 `b6502b0d97d5465c3d5995ec7fb43fc235d2673e7a9ca688e3dd906a2bbc68df`. The executable JAR embedded all 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified the copied reference and exact retry at 1440 and 390 pixels. Archive SHA-256 `7e99c86c9cbd40cbcd62edcc6ef145034a1e04e55c2ba9e2eb82a5b5008ea53f`. Runtime log SHA-256 `4e337e1da2cda84171acd740f49c4827f5ca36b71543dae6b3516fefa13be871`. [Desktop](repository-branch-inventory/error-reference-desktop.png), [mobile](repository-branch-inventory/error-reference-mobile.png).

## Filter branches by integration

`REQ-WEB-275` is `implemented-and-validated` in the acknowledged no-login development web under `ORV-017`. **Branch integration** offers **Merged into default** and **Not merged into default**. The captured default is included in the merged selection. A candidate can have the same tree as the default and still be unmerged. Git ancestry includes every parent of a merge commit. The name and activity selections intersect with integration before paging, and the browser address restores the integration selection.

Git Repository owns the query and the authoritative refs and commit history. The hosted adapter classifies the captured branch set with a bounded parent walk per capture, then rechecks the capture before publishing. A continuation binds the selected integration filter, captured default, and matching refs. It requires current Catalog READ by stable UUID. The browser uses the advertised HAL continuation for paging and retry.

Each walk admits at most 2,048 visited commits and 8,192 traversed parent edges. Each required commit obeys the hosted 64 KiB commit-read bound. An unborn default yields an empty filtered window. A missing or invalid required commit yields a typed 503, ambiguous ref state yields typed 409, and exhaustion yields typed 422. The browser describes the unavailable result. Provider check status remains open under `ORV-051`.

The Story first failed because the inventory did not confirm the selected integration filter. The four-suite focused run passed 85 scenarios and 394 steps. The native Git 2.56.1 oracle checked both integration selections, 64+4 unmerged rows, the second parent of the default merge, search and activity intersection, cursor rejection after the default moved away and back, and an unavailable required commit. A native 2,049-commit history above the integration anchor checked the graph limit. The browser followed the filtered address, retried the exact second page after storage returned, and concealed it after READ revocation. The architecture suite rejected a mismatched integration projection before querying branch policy.

The affected Maven reactor passed 109 Cucumber scenarios and 776 steps across 28 suites and 27 modules. The standalone executable contained all 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px verified the native filtered rows, keyboard paging, browser history, and reload. Native Git verified unchanged refs and object IDs and a successful `git fsck --strict --no-dangling` on the isolated copy. Vitest passed 514 tests across 48 files. The isolated visual preview and C4 JSON export passed. Structurizr emitted its default hosted theme advisory.

```bash
run=$(cat target/branch-integration-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb275AcceptanceTest
bash "$run/verify.sh" focused-boundary ReqWeb275AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb094AcceptanceTest,ReqWeb087AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend test
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/branch-integration.8reJd1ua`. The Maven log SHA-256 values are `cbc6ab62e6eb8b45aae06970ba9de472c725bbc59679426a7987732eed5e44d8` for `semantic-red.log`, `7223210c9d9e49033e4d56fff6d8680c4be4999c685535e71a49ad909b35be62` for `focused-boundary.log`, and `687184211436e04daaeded2e13da9c9a024329ce239d382906e8bfea9f37ed9c` for `affected.log`. The packaged browser and Git output is in `package/probe.log`.

- [Story and acceptance status](../../src/test/resources/features/repository-revision-selection.feature), [boundary regression](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [browser and native Git oracle](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- [Application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [hosted read capture](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [Git parent walk](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitBranchIntegration.java)
- [HAL mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser view](../../graphical-web-frontend/src/app/views/repository-branches.js), [repository routes](../../graphical-web-frontend/src/app/route-codec.js)
- [Acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb275AcceptanceTest.java), [branch activity integration](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchActivityJourney.java)
- [Hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [query result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed read failure](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [inventory relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java)
- [Browser router](../../graphical-web-frontend/src/app/router.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [revision projection](../../graphical-web-frontend/src/app/repository-revisions.js), [branch command relations](../../graphical-web-frontend/src/app/repository-branch-creation.js), [read problems](../../graphical-web-frontend/src/app/repository-read-problem.js)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-275), [feature inventory](../../src/test/resources/features/README.md)
