# Create a lightweight Git tag

**REQ-WEB-194** is `implemented-and-validated` in the acknowledged no-login development web. Open **Tags → New tag** on a ready VANILLA repository with current READ and direct PUSH. Enter a Git tag name and a full commit ID. The confirmed result offers **Open tagged commit** at that exact revision. Tags refreshes its inventory from Git.

## Ownership and consistency

Git Repository owns the exact ref and commit. The command's repository UUID, tag name and commit ID are command values. The receipt is an immutable response to the accepted update. Namespace Catalog owns ready state and current repository grants. Bootstrap translates its explicit write admission to the Git Repository application contract. The existing bounded catalog worker holds the SQLite reservation through the Git update. The HTTP route extracts the submitted values and presents the application result.

The existing reftable is the Git ref current-state store. Git verifies that the requested object is a commit, expects the full tag ref to be absent and applies one atomic conditional update. An existing name, including one that already points at the same commit, conflicts. The ref writer preserves owner-only reftable files. A missing object or an object of a different kind leaves the refs unchanged. When the browser cannot confirm a response, it directs the operator to inspect Tags before retrying.

The governed path retains its own authority. The tag creation command is only advertised and bound in the acknowledged development profile. The later [tag audit](repository-tag-audit.md) records attempts for this command. [ORV-022](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc) tracks the current capability.

## Verification

The semantic RED reached the authorized tag inventory populated from real Git refs. It failed at the missing creation relation. The browser story then creates a namespaced lightweight tag at a commit distinct from the default. Native Git verifies the direct ref, commit type and unchanged default after an ordinary restart. Competing requests to the same absent ref give one success and one conflict. Duplicate names, missing or non-commit targets, invalid ref names, foreign origins and revoked grants leave the refs unchanged.

The tag protection story grants a ready governed repository direct PUSH alongside READ and a verified binding. The creation relation stays absent and the direct VANILLA web command is refused. The existing protected tag rows and Code links stay usable.

The packaged probe used Firefox at 1440 px and Chromium at 390 px. Native Git seeded 70 preceding tags so the new ref fell outside the first inventory page. The confirmed result offered the exact commit link and retained keyboard focus. Tag search found the new ref, and an ordinary process restart preserved the exact direct refs, the original default and owner-only reftable files. The tested executable SHA-256 was `1c9325177793c82bddf9cbf67a6c7f65a4630799dfc3f1d51c6f7b2691e40432`, with all 20 frontend build resources byte-identical.

```bash
run=$(cat target/repository-tag-creation-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" focused ReqWeb194AcceptanceTest,ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final ReqWeb194AcceptanceTest,ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb096AcceptanceTest,ReqAuth001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
```

The focused reactor passed 58 scenarios and 279 steps. The broader regression passed 100 scenarios and 864 steps across 44 runners. After adding the direct confirmation link and compact form, the final affected reactor passed 62 scenarios and 382 steps across seven runners. Frontend verification passed 452 tests. The C4 workspace exported successfully.

## Changed paths

- **Git Repository** · [RepositoryTagMutations.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagMutations.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **Namespace Catalog** · [VanillaRepositoryWriteAdmission.java](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryWriteAdmission.java), [SqliteNamespaceCatalogAdapter.java](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java), [SqliteRepositoryDetailAccess.java](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java)
- **HTTP and runtime** · [RepositoryTagMutationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagMutationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java)
- **Browser** · [repository-tag-creation.js](../../graphical-web-frontend/src/app/repository-tag-mutations.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [router.js](../../graphical-web-frontend/src/app/router.js), [repository-tags.js](../../graphical-web-frontend/src/app/views/repository-tags.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [ReqWeb194AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb194AcceptanceTest.java), [RepositoryTagCreationJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryTagCreationJourney.java), [TagProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/TagProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [repository-tag-creation.feature](../../src/test/resources/features/repository-tag-creation.feature), [repository-revision-selection.feature](../../src/test/resources/features/repository-revision-selection.feature)
- **Documentation** · [README.md](../../README.md), [0017-deliver-the-first-local-first-vanilla-graphical-release.md](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [workspace.dsl](../c4/workspace.dsl), [06-runtime-view.adoc](../arc42/06-runtime-view.adoc), [12-glossary.adoc](../arc42/12-glossary.adoc), [appendix-gitlab-open-repository-view-gap-analysis.adoc](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [appendix-implementation-status-and-evidence.adoc](../arc42/appendix-implementation-status-and-evidence.adoc), [appendix-requirements.adoc](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)
