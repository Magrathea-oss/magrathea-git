# File blame in the development browser

REQ-WEB-039 adds **Blame** beside **History** in the file view. A reader can see the author, commit, historical filename and original line number, open the source file or commit, and inspect the file before a change. The browser address carries the selected commit, file, mode and first line. Desktop places provenance beside the code. Mobile places it above the affected lines. [Desktop capture](repository-file-blame/desktop.png) and [mobile capture](repository-file-blame/mobile.png).

After a transient read failure, **Try again** restores the selected attribution window and mode. [REQ-WEB-080 recovery evidence](repository-file-inspection-recovery.md).

## Git authority and admission

Git Repository owns the immutable Git objects used for this read. The application query and row data are request-scoped read projections. The repository UUID, captured commit, file, mode and window identify one page. Each subscription resolves current catalog context and current read permission, then checks the returned repository and query. The origin commit and previous filename come from Git. The commit author describes the recorded change and conveys no permission.

The HTTP adapter extracts query parameters and maps the response. JGit admits the exact commit and selected regular or executable file. Native Git computes attribution across merges and renames using a private temporary bare repository and the already authorized object directory. The worker receives fixed argument vectors, literal paths, exact object IDs, isolated configuration and disabled text conversion. The caller closes resources and removes its temporary directory before publishing a page. There is no new durable state.

Repository mode reads the root `.git-blame-ignore-revs` from the selected commit. Blank lines and hash comments are accepted. Each revision must be a full lowercase commit ID present in this repository. A malformed list produces a distinct state. **Show every revision** reruns the same window with ordinary attribution. The displayed text always comes from the requested revision. Git distinguishes successful reassignment from a line that cannot be attributed to an earlier change. The public response omits Git's email fields. [Git blame formats and ignore semantics](https://git-scm.com/docs/git-blame).

## Read limits

Each page contains at most 64 lines. Admission allows UTF-8 text of up to 256 KiB and 16,384 lines. The reader checks both Git's binary heuristic and null bytes throughout the file. Tree admission is limited to 32 components, 4,096 UTF-8 path bytes, 512 KiB per tree and 4 MiB of tree reads per request. The pinned ignore file is limited to 8 KiB and 64 distinct commits.

Linux must provide `/usr/bin/git`, `/usr/bin/prlimit` and writable private temporary storage. Each child has 512 MiB of address space, a 4-second CPU soft limit, a 5-second hard limit, a 6-second wall timeout and a 2 MiB output-file limit. After initialization, a page runs one porcelain read and, when the ignore list is populated, one annotated read for portable ignore markers. JGit preflight and child waits run on the existing bounded Git scheduler. Size, binary, invalid ignore list, work limit and empty text are distinguishable. Git or storage failure makes the exact read unavailable. Manual screen-reader qualification and non-Linux runtime support remain outside this validation.

## Verification

The first scenario run failed because the authorized repository did not advertise line attribution. An added fixture with a null byte after 12,000 characters also failed before the full-file check. The final oracle compares all 72 rows in both modes across a merged side branch, a rename with an edit and an ignored formatting commit. It checks the original line numbers, paths, OIDs and commit titles. Other cases include an unassignable inserted line, Unicode names, CRLF without a final newline, excessive depth, byte and line ceilings, invalid UTF-8, bad ignore rules, foreign objects and current grant revocation.

Chrome exercised keyboard entry, line paging, reload, both ignore modes, navigation to the prior file, browser Back and revoked access. The architecture regressions inject repository, commit, path, mode and window mismatches. The focused group passed 21 executed cases. The full Maven reactor passed all 26 modules in 4 min 29 s with 416 executed Java tests and zero failures or errors. Vitest passed 301 tests in 29 files, including rejection of mismatched pages and a late response after a mode change.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb039AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb003AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The Dockerfile built with Podman using Docker Hub for the existing short base-image names. An offline container probe invoked the packaged Java reader against a read-only synthetic repository using both attribution modes. Java 21.0.13 and the image's Git 2.53.0 returned the expected OIDs and both ignore markers. The host browser suite used Git 2.56.1.

| Local verification log | SHA-256 |
| --- | --- |
| `magr-blame-red.log` | `4e3d109d10e592dd1da4904d7ae2abcfd8b780773f157cd9e7d74427799b9149` |
| `magr-blame-new.log` | `1454f0ed145a3c9afc73f3ea370ac1013f427f4708419a11668cf260dded12f2` |
| `magr-blame-focused.log` | `95204db9c0e784c76926be2f1496197f7fb805f24fdfa30544406bc8c9e3ab2e` |
| `magr-blame-verify.log` | `cc7b2b68ffbfd1314dfa1a34f0f500debfc71b5ffdb99b8f2e74286825fd233f` |
| `magr-blame-front.log` | `d24bd24b9e5f5bc81dd85ca9e8ccb69af0313228c236ac8148e9fb982087f75f` |
| `magr-blame-image.log` | `f7ea783b220ceb5eed82daabd47934750aef35cb4ce2dbad4e301a70844fa491` |
| `magr-blame-image-probe.log` | `89a9c6b59753b5a6df5b1c035353b43df4f07fcbc1e40eb73572272eaa03f1c4` |

