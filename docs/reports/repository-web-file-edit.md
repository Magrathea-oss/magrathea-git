# Edit a tracked text file in the development web

Status `implemented-and-validated` for [REQ-WEB-208](../../src/test/resources/features/repository-web-file-edit.feature). Roadmap item `ORV-034` remains `partial`. The acknowledged single-operator development web offers **Edit file** on a tracked UTF-8 text preview at the current ready VANILLA default tip. Saving opens the file at the new Git commit. A rejected stale save keeps the draft and message in the open editor.

## Ownership and bounds

**Git Repository** owns the application service, the hosted ports and the commit receipt. The immutable command is scoped by the repository UUID, full local branch, expected commit and literal path. The receipt identifies the published commit and its parent selection. Git objects and refs are the authoritative persistent state.

**Namespace Catalog** owns repository readiness, type and grants. The optional preview relation uses a current Catalog decision and the existing bounded hosted read worker. The write reacquires current READ and direct PUSH under the existing Catalog reservation, held through Git publication on its bounded writer. Web Experience owns form presentation, same-origin submission and the pinned location.

The hosted adapter reads the exact tree at the expected parent. It preserves regular or executable file mode, rewrites only the selected blob and its ancestor trees, and constructs one unsigned Git commit. The operator's stable principal UUID identifies the author and committer. The atomic reftable transaction checks symbolic HEAD and compares the full expected tip before advancing its branch. Git object insertion precedes ref publication. A lost response or storage failure can leave an unconfirmed result. The operator can inspect current Git state before retrying.

The command accepts tracked regular or executable UTF-8 files with LF line endings and at most 64 KiB before and after the edit. Paths are bounded to 4,096 UTF-8 bytes and 64 components. Commit messages are nonblank and bounded to 512 UTF-8 bytes. Each ancestor tree is bounded to 1 MiB with a combined 8 MiB limit. Files with unchanged content, unsupported encoding, invalid paths or changed selections are rejected. Dedicated file-edit audit and crash recovery remain open. [Later GOVERNED file admission](repository-governed-web-files.md). [Later branch destination and review evidence](repository-web-file-destinations.md). [Later upload and replacement evidence](repository-web-file-upload.md). The later REQ-WEB-209 delivers text creation and tracked-file removal through the same application boundary. [Creation and deletion evidence](repository-web-file-lifecycle.md).

## Verification

The semantic RED failed at the current-file edit relation before implementing the command. The affected Maven reactor passes 67 Cucumber scenarios and 473 steps across 27 projects, including the domain-driven architecture scenarios, open and bearer-gated browsing, and the annotated-tag regressions for shared hosted object insertion. The frontend passes 452 tests in 46 files.

Packaged Firefox at 1,440 px and Chromium at 390 px exercised pointer and keyboard save respectively. The file matched native Git 2.56.1's `git add` and `git write-tree` tree ID. The checks compared all refs, ran `git fsck --strict --no-dangling`, verified the original bytes and read the published state after a separate JAR restart. Two requests against the same parent produced one confirmed commit and one conflict in each isolated fixture. The Cucumber story additionally exercises symbolic HEAD moving to a different branch at the same commit, authorization withdrawal, foreign origin rejection and draft retention. The executable SHA-256 is `cc9089c1858bed41883e83cd9673e5f4045ddcff5d845026554ff1233bb373f0`. All 20 bundled frontend resources matched the built assets.

```bash
run=$(cat target/repository-web-file-edit-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb208AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/final-package/probe.py" "$run"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository** · [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [LocalBareWebFileEdit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [LocalBareHostedRepositoryReadAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java), [HostedLooseObjects.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedLooseObjects.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **HTTP and Bootstrap** · [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [RepositoryBrowsingRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [repository-read-problem.js](../../graphical-web-frontend/src/app/repository-read-problem.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-web-file-edit.feature](../../src/test/resources/features/repository-web-file-edit.feature), [ReqWeb208AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb208AcceptanceTest.java), [RepositoryWebEditJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebEditJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)
