# Delete the displayed Git tag

**REQ-WEB-195** is `implemented-and-validated` in the acknowledged no-login development web. Open **Tags → Delete tag** on a row in a writable ready VANILLA repository. The confirmation shows the full direct Git object ID and initially focuses **Cancel**. **Confirm delete** requests the removal of that same ref and object pair.

## Ownership and consistency

Git Repository owns the ref and the object ID. The requested ref and expected object ID are command values. The deletion receipt identifies that same pair under the stable repository UUID. Namespace Catalog owns ready repository state and the current READ and direct PUSH grants. The same bounded write admission serves lightweight creation and deletion. Bootstrap translates the admission contract and holds it through the Git mutation.

For an annotated tag, the precondition uses the tag object's ID. The exact `refs/tags/` name and the direct ID pass to one expected-old reftable update. Git checks the precondition at publication. A moved, missing or symbolic ref yields a conflict. The existing reftable is the current-state authority. The stored objects remain in Git after the ref is removed. A success or conflict opens a fresh tag window for the current search and places focus on the result. An unconfirmed response directs the operator to inspect Tags before retrying.

The later [tag audit](repository-tag-audit.md) records the direct object ID and observed outcome for this command.

## Verification

The semantic RED reached the authorized inventory of actual Git refs and failed on the missing deletion relation. The browser scenario opens and cancels the annotated-tag confirmation, rejects deletion using the peeled commit, and then deletes the displayed ref with its direct object ID. Native Git verifies the remaining tag and commit objects, the independent lightweight tag and the default branch after an ordinary restart. A native ref update made during an open confirmation exercises stale-object protection. The scenario also deletes a tag to a blob and checks rejection for branch refs, foreign origins and current grant revocation. The protected Tags regression confirms that a governed repository with READ and direct PUSH refuses the VANILLA command.

The isolated executable probe uses native Git to create annotated tags with names containing `/` and `#`. Firefox at 1440 px and Chromium at 390 px verify that Cancel sends zero DELETE requests. Each browser submits the displayed direct object, restores focus to the outcome and refreshes the inventory. Native Git reopens the repository after a process restart and observes the two deletions, both annotation objects, the independent tag, the default branch and owner-only reftable files. The executable SHA-256 was `e92962ea37c7cc0813bdd9d81a6047daa6ec9234a90f451ddf03ed4269aa6dbe`, with all 20 frontend resources matching the build.

```bash
run=$(cat target/repository-tag-deletion-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" focused ReqWeb195AcceptanceTest,ReqWeb194AcceptanceTest,ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
```

The focused Maven run passed 59 scenarios and 292 steps. The affected reactor passed 101 scenarios and 877 steps across 45 runners. The frontend passed 452 tests. The Structurizr workspace exported successfully.

## Changed paths

- **Git Repository** · [RepositoryTagMutations.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagMutations.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **HTTP and runtime** · [RepositoryTagMutationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagMutationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java)
- **Browser** · [repository-tag-mutations.js](../../graphical-web-frontend/src/app/repository-tag-mutations.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [router.js](../../graphical-web-frontend/src/app/router.js), [repository-tags.js](../../graphical-web-frontend/src/app/views/repository-tags.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [ReqWeb195AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb195AcceptanceTest.java), [RepositoryTagDeletionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryTagDeletionJourney.java), [TagProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/TagProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [repository-tag-deletion.feature](../../src/test/resources/features/repository-tag-deletion.feature), [repository-revision-selection.feature](../../src/test/resources/features/repository-revision-selection.feature)
- **Documentation** · [README.md](../../README.md), [repository-tag-creation.md](repository-tag-creation.md), [0017-deliver-the-first-local-first-vanilla-graphical-release.md](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [workspace.dsl](../c4/workspace.dsl), [06-runtime-view.adoc](../arc42/06-runtime-view.adoc), [12-glossary.adoc](../arc42/12-glossary.adoc), [appendix-gitlab-open-repository-view-gap-analysis.adoc](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [appendix-implementation-status-and-evidence.adoc](../arc42/appendix-implementation-status-and-evidence.adoc), [appendix-requirements.adoc](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)
