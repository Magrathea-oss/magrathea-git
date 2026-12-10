# Open a pinned file as raw text

Select a file in **Code** and choose **Raw**. The view opens a shareable URL at
the exact commit and path in both access modes. In the no-login development web,
**Open plain text** opens the original HTTP response. The authenticated web uses
its in-memory bearer for the user-facing view. A moved branch leaves the selected
file unchanged.

[Original native desktop view](repository-raw-files/desktop.png) · [Original native mobile view](repository-raw-files/mobile.png)

## Scope and ownership

Git Repository owns the bytes, repository identity, commit and path. The stable browsing application reauthorizes each read through Namespace Catalog, checks the returned identity and byte count, and admits strict UTF-8 text up to 1 MiB. Text may contain tabs, line breaks and a byte-order mark. Binary controls or invalid UTF-8 produce an explicit media-type error. The fetch for an oversized file produces the existing size error.

Web Experience returns the original bytes with inline disposition, UTF-8 plain text, sandboxing, MIME sniffing disabled and no-store caching. A range request receives the complete file. The application Raw view verifies the response media type and length, then uses a text node. [Raw handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser response handling](../../graphical-web-frontend/src/app/file-download.js).

## Verification

The first Cucumber run failed on the missing authorized Raw relation. The passing story checks that the bytes match native Git for empty text, executable text, a file exactly at the 1 MiB limit, and an HTML-named file with BOM, CRLF, accents and non-Latin characters. Chromium displays the tags literally on desktop and mobile after the ref moves. The story checks incorrect selection parameters, invalid UTF-8, binary content, oversized files, unsafe paths, ranges and loss of read permission. Additional architecture cases cover each subscription and rejection of mismatched results.

A separate executable JAR run checks the action and the original Git bytes in the no-login shell. A second installation verifies anonymous denial under LOCAL authentication, exact bytes with a real bearer, and the authenticated Chromium view.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb070AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb065AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The focused run passed 37 acceptance cases, including 34 architecture cases. The frontend passed 378 tests in 40 files.

The full reactor for this increment passed all 27 modules in 10 min 51 s. The Surefire reports agree on 504 executed Java cases across 226 suites, including 292 acceptance cases and 212 other cases, with zero failures or errors. The Maven log SHA-256 is `a24e1356779c7b7811d3707ee81380d8f3025bb07af590547635ace32fe80bd6`.

## Recover the Raw view

An unexpected Raw read failure shows a copyable reference that identifies the matching server log entry. **Try again** repeats the advertised Raw request for the same repository, commit and path. A typed Git outage can also be retried. The view explains binary, invalid UTF-8 and size limits. If READ is revoked before retry, the view clears the previous reference and recovery actions and conceals the content.

Git Repository owns the immutable file selection and the raw bytes. The existing browsing application rechecks current Namespace Catalog READ for each request. Web Experience retains the advertised relation and validated error details for the duration of the active view. The file appears as inert text after recovery, focus returns to the panel, and **Open plain text** in the no-login view still returns the original bytes, including BOM and CRLF. [Browser orchestration](../../graphical-web-frontend/src/app/router.js) · [Raw view](../../graphical-web-frontend/src/app/views/repositories.js) · [Canonical story](../../src/test/resources/features/repository-revision-selection.feature) · [Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileDownloadJourney.java).

The first `REQ-WEB-144` run reached a real HTTP 500 with a logged reference and failed because Raw displayed no reference. The focused run passed after the browser change. The first `REQ-WEB-070` regression used a keyboard probe tied to the document that the native link replaces. The corrected assertion activates the link with Enter and observes the new `text/plain` document. Both stories then passed in the affected reactor.

```sh
run="$PWD/target/web144.xpU1kcX5"
bash "$run/story.sh" red 144
bash "$run/story.sh" green 144
bash "$run/story.sh" regression 070
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
java_tmp="$run/java-tmp"
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=ReqWeb144AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb109AcceptanceTest,FileReadReferenceAcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$java_tmp" \
  PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21/bin:$PATH" \
  python3 "$run/package.py"
bash "$run/story.sh" promoted 144
```

The affected reactor passed 59 acceptance cases across 12 suites and 27 modules, including 47 architecture cases. The frontend build passed and Vitest passed 386 tests in 41 files. The C4 workspace exported to JSON with a warning about the hosted default theme.

The executable JAR contained all 20 verified frontend resources. Chromium exercised a real logged failure, reference copying, exact recovery and keyboard focus at 1440px and 390px without login, and at 1440px with a LOCAL bearer. The LOCAL probe also verified anonymous denial. [No-login desktop](repository-raw-files/raw-error-reference-open-desktop.png) · [No-login mobile](repository-raw-files/raw-error-reference-open-mobile.png) · [LOCAL desktop](repository-raw-files/raw-error-reference-local-desktop.png).

| Evidence | SHA-256 |
| --- | --- |
| Story RED | `3541e17cb7d59b23076be50e1b9ad81eb6bc0bbaa2c9e8bfa4f2c1242cb38413` |
| Story GREEN | `8be6d71e609a34903fb8bafe99ccde85452910b8e947ef052153606b6eedb946` |
| First native-link regression | `4e4c26fa74a5a3f3dcb5115a2bf9cdde0e9df1e2fd2472ccfa0275f7b5d0f396` |
| Corrected native-link regression | `d22b8e7e659ad69900e0e424ea8eb990917469a81e78f31321067f010fb2770a` |
| Frontend build | `73446aeecf7c9a6fc21170a22b2df6efdca6db62676ebe4e559b027208962bbc` |
| Frontend tests | `ba667d61c18c92325e3b23816047265d347f8eccb6a887a5fa6948915d3f3970` |
| Affected reactor | `a76623d6cc80900e7bd3b15f2ee9a14ae9b22815ee07958008206e1dc808c96a` |
| Exported C4 workspace | `d67faef3a1f936548b13f60279a27f6aa678cdc50540a2eab4628537a4c7d0c6` |
| Executable JAR | `ca0a94e45fc61297c193c600845bade91b0bcf391e8af37cd97514faf95f0ce7` |
| Executable JAR browser probe | `0923b5160388500f7c1c6dfddb7f5fcc0f02b9b419b0f51549192d320b9405c4` |
| Final focused story | `3d548808001499122dfaecea6325da1714cfd10be2b78dac5c0e97e1e46a716e` |
