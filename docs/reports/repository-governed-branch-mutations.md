# Governed Git branch mutations in the development web

Status `implemented-and-validated` for [REQ-WEB-202](../../src/test/resources/features/repository-governed-branch-mutations.feature).

In a ready GOVERNED repository in the acknowledged development web, **Branches → New branch** offers the exact branch names permitted by the verified profile. **Delete branch** is available on admitted branches proven integrated into the default. Creation resolves the selected Git start at execution and expects an absent destination. Deletion confirms the exact branch and default tips and checks both tips and symbolic HEAD in the Git transaction.

## Authority and ownership

- Namespace Catalog owns the stable repository UUID, ready kind, current READ and direct PUSH. `GovernedRepositoryWriteAdmission` is the bounded application port used by both branch and tag admission. Its SQLite reservation holds the current grants through publication.
- Repository Governance owns the exact profile decision. `GovernedBranchPolicy` is an application service over the immutable verified profile. It applies the existing direct-push decision to the short branch matcher without path facts. Full ref matchers such as `refs/tags/release` retain their own namespaces. Declared deny and unmatched branch rules prevent publication.
- Bootstrap translates the two authorities. It checks Catalog access, verifies the rule and reacquires current Catalog access while reserving the same verified binding and profile. The bounded worker then invokes the existing branch operation. The profile lock protects the decision through publication.
- Git Repository owns the command values, repository-local Git plumbing and receipts. The command mode selects the configured admission, while Catalog verifies the actual repository kind. The offered branch names and mutation receipts are immutable projections. The separate governed HTTP relation and the browser controls follow those projections. Git retains authority for current refs, ancestry and the result.

[Durable branch audit](repository-branch-audit.md) preserves admitted attempts and observed outcomes. [Branch audit recovery](repository-branch-audit-recovery.md) confirms interrupted observations from exact Git witnesses in ORV-018.

## Verification

The semantic RED reached the readable governed inventory and failed because the exact governed commands were absent. The focused GREEN exercised the browser create and delete sequence, restart, current read and push grants, denied, path-bound and tag-only rules, an allowed unmerged branch, stale expected tips, foreign origin and reserved, changed or unavailable policy. The integration story compared the complete hosted ref list with the result of executing native `git branch` and `git branch -d` on a separate Git copy. The focused run passed five scenarios and 64 steps including the VANILLA creation and deletion, branch rules and governed tag stories.

Firefox at 1440 px and Chromium at 390 px used the Java 21 executable on isolated local copies. Both verified the permitted branch-name picker, keyboard access, the exact conditional request receipts and cancellation before deletion. After separate JVM restarts, every hosted ref matched a copy operated on by Git 2.56.1. The symbolic default and the verified profile binding were retained. The executable SHA-256 is `08308721d917f29abcc06621ab736080343b2eb4fcd2eeb9e8f69df82613c9b2` and its 20 bundled frontend resources matched the built assets.

The affected reactor passed 32 Cucumber suites, 93 scenarios and 953 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully.

RefactorKit inspected the application references and previewed the shared Catalog port rename. JDT type binding was unavailable, so its managed writer refused the lexical preview. The reviewed rename was applied as an exact occurrence and filename change, with the new comment describing the existing reservation for both ref kinds.

```bash
run=$(cat target/repository-governed-branch-mutations-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
refactorkit references --symbol works.magrathea.git.git.repository.application.RepositoryBranchCreation .
refactorkit rename --symbol works.magrathea.git.namespace.catalog.application.GovernedTagWriteAdmission \
  --to GovernedRepositoryWriteAdmission .
bash "$run/verify.sh" semantic-red ReqWeb202AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb202AcceptanceTest,ReqWeb199AcceptanceTest,ReqWeb200AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb093AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture-source")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository** · [RepositoryBranchCreation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchCreation.java), [RepositoryBranchDeletion.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchDeletion.java)
- **Governance and Catalog** · [GovernedBranchPolicy.java](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/GovernedBranchPolicy.java), [GovernedRepositoryWriteAdmission.java](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/GovernedRepositoryWriteAdmission.java), [SqliteNamespaceCatalogAdapter.java](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java)
- **HTTP and Bootstrap** · [RepositoryBranchCreationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBranchCreationRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [DevelopmentBranchAdmission.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentBranchAdmission.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [GovernedTagAdmission.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernedTagAdmission.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java)
- **Browser** · [repository-branch-creation.js](../../graphical-web-frontend/src/app/repository-branch-creation.js), [router.js](../../graphical-web-frontend/src/app/router.js), [branch-creation.js](../../graphical-web-frontend/src/app/views/branch-creation.js), [repository-branches.js](../../graphical-web-frontend/src/app/views/repository-branches.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-governed-branch-mutations.feature](../../src/test/resources/features/repository-governed-branch-mutations.feature), [ReqWeb202AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb202AcceptanceTest.java), [RepositoryGovernedBranchJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedBranchJourney.java), [BranchProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Branch creation](repository-branch-creation.md), [Merged-branch deletion](repository-merged-branch-deletion.md)
