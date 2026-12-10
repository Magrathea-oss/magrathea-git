# Page through the recorded pull request diff

In the no-login development web, open **Files changed** and choose **Next files** or **Previous files**. The address identifies the exact review and file page. A copied address or reload opens that page. The diff keeps the pull request’s opening source, target and merge base as live branches move. Use **Comment** on a displayed changed line to leave a note on any available file page. **Try again** reloads the selected files and inline comment page after a temporary failure. An unavailable file page offers **First files**.

**Files changed** is the familiar pull-request entry to the diff. GitHub places it in the pull-request tab bar. Magrathea keeps it as an expandable section in the review, with keyboard-accessible previous and next links. [GitHub pull-request navigation](https://docs.github.com/en/pull-requests/reference/pull-requests#working-with-pull-requests).

## Ownership and limits

Code Review owns the stored opening commits, individual view grant, comment coordinates and keyed comment result. Namespace Catalog reserves current repository READ for the operation. The bootstrap translator requests the selected merge-base comparison window from Git Repository and verifies its repository, commits, comparison mode and page. The file selection is a read position. The stored anchor remains the exact target, merge base, source, path, side and line.

The development reader projects up to 32 changed paths per window. Git’s tree and graph limits, the 128 KiB patch budget, the 64 KiB blob limit and the 4,096 numbered-record limit continue to apply. The comparison supports up to 128 file pages within those bounds. File links preserve the exact review and select adjacent available windows. A changed line offers a comment action when its coordinates are available from Git and the review admits new comments.

The SQLite current-state reader scopes each inline comment page and cursor to the recorded comparison and visible file paths. A fresh comment supplies the selected file page. Code Review checks its exact line against that page before committing the comment and keyed result. An authorized keyed replay continues to identify the stored comment by its body and anchor. The ordinary conversation still contains the review’s inline comments from all windows. The assigned-review inspection keeps its original bounded opening window.

## Verification

The initial RED reproduced a real review with 36 changed paths and no next-file link. The canonical browser story now verifies 32 paths on the first page and four distinct paths on the second. It checks invalid page input and refuses a fresh comment whose anchor belongs to another window. It writes the later-file comment by keyboard, rejects use of its cursor on the first page, moves both live refs and verifies exact display after Back, Forward and reload. It then makes Git temporarily unavailable, retries the same selected page and verifies concealment after withdrawing access.

The first packaged Firefox run recorded `Origin: null` and the existing origin guard refused the comment submission. The shared comment client now explicitly supplies the origin referrer policy. The server applies the same access and origin checks. Vitest passed 410 tests in 43 files and checks the canonical file address, scoped links, captured commits and comments for the current page.

The focused verification passed 52 Cucumber cases. The final Maven reactor passed all 27 modules and executed 63 selected Cucumber cases across 15 runners, including the 49 architecture cases. The final browser scenario also checks that the first window still displays the partial diff notice when another file page is available.

The executable JAR with SHA-256 `d238f1fdda00b022d1763e2b2fd0f7393d26f2b08604f087d0db68a1eef7e076` embeds all 20 resources from the frontend build byte for byte. An isolated development installation received two Git refs over SSH. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels verified the partial diff notice, keyboard navigation and comment submission on page two, reload, previous page and the return from an unavailable page. After a graceful restart, the second JVM reopened the same comparison and read both comments on page two. [Desktop screenshot](recorded-review-file-pages/desktop.png), [mobile screenshot](recorded-review-file-pages/mobile.png).

Structurizr exported the updated workspace, including the recorded file read sequence. Its configured hosted theme produced an end-of-life warning. The export completed, and theme availability remains `stale`.

```sh
run=$(cat target/web158-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb158AcceptanceTest,ReqWeb052AcceptanceTest,ReqWeb111AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
REVIEW_FILE_ABSENT_PAGE=yes python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web158-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `c6127c64f60764d33cd73710117ba88c5accf6ebb4cfc634349b12f23ee601e0` |
| `focused.log` | `22dedc866e1b902dd4a646113ab25f1d0109020a3848de34483a28dccc5cb1a4` |
| `package/first-package.log` | `46f9f1799b38b42aecadbe417386fe5cfa7d116437ffdf5bef294b12b077f974` |
| `final-reactor.log` | `8507cdf932908e880766df1136377b07ebb4eb6b6dc2d81e8b88165a6e1033df` |
| `frontend.log` | `cf4e3557ec4c25957a001b6b6ad4933af9f73e82e3807e4edd151075968d5839` |
| `package/run.log` | `7885c2e74011ca906100aa24328495823d77af9af64636661cb2ade8423c1ee7` |
| `c4-json/workspace.json` | `76198621fd8d2807f666ab6e51f0ef79fd3bb81d0fc78d18d82c16142f84ede3` |

## Implementation paths

- [Code Review file and position contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [inline write command](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/SubmitReviewComment.java), [view and write reservation](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java) and [comment window](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteInlineReviewComments.java).
- [Git comparison contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [Git read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [opening-diff translator](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java) and [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).
- [Canonical browser route](../../graphical-web-frontend/src/app/route-codec.js), [file and cursor validation](../../graphical-web-frontend/src/app/review-files.js) and [file page controls](../../graphical-web-frontend/src/app/views/review-files.js).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [scenario runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb158AcceptanceTest.java) and [browser and HTTP journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewFileWindowsJourney.java).

## Open the recorded file versions

`REQ-WEB-179` is `implemented-and-validated` in the no-login development web. Open **Files changed** and choose **View base version** or **View source version** when that side exists. The base link opens the merge-base entry. The source link opens the recorded opening source entry. A removed path offers its base version, and an added path offers its source version. A rename represented by two recorded rows opens the old path from the removal and the new path from the addition. Back restores the same review file page.

Git Repository owns the tree modes and literal paths. The bootstrap translator maps them into optional Code Review file versions under the recorded comparison. Web Experience advertises a concrete relation for each addressable side and checks its path, kind, repository UUID and commit before navigation. Regular and executable files open in the file view. Symbolic links and gitlinks open in their dedicated views. Current Catalog READ and individual review VIEW govern the file page. The destination performs its own current repository READ check.

The meaningful RED verified a distinct opening target and merge base, then failed because the recorded base version was missing. Its log SHA-256 is `4ff288e78079c3af3e73588298ff77bb29369b97ae5e1c59ec94b54b9268cbdf`. The passing scenario confirms the rename with native `git diff -M` and checks each link against `git ls-tree`. It moves both branches and opens the original and renamed files, a deleted file, a symbolic-link replacement and an added submodule from the second file page. The story checks review revocation while repository READ is granted, then revokes repository READ and verifies that the old file relation is denied. The frontend rejects a foreign origin, repository, commit or path, and a mutable query override on a recorded version relation.

The executable JAR has SHA-256 `368477b117a1c7cf1f9a90d0670595b9b31b6f3c8ed1d6b7049963658d67d0be`. Its 20 packaged frontend resources matched the production build. A Java 21 loopback installation used native Git over SSH to publish and advance both branches. Firefox at 1440 pixels and Chromium at 390 pixels opened the original, renamed and symbolic-link entries by keyboard and restored file page two.

```sh
run=$(cat target/review-file-versions-location)
bash "$run/verify.sh" missing-versions ReqWeb179AcceptanceTest
bash "$run/verify.sh" verified-focused ReqArch001AcceptanceTest,ReqWeb179AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 68 scenarios, including all 51 architecture cases, with zero failures or errors. Its log SHA-256 is `22f871f94fe0a91f7314645e13402b2c8d28dfb5da560779406f321e91d40d2e`.

The selected runners were `ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb112AcceptanceTest,ReqWeb149AcceptanceTest,ReqWeb156AcceptanceTest,ReqWeb157AcceptanceTest,ReqWeb160AcceptanceTest,ReqWeb161AcceptanceTest,ReqWeb163AcceptanceTest,ReqWeb164AcceptanceTest,ReqWeb165AcceptanceTest,ReqWeb172AcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb174AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb179AcceptanceTest`. The frontend passed 426 tests in 45 files. Vite and the production asset and path checks passed. Structurizr exported the C4 workspace to JSON.

Entry links cover addressable paths in the bounded recorded Git window. Source availability remains subject to the repository entry read limits.

[Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb179AcceptanceTest.java), [Cucumber glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewFileVersionsJourney.java), [Code Review projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), and [Git translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java).

[Review HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [Git HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [shared version relations](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryEntryLinks.java), [browser link validation](../../graphical-web-frontend/src/app/review-files.js), [link validation test](../../graphical-web-frontend/src/app/review-files.test.js), and [changed-file view](../../graphical-web-frontend/src/app/views/review-files.js).

## Annotate a split recorded diff

`REQ-WEB-280` is `implemented-and-validated` in the no-login development web under `ORV-047`. In **Files changed**, choose **Split** to read the recorded merge base and source side by side. Contiguous removed and added lines align within the same hunk, and context appears on both sides. A change that exists on only one side leaves the opposite cell empty. **Comment** on a changed line uses the same review and coordinates as **Unified**. The display choice survives paging, direct comment locations, Back, reload and exact retry.

Layout is a browser route value scoped to one admitted review file page or recorded comment. It has no durable state and travels in the browser address. Web Experience renders the existing numbered lines and visible comments from Code Review. Code Review owns the stored exact target, merge base, source, path, side and line, validates those coordinates against Git, and admits reads and comments with the existing current grants. Both layouts use the same file and comment operations. Binary or unavailable changes retain their existing disclosure.

The Story first failed because the recorded file window offered no Split layout. Focused verification passed 87 Cucumber scenarios and 403 steps, including the existing file-window and 85 architecture cases. The additional focused run passed one scenario and fourteen steps with native Git. `git show` verified the replaced README line at each recorded coordinate. Both comments persisted on their respective sides after replacing both live branch tips. Unified showed the same saved comments. A direct comment address selected the original removed line, and **Show file page** kept Split. The later window contained no first-page comments. Git storage recovery retried the same file page, and individual review revocation concealed the workspace.

The affected Maven reactor passed 107 Cucumber scenarios and 715 steps across 23 suites and 27 modules. The standalone executable contained 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px verified both stored anchors against native Git, keyboard paging, reload and exact focused-comment navigation. The mobile Split capture showed the two columns, original text, line controls and separately placed comments. Vitest passed 514 tests in 48 files. The visual preview and C4 JSON export passed. Structurizr emitted its hosted theme advisory.

```bash
run=$(cat target/review-split-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb280AcceptanceTest
bash "$run/verify.sh" focused ReqWeb280AcceptanceTest,ReqWeb158AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" focused-native ReqWeb280AcceptanceTest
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

Local evidence is under `target/review-split.V0owY2w5`. Maven log SHA-256 values are `588a108c8106852406da9d192db423f1f5e812e8be537a19b25942baac7cb726` for `semantic-red.log`, `c62ce3a9ab85e426b4a5b52bdfb028eb67142beec5ee20eaab4e7511c5291f43` for `focused.log`, `dbe9c43154eaec0cac16acda9160e5e726457c8029d900277369cd6cca78dd77` for `focused-native.log`, and `718f261f0d651183cc6b03423a85c2a23679e725bf3f8efc80e2bfd568bf534f` for `affected.log`. Packaged verification is in `package/probe.log` with the inspected capture in `package/mobile-split.png`.

- [Product Story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb280AcceptanceTest.java), [native Git setup](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [browser and anchor checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewFileWindowsJourney.java)
- [Canonical browser address](../../graphical-web-frontend/src/app/route-codec.js), [workspace navigation](../../graphical-web-frontend/src/app/review-workspace.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js), [review file view](../../graphical-web-frontend/src/app/views/review-files.js), [responsive diff styles](../../graphical-web-frontend/style.css)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-280), [feature inventory](../../src/test/resources/features/README.md)
