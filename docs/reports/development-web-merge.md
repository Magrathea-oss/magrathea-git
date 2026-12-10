# Confirm a protected merge in the development web

In the acknowledged single-operator development installation, open **Pull requests**, select an eligible governed review, then choose **Merge pull request**. The confirmation names both branches and the exact reviewed commits. **Cancel** returns keyboard focus to the original button. **Confirm merge** publishes a two-parent commit and the review displays **MERGED**. The recorded opening comparison remains available. [Desktop confirmation](development-web-merge/confirmation.png), [mobile review](development-web-merge/mobile-review.png).

If the target moved successfully but recording the result failed, a fresh visit offers the authorized submitter **Recover confirmed merge**. It can finish the review and recover the original receipt even after a later commit reached the target or the current policy store went offline. [Recovery screen](development-web-merge/recovery.png).

## Where this applies

A repository created through the ordinary development web starts as vanilla. Enabling Code Review grants review access. These tests also provision a governed target, the operator’s explicit merge grant, two independent reviewer approvals and the required build and security check results. The [development merge permission command](local-development-merge-permission.md) now provisions the operator grant. A fresh installation can now prepare the governed target with the development sample launcher. Independent approvals in the merge qualification still come from fixtures. The new HTTP action exists in the open development posture and supports the merge-commit strategy. A governed review must pass the bounded Git conflict check for the submitted pair. The confirmation, revocation and recovery stories exercise the real application through Chromium. [Executable requirements](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser fixtures](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/WebOpenedMergeJourney.java).

The review tab, review detail, merge button and explicit confirmation follow GitHub’s documented browser sequence. Magrathea displays the branch pair and full commit IDs for verification. The current mobile layout gives the review UUID substantial space ahead of the branch names. GitHub also supports configurable squash and rebase methods. [GitHub’s merge workflow](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/merging-a-pull-request).

The same-origin browser submits JSON to `POST /api/repositories/{repositoryId}/pull-requests/{pullRequestId}/merge`. It sends the displayed `source`, `target`, `bindingRevision`, `semanticHash` and `strategy`. The server resolves the acting principal from the installation. Revoking catalog access while confirmation is open yields HTTP 404 and the page removes the previous review details. The browser validates the receipt against the submitted review, commits, target ref, policy and strategy before refreshing the review.

## Authority at publication

| Owner | State checked while Git moves the target |
| --- | --- |
| Namespace Catalog | Holds a SQLite write reservation on the stable repository’s current ready, governed state and the actor’s effective read grant. |
| Code Review | Holds its own SQLite write reservation on the original publication attempt, actor, individual review permission, repository merge permission, open lifecycle, permitted strategy and current approval and check evidence. |
| Repository Governance | Verifies the private Git binding revision and compiled profile hash, then holds an operating-system file lock shared with normal private binding writers. |
| Hosted Git | Guards both submitted tips in the ref transaction and records the publication attempt identifier with the target update. |

Candidate preparation precedes these reservations. The application acquires them in the table’s order and releases them after the ref update returns. A definite pre-publication refusal releases the pending attempt. An ambiguous result retains it. A retry checks the original actor and submission, current view and merge permission, the ref-update witness and the candidate’s ordered parents. Once proven, Code Review completes the lifecycle, audit and exact result in one transaction. A retry performs no additional ref update. Recovery searches up to 128 entries of target history. A missing or expired witness leaves the attempt pending. The cross-process contention and recovery tests cover a single local installation with reftable storage. [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ConfirmReviewMergeHttp.java), [application boundary](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ConfirmReviewMerge.java), [catalog port](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/GovernedRepositoryAdmission.java), [publication wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessMergeConfiguration.java), [review storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java), [governance storage](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareGovernanceGitStore.java).

## Verification

