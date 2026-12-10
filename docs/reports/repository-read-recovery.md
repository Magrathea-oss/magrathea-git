# Recover a failed repository read in Code

A missing directory or file and a denied read have distinct explanations. An active ref change or temporarily unavailable Git storage offers **Try again**. The retry stays at the selected location, including its directory page or file selection. The failed region clears its previous content and content actions.

[No-login desktop directory](repository-read-recovery/desktop.png) · [LOCAL authenticated mobile file](repository-read-recovery/mobile.png)

## Scope and ownership

Stable Repository Browsing rechecks the current READ grant supplied by Namespace Catalog and relies on Git Repository for the read outcome. Web Experience presents local copy. It recognizes the transient outcomes only when the response uses `application/problem+json` and both the HTTP status and the declared problem status agree with the recognized type. The view renders its own messages, including when the HTTP response includes `title` or `detail`.

Retry repeats the existing advertised read for the repository UUID, commit, path and optional cursor. The router guards the result by route and request identity. The keyboard action returns focus to the updated region when focus would otherwise fall to the page. `ORV-036` tracks the remaining repository views, maintenance notices and operator recovery. [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [roadmap gap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Verification

The browser reproduced the missing-directory state without an explanation before production changed. The passing Story BDD scenario checks a missing directory, a real storage outage at a continued Git tree page, and a fresh denial after the read grant is removed. The file conflict is controlled in Chromium by substituting a typed `409` for one successful file response. That check covers routing, local copy, retry and suppression of internal response text. Storage failure, missing directory and revocation exercise the real server.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb075AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb075AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The browser runs used Chrome for Testing `151.0.7922.34`. The initial failing browser run has SHA-256 `64f637b1451b53ce6656d7fa7f9968bc196156225aef04449e3cc5aea0d27a89`. The focused run passed one scenario with eight source steps and one hook. The related run passed 44 acceptance cases, including 38 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the updated C4 workspace to JSON.

The executable JAR with SHA-256 `4800f1f6898241e1b1253e0cbf9838309fec7802821185e2746e7e306bce8e77` ran on two isolated loopback installations. Desktop Chromium checked Code root and directory in acknowledged open development access. Mobile Chromium checked a selected file in LOCAL mode with a real in-memory bearer. Temporarily removing each fixture's Git directory produced real `503` responses. Restoring it and pressing Enter recovered the same URL without adding a history entry, restored focus and brought back the current content. Both viewports were checked for horizontal overflow and suppressed storage details.

The full Maven reactor passed in 13 min 56 s. The Maven output and Surefire XML agree on 513 executed tests across 231 suites and all 27 modules, including 301 acceptance cases and 212 other cases, with zero failures or errors. The Maven log SHA-256 is `470057493b974159acb757a22802de4f401d922e4abeb1e455c3f51150942c4f`.

## Implementation paths

- The HAL client reads recognized problem types at the tree and file response boundaries. [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [problem mapping](../../graphical-web-frontend/src/app/repository-read-problem.js).
- The router repeats the current read and the repository view presents the status and retry action. [Router](../../graphical-web-frontend/src/app/router.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js).
- The acceptance suite covers the user-visible outcomes through Chromium. [Runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb075AcceptanceTest.java), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java).

## Recover a branch or tag inventory window

`REQ-WEB-096` adds **Try again** to Branches and Tags for a typed Git storage outage. Retry reads the exact advertised page, including the name query, cursor, and the branch activity filter and captured UTC date when present. The page discards the failed result and its actions. A keyboard retry keeps the canonical browser location and puts focus on the returned page status.

Git Repository owns the captured refs, cursor generation and storage outcome. Namespace Catalog evaluates current READ for the repository UUID on each request. The browser's pending read keeps one request for the current inventory in memory. Its lifetime ends when the query is replaced or the operator leaves the view. An outdated cursor asks for a fresh search. A denied or concealed inventory clears retry and shows the same unavailable state.

- The isolated Cucumber RED reached the real Git storage `503` and found the missing explanation and retry. Log SHA-256 `4e2d8cc3562dec487f06c7f3d9c79afd90940711ba03a221d52effe0cfde821a`.
- The isolated GREEN compiled the changed glue for Java 21 and ran the canonical feature through the Cucumber CLI on the same production Spring context and compiled frontend. Chromium repeated the exact filtered branch and tag continuations, checked page-two commit links and restored keyboard focus. A moved tag produced a real `409`. After a real READ revocation, the same failed request returned a concealed inventory with no retry action. Log SHA-256 `ac6640467f1a23880a8c3943f024ce9d27ffb26224b40ffd0c0d8c2acb9f4a55`.
- The focused Maven package passed 56 executed cases across 13 suites, including all 44 architecture cases. Log SHA-256 `043651c4eab221e3719bf465c28649d42234fd45ab1eb5444c298dfc51e3bcc8`.
- The frontend suite passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.
- The executable JAR with SHA-256 `3e3f2ec1895fa0b4a5aae99a9df128533223abd5b9d9949d7b887f6674c78687` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Native Git populated the 65 matching refs for each inventory. Desktop Branches started without login and recovered the exact Active continuation. LOCAL mobile required its bearer and recovered the exact Tags continuation. Both encountered an actual Git `503`, kept the current location and restored keyboard focus to page two. The last row's Code link matched the native Git commit. Runtime log SHA-256 `9cf4d8ea16207786cce2a082a097617d19718423b001d570e3a3cfbe4b217cf8`. [No-login desktop Branches](repository-read-recovery/branches-desktop.png), [LOCAL mobile Tags](repository-read-recovery/tags-mobile.png).
- The full Maven reactor passed in 15 minutes and 34 seconds. Maven and Surefire XML agree on 540 executed tests across 250 suites and 27 modules, including 328 acceptance cases, with zero failures or errors. Reactor log SHA-256 `a4bd807665c83d8e0f7663fe20d8b3013222ad85f416e72eaa953dec8b624432`. Manual screen-reader verification remains open.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb096AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb091AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb094AcceptanceTest,ReqWeb095AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web096.PBgk4ACT/c4
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RefInventoryRecoveryJourney.java), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb096AcceptanceTest.java), [router](../../graphical-web-frontend/src/app/router.js), [status and retry](../../graphical-web-frontend/src/app/views/ref-inventory-status.js), [repository focus handling](../../graphical-web-frontend/src/app/views/repositories.js), [Branches](../../graphical-web-frontend/src/app/views/repository-branches.js), [Tags](../../graphical-web-frontend/src/app/views/repository-tags.js).