## Changed paths

- [Cucumber story](../../src/test/resources/features/repository-file-blame.feature), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java), [architecture story](../../src/test/resources/features/domain-driven-architecture.feature)
- [Application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [query and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java)
- [JGit object admission](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileBlame.java), [bounded native process](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeBlameProcess.java), [runtime image](../../Dockerfile)
- [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [advertised relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java)
- [Browser route](../../graphical-web-frontend/src/app/route-codec.js), [read and validation](../../graphical-web-frontend/src/app/router.js), [line view](../../graphical-web-frontend/src/app/views/file-blame.js), [responsive styles](../../graphical-web-frontend/style.css)

## Trace moved and copied lines

`REQ-WEB-220` adds **Trace moved and copied lines** in the existing Blame view. It invokes native `git blame -M -C -C -C` for moves within a file and copies across files, using Git's default thresholds. The final repeated `-C` can find origins in unchanged files when a later commit copies lines into an existing file. The ignore-list selection stays independent. [Git movement and copy rules](https://git-scm.com/docs/git-blame#Documentation/git-blame.txt--Cltnumgt).

The advertised blame template accepts `movement=trace`. The browser records the choice with `/trace/path/` at the pinned commit and line window. The source line opens the exact Git commit, historical path and line. Omitting the option uses standard attribution. The application treats this as an immutable query option and verifies it with the rest of the result after current Catalog READ admission. Native Git provides the origin, while the browser provides the view and its links. The same per-process and line window limits apply. A trace that exhausts the native work budget returns the existing work-limit state. No durable data is added.

The new story first failed because the response did not carry traced attribution. The acceptance fixture checks every returned commit, path and line for both attribution selections and a moved block. It copies lines into an existing file from a source with an unchanged Unicode filename. The browser exercises keyboard navigation at 390 pixels, moves the default branch beyond the captured revision, reloads the second page, switches the ignore selection, and opens the exact original line. Invalid and duplicate options fail, and a current READ denial conceals the page. The architecture fixture rejects a movement mismatch from the Git port. Frontend checks cover canonical address parsing and mismatched response rejection.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb220AcceptanceTest,ReqWeb039AcceptanceTest,ReqArch001AcceptanceTest,FileInspectionRecoveryAcceptanceTest,FileInspectionReferenceAcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The affected Maven reactor passed all 26 projects with 65 selected scenarios and 415 steps. The run used Java 21, Git 2.56.1 and Chromium with private temporary directories. Vitest passed 454 tests in 46 files. C4 workspace export to JSON succeeded.

The executable JAR was started twice in sequence with the same isolated development fixture. Each process matched all 16 requested native trace rows, the exact original blob bytes, the standard attribution and duplicate-option rejection. The tested JAR SHA-256 was `f41e5358de54750da048afdd3c4571bfb31371b3536c9c9c19ff882a1c3e9c36`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red-confirmed.log` | `31902f24508525389343f99b6ca0302e7d0245a1c0f1e11bf7ed5422baa6d549` |
| `affected-final.log` | `3fd5c91dca87d53bc14601e14f53eb65f82f7d60a2414f54e775dd961f87fde9` |
| `frontend.log` | `de60db70af2e772cb244b0dbec6de6bd65dbea068f121` |
| `package/probe.log` | `5ea66d78d6b26c8f03b99db67971559e633d3a672e0ab90390a12b2876bda34f` |

### Changed paths for tracing

- [Story](../../src/test/resources/features/repository-file-blame.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb220AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [Git and Chromium fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java) and [controlled boundary](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- [Application query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [native attribution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeBlameProcess.java), [HTTP query and result](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [discovery template](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java).
- [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [browser route](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [view](../../graphical-web-frontend/src/app/views/file-blame.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js) and [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [Gherkin inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Ignore whitespace in Blame

`REQ-WEB-250` is `implemented-and-validated` in the acknowledged no-login development web. **Ignore whitespace** applies native `git blame -w` to the captured file and line window. The browser displays the captured text with Git's returned commit, path and source line. **Include whitespace changes** restores the ordinary matching choice. The choice is independent of the pinned `.git-blame-ignore-revs` and movement tracing.

Git Repository owns the immutable query and returned attribution. Stable Repository Browsing checks the entire result query after Namespace Catalog confirms current READ for the repository UUID. The bounded native process includes `-w` in its attribution and configured marker reads. Web Experience advertises `whitespace=ignore-all` and preserves the option in `/ignore-whitespace/path/` within the Blame address, including paging, retry, direct open, reload and Back. A numbered source link continues to open the Git origin.

The Story BDD RED reached native Git history but observed a response without the requested whitespace option. The final story compares all 72 lines across two windows for both ignore-list modes, with and without movement tracing. The fixture separates a whitespace-only edit from a substantive edit and a revision recorded in `.git-blame-ignore-revs`. Git's porcelain output supplies each expected commit, original path, line number and captured line text. The browser verifies an exact retry after a real storage interruption, branch movement, restoration of ordinary matching, an original source link, malformed options and revoked READ. The architecture harness and browser router reject a mismatched whitespace selection.

The focused verification passed 61 Cucumber scenarios, including the new story's ten steps and 60 architecture cases. The affected reactor passed 72 scenarios and 444 steps across 11 suites. RED log SHA-256 `d3f894c31948bb9f494fc642c862b91d83f57f3cc71ff7e173f447ee91df3177`. Affected log SHA-256 `2f7c7b834ef923f7a5951fa2eee4f8e2f5095011a78912b871d11c2e8aa9c153`.

The no-login JAR with SHA-256 `3768275f5ff35525a6fb238c9c137102090ea232fee216739eea9df6197cda54` contained 21 matching frontend assets. Chromium at 390 pixels and Firefox at 1440 pixels independently matched native Git on the captured window, exercised both keyboard options and verified source navigation after reload and direct open. The 467 frontend tests in 48 files passed. The production and visual preview builds passed. Structurizr exported the updated C4 workspace with its existing hosted theme warning.

```bash
run=$(cat target/blame-whitespace-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb217AcceptanceTest,ReqWeb220AcceptanceTest,ReqWeb233AcceptanceTest,ReqWeb250AcceptanceTest,FileInspectionRecoveryAcceptanceTest,FileInspectionReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb250AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

- **Git Repository** · [Blame query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [native attribution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeBlameProcess.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [Blame controls](../../graphical-web-frontend/src/app/views/file-blame.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-file-blame.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb250AcceptanceTest.java), [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [application boundary harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-250), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)

## Follow the first parent in Blame

`REQ-WEB-266` is `implemented-and-validated` in the acknowledged no-login development web. **First parent** runs native `git blame --first-parent` on the captured file. For the fixture's line 70, ordinary Blame links to the side branch commit and first-parent Blame links to the integration merge. Both links resolve to the source path and line reported by Git. Paging, switching attribution options and browser navigation preserve the captured repository, commit and path. Switching traversal keeps the current starting line. Omission of traversal selects all parents and keeps existing addresses valid.

The Git Repository application owns `BlameQuery`, an immutable read query identified by the selected commit, path, starting line and attribution options inside the authorized repository UUID. It reuses `CommitTraversal` and checks that the returned projection matches the complete query. Each request resolves stable identity and obtains current READ before accessing Git. Git owns the commit graph and line origins. The adapter adds a fixed native argument within the existing process and page limits. The HTTP template advertises the new option and the browser checks the echoed traversal before rendering. The story covers malformed and repeated traversal values and verifies that revocation removes access to attribution and source links.

The Story BDD RED reached the Git fixture and failed because the response omitted the requested first-parent selection. The GREEN compares Git 2.56.1 porcelain with each returned origin, path, source line and captured text across both windows, including a request that combines first-parent traversal, the configured ignore list, whitespace matching and movement tracing. The architecture harness rejects traversal mismatches after one authorized read, and the browser router conceals a response for a different traversal. The focused run passed 83 scenarios and 367 steps, including 82 architecture cases. The affected reactor passed 98 scenarios and 572 steps across 15 suites and 27 Maven projects. RED log SHA-256 `1ab413d7d1906a6ff54bdc157d51a038d314ade949d16367f6226b8db8123070`. Affected log SHA-256 `e3e23472b22ce5e248c19c5cfc14c478fc97c090a41154ebd44579c742f142c3`.

The standalone executable JAR with SHA-256 `011013003add5728034a49421724d62c4b59dbc44ce22ef4b8b51faa893ba28d` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels exercised keyboard traversal, paging, reload, Back and the merge source link on a copied fixture whose branch had advanced. Both browsers matched native attribution. The fixture passed `git fsck --strict --no-dangling`. Vitest passed 513 tests in 48 files, and the visual preview build passed. C4 exported successfully to JSON with a warning about the hosted default theme. The checks exercised the local Linux development profile with native Git and the existing Blame limits.

```bash
run=$(cat target/first-parent-blame-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb217AcceptanceTest,ReqWeb220AcceptanceTest,ReqWeb233AcceptanceTest,ReqWeb250AcceptanceTest,ReqWeb251AcceptanceTest,ReqWeb266AcceptanceTest,FileInspectionRecoveryAcceptanceTest,FileInspectionReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb266AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb266AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

- **Git Repository** · [Blame query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [native attribution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeBlameProcess.java)
- **Web Experience** · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request and response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [Blame controls](../../graphical-web-frontend/src/app/views/file-blame.js), [route test](../../graphical-web-frontend/src/app/route-codec.test.js), [router test](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-file-blame.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb266AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture harness](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-266), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)
