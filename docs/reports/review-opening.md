# Open a pull request and compare its recorded commits

In the acknowledged single-operator development installation, a repository with a Code Review repository grant exposes **Pull requests → New pull request**. Choose the base and compare branches, supply a title and an optional description, and choose **Create pull request**. The detail offers **Compare recorded commits**. The comparison uses those two commits even after both branches move. The operator needs current Namespace Catalog read access as well as the Code Review grant. The original fixture seeded that grant explicitly. The current journey invokes the local installation command for a browser-created repository. The denied listing shows its exact launcher command. [Development review enablement](development-review-enablement.md). [Canonical opening and acceptance stories](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

## GitHub UX comparison

The base and compare selectors use familiar GitHub terminology. The current form accepts an optional description, displayed as literal text in Conversation. The separate recorded comparison keeps the exact opening commits. [Current opening description](review-opening-description.md). [Review navigation](review-workspace-navigation.md).

## Ownership and persistence

| Owner | Responsibility and consistency boundary |
| --- | --- |
| Namespace Catalog | Reserves current read access for the principal and stable repository UUID for the duration of the opening. The bounded catalog scheduler runs the synchronous store and Git operations. |
| Git Repository | Owns hosted refs and objects. The observation port reads two exact direct local branch names from one merged reftable generation, checks each referenced object has commit type, and returns repository, ref and commit identities. A bootstrap adapter translates the result for Code Review. |
| Code Review | The opening command is an immutable application input. The application service checks that the observation belongs to the requested repository and branches. The aggregate is identified by repository and pull request ID. A new review requires distinct branches, two full nonzero lowercase SHA-1s, a title and a creation instant. Different branches may point at the same commit. Reconstitution preserves historical facts. |
| SQLite Code Review adapter | Obtains the review writer after the catalog reservation, verifies the current repository review grant and looks up the submission key. A new command commits the review current state, author view permission and keyed result together. The key is scoped to the repository and principal. Replays check the current individual grant, match source, target and title and reuse the stored opening facts. The submission table is an idempotency store. |
| Web Experience | The same-origin collection accepts the opening command in open development mode. Its detail and comparison are projections. The browser offers Git branch suggestions and accepts exact branch names outside that list. The pending submission key is kept in the browser client for a retry with the same request. |

The source and target commits describe what Git observed during opening. Later ref movement cannot change either value in the recorded review. The comparison reads repository objects on demand. If Git prunes an unreachable object, retaining its ID alone cannot restore its contents. Older reviews without recorded tips stay readable and display **Commit not recorded**. Existing ordinary comments and the author view are available after opening. Inline discussions, approval and check validity, cross-repository reviews and the merge-store integration remain separate roadmap work.

[Aggregate](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/PullRequest.java), [application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/OpenPullRequestUseCase.java), [Git observation port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedBranchObservation.java), [reftable reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [context translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewBranches.java), [open-mode wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [transactional store](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

## Behavior and evidence

- **REQ-PR-001.** Before the fix the caller supplied two distinct 40-character commit IDs in the test observation, yet SQLite contained forty zeros in place of the expected source commit. The corrected command persists both supplied observations, the stable repository ID and the application clock value.
- **REQ-PR-009.** Four cases exercise an observation for a foreign repository, reversed ref identities, a missing commit represented by zeros and an unavailable Git store. All four leave zero new review, individual-grant and submission rows. The original key can subsequently create one review.
- **REQ-WEB-050.** The first packaged-browser run reached the authorized collection and failed on the missing opening action. The passing journey submits through Chromium, discards the successful response and repeats the same submission. It checks one stored row, exact refs and commits, receipt identity and author access. After moving both refs and restarting the installation in the same JVM, replay still returns the original receipt. During 32 concurrent two-ref atomic Git updates the reader returns only a pair from one generation.
- **Browser and write semantics.** At 1440 px and 390 px the recorded comparison shows the changed README and supports reload and Back. Two concurrent submissions with one new key produce the same receipt. Changed facts on a used key return 409. Invalid refs and non-commit objects cannot create a review. Revoking either required repository grant denies both new submissions and replays. The fixture updates the hosted Git directory directly and restores its owner-only modes before restart.
- **Pure domain.** The prior JavaSpec had 12 passing examples. Against the prior aggregate the revised spec had 13 passes and two behavioral failures for invalid commits and identical branches. Against the changed aggregate the same authored spec passes all 15. Dry-run generation proposed only test support. An earlier isolated generator attempt inferred an unusable factory overload. That compile failure was discarded before recording behavioral RED. [Sealed JavaSpec trajectory](review-opening/trajectory.json) and [authored specification](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/PullRequestSpec.java).

[HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser form](../../graphical-web-frontend/src/app/views/review-opening.js), [scoped action and comparison](../../graphical-web-frontend/src/app/review-opening.js), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpeningReviewJourney.java) and [repository architecture regression](../../src/test/resources/features/domain-driven-architecture.feature).

## Verification commands

Run from the project root. The Maven suites use Chromium and local HTTP and SSH sockets.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=PullRequestSpec,ReqPr001AcceptanceTest,ReqPr009AcceptanceTest,ReqWeb050AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl -format json -output /tmp/magrathea-open-pr-c4
git diff --check
```

Two full runs timed out in Chromium DevTools during initial catalog navigation in `ReqWeb020AcceptanceTest`. The same 27-step scenario passed in isolation between the runs. The test client allowed concurrent writes to one Java WebSocket and ignored the asynchronous send result. A blank-page probe with eight callers reproduced the missing response before the fix. With serialized text sends, the identical probe received all 64 responses with their correct request IDs. Reply processing stays concurrent and the test keeps its existing timeout and behavioral assertions. [Catalog acceptance client](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementAcceptanceHarness.java).

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb020AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## Verification results

The full Maven reactor passed 27 projects in 05:48 min. The log and 197 Surefire XML suites agree on 458 executed Java tests, including 257 acceptance cases, with zero failures and zero errors. The frontend passed 341 tests across 34 files. The focused run passed all 15 aggregate specifications, 26 architecture cases and six opening acceptance cases. Structurizr exported the seven interactions in the PullRequestOpen view.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-open-pr-tips-red.log` | `08a66e4bc6d1dda89e0ea9eac798e2ddfd28ae5223fffb618a2b5eb1270a685c` |
| `magrathea-open-pr-browser-red.log` | `be5a5eaa21791f7c4b356b9091ad40b937626508cf332ea51e98fd6f413e0ad8` |
| `magrathea-open-pr-domain-red-behavior.log` | `7889a5cf70269a199aeb129efc1a26e2a49abd408cd16510f1dcd4d0b3a42f49` |
| `magrathea-open-pr-domain-green.log` | `0b95ad58bc5b2977e7712a6b83ff4ac816966ae64da1855ed74df69447cf4a79` |
| `magrathea-open-pr-final-focused.log` | `b687748c769094633919c90096cf02d1f6f6f7949f5c7094a03b7306982574ec` |
| `magrathea-open-pr-final-reactor.log` | `f9298c17c43613dff22a1164df035f3de823c6f5e9d6ed9c226293207f93ac2d` |
| `magrathea-open-pr-web020-repeat.log` | `ae244987b4bf2e34e6cf5926d51efc66cfa9416dc9ddd0a3e4bb9e5328148d0b` |
| `magrathea-open-pr-final-reactor-repeat.log` | `c07282a882c38cb697a69c0ee79fe140a060a0cafef59430fa46ea9e8a0f5ce2` |
| `magrathea-open-pr-cdp-before.log` | `b40ceb12fd3af9960393070cd0ae88b2b8f360ec17237d0fbe949d16785debd2` |
| `magrathea-open-pr-cdp-after.log` | `fe57835579f9305bc5980b395ad66400831e118ff8e463121ed1e8d87e8a4974` |
| `magrathea-open-pr-fixed-web020.log` | `cfe874feaba3d3af8ea850d98dededb1d3a27e54ac70a178307df13129d8835f` |
| `magrathea-open-pr-final-reactor-fixed.log` | `e9d72c55139dfd501d56c9ff2a82a439ca52860fbc3355fa5f6d703806d94fd9` |
| `magrathea-open-pr-final-ui.log` | `1d0ba1fef4b8bf8a3891588d9bdb6ac791764090d01cb7bb75ca5209d56729ea` |
| `magrathea-open-pr-c4.log` | `79d255d09372585951e6b42376f58948746ace2d1cf2974717609b2dbec2da3c` |