## Recover commit history for the selected revision

`REQ-WEB-105` offers **Try again** in Commits after a recognized temporary Git failure. Web Experience holds the advertised HAL relation and its original commit or ref selector for the lifetime of the failed navigation. The router repeats that read on explicit activation and discards a response superseded by a different repository, selection or request. Git Repository owns the history and failure result, and Namespace Catalog evaluates current READ on the next request. A denial clears the failed view, leaves no row or retry action, and keeps the browser location. The focus returns to the first recovered commit when the keyboard action owned focus.

- The isolated Story BDD RED reached a real typed `503` from Git storage and failed because the browser omitted the retry. One scenario failed at the outage step. Log SHA-256 `e626d09506b1ba8c0b459d7f211f9cec4b0f268947011298bbd557d306d3f837`.
- Isolated GREEN passed one scenario and 10 executions. Chromium repeated the same request and restored focus without adding a history entry, even after the original branch advanced. It held an authorized response until a new revision had loaded, then verified that the late response could not replace the new history. A subsequent current READ denial returned `403` and displayed no history. Log SHA-256 `f4e246189eb301a857dae3561824957726708c78ecd9b45277c53e51c163b883`. The first GREEN attempt used native Git on a JGit-generated test repository. The passing fixture uses the same reftable-aware JGit writer used elsewhere in the scenario suite.
- The frontend suite passed 385 tests in 41 files from the worktree. Log SHA-256 `f6b69da9761b9d99018a58e7446e96816121ac07707d3abfbc2ff94c74296b26`. The isolated architecture suite passed 47 scenarios and 211 executions, with log SHA-256 `6966f0abe4138797009ae746dafb8f0f69b8504f7ccacbe13b8f040d41d2f656`. Structurizr exported the C4 workspace with SHA-256 `9057fdf4b4d0bd083f890c3e0cfe537fc31dd01e1840fca795470571fc593a9b`.
- The first Maven run failed its exact-request assertion. The browser test now matches the exact request before checking the error and retry. The repeated Maven package passed 53 acceptance cases in six suites, including all 47 architecture cases. First log SHA-256 `3b07d6efd9d897cc068f03815259f64683cb84ccc327b6c73598f8044e540eba`. Passing log SHA-256 `c2bf8ad7861cf14902fcf5472d63bbf41949778cd27f91eec25832f8862382d0`.
- The executable JAR with SHA-256 `493ee2894ffa103d5939302e185cdaed5aaaf28cd92a40641d1e001f5c4bdccf` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. No-login desktop and LOCAL mobile verified the typed outage, exact keyboard retry after ref movement, and suppression of an older reply. LOCAL denied the unauthenticated history request. Runtime log SHA-256 `2631b09ae1aa20a666910edaeded02ef3db65126c025d455285c583900cf58a8`. [No-login desktop](repository-read-recovery/history-recovery-desktop.png), [LOCAL mobile](repository-read-recovery/history-recovery-mobile.png).
- The first full reactor ran the retry and pagination stories and reported one fixture error in branch protection. The fixture passed its targeted rerun. The subsequent full reactor passed all 27 modules and 342 acceptance cases, including the retry. See [full verification notes](repository-commit-inspection.md#page-through-history-for-the-captured-commit).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb105AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb079AcceptanceTest,ReqWeb104AcceptanceTest,PatchReadRecoveryAcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitHistoryRecoveryJourney.java), [router](../../graphical-web-frontend/src/app/router.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js).

## Find an unexpected Code or history error in the server log

In the no-login development web, an unexpected failure in **Code**, a directory page or **Commits** shows **Error reference**. Choose **Copy reference** and search the server log for the matching `instance=` record. The affected view replaces the earlier rows and actions with **Try again**. Retry uses the original commit, directory path or continuation, keeps the address and history, and returns keyboard focus to the updated region or the first recovered commit. A new directory or history denial removes the reference and results.

Stable Repository Browsing obtains catalog READ for the stable repository UUID on every attempt. Git Repository owns the Git commit, tree and history window. Web Experience holds the exact failed request and displays only the instance that the shared problem reader validates. The instance belongs to the failed response and has no authorization role. [Router](../../graphical-web-frontend/src/app/router.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js), [directory journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java) and [history journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitHistoryPagingJourney.java).

`REQ-WEB-130` and `REQ-WEB-131` are `implemented-and-validated` for these views. Their isolated Story BDD cases temporarily renamed the repository read-grant table after the view resolved its links. Both RED cases observed the genuine logged HTTP 500 and failed on the absent reference. The GREEN cases verified that advancing the branch preserves the selected root and history window, the continued directory restores the expected rows, and both continued windows observe a fresh HTTP 403 after access is revoked.

| Requirement | RED log SHA-256 | First passing behavior log SHA-256 |
| --- | --- | --- |
| `REQ-WEB-130` | `ef74f86f773114cfb7cf91f8fa664da5e13c4549256173965965ce0e99ee3d06` | `061d93f0d25cdf07f3fedec501e513cbf2d3598ef0774e2b0687a2e94670a050` |
| `REQ-WEB-131` | `2bc7cb8f3aa090a6e32d223afb8f7062d84892acedb6d1b8bcade9ce4fc53caf` | `04dda84e25e27566d3836892b3d3d367fedda09f7e4cc01cbcd384cdc88db882` |

Visual review found that the Code pane clipped the left side of the copy button's keyboard focus indicator. The regression failed before the spacing correction with log SHA-256 `c24ab50a55f86f547b8c3171367603baa2b58b67543eec5755aaba6f94bc9e27`. The passing scenario checks the full outline width and offset against the pane edge on the root and directory views. The passing log SHA-256 is `f8e18a935925b49cc14ecfa95e0dc95c885b15f1b663d6bd8773f8fce350cfa6`.

The guarded build and 386 frontend tests across 41 files passed. Build log SHA-256 `a42615ce6ac481bf579c81f0ee25a2bd35b1bbb5192eb978e61c2d389a4abfa7`. Test log SHA-256 `8cf344c015e40bc99b9ffde14a90ad1a8dd43667dcf60a02dc268550b324ff5f`. Structurizr exported the workspace JSON with SHA-256 `2dfb15913eb5bc2571c2a4082f1c58a63747497306bbfdac258689486025edd6`.

After the focus correction, the affected Maven reactor passed all 27 modules. It executed 58 acceptance cases, including both promoted Gherkin scenarios and 47 architecture regressions, with zero failures or errors. The final log SHA-256 is `8fd792b36ce697461322ea6155216f689fce8671965589781f692de3bb0b8d71`.

The executable JAR contains all 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 tested Code, an exact directory continuation and an exact history continuation at 1440 and 390 pixels. Each copied value matched the server log, and recovery restored the exact request and keyboard focus. The Code root and directory runs also verified the copy focus outline. Archive SHA-256 `9587058f6a997c399fba68d9c092dc5d248fc347c43cd5844253f4eebce8c3ae`. Runtime log SHA-256 `1ec3f10b5bac98c4dd7d79fcb0493894ea784f1b05809a744e15ac5cab42c601`.

- Code root. [Desktop](repository-read-recovery/root-error-reference-desktop.png) · [Mobile](repository-read-recovery/root-error-reference-mobile.png)
- Directory. [Desktop](repository-read-recovery/directory-error-reference-desktop.png) · [Mobile](repository-read-recovery/directory-error-reference-mobile.png)
- Commit history. [Desktop](repository-read-recovery/history-error-reference-desktop.png) · [Mobile](repository-read-recovery/history-error-reference-mobile.png)

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=CodeHistoryReadReferenceAcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb076AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb106AcceptanceTest,ReqWeb109AcceptanceTest,PatchReadReferenceAcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```

## Find an unexpected ref inventory error in the server log

In the no-login development web, **Branches** and **Tags** show a copyable **Error reference** when their inventory receives a validated unexpected server error. The view removes previous rows and paging actions. **Try again** repeats the advertised request with its submitted name filter, exact cursor and branch activity scope when present. A successful retry clears the reference and returns keyboard focus to the page status without changing browser history.

Stable Repository Ref Discovery rechecks current Namespace Catalog READ for the repository UUID on each attempt. Git Repository owns the captured refs, cursor and branch activity date. Web Experience keeps the failed request and validated problem instance in the current view. A changed tag invalidates the old cursor and prompts a fresh search. A denied read conceals the inventory. Both outcomes clear the obsolete reference and retry.

`REQ-WEB-138` is `implemented-and-validated` for the inventory continuation. The RED reached a genuine logged HTTP 500 from Branches by temporarily renaming the grants table in the isolated acceptance installation. It failed at the absent browser reference. The GREEN passed one scenario and ten executions. It matched the server log and clipboard in both inventories, recovered the exact continuation and tested a stale tag and current READ revocation. The RED log SHA-256 is `3305df1e1c3e5896cce061cafde9032b20c6220d787d627e24facaa721534eb2`. The first GREEN log SHA-256 is `6554d54de4425485e11523dd6245c22b0717cf74730659d67060cdfd239959f3`.

The affected Maven reactor passed 27 modules and 62 executed acceptance cases across 16 suites, including 47 DDD architecture cases. Its log SHA-256 is `99a9d7899412ac5111d1bbec72f7c3bcdd0edcf0e3efea06ccc8a94e9a66c845`. The guarded frontend build and 386 tests in 41 files passed. Their log SHA-256 values are `0ae5aad09ccfbfe15ecfeffa920d22c5bbc20d6974941a448a9684bc7014b094` and `c547452308797265571870864f590ca58e9741d26356b54f6ffc3f709ac61cf3`.

The promoted story passed all ten executions again. Its log SHA-256 is `1fca4b8470a50788cec77b38b8a761693022fbf5718613250e435fd1f323efe9`. The C4 JSON export passed with a warning about the hosted default theme. The exported workspace SHA-256 is `cd957f0bb2cc13975cf2d4b18081524bde6bfbb4372616faaaab08db3451ff46`.

The executable JAR, SHA-256 `f3fc69524236edbf5c8e22e0b6aa428f0b7d74435376f3b2c375824e04c1f24e`, contains all 20 built frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34, each inventory passed the no-login log, clipboard and exact retry checks at 1440 and 390 pixels.

- Branches. [Desktop](repository-read-recovery/branches-error-reference-desktop.png) · [Mobile](repository-read-recovery/branches-error-reference-mobile.png)
- Tags. [Desktop](repository-read-recovery/tags-error-reference-desktop.png) · [Mobile](repository-read-recovery/tags-error-reference-mobile.png)

The revision selector has a separate combined search. [Combined search recovery](repository-ref-search-pagination.md#recover-the-same-branch-and-tag-search-window). Broader manual acceptance remains open in `ORV-066`.

The subsequent mobile acceptance found retry buttons about 40 CSS pixels tall in both inventories. The updated `REQ-WEB-138` received a genuine HTTP 500 and failed on the measured Branches height of 39.5625 pixels. The scoped CSS adjustment makes both mobile dimensions at least 44 pixels. The successful rerun verified both inventories and passed all ten steps. Log SHA-256 values are `7ca570d87257f7934c6c9ad7c19777706e8925ef52b4f99a6ee6a6f824ed2147` for RED and `74884e7e4a54ebc788281c183ee63579249f3f7ce679c3c90b6eef95aa3bd4fa` for GREEN.

```sh
run="$PWD/target/web138.yhpSKOnx"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export TMPDIR=$(cat "$run/chromium-tmp-location")
runners=ReqWeb138AcceptanceTest,ReqWeb096AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb091AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb094AcceptanceTest,ReqWeb095AcceptanceTest,ReqWeb122AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RefInventoryRecoveryJourney.java), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb138AcceptanceTest.java), [inventory status view](../../graphical-web-frontend/src/app/views/ref-inventory-status.js).

