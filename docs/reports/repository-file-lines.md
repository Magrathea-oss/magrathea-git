# Share source lines from a selected commit

Open a text file in **Code**, click a line number and Shift-click a second number to extend the selection. **Copy permalink** puts the complete URL on the clipboard. The link opens the same repository, commit, path and inclusive range after a branch moves. In the keyboard gutter, use the arrow keys and Enter. **Select lines** accepts the first and last line directly, including on mobile.

The development web uses GitHub's familiar click, Shift-click and copy interaction. Magrathea also provides numeric range entry and pages long text in groups of 100 lines. The no-login launcher uses loopback, so a copied URL requires access to that same running installation. [GitHub's source permalink guide](https://docs.github.com/en/get-started/writing-on-github/working-with-advanced-formatting/creating-a-permanent-link-to-a-code-snippet).

[Desktop example](repository-file-lines/desktop.png) · [Mobile example](repository-file-lines/mobile.png)

## What a link identifies

A file location ends in the encoded path followed by `#L12` or `#L12-L24`. A literal hash in a filename is encoded as `%23`. The clipboard URL uses the current origin and shell path and omits the page query. Selecting another line on the open page updates history using already displayed text. Back, Forward, reload and direct navigation restore the destination through the existing repository browsing application. A Blame line links to its original commit, path and line number, including lines grouped under another attribution heading.

Web Experience owns the line-selection projection. Namespace Catalog supplies the stable repository identity and current read decision through the application boundary. Git Repository owns the bytes and historical coordinates. The selection lives in the URL. Returning to a copied link after read permission is revoked produces an unavailable repository. [Route codec](../../graphical-web-frontend/src/app/route-codec.js), [source reader](../../graphical-web-frontend/src/app/source-lines.js), [architecture stories](../../src/test/resources/features/domain-driven-architecture.feature).

## Text and size limits

The normal preview reads up to 4 KiB. An explicit **View source lines** action or a direct line link can read a larger file through the authorized Raw text relation, up to 1 MiB. The browser renders at most 100 lines at a time. Paging keeps the selection. UTF-8 text is inserted as text, preserving tabs, blank lines and escaped markup. Both LF and CRLF end a line. A final newline adds no extra numbered row, and a lone carriage return is shown as `␍`. Binary content, invalid UTF-8, empty files, oversized files and selections beyond the end have explicit outcomes.

## Verification

The first browser failure found the correct file without selectable line numbers. Two further failures caught redundant Git reads during selection and a Blame number missing its historical permalink. The passing Cucumber journeys exercise physical pointer and keyboard input, actual clipboard contents, history traversal, a second mobile browser, invalid selections and read revocation. The Blame case checks the destination against native Git. [Source line story](../../src/test/resources/features/repository-revision-selection.feature), [Blame story](../../src/test/resources/features/repository-file-blame.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileLineJourney.java).

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb065AcceptanceTest,ReqWeb039AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb035AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqRepo016AcceptanceTest,ReqWeb041AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

An independent run of the executable JAR opened the desktop clipboard URL in a clean 390-pixel mobile browser after moving the sample branch. The selected lines in the 238-line fixture matched lines 137 through 139 of native `git show` at the original commit. Only 100 lines were mounted in that window.

The first full build also exposed two timing problems outside line selection. In REQ-REPO-016 the test inspected the grant query before the same SQLite transaction had finished its parent-route check. The test now awaits the first cycle’s terminal signal and checks both queries on the same connection. Three isolated runs passed all 65 steps. In REQ-WEB-041 a late history response cleared the selected RSS branch. Its browser story now holds the real response until a branch has been chosen and verifies the feed after rendering. [SQLite reconciliation observer](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo016/acceptance/IntentCanonicalRouteMismatchReconciliationHarness.java), [RSS journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitSearchAcceptanceJourney.java).

The focused reactor passed 32 acceptance cases, including 28 architecture cases. Both corrected regression cases passed together through Maven. The frontend passed 366 tests in 40 files. The final Maven reactor passed all 27 modules in 10 minutes 42 seconds. Its build log and 221 Surefire reports agree on 493 executed Java tests, including 281 acceptance cases, with zero failures and zero errors. The reactor log SHA-256 is `ec78140cabc3f5ad3c0a0d046cd9da63e32a087ec82acf30a30431b0e3accc14`.

## Follow a Markdown file heading

`REQ-WEB-247` is `implemented-and-validated` in the acknowledged no-login development web. Open **Headings** in a readable `.md` or `.markdown` file and choose a title to focus its original source line. Duplicate titles include their Git line number in the accessible name. The existing **Copy permalink** action shares the selected line. Files over 4 KiB use **View source lines** under the existing 1 MiB limit. The outline and source show up to 100 rows per window.

Web Experience owns the outline as a projection of the admitted UTF-8 file. It reuses CommonMark offsets and counts LF characters to turn those offsets into the source view's Git line numbers, including when a lone carriage return occurs earlier in the file. The URL carries the stable repository UUID, captured Git commit and path, and Git Repository owns the bytes. A fresh open goes through the same file application contract and current READ decision from Namespace Catalog. Markdown and HTML appear as source text.

The Story BDD RED reached a source file from native Git and could not find **Headings** in the tab order. GREEN passed one scenario and 11 steps. Native `git cat-file blob <commit>:<path>` supplies the expected line and its text. The scenario covers repeated ATX and Setext headings, fenced and literal HTML examples, branch movement, keyboard focus, reload, direct open, binary and plain text exclusion, the authorized large-file path and READ revocation.

The affected reactor passed 70 Cucumber scenarios and 434 steps across 11 suites, including 60 architecture scenarios. The standalone no-login JAR with SHA-256 `7a4e96d39cc2f865118cd1f0d5400c84e8c5399c07c56d63b9c7cb50b273a1a4` passed keyboard and direct navigation in Chromium at 390 pixels and Firefox at 1440 pixels. All 21 packaged frontend resources matched the production build, and the packaged server delivered the CommonMark parser's license notice. Frontend tests passed 465 cases in 48 files. The production and visual preview builds passed. Structurizr exported the C4 model with the existing external theme warning. Manual assistive technology compatibility remains open.

### Markdown file heading verification commands

```bash
run=$(cat target/markdown-file-headings-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb145AcceptanceTest,ReqWeb229AcceptanceTest,ReqWeb246AcceptanceTest,ReqWeb247AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb247AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

### Markdown file heading paths

- **Web Experience** · [Source coordinates](../../graphical-web-frontend/src/app/source-lines.js), [admitted text](../../graphical-web-frontend/src/app/router.js), [outline and focus](../../graphical-web-frontend/src/app/views/source-lines.js), [outline styles](../../graphical-web-frontend/style.css)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb247AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/MarkdownFileHeadingJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-247), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)
