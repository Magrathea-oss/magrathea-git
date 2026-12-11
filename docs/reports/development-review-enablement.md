# Enable Code Review on a development repository

Open **Pull requests** on a newly created repository. When the development browser receives a forbidden listing, it shows the command for that repository. Stop the development server, run the displayed command from the project checkout and reload the browser tab. The **New pull request** form is then available. Both the original and restarted processes must use the same installation data directory.

```sh
bash scripts/dev-web.sh --acknowledge-single-operator --enable-code-review "$repository_id"
```

The browser supplies the actual UUID in place of the shell variable in this example. A normal restart thereafter needs only `--acknowledge-single-operator`. A malformed UUID or a refused grant exits before the launcher starts the server. The operator may also run the packaged command separately while the service is stopped.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  review-access enable --data-dir "$absolute_data_directory" --repository "$repository_id"
```

## Authority and state

The installation owner selects a single stable repository ID at the local terminal. The existing owner-only installation lock excludes the running service and competing commands. The Code Review application service resolves the operator through Identity and Access. Namespace Catalog reserves that principal's current read access across the write. Code Review updates its existing current-state permission row keyed by repository and principal. A repeat with access already enabled leaves the row in place. Ordinary restarts perform no grant operation. A new explicit invocation can enable the same repository again.

The command checks local identity recovery state and validates its catalog and review SQLite files under the lock. A grant cannot select another user or open an individual review. Browsing and opening continue to check the current catalog and Code Review grants. The form and launcher text are projections. The open browser has no grant-write route. Grant administration for other users and hosted multi-user deployments remain outside this development workflow.

[Application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/EnableLocalReviewAccess.java), [command and wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewAccessCommand.java), [durable permission adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [launcher](../../scripts/dev-web.sh), [browser presentation](../../graphical-web-frontend/src/app/views/repositories.js) and [ADR-0018](../adr/0018-grant-the-administrator-full-catalog-authority-and-anonymous-equality-in-the-open-posture.md).

## Behavior and evidence

- The first `REQ-WEB-051` run reached a new browser-created repository and showed that the proposed local command fell through to web startup. The second behavioral RED reached the forbidden listing but found no repository-specific command. [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).
- The browser now shows the exact command on a forbidden listing in the open posture. Starting the local operation against a running installation refuses the write. Once stopped, the first invocation reports enabled and the second reports already enabled. On browser reload the setup instructions disappear and the form is available. The test creates two readable repositories and checks the only persisted grant, including its principal. A normal restart preserves revocation. Unknown and unreadable repositories and malformed input receive distinct command outcomes. [Grant assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/LocalReviewEnablementJourney.java).
- The `REQ-WEB-050` opening journey now uses that production command to obtain its initial grant. It still opens a genuine two-branch PR in Chromium, exercises retry and restart, verifies both stored commit IDs and compares them on desktop and mobile. [Opening journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpeningReviewJourney.java).
- A separate packaged check starts the real launcher on a new owner-only temporary installation, creates two repositories using anonymous HTTP and observes 403 on both review collections. Restarting with the displayed option produces a 200 listing and a scoped opening link only for the selected UUID. A repeated grant and a subsequent ordinary launch preserve that result. The sibling returns 403 on every launch. Two malformed launcher arguments exit with status 2.
- The first browser check after enablement revisited the already-open hash in the same tab. That kept its earlier denied view. The verified operator flow explicitly reloads the page after restarting. The router retains its existing error shape for ordinary backend outages.

## Verification commands

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb051AcceptanceTest,ReqWeb050AcceptanceTest,ReqWeb047AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
bash -n scripts/dev-web.sh
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl -format json -output /tmp/magrathea-enable-review-c4
git diff --check
```

## Verification results

The full reactor passed 27 Maven projects in 06:20 min. The build log and 198 Surefire XML reports agree on 459 executed Java tests, including 258 acceptance cases, with zero failures or errors. The frontend passed all 341 tests in 34 files. The focused run passed 26 architecture cases and all three review journeys. The packaged launcher checks passed and Structurizr exported four interactions for LocalReviewEnablement.

| Local evidence file | SHA-256 |
| --- | --- |
| `magrathea-enable-review-red.log` | `d52b5ef05df766fd6e8dcb4743d7b2e0dc996c7273b94d41881c5290f6f28ecb` |
| `magrathea-enable-review-ui-red.log` | `0ea9e23cfc67c630d1ee940698f40d5847e840ea099a6b797387ccf2667b1735` |
| `magrathea-enable-review-focused-green.log` | `985c809bc1e53565ca3421cadfde21aa35e5f0faf11bdad6db5ffa88b7b43778` |
| `magrathea-enable-review-reactor.log` | `58ee85613e3a9f03b8df7848e554114309898d33fb5c5cd3b927db6e6c554f05` |
| `magrathea-enable-review-ui-final.log` | `4c4d9941e787e1a3a21a644ae8ecfe7b52046fca6ce1624e5b50451be12b25ac` |
| `magrathea-enable-review-launcher.log` | `f0b0268262687a1c7159a34f7b513e463f8970df73a751353872855853bf69f0` |
| `magrathea-enable-review-c4.log` | `d05ebcd23a088f040ce6480dc4ea688329cde208538581c3f9047a388381e7e4` |

## Confirmed denial in the G01 candidate

The repository detail identifies a definitive current collection denial separately from a busy or empty permission decision. The no-login development browser uses this indication to show the repository-specific stopped-service enablement command without constructing or advertising a list URI. The prompt is limited to the explicit open development mode; other modes do not show it. Code Review retains authorization and the launcher retains the stopped-service and identity checks. Temporary admission failure does not become a denial or a setup suggestion. The G01 focused and full-reactor qualification are recorded separately.

The refreshed REQ-WEB-051 story first failed because definitive denial was not represented. The affected Java 21 reactor then passed REQ-WEB-037, 048, 051, 056, 110, 155, 157 and 278 plus 87 REQ-ARCH-001 cases: 95 executed, no failures, with 4,303 repeated-discovery skips; SHA-256 `d6fe3d01aafadb41f68be6f2f092cfb6a0e8f99efa00b50c98cb772fbf2c715b`. The busy-store story asserts no denial indication and no development setup prompt. Vitest passed 526 tests; SHA-256 `1c6c6dd4eb661198086ac49cd21d28082ab537739c70d37ec4f334eda1af631a`. G01 full-reactor and image qualification remain open.
