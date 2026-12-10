# Create the first commit from the development web

Status `implemented-and-validated` for [REQ-WEB-210](../../src/test/resources/features/repository-web-first-commit.feature), within roadmap item `ORV-034`. In the acknowledged single-operator development web, **Create first commit** is offered in Code for a ready, writable VANILLA repository whose authorized unfiltered ref snapshot has an unborn symbolic default and complete empty branch and tag windows.

The form accepts one relative path, up to 64 KiB of UTF-8 text with LF line endings, and a commit message. The successful response opens the file at its full published commit ID. A moved symbolic default or newly established target ref causes a conflict and keeps the browser draft. The existing SSH workflow remains available.

## Ownership and consistency

Git Repository owns the immutable first-file selection and the initial commit receipt. The command is scoped by stable repository UUID and the exact full local branch, with the branch expected absent. The hosted adapter derives the current unborn target from direct symbolic HEAD, constructs the tree for the literal file path, creates a commit with zero parents, and atomically guards HEAD and the target's absence when publishing the new ref. The receipt names the branch, commit and file. Git objects and refs are the persistent authority. Other refs are irrelevant to the Git compare-and-set transaction. The empty branch and tag windows govern the user-facing offer.

Namespace Catalog supplies current repository readiness, VANILLA kind, READ and direct PUSH. The existing bounded write reservation holds this decision through the Git transaction. Web Experience projects the allowed relation, gathers input and presents the confirmed result or rejection. File mutation audit remains open. [Later file writes in initialized GOVERNED repositories](repository-governed-web-files.md). [Later branch destination and review evidence](repository-web-file-destinations.md). [Later upload and replacement evidence](repository-web-file-upload.md).

## Verification

The semantic RED failed on the missing first-file relation for an admitted unborn default. The focused acceptance run passes the first-commit story and both file editing regressions. It verifies the custom `release/current` default, stale symbolic HEAD with draft retention, native root and exact bytes, clone after restart, removal of the first-file relation and rejection of stale, foreign and unauthorized requests. The affected reactor passed 80 Cucumber scenarios and 612 steps across 27 projects, including the DDD boundaries, SSH onboarding, ref and branch operations, and existing file editing. Vitest passed 452 tests in 46 files. Structurizr exported the updated C4 workspace.

The packaged run exercises pointer submission in Firefox at 1,440 px and keyboard submission in Chromium at 390 px. In both, the native Git 2.56.1 index produced the same tree ID as the web commit. Native refs, no-parent history, `git fsck --strict --no-dangling`, pinned web reads and clone after a separate JVM restart agree. The supported relation disappears and a direct request is denied when PUSH is withdrawn from the unborn fixture. Concurrent first-file requests publish exactly one parentless commit. An additional race with native `git update-ref` using the expected-absent value also leaves exactly one initializer. The executable SHA-256 is `77a48caf17ffffa755b23567569d34e97e99091d92a23dcc2c1380661d2a4d9e`. All 20 bundled frontend resources matched the build.

```bash
run=$(cat target/repository-web-first-commit-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb210AcceptanceTest
bash "$run/verify.sh" focused ReqWeb210AcceptanceTest,ReqWeb209AcceptanceTest,ReqWeb208AcceptanceTest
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

- **Git Repository** · [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [LocalBareWebFileEdit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java)
- **HTTP and Bootstrap** · [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js)
- **Acceptance** · [repository-web-first-commit.feature](../../src/test/resources/features/repository-web-first-commit.feature), [ReqWeb210AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb210AcceptanceTest.java), [RepositoryWebFirstCommitJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFirstCommitJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [File lifecycle evidence](repository-web-file-lifecycle.md)
