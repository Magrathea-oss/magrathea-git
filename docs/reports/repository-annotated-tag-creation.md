# Create an annotated Git tag in the development web

Status `implemented-and-validated` for [REQ-WEB-196](../../src/test/resources/features/repository-annotated-tag-creation.feature).

In a writable VANILLA repository, open **Tags → New tag**, select **Annotated tag**, and enter a tag name, the full commit ID, and a message. The result links to Code at that commit. The Tags inventory displays a separate tag object ID and commit ID.

## Git behavior and ownership

- Git Repository owns the write through `RepositoryTagMutations`. The target and annotation are command values. The supported target is a real commit in the selected repository. The annotation contains up to 8,192 UTF-8 bytes with at least one nonblank character. The unsigned command rejects NUL, invalid UTF-8 input, and signature armor headers.
- Web Experience follows the advertised `create-annotated-tag` relation at the repository's own Tags resource. The POST takes the tag name, full commit ID, and message. The local identity supplies the Git tagger name as the principal UUID. The runtime records `tags@localhost` as the synthetic address and the current UTC timestamp. The response projects the confirmed ref, direct tag object ID, and target commit ID.
- Bootstrap translates the existing Namespace Catalog admission into the Git application port. The bounded worker holds the write reservation under current READ and direct PUSH on a ready VANILLA repository. The adapter verifies the commit type and expected absence before inserting the immutable Git object. It publishes only one expected-absent reftable update. Git owns the immutable annotation in its object database and the publication state in its refs.
- The stored message follows native Git's `git tag -a --cleanup=verbatim` behavior. It preserves significant whitespace and the presence or absence of the final newline. If a competing native writer takes the ref after object insertion, the ref compare-and-swap fails and Git can retain an unreachable tag object for ordinary garbage collection.

The later [tag audit](repository-tag-audit.md) records the proposed tag object ID and observed outcome for this command. The verified persistence boundary covers graceful restart.

## Verification

The first Cucumber run reached the writable Tags inventory and failed on its missing annotated action. The focused GREEN passed one scenario and ten executed steps on Java 21. They cover mobile keyboard activation, the native message and tagger across restart, duplicate and conflicting names, byte limits, signature markers, a foreign origin, target type, and current permissions. REQ-WEB-095 verifies that governed Tags omits the development action and refuses its direct POST.

The executable probe runs the Java 21 JAR with isolated data. It compares packaged frontend resources against the build, creates separate tags through Firefox at 1440 px and Chromium at 390 px, validates the exact browser receipts and focus, and restarts the server in a fresh process. Git 2.56.1 independently creates both tag objects using the same name, commit, tagger and time. It compares the bytes and object IDs, verifies the same default commit ID, and checks owner-only object and reftable modes.

The affected reactor covered 46 suites, 102 passing scenarios, and 887 passing steps. The web batch passed 63 scenarios and 395 steps, and the repository batch passed 18 scenarios and 200 steps. The Analytics and SSH batch passed 20 scenarios and 281 steps. One pull-request scenario encountered an occupied SSH fixture port during startup and passed all 11 steps in an isolated retry. An earlier combined invocation reached the command runner's duration limit. Frontend verification passed 452 tests. The C4 model exported successfully.

The verified executable SHA-256 is `d6d60504be7c441ef0b9ebf65df8e16b5a53f860fb2ba5921ebad0e0176fa65e`. The probe matched all 20 packaged web resources to the build.

```bash
run=$(cat target/repository-annotated-tags-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" red ReqWeb196AcceptanceTest
bash "$run/verify.sh" green2 ReqWeb196AcceptanceTest
bash "$run/verify.sh" final-ui ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb095AcceptanceTest,ReqWeb194AcceptanceTest,ReqWeb195AcceptanceTest,ReqWeb196AcceptanceTest
bash "$run/verify.sh" batch-repository "$(cat "$run/batch-repository.runners")"
bash "$run/verify.sh" batch-analytics "$(cat "$run/batch-analytics.runners")"
bash "$run/verify.sh" port-retry ReqWeb047AcceptanceTest
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository** · [RepositoryTagMutations.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagMutations.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **HTTP and runtime** · [RepositoryTagMutationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagMutationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java)
- **Browser** · [repository-tag-mutations.js](../../graphical-web-frontend/src/app/repository-tag-mutations.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [router.js](../../graphical-web-frontend/src/app/router.js), [repository-tags.js](../../graphical-web-frontend/src/app/views/repository-tags.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [ReqWeb196AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb196AcceptanceTest.java), [RepositoryAnnotatedTagCreationJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryAnnotatedTagCreationJourney.java), [TagProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/TagProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [repository-annotated-tag-creation.feature](../../src/test/resources/features/repository-annotated-tag-creation.feature)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view gap analysis](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation status](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)