## Recover the initial revision selector

In the no-login development web, an unexpected failure while loading the revision selector in **Code** or a pinned directory shows a copyable **Error reference**. **Try again** repeats the advertised initial branch and tag window under current repository READ. A typed transient Git failure also offers retry. A denied retry conceals the revision choices and clears the old reference and action.

Stable Repository Ref Discovery checks Namespace Catalog READ for the repository UUID and obtains a bounded window from Git Repository. Web Experience keeps the failed relation and validated problem instance in the browser. The retry refreshes the selector and restores keyboard focus without replacing the open tree, repeating history or changing the browser location. If the default branch has moved, the selector labels the Code tree by its captured commit and lists the current branch tip separately. Another failed Git read keeps its own recovery.

The Story BDD RED received a genuine logged HTTP 500 after temporarily renaming the grant table in the isolated fixture. It failed on the browser's missing reference. The first GREEN passed nine executions and verified exact request replay, reference and clipboard matching, a moved default branch, a pinned directory, a typed Git outage and revocation. The first affected reactor detected the missing **Repository state unavailable** status when both the selector and the tree failed. The status panel now preserves that Code state and offers the scoped revision retry.

| Evidence | SHA-256 |
| --- | --- |
| Meaningful RED | `227158c5e3f0f20b8ae0820987b1a8375dc55161cee23f359749b9a60faa1799` |
| First GREEN | `0ac7864d1b1bc57e957419b05ea68c8c866e9c09be61d95e12aff8948ab2a67d` |
| First affected reactor with the Code status regression | `8a0ef00611eeefd799f48e76ebd6bd8f699aeab827dde5a3776f1024c696c8e0` |
| Passing Code status regression after the correction | `9f0f6a8b9a65002bfb17698872ee9a6e1e64e2ae2d522766d7e0e0bad06ab877` |
| Final frontend build | `442b6cf1555be8c8b7c446d506937d9a7b3444cc285a5d9b7842eb8ec3ad359f` |
| Final frontend tests | `edae9141a030243780dd089f4e988008b93bd28cbe5bf298b9587866efa8f541` |
| C4 JSON export | `963f9c08b73c03dd35ed2d34c9169daf11833aab47351fa45b3876871c28d431` |
| Final affected reactor | `96464c08ba57af02ea9ac4b51d6aad6aae17615ed0333069ad87ec275eef657f` |
| Passing story after status promotion | `4eea4b60f5bb20e0fb4dabe444aad54cc1b8d3367cbf9bee4b7f1a0b5fb89b4d` |
| Code and directory reference regression | `67d9ff18f1bfac108fff390e427cfc9a25ae3f18ab197537e82ff0274249340a` |
| Commit history reference regression | `e654ac13ae56987d0edf09a0ca00456d1275e29141078791e539389ffab0cdac` |

