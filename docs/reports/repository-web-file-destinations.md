# Choose a Git branch for a web file change

Status `implemented-and-validated` for [REQ-WEB-213](../../src/test/resources/features/repository-web-file-destinations.feature), within roadmap item `ORV-034`. **Commit destination** offers the bounded set of direct local branches at the displayed commit and **Create a new branch**. The development web offers these controls for the admitted VANILLA file changes, including text changes, deletion, upload and binary replacement. A new branch is first published at the edited commit. When the same repository advertises the Code Review opening relation, the confirmed branch offers **Open a pull request**. The existing form prefills the source and base branch names and waits for explicit submission.

## Ownership and write guards

Git Repository owns the immutable branch destinations and result projection. It reads direct branches from one native ref view after current Catalog admission, with the configured traversal and branch-window limits. The displayed parent identifies the exact source tree. An existing destination advances only when its direct tip matches that parent. The default selection retains its symbolic HEAD guard. A new branch publishes the new commit in one atomic reftable transaction with a guard on the starting ref and expected destination absence. The result identifies the stable repository UUID, exact resulting branch, captured parent, new commit and file path.

Namespace Catalog maintains the existing ready VANILLA READ and direct PUSH reservation through publication. Code Review owns review creation, permissions and the initial observation of current source and target tips at explicit submission. Web Experience owns the route-scoped handoff and prefill. Git owns the objects and refs.

The destination list is scoped to live tips at the viewed commit. The first-commit workflow still initializes the exact unborn default. The review shortcut is offered after a new branch save in the current browser route. Dedicated mutation audit is open. [Later GOVERNED file admission](repository-governed-web-files.md).

## Verification

The semantic RED reaches the native non-default file and fails at the missing matching branch choices. The passing story updates an existing non-default branch and creates a new branch from the captured default, confirms the exact native parents and refs, and opens one review only after explicit confirmation. It exercises stale source and destination tips, existing and namespace-conflicting names, invalid names, and a binary upload on the chosen existing branch. Earlier editing and upload stories still prove that a commit without a live branch tip offers no mutation. The affected reactor passed 85 Cucumber scenarios and 670 steps across 27 projects, including the DDD boundaries and Code Review opening and admission. The frontend passed 452 tests in 46 files. Structurizr exported the updated workspace.

Firefox at 1,440 px and Chromium at 390 px verify the packaged editor and explicit review opening. Both file destinations match independent native Git 2.56.1 staging tree IDs and the full ref inventory. The probe checks `git fsck --strict --no-dangling`, the clone of the new branch, and the recorded review after a separate JVM restart. The executable SHA-256 is `ecc84368f44dbadf998034dd91c5471420b0f9adfa3c4df5d61953f656cde358`. All 20 bundled frontend resources match the production build.

```bash
run=$(cat target/repository-web-file-destinations-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" verified-red ReqWeb213AcceptanceTest
bash "$run/verify.sh" story ReqWeb213AcceptanceTest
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

- **Git Repository** · [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [LocalBareWebFileEdit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [LocalBareHostedRepositoryReadAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **HTTP and Bootstrap** · [RepositoryFileUploadRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileUploadRestHandler.java), [RepositoryBrowsingRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java)
- **Browser** · [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [review-opening.js](../../graphical-web-frontend/src/app/views/review-opening.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [repository-read-problem.js](../../graphical-web-frontend/src/app/repository-read-problem.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-web-file-destinations.feature](../../src/test/resources/features/repository-web-file-destinations.feature), [ReqWeb213AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb213AcceptanceTest.java), [RepositoryWebFileDestinationsJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileDestinationsJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [editing](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebEditJourney.java), [lifecycle](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileLifecycleJourney.java) and [upload](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileUploadJourney.java) regressions
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), earlier evidence for [editing](repository-web-file-edit.md), [file lifecycle](repository-web-file-lifecycle.md), [first commit](repository-web-first-commit.md), and [upload](repository-web-file-upload.md)
