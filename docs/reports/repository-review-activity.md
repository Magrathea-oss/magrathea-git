# Recorded review activity

**REQ-WEB-190–192** are `implemented-and-validated` for the acknowledged no-login development web. Open **Code → About → Activity → Reviews** for the sixteen most recent visible pull request openings, comments, closures and merge completions. Review lifecycle entries link to the pull request. Comments link to their conversation pages. Older activity preserves its exact boundary when a newer event arrives.

## Source and access

Code Review projects recorded review facts from its current-state repository. Each event is identified by the repository and its recorded review or comment ID. Events are ordered by recorded time, followed by the terminal, comment and opening groups, then by stable source identity. The page includes the current review title. It omits comment bodies, author identities and key material. Git Repository remains authoritative for the refs and objects in the **Pushes** tab.

The read boundary admits the current catalog repository and checks the collection grant for every request. SQLite rechecks the collection and individual review grants with the anchor and entries in a single bounded snapshot. A missing or hidden anchor yields an expired page without entries. The storage read limits work to one million SQLite virtual machine instructions and checks its one-second execution budget every thousand instructions. Crossing either limit returns a limit status without a partial page. The HTTP representation is served with `Cache-Control: no-store`.

## Opening and comment evidence

- The initial acceptance RED opened a real review and recorded a comment before failing on the missing review activity relation.
- The GREEN browser scenario opens a pull request over real hosted Git refs, submits two comments through the production command endpoint, and uses bounded fixtures for tied and inaccessible review rows. It verifies recorded times, history and direct conversation links, sixteen-entry paging, stable continuation after a newer comment, and individual, collection and repository grant revocation.
- The Code Review architecture scenario verifies that the HTTP handler delegates to the owning application boundary. The application repeats authorization per subscription and rejects foreign context, a mismatched page, a mismatched cursor and dependency failures.

The packaged probe used a separate Java 21 process and isolated development data. It seeded two native Git branches, opened a pull request and posted two comments through the application, then verified keyboard navigation and the exact second comment in desktop Firefox and mobile-width Chromium. The executable contained all 20 byte-identical frontend resources from the build. Its SHA-256 was `e6ac1fcc11d16b89f782db6e11451dc41d677c522a11b494bc3582c28ffe9d7d`.

```bash
run=$(cat target/review-activity-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" final-focused ReqWeb190AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
```

The focused run passed one scenario and twelve executed steps. The affected Maven reactor passed 87 Cucumber scenarios and 722 steps across 31 runners, including 56 domain-boundary scenarios. Frontend verification passed 440 tests. The Structurizr workspace exported successfully.

## Terminal review events

Code Review records the first terminal transition in the existing pull request row. The terminal time and lifecycle status commit together. The merge transaction also commits the existing publication completion and audit evidence after Git confirms the result. When the result requires recovery, the entry records when Code Review completes it. Git commit dates and later target moves do not supply that time. Replaying an already terminal command returns its existing result and preserves the original time. The additive schema migration leaves undated terminal rows with their original opening and comment events.

- `REQ-WEB-191` had a semantic RED at the missing closure after the real browser close command. The GREEN scenario uses a lost response, replays the command, restarts and verifies one closure with the original time, its exact destination, an exclusive continuation and expiry after individual access is revoked.
- `REQ-WEB-192` had a semantic RED at the missing recorded merge after recovery. The GREEN scenario verifies the original two-parent Git result and a later target. It observes no terminal activity during delayed completion, recovers in the browser, then checks one dated merge, replay, restart, continuation and revocation.
- The packaged upgrade probe ran the previous executable on an isolated installation, created and closed a review and inspected the pre-change schema. It then started the new executable against the same data. The old review kept its status and opening, while a new closure kept its date and cursor across replay and restart. Native Git confirmed that the target ref remained unchanged. The broader reactor candidate had SHA-256 `cc2e57904299957ba96dfd261ea48db21f01de28dd427d1f4f8328535297faaf`. The final executable, SHA-256 `bbc1a6df7ced66dd5f3e024efe40401ad9580c2d169c3930c3f21a5634413277`, repeated the upgrade checks and proved in Chromium at 390 px that an untitled historic review has a visible keyboard link labeled with its stable ID.

```bash
run=$(cat target/review-terminal-activity-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" green ReqWeb191AcceptanceTest,ReqWeb192AcceptanceTest,ReqWeb190AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb156AcceptanceTest,ReqWeb059AcceptanceTest,ReqWeb190AcceptanceTest,ReqWeb191AcceptanceTest,ReqWeb192AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/legacy-link.py"
```

The first focused Maven run passed 59 scenarios and 299 executed steps. The broader reactor passed 116 scenarios and 1,011 steps across 51 runners, including Code Review lifecycle, protected Git merge and recovery, architecture, SSH and repository browsing. After the legacy link refinement, the final affected reactor passed 62 scenarios and 398 steps across seven runners. Frontend verification passed 442 tests. The updated Structurizr view exported successfully.

The project Activity roadmap item ORV-045 remains `partial`. Issue, design and membership activity still need their own admitted sources and visibility contracts.

## Changed paths

- **Code Review** · [PullRequestReadService.java](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [ReviewActivity.java](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewActivity.java), [ReviewActivityPagePort.java](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewActivityPagePort.java), [SqlitePullRequestRepositoryAdapter.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [SqliteViewableReviewPages.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteViewableReviewPages.java), [SqliteReviewActivity.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewActivity.java), [SqlitePullRequestSchema.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestSchema.java), [SqliteReviewClosing.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewClosing.java), [SqlitePullRequestMergeStore.java](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java)
- **HTTP and runtime** · [PullRequestRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [NamespaceCatalogRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LocalAuthenticationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java)
- **Browser** · [route-codec.js](../../graphical-web-frontend/src/app/route-codec.js), [route-codec.test.js](../../graphical-web-frontend/src/app/route-codec.test.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [review-activity.js](../../graphical-web-frontend/src/app/review-activity.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [repository-activity-header.js](../../graphical-web-frontend/src/app/views/repository-activity-header.js), [repository-push-activity.js](../../graphical-web-frontend/src/app/views/repository-push-activity.js), [repository-review-activity.js](../../graphical-web-frontend/src/app/views/repository-review-activity.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [ReqWeb190AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb190AcceptanceTest.java), [RepositoryReviewActivityJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryReviewActivityJourney.java), [ReqWeb191AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb191AcceptanceTest.java), [ReqWeb192AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb192AcceptanceTest.java), [ReviewTerminalActivityJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewTerminalActivityJourney.java), [WebOpenedMergeJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/WebOpenedMergeJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [PullRequestReadBoundarySteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java), [repository-review-activity.feature](../../src/test/resources/features/repository-review-activity.feature), [domain-driven-architecture.feature](../../src/test/resources/features/domain-driven-architecture.feature)
- **Documentation** · [README.md](../../README.md), [0017-deliver-the-first-local-first-vanilla-graphical-release.md](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [workspace.dsl](../c4/workspace.dsl), [06-runtime-view.adoc](../arc42/06-runtime-view.adoc), [12-glossary.adoc](../arc42/12-glossary.adoc), [appendix-requirements.adoc](../arc42/appendix-requirements.adoc), [appendix-implementation-status-and-evidence.adoc](../arc42/appendix-implementation-status-and-evidence.adoc), [appendix-gitlab-open-repository-view-gap-analysis.adoc](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Feature inventory](../../src/test/resources/features/README.md)