The dedicated Story BDD runners create disposable installations. Set `CHROME_BIN` to the installed Chromium executable. Run from the repository root.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am '-Dtest=ReqArch001AcceptanceTest,ReqPr011AcceptanceTest,ReqPr012AcceptanceTest,ReqPr013AcceptanceTest,ReqWeb057AcceptanceTest,ReqWeb058AcceptanceTest,ReqWeb059AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am '-Dtest=ReqPr013AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,ReqWeb058AcceptanceTest,ReqWeb059AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test -- src/app/review-evidence.test.js
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The first browser RED reached the eligible review and could not find the merge button. The recovery RED published the merge, failed SQLite completion and could not find a recovery action on reload. The unguarded publication control moved the ref after catalog revocation. The guarded production path refuses that operation and also prevents independent catalog, review and private Git writers from interleaving with an admitted ref change. One private Git writer runs in a separate JVM.

A full integration run exposed an acceptance fixture that kept its Spring context and browser alive after the new authority scenario. Its scheduled reconciliation then interfered with subsequent shutdown and log assertions. The shared fixture now closes any browser and context it owns after every scenario using that glue.

Two separate packaged runs used `bash scripts/dev-web.sh --acknowledge-single-operator` on loopback. Each created its own data directory, enabled Code Review for its selected repository and recorded a check through the launcher. Fixtures supplied the remaining grants, independent approvals and governed Git data. Chromium completed or recovered the merge, then the launcher restarted and SQLite showed one audit, the completed publication record and the merged review. The recovery run separately checked that Git preserved the later target. [Packaged development launcher](../../scripts/dev-web.sh).

## Recorded results on November 20, 2026

The full Maven reactor passed all 27 projects in 08:51 min. Surefire XML and the build log agree on 483 executed Java tests across 213 suites, including 271 acceptance cases, with zero failures or errors. The focused regression passed all 33 cases. All five fixture cleanup regression cases passed together. The frontend passed 357 tests in 37 files. The Gherkin parser found 200 requirements and 317 concrete cases. The C4 export contains 13 interactions in the protected merge view. Visual review of the full C4 view set remains pending.

The reactor logged 15 SSH server shutdown warnings. The packaged merge runs restarted successfully.

| Evidence | Verification log | SHA-256 |
| --- | --- | --- |
| Browser confirmation RED | magrathea-web058-red.log | `b8fca4ecfc8d78e87c5b3bc4856890708d79a40b3ddd7a98943097a890c2bb6e` |
| Browser recovery RED | magrathea-web059-red.log | `80d134541d8ae6a7d8c2653fc9128a6d1a81265836743069f721dc90e2bb4d6c` |
| Unguarded publication control | magrathea-pr013-red.log | `e1ae7d97ce74e30cce1799ea1be553a8eee8f67ad4a6482132f84805b9e26ec6` |
| Focused suites | magrathea-web-merge-fence-regression.log | `46e0c56e67ca786be3129207e407b7cfd7e46ef4c4499a2018b800ace289fb04` |
| Frontend | magrathea-web058-ui.log | `90bbd5b412f6e13a8fbc98b216268d0a85ffee9f5a57d93932f542becf18ca9f` |
| Packaged confirmation | magrathea-web058-jar.log | `6632945b372499b997a462961c544f714cb2b099684c868f2f803b6fd6de9e6b` |
| Packaged recovery | magrathea-web059-jar.log | `0f4212c46b1f9f4e565d5ea6b2ba18561556c02bbdc887ef959a12bb0d898121` |
| Feature inventory | magrathea-web058-inventory.log | `ce178a0797b251d76969865fb232f3347032f862cbd748c9595688b6af5803e1` |
| C4 export | magrathea-web058-c4.log | `b09953d34da02043119d2ef50997b29dca0355807e1c780d08ab1c67b80f8afa` |
| Initial full integration run | magrathea-web058-reactor-final.log | `8bd2df5f8052089c2b058414c8dfaaed8986a7d8ec18894ad5c8e3df84a23fb5` |
| Fixture cleanup regression | magrathea-web058-cleanup.log | `01635d14ffad9f592cc997ed4e4f97a091434d7a4d3043efe234ee0b83dd4bdb` |
| Full reactor | magrathea-web058-reactor-verified.log | `61c22b2e435667f6fea2f3bc78b4f7c7cce3247847bea35acb0d1c6e1f71c3ee` |
