# Create an absent branch at an exact Git start point

Status `implemented-and-validated` for [REQ-WEB-200](../../src/test/resources/features/repository-branch-creation.feature).

In a writable VANILLA repository, open **Branches → New branch**. Choose a name and a starting branch or tag by full ref name, a full Git object ID, or HEAD. A born default is prefilled, and the current branch window offers exact source suggestions. The confirmed receipt links to the starting commit. The action is available in the acknowledged development web.

## Git behavior and boundaries

- Git Repository owns the application command and native ref effect. Its start point is a typed command value, and the receipt projects the actual commit that was published. Namespace Catalog holds current READ and direct PUSH for the stable repository UUID on a bounded worker throughout the operation.
- The adapter resolves the start once during execution. It peels annotated tags, including a full tag object ID, under the existing hosted object-size and depth limits. Expressions and refs outside the local branch and tag namespaces fall outside the supported selection. HEAD resolves through the actual symbolic default when it has a commit.
- The destination must be absent. The native reftable compare-and-swap protects existing names, namespace conflicts and competing creations. Creating the exact target of an unborn symbolic HEAD can make the default branch born while its symbolic target stays the same.
- The branch and tag infrastructure adapters share the owner-only hosted reftable writer. Branch creation uses existing objects. A successful ref is visible in native Git and on the refreshed repository page. An ambiguous response directs the operator to check Branches before retrying.

The later [merged-branch deletion](repository-merged-branch-deletion.md) shares the writer and authorization boundary. [Governed branch writes](repository-governed-branch-mutations.md) use the same Git operation through verified policy. [Durable branch audit](repository-branch-audit.md) preserves admitted attempts and observed outcomes. [Branch audit recovery](repository-branch-audit-recovery.md) confirms interrupted observations from exact Git witnesses in ORV-018.

## Verification

The semantic RED reached writable Branches and failed on the missing branch creation relation. The final story covers a mobile keyboard workflow, exact browser receipt and source, native annotated-tag and object-ID resolution, actual and unborn HEAD, moved source refs, concurrent expected absence, namespace collisions, foreign origin, revoked READ and PUSH, and refusal of a governed repository at the VANILLA route.

The packaged Java 21 executable matches all twenty frontend resources. Firefox at 1440 px creates from a branch and Chromium at 390 px creates from an annotated tag. Native Git 2.56.1's `git branch` resolves both starts independently in the fixture. A separate process restart preserves the observed branch object IDs, source refs, symbolic HEAD and private reftable modes.

The affected reactor passed 29 Cucumber suites, 87 scenarios and 750 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully. The verified executable SHA-256 is `ea269c2e66fbe3fa0cf08b68c794b94341f32f61322cca4f61deff718f067c07`.

```bash
run=$(cat target/repository-branch-creation-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb200AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb200AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb195AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository** · [RepositoryBranchCreation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchCreation.java), [LocalBareHostedBranchCreation.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchCreation.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **HTTP and bootstrap** · [RepositoryBranchCreationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBranchCreationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java)
- **Browser** · [repository-branch-creation.js](../../graphical-web-frontend/src/app/repository-branch-creation.js), [branch-creation.js](../../graphical-web-frontend/src/app/views/branch-creation.js), [repository-branches.js](../../graphical-web-frontend/src/app/views/repository-branches.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [router.js](../../graphical-web-frontend/src/app/router.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-branch-creation.feature](../../src/test/resources/features/repository-branch-creation.feature), [ReqWeb200AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb200AcceptanceTest.java), [RepositoryBranchCreationJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryBranchCreationJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)
