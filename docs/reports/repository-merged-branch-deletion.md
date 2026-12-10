# Delete an exact Git branch integrated into the default

Status `implemented-and-validated` for [REQ-WEB-201](../../src/test/resources/features/repository-merged-branch-deletion.feature).

In a writable VANILLA repository in the acknowledged development web, **Branches → Delete branch** is offered for a non-default branch with exact merged evidence in the displayed window. The confirmation shows the branch and default tips and focuses **Cancel**. After confirmation the view refreshes and focuses the observed result.

## Git semantics and ownership

- Namespace Catalog holds current READ and direct PUSH for the stable repository UUID on its bounded worker. The Git Repository application owns the deletion command. Its selection is a value with two exact refs and their observed object IDs. The receipt projects the confirmed deletion.
- The managed bare repository supplies its actual symbolic HEAD as the integration target. Git proves the selected branch tip is an ancestor of the default tip using the existing bounded comparison graph. Equal trees alone leave a divergent branch ineligible. An incomplete ancestry proof refuses publication.
- The hosted reftable writer uses one atomic batch. It compares and reasserts the same symbolic HEAD and default tip with their guard reflogs disabled, then removes the exact branch ref under its expected object ID. A moved branch, changed default, or busy table yields a conflict. The commit object and the verified default remain usable in native Git.
- The browser sends only the authorized command for its current inventory selection. The REST boundary checks the exact parameter set and delegates to the application service. A missing or ambiguous outcome directs the operator to inspect Branches.

[Governed branch mutations](repository-governed-branch-mutations.md) apply verified policy to the same Git operation. [Durable branch audit](repository-branch-audit.md) preserves admitted attempts and observed outcomes. [Branch audit recovery](repository-branch-audit-recovery.md) confirms interrupted observations from exact Git witnesses in ORV-018.

## Verification

The semantic RED reached the writable Branches inventory and failed on the missing delete relation. The acceptance story validates native ancestry with equal trees and distinct commit histories, mobile cancellation and confirmation, both captured IDs, owner-only restart, protected default and divergent refs, a stale source tip, a moved default tip, a changed symbolic HEAD, reftable contention, foreign origin, revoked READ and PUSH, and separation from a governed repository.

The Java 21 executable probe matched all twenty built web resources. Firefox at 1440 px and Chromium at 390 px cancelled safely, then confirmed deletion through the keyboard. After a restart in a separate process, the hosted refs matched the result of native Git 2.56.1's `git branch -d` in the independent fixture. The native oracle also confirmed symbolic HEAD, commit availability and private reftable modes.

The affected reactor passed 30 Cucumber suites, 88 scenarios and 764 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully. The verified executable SHA-256 is `2327bddd9a7cd9f4c09546d2c32b69819204fdd6b0e2ea4eb451b0ce9a72da54`.

```bash
run=$(cat target/repository-merged-branch-deletion-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb201AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb201AcceptanceTest,ReqWeb200AcceptanceTest,ReqWeb087AcceptanceTest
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

- **Git Repository** · [RepositoryBranchDeletion.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchDeletion.java), [LocalBareHostedBranchDeletion.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchDeletion.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java)
- **HTTP and bootstrap** · [RepositoryBranchCreationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBranchCreationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [repository-branch-creation.js](../../graphical-web-frontend/src/app/repository-branch-creation.js), [branch-deletion.js](../../graphical-web-frontend/src/app/views/branch-deletion.js), [repository-branches.js](../../graphical-web-frontend/src/app/views/repository-branches.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [router.js](../../graphical-web-frontend/src/app/router.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-merged-branch-deletion.feature](../../src/test/resources/features/repository-merged-branch-deletion.feature), [ReqWeb201AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb201AcceptanceTest.java), [RepositoryMergedBranchDeletionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryMergedBranchDeletionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Branch creation](repository-branch-creation.md)
