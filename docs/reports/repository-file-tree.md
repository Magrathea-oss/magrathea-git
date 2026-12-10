# Browse the expandable file tree

Open **File tree** from a Code listing or directory. The view starts with the root of the selected commit. Click a folder to reveal its immediate children. Large folders expose **Previous entries** and **Next entries** within the branch. File links open the preview at the tree's commit, including after the branch advances.

Use Up and Down to move among visible items, Right to expand a folder or focus its first child, and Left to collapse a folder or return to its parent. Home and End move to the first and last visible items. Typing the start of a name moves focus to a matching visible item. Enter toggles a folder or opens a file. The tree has one tab stop. [W3C treeview keyboard pattern](https://www.w3.org/WAI/ARIA/apg/patterns/treeview/).

[Desktop](repository-file-tree/desktop.png) · [Mobile](repository-file-tree/mobile.png)

## Scope and ownership

Web Experience owns expansion, focus and the canonical file-tree URL with the repository UUID and commit. Expansion is local to the open view. The browser requests one directory page at a time, following the advertised code-tree relation. Each request reaches the same Git Repository application boundary, which reauthorizes the UUID against current Namespace Catalog access and checks the returned commit, path and cursor. Collapsing a folder discards its entries and cancels outstanding requests. Reopening requests a fresh page. Empty trees, pending reads and unavailable folders have explicit feedback.

The tests exercise browser keyboard and pointer behavior in Chromium. Manual screen-reader compatibility and latency on large installations remain open.

## Verification

The first executable failure showed that Code offered no file-tree link at a readable commit. The final Cucumber journey checks the lack of child requests before expansion, roving focus, nested expansion and collapse, typeahead, empty folders, a delayed reply after collapse, and the end of a 135-entry folder after branch movement. It compares the mobile page with native Git and verifies that a newly opened tree hides filenames after read access is revoked.

An intermediate run found that the physical-click harness treated a non-tab-stop tree item as a generic span until it received focus. The harness now recognizes the tree item role when attributing real click events. The browser still verifies trusted input, label, hit target and resulting path.

An independent run on the executable JAR opens the tree from Code, expands the same paths on desktop and mobile, compares the resulting child paths with native Git, and opens the original file after the branch advances.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb069AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The focused run passed the file tree story, the Code workspace story and 32 architecture cases. The frontend passed 376 tests in 40 files. [Tree view](../../graphical-web-frontend/src/app/views/file-tree.js), [router](../../graphical-web-frontend/src/app/router.js), [executable story](../../src/test/resources/features/repository-revision-selection.feature).

The full reactor passed all 27 modules in 11 minutes 38 seconds. The build log and 225 Surefire reports agree on 501 executed Java tests, including 289 acceptance cases, with zero failures and zero errors. The verified log SHA-256 is `98f56cf40bb7a12b25d6666674157fe416916cfe94dda6d8150d28c101cf8f38`.

## Recover a failed window

After a typed storage outage or ref conflict, **Try again** repeats the request for the same repository, commit, folder and page cursor. Other expanded branches stay visible during a transient failure. The new window receives focus if the operator activated the control with focus in the affected window and has stayed there. When the application denies a read, the view clears the tree and cancels its outstanding child requests. The existing Git Repository application boundary supplies each outcome following the current Namespace Catalog grant check. The browser projects the result and holds only expansion and focus state.

The meaningful RED failed on the missing explanation for a real Git storage outage at the root. Its log SHA-256 is `be699bc4c274872b5369f98de732dd449923da232cef2036084ccdf0d9b9a74e`. The final Cucumber story covers keyboard recovery at the root and on an expanded folder's continuation, checks exact request equality and browser history, and confirms that a real `403` after revocation clears the tree. A controlled delay in Chromium holds an authorized child response from the real server until after revocation, then verifies its cancellation and that the released response cannot restore filenames. The related run passed 43 acceptance cases, including 38 architecture cases. The frontend suite passed 385 tests in 41 files.

The executable JAR with SHA-256 `10ea2350a84cd7f2e716c9aa4b5a6242267dbb6f7a3e21f8f020c05469b92089` ran on loopback in acknowledged no-login development mode. Chrome for Testing `151.0.7922.34` recovered the desktop root by keyboard and the mobile continuation by pointer after real `503` responses. The checks covered stale names, page overflow and the exact retry request. Structurizr exported the updated C4 workspace to JSON. [Desktop root failure](repository-file-tree/recovery-root-desktop.png), [mobile continuation failure](repository-file-tree/recovery-window-mobile.png).

The full reactor passed in 13 min 23 s. The Maven log and Surefire XML agree on 514 executed tests across 232 suites and 27 modules, including 302 acceptance cases and 212 other cases, with zero failures or errors. The full Maven log SHA-256 is `e01e4f91e649a67460408cf626aa471a7a153325aefa97e351c6f2d346ad0050`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb076AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb076AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Production changes are in the Web Experience tree view and shared error messages. Browser acceptance extends the existing directory journey. Manual assistive-technology verification and operator maintenance remain open. [File tree view](../../graphical-web-frontend/src/app/views/file-tree.js), [error messages](../../graphical-web-frontend/src/app/repository-read-problem.js), [Code view](../../graphical-web-frontend/src/app/views/repositories.js), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb076AcceptanceTest.java).

