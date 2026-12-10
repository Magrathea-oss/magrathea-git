# File history in the development browser

REQ-WEB-038 is implemented-and-validated for tracing a file from an exact Git commit in one authorized repository. Open a file and choose **History**. The result can be filtered by inclusive UTC dates and shared by URL. **View file** uses the row's commit and historical path. A file exceeding the 4,096-byte development preview limit still offers History.

After a transient read failure, **Try again** restores the exact dated continuation. [REQ-WEB-079 recovery evidence](repository-file-inspection-recovery.md).

## Lineage and identity

The Git Repository context owns commits, tree entries, blob identities and parent order. The read query carries the selected commit, path, dates, traversal and continuation. Repository identity and current permission come from Namespace Catalog. The stable application service checks the returned UUID and entire query before publishing a page. The hosted reader and its caches live for one request on the bounded Git scheduler. The new read uses the existing Git object store.

A file is tracked by its tree entry at a commit. Equal mode and object ID mean the path is unchanged. In the default mode, when a merge takes the same entry as one parent, the walk follows the first such parent. A merge that changes the path against every parent contributes a row and follows the relevant parents separately. Pending changes are explored by descending committer time, with insertion order breaking ties. The same commit and path are considered once. The root can contribute an addition.

An addition against an existing parent tree is checked for a rename. JGit recognizes matching object IDs and scores eligible edited files with a minimum similarity of 60 percent. A detected rename changes the path used for subsequent parent reads. Copies keep separate path histories. Ambiguous or heavily rewritten files are subject to Git's rename heuristic. UTC filters use the committer's date and continue traversing older parents even when a date falls outside the range.

Each row exposes the commit metadata, change kind, historical path, optional prior name and the blob OID if a file exists at that commit. Signature presence is derived from the commit's embedded signature header. Signature trust remains outside this projection.

## Read limits

| Boundary | Behavior |
| --- | --- |
| One page | At most 16 matching changes and at most 128 new commit/path visits. A sparse page can be empty and still offer a continuation. |
| Complete query walk | Up to 2,048 visits and 8,192 parent edges, with at most 32 parents per commit. A five-second elapsed-time check runs between visits. A hard limit yields `LIMIT_REACHED` and the proven prefix. |
| Trees and names | Up to 32 path segments, 4,096 UTF-8 path bytes, 512 KiB per tree and 32 MiB of admitted tree reads per request. |
| Rename detection | At most 32 tree comparisons requiring rename analysis and 16,384 scanned tree entries per request. A comparison admits at most 64 added/deleted blob candidates. Edited text similarity uses a 64 KiB size ceiling. Binary content is eligible for exact-object matching. |
| Continuation | A stateless versioned cursor binds repository UUID, commit, path, dates, traversal mode and offset. A page replays the bounded deterministic prefix against immutable objects under a fresh read grant. Moving a branch cannot shift the result. A cursor does not grant access. |

The path must identify a blob at the starting commit. A deleted file can be traced from a revision where it existed. The read does not build a persistent history index. A complete signature trust decision and line-level blame remain separate capabilities.

## Verification

The first fully bound Cucumber run reached a real repository and failed because its detail had no file-history relation. A second RED exposed the order of changes in a resolved two-parent merge. The final story compares the result with native `git log --follow` on the originating branch and `git log -- <path>` on a resolved merge with unequal branch lengths. Native `git show` and `git rev-parse <commit>:<path>` verify row metadata and blob OIDs.

The story moves the default branch between pages, checks an edited rename under both names, submits and reloads a one-day UTC filter, restores an older page through browser Back and opens the original file from that page. It creates an SSH-signed commit, verifies the fixture with native `git verify-commit` and checks the browser's signature-presence label. A 70,000-byte file has readable history when its contents exceed the preview ceiling. Sparse traversal over a 2,050-commit fixture reaches an explicit terminal limit. Negative reads cover wrong object types, missing paths, directories, duplicate parameters, invalid dates, cursor reuse across queries, another repository and current read revocation.

ARCH-001/002/003 cover 16 boundary cases, including cold read admission and containment of wrong repository, commit, path and window. Frontend tests cover stale filter responses, malformed entries and navigation state. Screenshots show the tested filtered rename at [1440 × 900](repository-file-history/desktop.png) and [390 × 844](repository-file-history/mobile.png).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb038AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb038AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb037AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The full Maven reactor passed all 26 projects in 04:18 min with 413 executed Java tests, including 219 acceptance executions, and zero failures or errors. All 19 focused cases passed. The independent frontend suite passed 290 tests in 29 files.