`REQ-WEB-140` is `implemented-and-validated` for Code and pinned directories in the no-login development web. The corrected Maven reactor passed 58 executed acceptance cases across 27 modules, including 47 DDD architecture cases. The final frontend build and 386 tests in 41 files passed. Structurizr exported the C4 JSON with a warning about the hosted default theme.

The executable JAR with SHA-256 `9fb76261994f85d063ddfb327152c0b4307c2a5341d1a0d226523b5170f2b9a4` contains all 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified the matching server log, clipboard and exact keyboard retry in the two mounted views. The files remained visible through recovery.

- [Code at 1440 pixels](repository-read-recovery/initial-revisions-code-desktop.png)
- [Pinned directory at 390 pixels](repository-read-recovery/initial-revisions-directory-mobile.png)

Repository opening has separate recovery for catalog detail failures. [Repository opening evidence](open-development-web-access.md#recover-a-repository-opening-failure). `ORV-066` remains open for auxiliary panels and broader manual acceptance.

```sh
run="$PWD/target/web140.H2fmwOir"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export TMPDIR=$(cat "$run/chromium-tmp-location")
runners=ReqWeb140AcceptanceTest,ReqWeb139AcceptanceTest,ReqWeb130AcceptanceTest,ReqWeb086AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
bash "$run/story.sh" promoted 140
bash "$run/story.sh" regression 130
bash "$run/story.sh" regression 131
```

The shared Code and history reference runner is `CodeHistoryReadReferenceAcceptanceTest`. The last two commands select its canonical stories directly against the final frontend assets.

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb140AcceptanceTest.java), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [router](../../graphical-web-frontend/src/app/router.js), [revision selector](../../graphical-web-frontend/src/app/views/repositories.js).

## Check error recovery in the packaged development web

The ORV-066 acceptance pass found two regressions. On a populated repository the first pull request page made a second collection GET after an unexpected failure. On mobile the Branches and Tags retry targets fell below the repository's 44 by 44 CSS pixel target. The canonical stories reproduced both against the previous assets and passed with the fixes. [First-page pull requests](pull-request-read-boundary.md#keep-the-first-page-failure-visible), [mobile inventories](#find-an-unexpected-ref-inventory-error-in-the-server-log).

The router fix passed 103 cases in 50 suites across all 27 reactor modules, including 47 architecture cases. The matrix included 55 Web Experience cases and the public internal-error contract. The reactor log SHA-256 is `8335662a58b8d0997d42cc2e85319f9f99e2f6476661b3b6773b364caa81c423`.

The final affected reactor passed 61 cases in 15 suites across all 27 modules, including the expanded inventory story, the new collection story and all 47 architecture cases. Console and Surefire counts agree. The log SHA-256 is `3bb10678c4e3f2ab30e0798436f60e14d947173b7fa80fc5d471cf2cb5ed0fd5`.

The standalone fixture starts the executable JAR in acknowledged single-operator no-login development mode and verifies the 20 packaged frontend resources against the production build. Each affected request reaches the instance's real SQLite or Git adapter. The fixture restores storage after receiving the genuine failure and delivers that response unchanged to the browser. Browser checks cover visible focus, keyboard access in both directions, the accessible name **Try again**, copy confirmation, the matching server log record, mobile target size and horizontal layout, the exact retry request, and the same canonical location and browser history. Where the view defines recovery focus, the check also verifies its destination. The fixture exercises a typed Git outage without a log reference and a newly denied opening retry without a stale reference or repository identity. The two download paths verify a native browser download after successful recovery.