## Find an unexpected file tree error in the server log

An unexpected root or expanded-folder failure shows **Try again** and a copyable **Error reference** in that window. The failed page's rows disappear while other expanded folders keep their entries. In the tree's keyboard navigation, press Down from **Try again** to reach **Copy reference**, then Enter to copy the `instance=` value that appears in the server log. The retry reads the same captured Git commit, path and cursor and focuses the first recovered row. A fresh denial clears the entire tree and cancels pending child reads. A response held before the denial cannot restore a filename.

Stable Repository Browsing obtains current catalog READ before accessing Git. Git Repository supplies the bounded tree window for one stable repository UUID and commit. Web Experience keeps only the validated error instance with the failed root or folder. The copy and retry controls participate in the tree's keyboard focus order. [File tree view](../../graphical-web-frontend/src/app/views/file-tree.js), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java) and [canonical feature](../../src/test/resources/features/repository-revision-selection.feature).

`REQ-WEB-133` is `implemented-and-validated`. The RED received a real logged HTTP 500 from the file tree root after the isolated SQLite grant table was temporarily renamed. It failed because the reference was absent. The GREEN passed eight executions. Chromium recovered the same root, copied the reference for the continued folder while its sibling stayed open, and repeated only that folder request. A later denied continuation aborted a pending child request whose successful response had been held before the denial. Releasing it left the tree empty. The RED log SHA-256 is `73406b18030dbc3fa179cdef7f6853a2a37c005aa197b22ebdca153edf1db95b`. The GREEN log SHA-256 is `ca0327d1d02e7f345ea9262e90f17cb4f41b5b474cf4a67c14bba0671d4e2f2c`.

The guarded build and all 386 frontend tests across 41 files passed. Build log SHA-256 `55bace44dee511367a9e9fa282847df38250b1779073a7c2564db71e747553fa`. Test log SHA-256 `fffb04c90b7d91441bae279352035e4dd12571cffe5d995c4373f79483669924`.

The affected Maven reactor passed 59 acceptance cases across 27 modules, including 47 architecture regressions. It ran both scenarios from the promoted Gherkin source. The reactor log SHA-256 is `c45d64cec17790ea19bf26b084053b7dbc4423aa2c9a768c8d11d640a09e3d73`. Structurizr exported the workspace JSON with SHA-256 `5d5e950a36d12b317a956ccf0754b12aa0930efae8743327113ecb82e0dec32b`.

The executable JAR includes all 20 frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified both the selected file and expanded folder without login at 1440 and 390 pixels. The browser copied the exact logged reference and recovered the same request and focus. The packaged fixture enters the tree continuation through its active tree item before using the arrow keys and Enter on the error controls. Archive SHA-256 `312a58b24ec15203fe95272688e771fbcbb0c7c41685f15d3fa1c1875ece3642`. Runtime log SHA-256 `eb94d2e50d4c3a32b057b367cc337695c6c5392d18011d2d5db7509adb4cf37d`. [Folder on desktop](repository-file-tree/folder-error-reference-desktop.png) and [folder on mobile](repository-file-tree/folder-error-reference-mobile.png).

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=FileReadReferenceAcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb076AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb108AcceptanceTest,ReqWeb109AcceptanceTest,CodeHistoryReadReferenceAcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```
