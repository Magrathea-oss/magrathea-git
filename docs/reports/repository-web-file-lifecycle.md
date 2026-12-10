# Create, copy, move and delete one file in the development web

Status `implemented-and-validated` for [REQ-WEB-209](../../src/test/resources/features/repository-web-file-lifecycle.feature), within roadmap item `ORV-034`. **New file** is available from Code and directory views at the current writable VANILLA default tip. It creates a regular file from UTF-8 text, including missing directory components. **Delete file** identifies the exact tracked path and asks for a message and confirmation. Cancelling returns focus to the action. Creation opens the exact new file. Deletion opens Code at the resulting commit, where a pruned directory may no longer exist.

## Ownership and scope

Git Repository owns the bounded application service. The immutable selection contains the stable repository UUID, full branch name, expected parent commit, literal path and operation data. The optional file commands are a snapshot projection, and the receipt confirms the resulting commit identity. The hosted Git adapter checks native tree shape, stages new entries in Git order, removes regular or executable entries and prunes empty ancestor trees. Sibling entries retain their object IDs and modes. One single-parent commit advances the exact branch in a reftable transaction that also checks symbolic HEAD. Git objects and refs are the only persistent authority for these changes.

Namespace Catalog owns repository readiness, kind, and current READ and direct PUSH grants. The existing bounded write reservation is held through publication. Web Experience owns the form, cancellation, commit receipt and pinned destination. Historical paths and read-only views omit the corresponding controls. A moved tip, occupied destination or non-directory ancestor fails explicitly.

Text creation admits up to 64 KiB of UTF-8 text with LF line endings. The existing pathname, message and bounded tree rules apply. Each read and written ancestor tree is bounded to 1 MiB with an 8 MiB cumulative limit in each direction. The deletion control is available for regular or executable files served by the normal file preview. An API deletion identifies one exact file and removes its tree entry by mode. Recursive directory deletion, symbolic link and submodule deletion are outside this command. The file mutation audit and recovery were added in REQ-WEB-215. [File audit evidence](repository-web-file-audit.md). [Later GOVERNED file admission](repository-governed-web-files.md). [Later branch destination and review evidence](repository-web-file-destinations.md). [Later upload and replacement evidence](repository-web-file-upload.md). REQ-WEB-210 also publishes the first text file on an unborn default. [First web commit evidence](repository-web-first-commit.md).

## Verification

The Cucumber RED failed on the missing create relation on the current directory. The passing story verifies the exact `git add` and `git rm` trees using a disposable native clone outside the private installation. It checks parent identity, unchanged unrelated refs, immutable historical content, mobile confirmation and cancellation, restart, stale selections, occupied paths, foreign origin and current grants. The affected reactor passed 76 Cucumber scenarios and 563 steps across 27 projects, including the DDD boundaries, browsing, the bounded search workload, and the existing edit scenario. The frontend passed 452 tests in 46 files. Structurizr exported the updated C4 workspace.

Firefox at 1,440 px exercised pointer controls from the Code root. Chromium at 390 px exercised the keyboard from the nested directory. Both packaged runs matched the native Git 2.56.1 tree IDs, compared the ref inventory and passed `git fsck --strict --no-dangling`. A separate JVM restart verified the historical file and current removal. Deleting the only tracked file in a separate native fixture produced the same empty root tree as `git mktree`. The executable SHA-256 is `8dcccded61f3f5ba4ba9ab26957d1858b9f43b089a0e0fab76a8fc64ff172a71`. All 20 bundled frontend resources matched the built assets.