The final JAR passed 72 checks on Java 21.0.11 at 1440 and 390 CSS pixels. Chromium 151.0.7922.34 passed all 24 paths per viewport. Firefox 148.0.2 passed 12 representative paths per viewport, including the first review page and both inventories. The mobile retry control measured 91.625 by 44 pixels in Chromium and about 91.65 by 44 pixels in Firefox on Branches and Tags. [Branches on Chromium](repository-read-recovery/branches-retry-mobile-44px.png), [Tags on Firefox](repository-read-recovery/tags-retry-mobile-44px.png).

| Browser pass | Paths |
| --- | --- |
| Collection, repository opening and supporting panels | Repository opening and denial after retry, namespace, Code root, About, Statistics, Languages, Raw unexpected failure and Git outage, file and commit diff downloads, review list and review detail. |
| Git reading and search | Directory, selected file, commit history and inspection, revision comparison, file and commit search, file history, Blame, Branches and Tags. |
| Firefox sample | Repository opening, Raw, file and diff downloads, review collection, directory, commit inspection, comparison, file search, Blame, Branches and Tags. |

The JAR SHA-256 is `c04fe58295bf0816c6994cbed777b9cd2d81f48344322e5554733881436965b6`. The two standalone logs have SHA-256 values `53c35c157142eb440076bf64ac3dcae35530b6458ec3f351e675b7af3e0380fb` and `f541293985df96b466e15946491699fcea65e244de872c40d4f8b12b904b16b8`.

