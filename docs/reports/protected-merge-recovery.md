# Recover a protected pull request merge

**REQ-PR-012 is implemented-and-validated for the protected application command on a provisioned local reftable repository.** After Git publishes an approved merge, restarting the command can finish the review and return the original receipt even if a later commit is already on the target branch. Neither recovery nor receipt replay writes a Git ref. [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [application command](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ExecutePullRequestMergeUseCase.java).

## Authority and durability

| Owner | Consistency and lifecycle |
| --- | --- |
| Code Review | The pull request is the aggregate, identified by repository and local review ID. A pending merge reserves its lifecycle so that a concurrent close cannot commit. Opening commits retain their original meaning. |
| Repository Governance | The immutable profile and accepted binding revision and semantic hash determine the permitted target, strategy, approvals and checks. The command rereads the binding after preparing the candidate. |
| Hosted Git | Git owns commits and refs. The target update carries a random attempt UUID in its reflog. The atomic reftable batch guards both tips. Recovery checks the target ref's historical old and new IDs, attempt UUID and the persisted commit's ordered parents. |
| Code Review storage | The SQLite write-ahead record elects one publisher per review. It freezes the submitting principal, strategy, refs, commits, approval count, successful checks and binding. On completion SQLite commits the lifecycle, separate audit evidence and exact result together. Each record has a versioned payload. |

The SQLite reservation rechecks review status, submitted tips, strategy, current evidence and permission before allowing publication. Web-opened reviews also require the submitter's individual grant. A definitive ref-lock refusal releases its reservation. Ambiguous failures retain it. Authorized retries must match the original principal, binding, revision pair and strategy. A completed result can be replayed when the current grants permit it. [Journal contract](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/CompletePullRequestMergePort.java), [SQLite records](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteMergePublication.java), [publication witness](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/LocalBarePullRequestMergeAdapter.java).

## Process and concurrency evidence

The original Cucumber RED terminated a JVM after Git publication. Another JVM advanced the target and removed the original check and approval observations. Recovery then tried to authorize a second merge and failed with GOV-MERGE-005 and GOV-MERGE-006. The second case reproduced the absence of a distinct outcome for an unproven publication. [Process fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/mergerecovery/MergeRecoveryProcess.java).

| Interruption or competing action | Verified result |
| --- | --- |
| Child exits with code 73 after Git publication and before SQLite completion | The review remains OPEN and the query finds zero completed audits. |
| A later writer advances the target beyond that merge and removes the current evidence | Two concurrent recovery JVMs and a subsequent fresh retry agree on the original merge commit. One audit contains the original two approvals and both check names. The later target survives. |
| Child exits with code 73 before publication and a different writer installs the exact candidate | The original attempt has no matching reflog entry. The typed command reports that recovery is required. The review stays OPEN with no audit. |
| Individual view or merge permission is revoked, a different authorized principal retries, or the submitted pair changes | The retry is refused and the original result remains undisclosed. Closing the pending review is also refused. |

Recovery examines the 128 most recent entries for the target. A missing or expired witness leaves the operation pending. Publication on the historical files-based backend continues to use its atomic ref-batch contract. This process-crash validation covers reftable. Historical merges from before the journal have no exact replay record. The development web exposes the merged state and assessment. The subsequent [development web merge](development-web-merge.md) adds execution-time admission and browser recovery. [Web integration](web-opened-protected-merge.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## No-login development browser

A separate run used the packaged launcher on loopback, created a repository and opened the governed review through the real web API. A child JVM stopped after the Git update. An independent writer advanced the target, then a retry recovered the original merge. Desktop Chromium at 1440 × 900 and mobile Chromium at 390 × 844 showed MERGED and linked to the opening comparison. After a further launcher restart the review and requirements endpoints both reported MERGED. A separate SQLite connection found one audit for the recovered commit. The fixture supplied two reviewers and both required checks. [Desktop capture](protected-merge-recovery/desktop.png), [mobile capture](protected-merge-recovery/mobile.png).

The repository's **Pull requests** tab leads to the individual review, with its conversation and changed files. At the time of this command-only evaluation, the last step was still missing. GitHub lets an authorized maintainer choose an allowed merge method and confirm it on the PR. This earlier build displayed feasibility and required the application command. The development browser now offers confirmation on an eligible governed review. The mobile view also gives the full UUID more prominence than the branch pair. [GitHub's documented browser flow](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/merging-a-pull-request).

## Verification

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqPr012AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am '-Dtest=ReqPr012AcceptanceTest,ReqPr011AcceptanceTest,ReqPr004AcceptanceTest,ReqPr005AcceptanceTest,ReqPr006AcceptanceTest,ReqGov013AcceptanceTest,ReqArch*AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
```

## Recorded results

The complete Maven reactor passed on November 20, 2026 in 07:55 min. All 27 projects succeeded, with 480 executed Java tests, including 268 acceptance cases, and zero failures or errors in 210 Surefire suites. The focused regression passed all 34 cases. The frontend passed 354 tests across 37 files. The Gherkin parser counted 197 requirements and 314 concrete cases. The protected merge C4 sequence exported with eight interactions.

The full suite logged 13 SSH shutdown warnings. The separate packaged launcher stopped gracefully.

The packaged run recovered commit `4c5e5f80fab4f1089c67769b9625ab793c8c3d90` with one audit and preserved the later target `cb59a8ce67a97ea6a50ae49c2b6a8b59913b37cc`.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-pr012-crash-red.log | `72061bab493970f81ef226482aacc435f4018374012204c9be3b7dbc068eb99d` |
| magrathea-pr012-green.log | `ee21ba48357f22fff431f41618704bc3bdf0abe7c64d6830f17a9f5eb8ca9ad1` |
| magrathea-pr012-regression.log | `2d7a8a926fe541966e9ccae46ab489bf285646308985bfca68ff8686e5a23f20` |
| magrathea-pr012-reactor-final.log | `a06cbfd1f42218b162f0acfc00206981718ee3fdc65dc34e90bfea0156680c7e` |
| magrathea-pr012-ui.log | `3102c6f6bcfb5e3145acb09ee8f57e26369a552d134cae50341558ac091d6671` |
| magrathea-pr012-inventory.log | `211a7013702c17a8f9ad5d81bb613957cc404e8b24795172fbef55a1065afe19` |
| magrathea-pr012-c4.log | `d544390d1b4e0bd7f413d008b0406e00ec76349a3bcb92154f8f5eaa9d7e9b95` |
| magrathea-pr012-packaged.log | `b5b03d192e1ea83aca0afea4e76d4bf7a40a311cf9e4d88008c472c32ec55b35` |
