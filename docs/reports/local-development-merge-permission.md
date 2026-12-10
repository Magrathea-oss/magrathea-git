# Manage merge permission during no-login development

On a governed repository, open a pull request and expand **Enable merge permission for development** beneath its review requirements. Stop the development server, run the displayed command from the checkout, then reload the review. Use the same installation data directory on every invocation. Both launcher commands restart the development server after successful local execution. [Mobile setup](local-development-merge-permission/mobile.png), [development launcher](../../scripts/dev-web.sh).

```sh
bash scripts/dev-web.sh --acknowledge-single-operator --enable-review-merge "$repository_id"
bash scripts/dev-web.sh --acknowledge-single-operator --disable-review-merge "$repository_id"
```

The first command enables merge permission for the active local administrator on the selected repository. The second revokes it. Each reports whether it changed the previous decision. Review access, branch protection, required checks and approvals retain their own authorities. The development web creates vanilla repositories. This permission verification used fixtures for the initial repository and policy. A fresh installation can now prepare both through the launcher. [Protected development sample](development-review-sample.md).

## Authority and durable state

Code Review owns the current permission keyed by repository UUID and principal ID. `ManageLocalMergePermission` is an application service. The terminal adapter verifies the installation’s owner-only files and acquires its stopped-service lock. Identity and Access resolves the operator. Namespace Catalog verifies the authoritative governed, ready repository and effective read permission, and holds a SQLite reservation until the scoped grant is written. Revocation uses the original stable key even after the operator loses repository read access. A missing grant is already disabled. No HTTP grant endpoint is exposed. [Application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ManageLocalMergePermission.java), [terminal adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewAccessCommand.java), [permission storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java).

The browser derives the command from the validated repository UUID on the current review route and displays it in the open development posture. Keyboard activation expands the instructions on the tested mobile viewport. After enablement the same page reports the grant, displays the outstanding approvals and checks, and withholds confirmation until the protected merge requirements are met. [Review presentation](../../graphical-web-frontend/src/app/views/review-evidence.js), [protected browser merge](development-web-merge.md).

## Verification

`REQ-WEB-060` is a Story BDD integration requirement. The first RED reached a governed pull request with a missing merge grant and found no setup instructions. The second reached the local command and received usage status 2 for the unrecognized operation. The scenario checks the runtime lock, repeat enablement, malformed and vanilla repository refusals, the exact granted repository and operator, and durable revocation after catalog access is lost and restored. The confirmation and recovery journeys also obtain their operator grant through the production command. [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser and command verification](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/LocalMergePermissionJourney.java).

Set `CHROME_BIN` to the installed Chromium executable before running the Maven checks from the checkout.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb060AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am '-Dtest=ReqPr013AcceptanceTest,ReqWeb051AcceptanceTest,ReqWeb057AcceptanceTest,ReqWeb058AcceptanceTest,ReqWeb059AcceptanceTest,ReqWeb060AcceptanceTest,ReqArch001AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
bash -n scripts/dev-web.sh
```

The packaged check used a separate private directory, the executable JAR and a Chromium viewport of 390 by 844 pixels. The ordinary launcher created a vanilla repository. The fixture supplied another, governed repository and its initial review. A live invocation refused the installation lock. The launcher refused the vanilla repository and malformed arguments while stopped. Enabling, repeating, revoking and starting normally produced the expected per-repository permission on each fresh visit. The review continued to require two approvals. [Launcher](../../scripts/dev-web.sh).

## Recorded results on November 20, 2026

All 27 Maven projects passed in 08:45 min. The build log and 214 Surefire XML reports agree on 484 executed Java tests, including 272 acceptance cases, with zero failures or errors. The focused regression passed 32 cases. The frontend passed 357 tests in 37 files. Two packaged installations passed independently. The feature inventory contains 201 requirements and 318 concrete cases. The C4 permission view exported with five interactions. Visual review of the full C4 workspace remains pending.

The full reactor logged 15 SSH server shutdown warnings. Both packaged permission checks stopped and restarted their development servers successfully.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-web060-red.log | `9e1bbcc8895c94a1d05ec0e00cb9ab599f2daf68cd23455ed8ccc29415d84f3e` |
| magrathea-web060-command-red.log | `8036ffd589aafeab8cf420382db6aa09c0c7cfd8ec9b22e40a26aa0d80232b9d` |
| magrathea-web060-green.log | `017df67de8c670a9ffae49ca332c92b964643fe290746c0df43affb8e4e2a3d0` |
| magrathea-web060-regression.log | `ff3e9e1655f455d0f80244821bb8f7f786e053fe678db1652fe48fa8f14073ab` |
| magrathea-web060-ui.log | `e4adf4580f5499394c4f8714840dcc1896a485261c0ae3b518359e21076d62af` |
| magrathea-web060-inventory.log | `03cc3b920b4a10faa36012331f6c63303e41ef17f1949fe9f63d7c8403984568` |
| magrathea-web060-c4.log | `bed8a09e7e76ba475fb30c5e7afee1bdaaea1c963036e6f5a479e7428f839d6b` |
| magrathea-web060-packaged.log | `33bbbf6242f3a8eac77078dcb565c69c5135a248848652431730570ab6bfa62c` |
| magrathea-web060-packaged-mobile.log | `8dc387aed3e295d95adaa8856deb1e67dce7133d9f1cc25afa1e7a0d2e095a3b` |
| magrathea-web060-reactor.log | `5d5fbf0f8f904c0881ffa7ae0bb6732d19b2d45e46a48d7e1a8c5430c0a49e2d` |