| Local verification log | SHA-256 |
| --- | --- |
| `magr-file-history-red.log` | `64d499bd63b4edad04b1e5f03fa9afb32cb9438b8ee827a4304b3990f73ea45e` |
| `magr-file-history-merge-red.log` | `d6a7f62f6f004aa5a8fe6a2cdfca101ef019622a851d0eec094ac2c3cce7a648` |
| `magr-file-history-signature-red.log` | `2c77e223d26800df5728d61899c63f036f1f33c0387c81b4e4b4b3d202e4e025` |
| `magr-file-history-final-focused.log` | `659320aeeaa0e6f06ad02dc442ddf65350c9f9afc38778df37e3148ab52c21c8` |
| `magr-file-history-front-gate.log` | `154d222e9c88d3878872cdfae7e1a841cb65814193b16870385a438cd6779089` |
| `magr-file-history-verify.log` | `bce15aa4e16b5bc09448438d330c6ae5c3e194818528407f649820016470336e` |

## Implementation paths

- [File-history story](../../src/test/resources/features/repository-file-history.feature), [native Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileHistoryAcceptanceJourney.java) and [architectural regressions](../../src/test/resources/features/domain-driven-architecture.feature)
- [Stable read admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [immutable query and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java) and [JGit lineage traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileHistory.java)
- [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [advertised relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java)
- [Route codec](../../graphical-web-frontend/src/app/route-codec.js), [navigation](../../graphical-web-frontend/src/app/router.js) and [file-history view](../../graphical-web-frontend/src/app/views/file-history.js)

## Follow the first parent

`REQ-WEB-251` is `implemented-and-validated` in the acknowledged no-login development web. **First parent** follows the first Git parent at each merge. The merge appears when it introduces a change to the selected file on that lineage. A detected rename keeps the historical path in the row and continues the read with that parent-side path. **All parents** returns to the ordinary history at the same commit and date filters.

Git Repository supplies the stored parent order and compares the path against the selected parent using the existing bounded tree reads and rename detection. A side parent outside the first-parent lineage is outside the object reads for that window. Stable Repository Browsing checks the whole query after resolving current READ through Namespace Catalog. The first-parent cursor is bound to that traversal, while pre-existing cursors still identify the default mode. Web Experience exposes the selected traversal in the HAL query and canonical address. A mode switch opens a fresh window. Paging, reload, Back and retry preserve the captured window.

The Story BDD RED reached a real file history and received the ordinary window after requesting first-parent traversal. GREEN matched both pages with `git log --first-parent --follow -M60%` and each historical blob with native Git. The fixture includes a rename with an edit and a merge that introduces a side-branch modification. Withholding the side commit leaves first-parent history readable and the default query reports the unavailable required object. The browser verifies the dated continuation after a storage interruption and a branch move, the historical path, mode change and Back. The application rejects a cursor reused under the other traversal, and a fresh READ denial conceals the history.

The focused verification passed 61 Cucumber scenarios and the new story's eleven steps. The affected reactor passed 71 scenarios and 436 steps across ten suites, including 60 architecture cases. RED log SHA-256 `6f023dd84f23afe7051d3bf06b910dc0e339f0511228431d3343f649d603f1a8`. Affected log SHA-256 `c994f5244b92b43414024f4e926644db5990298b730e6c9f42973e5b508ef8a6`.

The no-login JAR with SHA-256 `2fd0797b81f89e8b1ff6916977e05aa19aeab5f2589ec2c822621da1a6402a7c` contained 21 matching frontend assets. Chromium at 390 pixels and Firefox at 1440 pixels independently matched Git's first-parent order, restored a dated window after reload and direct open, and opened the original Git blob at its historical path. All 469 frontend tests in 48 files passed. The production and visual preview builds passed. Structurizr exported the updated C4 workspace with its existing hosted theme warning.

```bash
run=$(cat target/file-history-first-parent-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb221AcceptanceTest,ReqWeb234AcceptanceTest,ReqWeb251AcceptanceTest,FileInspectionRecoveryAcceptanceTest,FileInspectionReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb251AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

- **Git Repository** · [File history query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [Git traversal and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileHistory.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [File history controls](../../graphical-web-frontend/src/app/views/file-history.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-file-history.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb251AcceptanceTest.java), [Git and Chromium journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileHistoryAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [application boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-251), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)