```bash
run=$(cat target/repository-web-file-lifecycle-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb209AcceptanceTest
bash "$run/verify.sh" native-focused ReqWeb209AcceptanceTest,ReqWeb208AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$run"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository** · [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [LocalBareWebFileEdit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java)
- **HTTP and Bootstrap** · [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [RepositoryBrowsingRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [repository-read-problem.js](../../graphical-web-frontend/src/app/repository-read-problem.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-web-file-lifecycle.feature](../../src/test/resources/features/repository-web-file-lifecycle.feature), [ReqWeb209AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb209AcceptanceTest.java), [RepositoryWebFileLifecycleJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileLifecycleJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Prior edit evidence](repository-web-file-edit.md)

## Move a tracked file

`REQ-WEB-227` is `implemented-and-validated` within `ORV-034`. In the acknowledged VANILLA development web, **Move file** accepts a destination from the repository root. It is available on a supported tracked file even when the preview exceeds its byte limit. A successful publication opens the new path at the confirmed commit. The form keeps its draft after an occupied path or changed branch.

The immutable application command takes the stable repository UUID, captured branch and parent commit, source and destination paths, and commit message. The paths must be distinct and the destination must be absent in the captured Git tree. The source must be a tracked regular or executable file. Native Git owns the blob ID, file mode and refs. The bounded hosted writer preserves the source blob and mode at the new path and removes the source from the same tree before publishing one commit. It prunes empty ancestor trees and shares the existing 1 MiB tree and 8 MiB cumulative input and output budgets across both paths. Namespace Catalog owns current READ and direct PUSH admission through the write. The destination may be the captured default, an exact existing local branch at the captured commit, or an expected-absent new branch from that commit. Governed moves check both paths under one verified profile. [Governed move evidence](repository-governed-web-files.md#move-a-governed-file).

The existing owner-only audit-evidence store records the move under its attempt UUID with both paths and the exact proposed ref transition. An atomic SQLite schema upgrade retains the previous attempt sequence, stored values and pending index. The packaged probe wrote a genuine historical row with the previous executable, verified that row field for field after upgrading, then verified the move row and the published native commit after a third process opened the same scratch installation. The previous and upgraded executable SHA-256 digests were `963aa5e0aeace98d099a24deaf45ac2e04d887381bf5aee744c44dd508b90419` and `b94d206777882398dcf183af8d9bf0759d3c7dd74540a4053c468bb7ecef077e`. The probe exercised a graceful upgrade and restart. The existing `REQ-WEB-215` regression separately verifies a native lock conflict and recovery after an interrupted observation.

The semantic RED reached the oversized executable preview and found the move action missing. Focused GREEN passed 61 Cucumber cases and 271 source steps, including the Repository Browsing DDD checks. The final 27-module reactor passed 70 Cucumber cases and 429 source steps with zero failures. Chromium at 390 px exercised the form with the keyboard and preserved the draft through a collision and stale branch. Native Git 2.56.1 supplied the entire `git mv` tree as the oracle, and direct Git inspections checked the exact blob, executable mode, parent and destination ref. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model. [Git move manual](https://git-scm.com/docs/git-mv).

```bash
run=$(cat target/repository-file-move-location)
old=$(cat target/repository-merge-combined-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb227AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb227AcceptanceTest,ReqArch001AcceptanceTest
runners=ReqWeb003AcceptanceTest,ReqWeb208AcceptanceTest,ReqWeb209AcceptanceTest,ReqWeb210AcceptanceTest,ReqWeb211AcceptanceTest,ReqWeb212AcceptanceTest,ReqWeb213AcceptanceTest,ReqWeb214AcceptanceTest,ReqWeb215AcceptanceTest,ReqWeb227AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" affected "$runners"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$run/reactor-tmp/magrathea-open-access-4569296919383948515" \
  "$old/package/verified-executable.jar"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Move implementation paths

- **Git Repository** · [Application command and port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [audit contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileAudit.java), [hosted Git writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [SQLite audit evidence](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryFileAudit.java)
- **HTTP and Bootstrap** · [File mutation adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [file preview links](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [development route admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [File form](../../graphical-web-frontend/src/app/views/file-editor.js), [file action selection](../../graphical-web-frontend/src/app/repository-file-edit.js), [file view](../../graphical-web-frontend/src/app/views/repositories.js), [navigation](../../graphical-web-frontend/src/app/router.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js)
- **Acceptance** · [Story](../../src/test/resources/features/repository-web-file-lifecycle.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb227AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryFileMoveJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building block view](../arc42/05-building-block-view.adoc), [runtime view](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [implementation status](../arc42/appendix-implementation-status-and-evidence.adoc), [executable requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Copy a tracked file

`REQ-WEB-268` is `implemented-and-validated` in the acknowledged VANILLA development web. Choose **Copy file** in a writable file preview, give a distinct unused destination path from the repository root, and choose the commit branch. The published tree contains the original entry and the added entry with the same Git blob and mode. The browser opens the destination at the returned commit ID. The action also works when the source is larger than the preview and upload limits.

Git Repository owns the immutable copy command. It identifies the captured commit, branch selection and both literal paths in the authorized repository UUID. A bounded worker reads the regular or executable entry from that exact parent and uses its blob ID and mode to write the added path. Git objects and refs own the result. One guarded reftable transaction publishes the selected branch, with an expected-absent check when creating a branch. Namespace Catalog supplies current READ and direct PUSH under the existing reservation. Web Experience follows the advertised command and checks the resulting receipt.

The existing private audit-evidence store retains both paths and the exact ref transition for `COPY_FILE`. The update to its SQLite schema is atomic and preserves sequence numbers, existing fields, terminal outcomes and pending recovery candidates in both previous schemas. The same bounded audit recovery uses the native reflog. All write evidence stays in the owner-only store.

The semantic RED reached the authorized oversized file and showed that the copy action was absent. The focused GREEN passed 84 scenarios, including 82 architecture cases and the existing move story. The new story compares the complete tree to native Git 2.56.1 staging with `git update-index --cacheinfo` and `git write-tree`. It checks a single parent, the exact original and copied blob IDs and executable modes, collisions, an invalid path and symbolic link source, a foreign HTTP origin, a stale tip, fresh permission checks and a pinned browser destination.

A separate-JVM upgrade probe ran each of the two previous executables on an isolated fixture to create a genuine historical audit row. The updated executable preserved those rows field for field and preserved an unmatched pending row in each schema. Chromium at 390 pixels and Firefox at 1440 pixels each copied the oversized source to a new branch using the keyboard. Native Git verified each result. Two concurrent requests with the same expected default tip yielded one publication and one conflict. After a separate restart, both paths remained readable at the published revision, the audit was valid and `git fsck --strict --no-dangling` passed. The updated JAR SHA-256 is `bd0e7a0152730c228cca52195885445fc3b48089f7159e2332d1b0cca903911e`. All 21 packaged frontend resources matched. Vitest passed 514 tests in 48 files. The visual preview build passed. C4 exported to JSON with a warning about the hosted default theme. The VANILLA copy contract covers tracked regular and executable files on ready repositories. [GOVERNED copy evidence](repository-governed-web-files.md#copy-a-governed-file).

The copy regression reactor passed 94 scenarios and 562 steps across 12 suites and 27 Maven projects. The expanded run encountered an existing `REQ-WEB-020` bearer fixture failure. The isolated retry and a control with all 21 frontend resources from the previous executable reproduced the same empty-catalog timeout. Both bundles lack the hardcoded minified-script marker required by that fixture. The subsequent harness repair verifies the exact packaged script through the existing ephemeral test bootstrap. [Bearer verification](browser-catalog-bearer.md). The semantic RED log SHA-256 is `34f14c2f9b5f2dbb3ff53e547cf99700e491e3063317a1e41e5c56e703358d5d`. The copy regression log SHA-256 is `28cfb31fe4158ce0cf3b0586081034549833cbb96b9391e6387652963c420929`. [Bearer fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementAcceptanceHarness.java).

```bash
run=$(cat target/repository-file-copy-location)
old=$(cat target/repository-merge-combined-location)
previous=$(cat target/whole-word-search-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" semantic-red ReqWeb268AcceptanceTest
bash "$run/verify.sh" focused ReqWeb268AcceptanceTest,ReqWeb227AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
bash "$run/verify.sh" bearer-retry ReqWeb020AcceptanceTest
bash "$run/verify.sh" copy-regressions "$(cat "$run/copy-regression-runners")"
python3 "$run/bearer-baseline/probe.py" "$PWD"
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")" "$old/package/verified-executable.jar" v1
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")" "$previous/package/verified-executable.jar" v2
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Copy application service](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [Audit evidence contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileAudit.java), [Hosted writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [SQLite migration](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryFileAudit.java)
- **Web Experience** · [Copy endpoint](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [Authorized affordance](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [Development entry point](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [File selection](../../graphical-web-frontend/src/app/repository-file-edit.js), [Router](../../graphical-web-frontend/src/app/router.js), [File form](../../graphical-web-frontend/src/app/views/file-editor.js), [File view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-web-file-lifecycle.feature), [Runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb268AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryFileCopyJourney.java), [Development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Status](../arc42/appendix-implementation-status-and-evidence.adoc), [Requirements](../arc42/appendix-requirements.adoc#REQ-WEB-268), [Inventory](../../src/test/resources/features/README.md)