The following passes cover the denied, stale and interrupted collaboration reads. Assistive-technology validation remains tracked by `ORV-069`. [Collaboration acceptance](#check-collaboration-recovery-in-the-packaged-development-web), [continued-window acceptance](#check-continued-windows-and-late-responses).

The frontend build passed its asset and path checks, and 387 tests passed in 41 files. The build and Vitest logs have SHA-256 values `97f22dda29c689e9b828c6df677123ee39fe649c74f76ade7d634a1888146fa2` and `0b7558eb2b1ec9aaa87f70f83705c784907c1541e8be34cdf04a3ef0e022e271`. Structurizr exported the DSL to JSON with SHA-256 `9756bf9bd225158866178936039725a452236426fc50efd80bfbc2806bf58dcf` and reported the hosted default theme warning.

### Commands

```sh
router_run="$PWD/target/web149.bfGZEr7Y"
inventory_run=$(cat "$router_run/inventory-review-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$router_run/story.sh" green 149
bash "$inventory_run/story.sh" green 138
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
for run in "$router_run" "$inventory_run"; do
  export TMPDIR=$(cat "$run/chromium-tmp-location")
  runners=$(cat "$run/runners")
  ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
    -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
    "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
done
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$inventory_run/chromium-tmp-location")
for pass in core code; do
  check="$inventory_run/final-runtime/$pass"
  JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$check/tmp" python3 "$check/explore.py"
done
```

The local commands use the two recorded runner lists. The first reactor predates the mobile target change. The second exercises the final code and stylesheet. The test runners use their canonical Gherkin and the packaged frontend resources.

## Check collaboration recovery in the packaged development web

The next ORV-066 pass exercises **Conversation**, **Files changed**, **Review status**, **Reviewers**, and **Discussion** against a real packaged single-operator development installation. The fixture uses the HTTP application contracts to open two reviews, anchor a comment to a recorded changed line, and add a reply. It induces a genuine SQLite read failure on each selected HTTP resource and restores the affected table before delivering the original response to the browser.

The JAR passed 48 browser checks, 24 each on Chromium 151.0.7922.34 and Firefox 148.0.2. Each browser used Java 21.0.11 and ran the same checks at 1440 and 390 CSS pixels.

- Five recoveries match the visible reference to the server log, confirm copying, and verify the same authorized GET by keyboard. The selected content returns at the same location and focus returns to its result scope.
- Five fresh denials remove the reference and previous actions. Conversation rechecks the parent review before requesting comments. Files changed and Review status remove the selected review on an individual denial. Discussion removes the denied conversation. Reviewers removes the management surface when list admission is revoked and preserves the independently viewable review.
- Two interrupted Files changed reads show the pending state and capture real HTTP 200 and HTTP 403 responses. The harness delivers each after a different authorized review is visible. The late response leaves the new title, location and history intact. The old diff, error reference and retry remain absent.

On a current denied Files changed retry, focus moves to the unavailable review at the same destination. [Chromium mobile](inline-review-comments/denied-files-chromium-390.png), [Firefox desktop](inline-review-comments/denied-files-firefox-1440.png), [canonical denial evidence](inline-review-comments.md#conceal-the-review-after-a-denied-files-read).

The executable JAR matches all 20 production web resources. Its SHA-256 is `3ec213f166048d22c332b7a1e02407fb0fda6ec34b973c76493c14f2b806645b`, and the browser log SHA-256 is `ba6359427db701d8245236db1d18e2d8d55efe8cef26e04d3f3084c4eb622fb1`. The frontend build and all 387 tests in 41 files passed. The Structurizr JSON export SHA-256 is `e4133ff92534f3ac6dd22895c74338741cd274219acd40466eddbd032d68e591`, with the existing hosted theme warning.

The same JAR passed 16 further browser checks. Both browsers at both widths recovered the exact eligible reviewer search, the open review list for a captured branch and the related reviews for a selected commit. After the operator edits a candidate search, its delayed successful response supplies no obsolete **Request** action and leaves focus on the edited field. The supplemental log SHA-256 is `805a06c85f876c5390319fec2710b6ecc4b2c4204afb2fdad1e2ef0373048099`.

The affected Maven reactor passed 69 acceptance cases in 23 suites across 27 modules. This includes 47 architecture cases and both strengthened denial stories. The reactor log SHA-256 is `fd29ef2ce9d52682cfe16236b63a7cb712bbfa1b7c184762ea27eda99b97afc9`.

That standalone matrix covers the first selected window in each panel. The canonical stories also exercise continuations and reviewer lookup narrowed by provider. The subsequent browser pass verifies the continuation cases on both engines. [Continued-window acceptance](#check-continued-windows-and-late-responses).

```sh
run=$(cat target/orv066-review-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/story.sh" green 127
bash "$run/story.sh" green 111
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/final/tmp" python3 "$run/final/explore.py"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/related/tmp" python3 "$run/related/explore.py"
```

## Check continued windows and late responses

The fixture starts the no-login executable JAR with real Git and SQLite state. It creates a primary and a sibling pull request through the HTTP application. Deterministic SQLite fixture rows fill the selected windows. The packaged application admits each read and supplies the advertised continuation and expected row order. Pagination covers the open review collection, branch reviews at a captured ref and tip, commit-related reviews, conversation, Files changed, Review status, Reviewers, and line discussion replies.

The JAR passed 128 browser cases on Java 21.0.11, Chromium 151.0.7922.34, and Firefox 148.0.2 at 1440 and 390 CSS pixels. Each of the eight windows runs four cases on each browser and viewport.

| Case | Observable result |
| --- | --- |
| Unexpected error and successful keyboard retry | A real SQLite 500 replaces the previous rows with an operator reference matching the server log. Copy and retry are keyboard reachable. The exact GET returns the continued rows in order and restores focus within the same destination. |
| Unexpected error and a newly denied retry | The current 403 clears the affected review, conversation, collection or management surface. A reviewer-management denial preserves the separately admitted review. A 404 at the branch or commit cursor clears related reviews and preserves the admitted inventory or patch. |
| Late successful result | The browser withholds a genuine HTTP 200 until a different review, branch, page, or reopened related-review panel is active. Pending reads clear the old rows. The late result cannot repopulate the new selection. |
| Late denied result | A genuine HTTP 403 or 404 arrives after the selection changes. The active rows, location and history remain intact, and no stale recovery action or operator reference appears. |

A second pass repeated all 64 delayed-response cases, checking that the newly selected review stays visible and a keyboard control in the active destination retains focus. This includes changing from the continued collection or conversation to its first page and closing and reopening related reviews for the same commit while the previous request is outstanding.

Eight additional cases returned to a fresh first page after the selected branch or commit cursor lost VIEW. The new request returned the authorized rows in order, excluded the revoked review, and preserved the same branch inventory or commit patch. The reviewed desktop capture shows the focused unavailable state alongside the still-readable commit diff. [Branch continuation error on mobile](repository-read-recovery/branch-review-continuation-mobile.png), [commit cursor denial on desktop](repository-read-recovery/commit-review-continuation-denied-desktop.png).

Code Review owns current review admission and ordered review rows. Namespace Catalog supplies repository admission, and Git Repository owns the captured ref and commit. Web Experience follows the advertised continuation and applies a result only to its still-current presentation. The error reference corresponds to a single logged failure. A permission decision and an operator reference each originate from the relevant server response.

The 20 production frontend resources matched the verified executable JAR byte for byte. JAR SHA-256 `3ec213f166048d22c332b7a1e02407fb0fda6ec34b973c76493c14f2b806645b`. Browser log SHA-256 values are `c68990300c6be7a9f4353fbd04ca88be4bf008bd175f5f41c43de6d1ea0934c1` for the matrix, `504d3e2e615b9cd119d79c1dd4d8f56f9b94b2a8909bfa9c2b35de623a840059` for the stricter delayed-response checks, and `81c171eca11d080eb928cc004e7ea9069b6878e2fcc7ea9c6048184d167a23e5` for returning to the first page.

The affected Maven reactor passed 69 cases in 23 suites across all 27 modules, including 47 architecture cases and the canonical bounded branch and commit continuation stories. The reactor log SHA-256 is `28528f1d1ee1494181f3fa653c6fad940ca5bb43d4337ecc0b89c0b22db4a44d`. The rebuilt executable and the tested copy have equal contents, including nested archives, apart from the generated build-info file.

`ORV-066` is implemented-and-validated for the packaged no-login repository read and recovery surfaces. The evidence combines the existing Git, file, search, and download stories with the first-window collaboration checks and all eight continuation paths above. Broader operator health and recovery remain open under `ORV-067`. The manual assistive-technology and supported-browser target remains under `ORV-069`.

```sh
run=$(cat target/orv066-continuations-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/final/maven-tmp" "-DargLine=-Djava.io.tmpdir=$run/final/maven-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/final/tmp" python3 "$run/final/explore.py"
MAGRATHEA_TEST_MODES=late,late-denied JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/late/tmp" \
  python3 "$run/late/explore.py"
MAGRATHEA_TEST_WINDOWS=branch,commit MAGRATHEA_TEST_MODES=retry-denied \
  JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/return-confirmed/tmp" python3 "$run/return-confirmed/explore.py"
```

## Recover an unavailable Git snapshot object

`REQ-WEB-229` is `implemented-and-validated` in the acknowledged development Code view under `ORV-036`. A file or directory whose revision requires an unreadable Git object shows an explanation and **Try again**. The retry preserves the pinned commit, literal path and directory window, and rechecks current READ. An absent path or unknown commit keeps the concealed 404 outcome.

Git Repository owns the snapshot objects and the typed read outcome. The existing bounded hosted reader translates the Git exceptions for missing, corrupt or wrong-type required objects as it reads a directory or file preview. Stable Repository Browsing checks the repository UUID and current READ before invoking the reader. The HTTP adapter projects the typed failure as an uncached 503 with public copy. The browser recognizes that type, suppresses previous results and restores keyboard focus through the existing retry flow. The read operates on the requested snapshot. Repository health scans and repair remain tracked separately under ORV-036. [Native Git object diagnostics](https://git-scm.com/docs/git-fsck).

The semantic RED reached the actual HTTP 503 for a missing blob and received the generic storage result. It ran one scenario with six steps passed, one failed and four skipped. Focused GREEN passed one scenario and all eleven Cucumber steps. The final story uses `git ls-tree` and `git rev-list --objects --missing=print` to prove the difference between an absent path and an existing path with an absent object. It also checks a blob read that encounters an object of the wrong type. At 390 px Chromium clears the earlier file or tree, retries after the default branch advances and recovers the original selection. After READ is withdrawn, the next request returns the usual denial without disclosing object availability. Native `git fsck --strict --no-dangling` verifies the restored test repository.

The affected 27-module reactor passed 77 Cucumber cases and 487 steps, including all 60 DDD architecture cases. An independent probe started the executable JAR on a separate scratch installation and compared exact file and tree responses before, during and after native Git object faults. The newer revision stayed readable and the selected branch tip was preserved. The executable SHA-256 is `16ab3a3d2027c175a511af79a62612b8c9707ca2ed54e37e2e886a5ea42f26e3`. The frontend suite passed 465 tests in 48 files. Structurizr exported the C4 workspace to JSON.

```bash
run=$(cat target/snapshot-object-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb229AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb229AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Snapshot object recovery paths

- **Git Repository** · [Typed read outcome](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [HTTP failure projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser failure projection](../../graphical-web-frontend/src/app/repository-read-problem.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb229AcceptanceTest.java), [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositorySnapshotObjectJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Recover an inventory with an unavailable Git ref object

`REQ-WEB-239` is `implemented-and-validated` in the acknowledged no-login development web under ORV-017, ORV-021 and ORV-036. With a tip or a nested tag object removed, native Git 2.56.1 still lists the recorded direct ref object ID through `git for-each-ref`. The authorized web inventory differentiates that state from an empty name search. Native `git rev-parse` verifies the fully peeled nested tag on the recovered page. [Git for-each-ref](https://git-scm.com/docs/git-for-each-ref).

Git Repository owns the reftable capture, exact default target and tag traversal. A missing required commit in a matched activity candidate fails the capture before computing the filtered generation. A missing direct annotation, nested annotation or peeled target fails the admitted tag window. The ref REST adapter maps the typed outcome to the existing uncached HTTP 503 and sends no ref rows or continuation links. Stable repository READ is checked again on each request. The ordinary first branch page can still load when a later tip is absent. The first tag page can also load when a later annotation is absent. The separate Tags inventory stays readable when its own objects are available and a required default branch target is missing from the combined ref snapshot.

The semantic RED received HTTP 409 for the missing Active branch tip without a Git ref update. An intermediate run exposed the missing HTTP mapping in the ref adapter. Focused GREEN passes one scenario and twelve executions including the hook. Chromium resumes the exact branch continuation with its UTC activity date and the exact nested tag continuation after restoring the objects. Both preserve keyboard focus and restore the captured Code links. The denied retry starts with a fresh Tags view and checks current READ concealment. Existing generation-change tests still exercise a real ref move. The Git fixture passes `git fsck --strict --no-dangling` after restoration.

The affected 27-module reactor passed 74 Cucumber cases and 458 executions, including 60 Repository Browsing architecture cases. The executable JAR passed the same HTTP fault checks over loopback. It also verified that a real symbolic HEAD move and return invalidates a branch cursor while the tag cursor remains usable. The executable SHA-256 is `e8b21b17304f99e4f052a5759e7b537c962e5ad8748884e0d302332dcaaa5eee`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model with its existing default cloud theme warning. The fault matrix covers loose Git objects and healthy independent windows in acknowledged development. Packed-object corruption and manual screen-reader acceptance remain unverified for these inventory failures.

```bash
run=$(cat target/ref-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb239AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

### Ref object recovery paths

- **Git Repository** · [Hosted reference reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [branch activity reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitBranchActivityReader.java)
- **Web Experience** · [Ref REST adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser router](../../graphical-web-frontend/src/app/router.js), [window status and retry](../../graphical-web-frontend/src/app/views/ref-inventory-status.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb239AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RefInventoryRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Recover Code after a default commit becomes readable

`REQ-WEB-242` is `implemented-and-validated` in the acknowledged no-login development web. A Git symbolic HEAD still names its recorded default when the tip object is missing. The unqualified Code tree read now reports the required snapshot failure. An unknown explicitly requested commit still receives the concealed missing-resource outcome. The first RED reached HTTP 404 for the recorded default in the tree route. After correcting Git's read outcome, the second RED passed the HTTP checks and reproduced the browser's failure to request the root after a successful revision retry.

Git Repository owns the symbolic ref and commit objects. The read adapter translates the unavailable commit after resolving the recorded ref and returns the existing typed outcome through the stable browsing application boundary. Namespace Catalog supplies current READ per authorized UUID read. The router uses the authorized ref discovery's commit ID to read the Code root and matching history when initial Code has no captured commit. A healthy previously loaded root keeps its independent observation. When the root already has a selected commit and only its tree needs retry, Code repeats the exact tree read. A denied revision retry drops the initial failed tree and history presentation.

The fixture publishes two non-main branches with different files and moves native symbolic HEAD after the successful revision retry captures its commit. The browser uses the captured commit for both files and latest history and keeps the Code address, document, browser history and keyboard focus. Reload discovers the new default. The story also removes a root tree while the selected commit stays readable and checks that retry requests only the tree. After READ revocation, retry stops at authorization and removes its actions. The restored fixture passes `git fsck --strict --no-dangling`.

The final affected reactor passed 72 Cucumber scenarios across 13 suites, including 60 architecture regressions and the existing independent revision and tree recovery contracts. The focused run passed one scenario and ten source steps. The frontend passed 465 tests in 48 files. The executable JAR SHA-256 was `038c278efc4855c4283d59dd8cd2c687fed6bfc86879a0eb02954c899dc5b413`. All 20 packaged frontend resources matched the build. The loopback probe verified the HTTP contract and native HEAD race at 390 pixels in Chromium and 1440 pixels in Firefox. The Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciled 60 features, 386 requirements, 4,433 source steps and 537 concrete cases.

The evidence uses individual loose-object removal and two development browser configurations. Packed-object fault injection, a broader assistive-technology review and production deployment remain outside this validation.

### Default Code recovery verification commands

```bash
run=$(cat target/code-default-recovery-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb205AcceptanceTest,ReqWeb222AcceptanceTest,ReqWeb223AcceptanceTest,ReqWeb229AcceptanceTest,ReqWeb239AcceptanceTest,ReqWeb242AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb242AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Default Code recovery paths

- **Git Repository** · [Hosted tree and ref reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [Browser router](../../graphical-web-frontend/src/app/router.js), [repository view and focus](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb242AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DefaultCodeRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-242), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)

## Follow captured history from recovered Code

`REQ-WEB-243` is `implemented-and-validated` in the acknowledged no-login development web. The initial Code retry can capture an exact Git commit while symbolic HEAD changes. The RED confirmed that the Commits link still led to the unqualified history route. The browser now uses the existing revision routes for navigation from that recovered selection. The original Code address retains its current tab state. A fresh open of either unqualified address follows Git's current symbolic default.

The browser's selected commit is a read projection of the recovered Git identity. Git Repository supplies the exact history observation. Namespace Catalog supplies the current READ decision for the repository UUID on a fresh history or Code request. The link uses the full Git commit ID and stable repository UUID. The selected Code tab remains current, and the return from captured Commits opens the exact Code revision.

The Cucumber story moves native symbolic HEAD during recovery and compares all displayed history rows with `git rev-list` at the selected commit. It verifies keyboard activation, reload, direct reopen, the exact return link and both live default addresses. After current READ is revoked, the exact history becomes concealed. The executable JAR probe additionally opens the advertised Commits link in a separate tab and checks its history in Chromium at 390 pixels and Firefox at 1440 pixels. These checks cover the no-login development routes and the two tested browser configurations.

The focused Maven run passed one scenario and ten source steps. The affected reactor passed 68 Cucumber scenarios across nine suites, including 60 architecture regressions. The frontend suite passed 465 tests in 48 files. The packaged JAR SHA-256 was `00eb0c1c8bd28918e6dd25347c4dc89ef4feba3c7963887d9d9872b68099e436`, and its 20 frontend resources matched the production build. The Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciles 60 features, 387 requirements, 4,443 source steps and 538 concrete cases.

### Captured history verification commands

```bash
run=$(cat target/recovered-code-links-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb242AcceptanceTest,ReqWeb243AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb243AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Captured history paths

- **Web Experience** · [Router](../../graphical-web-frontend/src/app/router.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb243AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DefaultCodeRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-243), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)

## Keep Code and history on one commit during ref failure

`REQ-WEB-244` is `implemented-and-validated` for initial Code after a retryable revision discovery failure in the acknowledged no-login development web. An unavailable annotated tag stops revision discovery while the Git tree at symbolic HEAD remains readable. The RED showed that the browser requested unqualified history even after the root response had captured the first commit and HEAD had moved.

The router waits for the authorized root when initial Code has no selected commit and its ref failure offers retry. A readable root supplies the selected commit, the exact history request and the revision link. An unavailable root still allows an independent default history read. Namespace Catalog supplies current READ for each stable repository UUID request. Git Repository owns the symbolic ref and the returned commit. Web Experience ties the visible files and history to that Git identity.

The executable story removes the native tag object, releases a real root response after moving symbolic HEAD, and observes exactly one history request at the captured commit. Restoring the tag and retrying the selector updates the ref choices while retaining the visible files and history. With the tag and current root both unavailable, the browser can still reach standalone default Commits. The fixture passes `git fsck --strict --no-dangling` after restoring its objects.

The focused Maven run passed one scenario and ten source steps. The affected reactor passed 71 Cucumber scenarios in 12 suites, including 60 architecture regressions. The frontend suite passed 465 tests in 48 files. The executable JAR SHA-256 was `3ab24b68514ba6e2be81a07643d2ccc605496c15977a95da6299494c1dd6de89`, and its 20 frontend resources matched the production build. On loopback, Chromium at 390 pixels and Firefox at 1440 pixels observed the same root-history pair, matching native `git rev-list`, during the controlled HEAD move. The Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciles 60 features, 388 requirements, 4,453 source steps and 539 concrete cases.

### Code fallback verification commands

```bash
run=$(cat target/fallback-code-history-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb239AcceptanceTest,ReqWeb242AcceptanceTest,ReqWeb243AcceptanceTest,ReqWeb244AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb244AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Code fallback paths

- **Web Experience** · [Router](../../graphical-web-frontend/src/app/router.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb244AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DefaultCodeRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-244), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)

## Leave Code while the default root is loading

`REQ-WEB-245` is `implemented-and-validated` for the keyboard transition from unqualified Code with a pending default root to unqualified Commits in the acknowledged no-login development web. The fixture withholds a real Code root response while Git symbolic HEAD moves. The RED showed the superseded response triggering a project document read for the previous commit after Commits had already displayed the new native history.

Web Experience invalidates the pending Code tree when the user leaves without a captured commit. The standalone history remains independent of the delayed result. Returning from unqualified Commits without a selected commit goes through fresh Code discovery, so the new root and its history use one captured Git commit. The browser route and request sequence govern which results can be applied. Git Repository remains authoritative for refs and commits, and each advertised read uses the stable repository UUID with current Catalog READ.

The story verifies the exact standalone history rows with native `git rev-list`, observes delivery of the old root, and checks that no request for its project document or history follows. Returning to Code performs one root read and one history read scoped to the current Git commit while the ref selector still needs retry. The fixture passes `git fsck --strict --no-dangling` after restoring its objects.

The packaged loopback probe reproduced the sequence in Chromium at 390 pixels and Firefox at 1440 pixels. Its SHA-256 was `4ab9bcb6234fd5ca02134daa678f6caa39b8a5aa369d6388e0459e70f10bc265`, and all 20 packaged frontend resources matched the production build. The frontend suite passed 465 tests in 48 files. The Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciles 60 features, 389 requirements, 4,462 source steps and 540 concrete cases.

The first affected reactor exposed a timing assumption in the shared initial recovery fixture for `REQ-WEB-243`. The fixture now holds the missing object until the original history and review responses arrive. It allows the expected review collection denial and waits for the exact successful history response after retry. The corrected focused rerun passed `REQ-WEB-242`, `REQ-WEB-243` and `REQ-WEB-245`. The final affected reactor passed 72 Cucumber scenarios across 13 suites, including 60 architecture regressions.

### Delayed Code root verification commands

```bash
run=$(cat target/superseded-code-root-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb239AcceptanceTest,ReqWeb242AcceptanceTest,ReqWeb243AcceptanceTest,ReqWeb244AcceptanceTest,ReqWeb245AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb245AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb242AcceptanceTest,ReqWeb243AcceptanceTest,ReqWeb245AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Delayed Code root paths

- **Web Experience** · [Browser router](../../graphical-web-frontend/src/app/router.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb245AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DefaultCodeRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-245), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)
