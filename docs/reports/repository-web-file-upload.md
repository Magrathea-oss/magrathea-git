# Upload and replace exact file bytes in the development web

Status `implemented-and-validated` for [REQ-WEB-211 and REQ-WEB-212](../../src/test/resources/features/repository-web-file-upload.feature), within roadmap item `ORV-034`. **Upload file** adds a local file from Code or a directory. **Replace file** changes the bytes at an exact tracked path, including a regular or executable file that exceeds the preview limit. **Upload first file** publishes a root commit on an unborn default. All three return a pinned file location in the acknowledged single-operator web for a ready, writable VANILLA repository.

## Ownership and bounds

The Git Repository application owns the uploaded-file command and confirmed commit projection. One immutable sequence of up to 1 MiB is scoped by stable repository UUID, exact branch, captured commit or expected ref absence, literal path, and message. The distinction between a new path and an existing entry is explicit. The adapter writes the selected bytes as a native Git blob. A replacement compares the new blob ID with the existing ID, preserves the native file mode and changes only that entry. Creation establishes a regular file and creates any missing ancestor trees. The Git reftable transaction tests symbolic HEAD and the expected tip or absence. Git objects and refs remain authoritative.

Namespace Catalog owns current READ, direct PUSH, repository type and readiness. The existing bounded writer holds its reservation through publication. The HTTP adapter bounds the JSON byte count and decoded upload, and rejects malformed Base64 and shapes. Web Experience owns the file chooser and the admitted relation. An authorized file preview limit response can carry a replacement action without returning or rendering the original file bytes. A rejected commit leaves the selected file and message in the open form.

REQ-WEB-211 and REQ-WEB-212 cover one file per commit. Replacement applies to regular and executable entries. [File audit evidence](repository-web-file-audit.md). [Later GOVERNED file admission](repository-governed-web-files.md). [Later branch destination and review evidence](repository-web-file-destinations.md).

## Verification

Both semantic REDs fail on the missing upload relations. The focused reactor passes the upload and first-upload scenarios together with the three existing editing, lifecycle and first-text-file scenarios. Cucumber verifies a bare native repository, exact uploaded bytes and blob ID, executable mode, historical reads, tree and ref identity, stale draft retention, request bounds, input and path rejection, current grants and restart. The first upload at exactly 1 MiB produces a parentless Git commit on the actual symbolic default. The affected reactor passed 82 Cucumber scenarios and 633 steps across 27 projects, including the architecture boundaries, browsing and previous file operations. The frontend passed 452 tests in 46 files. Structurizr exported the updated C4 workspace.

Firefox at 1,440 px exercises pointer controls from Code. Chromium at 390 px exercises keyboard controls from a directory. Packaged runs upload and replace a binary file, then replace the oversized executable with a zero-byte file. All three tree IDs independently match native Git 2.56.1 staging. Native ref inventory and `git fsck --strict --no-dangling` agree. The previous and current download bytes still match after a separate JVM restart. The executable SHA-256 is `705911af239f7f60b0e164786362eb5810b37d9257b6cc2ebe219d90973a0826`. All 20 bundled frontend resources matched the build.

