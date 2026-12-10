# Complete a web-opened review against a newer revision

A pull request opened through the acknowledged development web can be completed through the protected application command. The review page then shows **MERGED**. Its recorded changes still use the commits observed at opening. Replaying the opening request with its original key returns the original receipt, including the creation time and OPEN status. The merge audit identifies the source actually merged, the previous target and the resulting two-parent commit. [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

The packaged launcher was exercised without a login at 1440 × 900 and 390 × 844. Both views show the merged lifecycle, the approval outcome and the link to the recorded commits. [Desktop capture](web-opened-protected-merge/desktop.png), [mobile capture](web-opened-protected-merge/mobile.png).

## Ownership

Code Review owns one lifecycle row per repository and local review ID. Both SQLite adapters create the same lifecycle and individual-view tables on an empty database. The protected command reads the actor’s individual grant and counts approvals for the submitted pair and successful checks for the submitted source. Repository merge permission and the pinned Governance rule remain independent requirements. Opening a review chooses no merge strategy. The application supplies the submitted commits and chosen strategy explicitly. [Execution use case](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ExecutePullRequestMergeUseCase.java), [shared schema](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestSchema.java).

Callers that previously stored an explicit proposal retain that contract. The optional current-state proposal table records its source, target and chosen strategy. Refreshing it preserves the review’s opening fields. Existing standalone merge databases copy the previously recorded proposal into this table and retain their original rows, evidence, grants and audit. Their old records supply no reliable original opening date or pair. The compatibility check covers the standalone command on those databases. The web integration covers existing web databases and new installations, with either adapter initializing first. [Execution storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java), [compatibility assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/PullRequestLifecycleSteps.java).

Git owns the objects and refs. Preparation writes the candidate and verifies its parent order. Publication uses an atomic JGit batch which compares the expected source and target and moves the target. A concurrent source update refuses the whole batch. An unsuccessful attempt can leave unreachable candidate objects in Git. Successful publication precedes the SQLite transaction that marks the review merged and appends the audit. [Git contract](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ExecuteValidatedPullRequestMergePort.java), [hosted adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/LocalBarePullRequestMergeAdapter.java).

## Verification

The first RED opened a governed review through its real HTTP endpoint and failed because execution required a legacy strategy column. A second RED advanced the source with an independent Git operation after candidate preparation. A target-only compare-and-set published the stale candidate. The corrected command preserves the competing source and leaves the target, review and audit unchanged. Restoring current permissions and submitting fresh approvals and checks then permits the new merge. The browser, recorded file comparison, exact opening replay and reopened audit are checked against the resulting Git history. The test fixture supplies evidence from two reviewers and two checks. [Browser and command journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/WebOpenedMergeJourney.java).

A separate crash experiment used a provisioned reftable repository in a temporary installation. A child JVM terminated with exit code 73 at the first instruction of SQLite completion, after Git published the merge. A fresh JVM found the expected two-parent target, the review OPEN and zero audits. Retrying refused the moved target. This reproduced the failure subsequently covered by [protected merge recovery](protected-merge-recovery.md). At this earlier command-only milestone, browser confirmation was pending. The subsequent [development web merge](development-web-merge.md) covers execution-time authorization and the browser action. The command reads the submitted evidence, grant and binding before preparing the Git candidate. A web mutation must also coordinate current catalog admission and changes to those authorities while preparation is in flight. An operator can inspect merge feasibility in the development web today. [Assessment and screenshots](review-merge-assessment.md).

A separate reftable experiment wrote a unique attempt ID to the target reflog in the same atomic batch as the ref update. After a process termination and a later target update, a fresh reader found the exact attempt and both object IDs in a bounded read of 16 log entries. The protected command now stores a durable intent and inspects up to 128 target entries on recovery. A missing or expired marker leaves publication uncertain. Any new attempt to move a ref requires fresh authorization and expected commits.

The packaged browser first reported the requirements of a merged review as CLOSED. Code Review now projects the stored lifecycle into separate MERGED and CLOSED outcomes. A merged PR explains that further approvals are unnecessary. Closing another review still reports CLOSED. [Application projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewRequirements.java), [requirements display](../../graphical-web-frontend/src/app/views/review-evidence.js).

An intermediate full run found that the historical catalog date test could scroll to About while the empty repository overview was still laying out. Its physical click now waits for the completed empty-state and language projections. Both creation-date browser scenarios passed three times each in fresh installations, retaining physical hit testing and the unknown-date assertion. [Creation date browser verification](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryCreationDateJourney.java).

The focused run covered 34 Cucumber cases, including 26 architecture cases, the standalone merge format and the governed preview.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqPr011AcceptanceTest,ReqPr010AcceptanceTest,ReqPr004AcceptanceTest,ReqPr005AcceptanceTest,ReqPr006AcceptanceTest,ReqWeb057AcceptanceTest,ReqGov013AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqPr011AcceptanceTest,ReqPr010AcceptanceTest,ReqPr004AcceptanceTest,ReqWeb055AcceptanceTest,ReqWeb057AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

## Results

All 27 Maven projects passed in 07:58 min. The reactor and 209 Surefire XML suites agree on 478 executed Java tests with zero failures or errors, including 266 acceptance cases. The frontend passed 354 tests. The parser found 196 unique requirements and 312 concrete cases. The C4 workspace exported with six interactions in the protected merge sequence.

The reactor logged 13 SSH server shutdown warnings. The separate packaged development launcher stopped gracefully.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-web-opened-merge-red.log | `e09089406a3b145ce6b10723747c52cda4835a84cd8414808c914f22099c4685` |
| magrathea-web-opened-merge-race-red.log | `9539c3798ae749385980d93c5ccef26433f719fc7a71c959ddf1f79ae8771e7c` |
| magrathea-web-opened-merge-race-green.log | `fa2cb11144e8881c3101ab4c6a94a7347b781dbecc2ffe3f1a08af1b583d8ff8` |
| magrathea-web-opened-merge-reactor.log | `dd2eb40e6c20f42797360b3041fc95256d639516497198a6bc55ce1e0aab0627` |
| magrathea-web-opened-merge-ui.log | `b826f74cfc14c70f9c932cb4e95577ffbe8185dbb78162435d42d6c884245700` |
| magrathea-web-opened-merge-inventory.log | `a10cff333d2bbc4025b3eaf8d54214ad9659c18167f1b76c1648adbacb00edc2` |
| magrathea-web-opened-merge-c4.log | `199451c7beedacf8580099e7d0f45450f1e5ea9646fa5c0f58597d5147b26b1b` |
| magrathea-web-opened-merge-jar.log | `13d5051586e587975ed9d8b7add31bd29b7ae80ede9359300efd80aaf63d4590` |
| magrathea-web-opened-merge-crash.log | `69f8f2a326ddfce56d42ae57acf1d634f27f1b465d0999ebd16b85f7426b6a44` |
| magrathea-web-opened-merge-label-red.log | `69ff94ebe71780ad52c95b6ea156e0db5576bbaa5f014baaaa3bb234e29ce635` |
| magrathea-web-opened-merge-label-green.log | `8958793ba812bd2a6da83a5ab4d08b2e011f4bf86d29e5d87a64bef0de2ce1fc` |
| magrathea-web-opened-merge-publication-experiment.log | `7bf17d85df98705d4ce4f978b5e562e48a86f56569c2f42fbff462593ccb1871` |