```bash
run=$(cat target/repository-web-file-upload-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb211AcceptanceTest
bash "$run/verify.sh" focused-retry ReqWeb211AcceptanceTest,ReqWeb210AcceptanceTest,ReqWeb209AcceptanceTest,ReqWeb208AcceptanceTest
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
- **HTTP and Bootstrap** · [RepositoryFileUploadRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileUploadRestHandler.java), [RepositoryBrowsingRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java)
- **Browser** · [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [repository-read-problem.js](../../graphical-web-frontend/src/app/repository-read-problem.js)
- **Acceptance** · [repository-web-file-upload.feature](../../src/test/resources/features/repository-web-file-upload.feature), [ReqWeb211AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb211AcceptanceTest.java), [RepositoryWebFileUploadJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileUploadJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [ReqWeb003CdpBrowser.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), earlier evidence for [editing](repository-web-file-edit.md), [file lifecycle](repository-web-file-lifecycle.md), and [first commit](repository-web-first-commit.md)

## Upload several files in one commit

`REQ-WEB-270` is `implemented-and-validated` for initialized VANILLA repositories in the acknowledged development web. An admitted **Upload file** chooser accepts two to sixteen local files with a combined decoded limit of 1 MiB. Their names become literal paths below the selected directory. One guarded Git commit adds every file. The browser verifies the full receipt and opens the directory at the published commit. A refused collision keeps the selected files and message available in the open form.

Git Repository owns the immutable upload selection and the confirmed directory receipt. The application checks each literal path, the combined bytes and conflicts between paths in the same batch. The bounded hosted writer checks the directory and every destination against the exact Git parent before inserting new objects. Namespace Catalog reserves current READ and direct PUSH through one native reftable publication, which compares the expected branch tip or expected absence of a new branch.

The private SQLite audit-evidence store commits the pending attempt and ordered manifest of every full path in the same transaction. Its root scope is recorded as `.`. Native Git owns the object and ref state. Recovery uses the exact matching reflog witness for the attempt UUID.

The semantic RED reached the captured directory and found the multiple-file relation absent. The new story checks a browser collision with a native executable, a symlink ancestor, duplicate and overlapping paths, invalid Base64, excessive file count, the combined byte limit, foreign origin, a stale tip and withdrawn grants. Two selected files totaling exactly 1 MiB, including an empty file, reproduce the complete tree staged by native Git 2.56.1 and one applied attempt with both paths.

The packaged executable SHA-256 is `61c002cc06f631549608e95fc650024730e28d6a665d3522d1a4ab84378a583d`. All 21 frontend resources matched the build. Chromium at 390 pixels and Firefox at 1440 pixels submitted separate batches to new branches from a nested directory and the root. Native Git confirmed both full trees, branch transitions and exact file modes. Isolated upgrades preserved genuine historical rows and an unmatched pending row from all three previous schemas. A manifest write fault rolled back the full private attempt and preserved the published branch tip. A terminal audit fault left the published 16-file commit pending with its full manifest. The restarted JVM observed the reflog, confirmed the attempt and preserved the exact bytes at earlier and current Git snapshots. SQLite integrity and foreign-key checks and `git fsck --strict --no-dangling` passed.

The focused reactor passed 85 scenarios and 391 steps. The affected Maven reactor passed 97 scenarios and 616 steps across 15 acceptance suites and 27 reactor modules. Vitest passed all 514 tests across 48 files. The visual preview build and C4 JSON export completed. The C4 export reported an advisory about the existing hosted default theme.

Local verification output is under `target/atomic-upload.RaExmbLT`. Maven log SHA-256 values are `d4333f3cbc6f746085b4249b0df7a8467095be9e406e41b2e5260fad8943f3a0` for `semantic-red.log`, `45047b7519ff932e283dc26031a887d3443972dc5924b5c3e7bc0dff1e21e2b8` for `focused.log`, and `0d172a9e9f98acc8a1cbf000e782ed8b4cb92781979b92a9c4a5301191239a65` for `affected.log`. The packaged evaluation output is in `package/probe-v1.log`, `package/probe-v2.log`, and `package/probe-v3.log`.

```bash
run=$(cat target/atomic-upload-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" semantic-red ReqWeb270AcceptanceTest
bash "$run/verify.sh" focused ReqWeb270AcceptanceTest,ReqWeb211AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
v1=$(cat target/repository-merge-combined-location)
v2=$(cat target/whole-word-search-location)
v3=$(cat target/governed-file-copy-location)
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")" "$v1/package/verified-executable.jar" v1
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")" "$v2/package/verified-executable.jar" v2
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")" "$v3/package/verified-executable.jar" v3
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Application command](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [audit manifest](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileAudit.java), [bounded hosted writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [SQLite audit](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryFileAudit.java)
- **Web Experience** · [Upload HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileUploadRestHandler.java), [request shape](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [directory affordance](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [development routes](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [chooser](../../graphical-web-frontend/src/app/views/file-editor.js), [selection](../../graphical-web-frontend/src/app/repository-file-edit.js), [receipt](../../graphical-web-frontend/src/app/hal-client.js), [navigation](../../graphical-web-frontend/src/app/router.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-web-file-upload.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb270AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileUploadJourney.java), [browser file chooser driver](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-270), [feature inventory](../../src/test/resources/features/README.md)
