# Comment admission in Code Review

**REQ-PR-007 and REQ-PR-008 are implemented-and-validated at the Code Review command and SQLite boundary.** The individual view/comment grant and the review's OPEN state must hold when the application stores a comment. Once a closure or revocation commits, the caller receives a typed refusal and the conversation acquires no comment. Rolling back the competing change allows the pending comment to commit once. This increment established the underlying command. The subsequent [development web story](development-review-comment-submission.md) validates the submission form and keyed command. [Canonical stories](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

## Identity and lifecycle

`PullRequest` is a final aggregate root with private construction. The stable identity is the repository ID together with the exact local review ID. Status, title, recorded tips and timestamp are facts about that review. Closing or merging an open review yields a new immutable state with the same identity and creation time. The aggregate admits comments only while open. Restoring a review accepts an older empty title. Creating a new review requires a nonblank title. `PullRequestId` is a value object. Generated UUIDs retain UUID ordering. Stored textual IDs retain their spelling, including the distinction between `42` and `042`. [Aggregate](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/PullRequest.java) and [local identifier](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/PullRequestId.java).

The opening application service supplies one creation instant at the millisecond precision of the existing database. The port accepts the open aggregate and persists that instant. The receipt and the row have the same recorded time. The compatibility overload for existing textual callers supplies a time at the application port. At this checkpoint the opening command stored zero placeholders. The subsequent development-web opening records both real Git commits. Approval validity and integration with the separate merge store remain outstanding. [Review opening evidence](review-opening.md). [Opening service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/OpenPullRequestUseCase.java) and [open port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/OpenPullRequestPort.java).

## One local write transaction

The comment command submits the principal, repository, review and body to a single current-state repository port. SQLite acquires the write reservation before loading the review joined to that principal's current grant. A missing or denied grant yields `Denied`. The aggregate decides comment eligibility from the restored lifecycle. A terminal review with a current grant yields `ReviewNotOpen`. A permitted append writes the authenticated command author and body. The port commits before completing, and the application then returns the receipt. JDBC work runs on the bounded Code Review scheduler. The change reuses the existing tables. [Application command](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/AddPullRequestCommentUseCase.java), [port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/AddPullRequestCommentPort.java) and [SQLite implementation](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

The serialization point covers the review row, individual grant and comment row in the Code Review database. Namespace Catalog access is a separate authority. The subsequent web increment holds current catalog admission through the keyed write, extracts the operator and returns a durable result. Two intentional invocations of the existing application comment command can create two comments.

## Executable evidence

| Case | Observed result |
| --- | --- |
| Original separate check and append | A closure and a grant revocation between the initial decision and the append each left a durable comment after the database was reopened. Both Cucumber examples failed. |
| Competing writer commits its closure | The waiting comment receives `ReviewNotOpen`. A newly opened connection finds zero comments. |
| Competing writer commits its revocation | The waiting comment receives `Denied`. A newly opened connection finds zero comments. |
| Competing writer rolls back either change | The pending command succeeds and the reopened database contains its one author and body. |
| Application-supplied creation time | A fixed clock produces the same exact UTC millisecond in the creation receipt and SQLite row. |

The interleaving story operates on a real second JDBC connection. It first holds an uncommitted change, waits for the application command to enter the append port, checks the result remains pending while the writer holds the reservation, and then commits or rolls back. The tests reopen the SQLite file before checking the durable result. [Cucumber fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/PullRequestLifecycleSteps.java).

JavaSpec established an initial 9 passing aggregate examples and 7 identifier examples. The existing record failed private/final construction and lifecycle identity assertions. UUID-only reconstitution failed admission of the existing ID `42`. The ambient factory failed the exact supplied-time assertion. The final subjects pass 12 and 8 examples. The run used the repository launcher's fingerprinted CLI on isolated source copies, with generated support and the preserve-constructor policy. Two intermediate generator proposals for static factories produced noncompiling no-argument construction. Those outputs stayed in isolated copies. Behavioral RED was obtained against the existing UUID and clock behavior and counted separately. The shape and ID RED/GREEN pairs have identical authored specs. The supplied-time RED and final GREEN have the same authored example. [Trajectory hashes and results](pull-request-comment-admission/trajectory.json), [aggregate specification](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/PullRequestSpec.java) and [identifier specification](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/PullRequestIdSpec.java).

```sh
./mvnw -o -B --no-transfer-progress -pl code-review-domain test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=PullRequestSpec,PullRequestIdSpec,ReqPr001AcceptanceTest,ReqPr002AcceptanceTest,ReqPr003AcceptanceTest,ReqPr007AcceptanceTest,ReqPr008AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-comment-write-c4
```

## Verification results

The focused run executed 29 tests, including all six new concurrency cases. The full Maven reactor passed 27 projects in 05:58 min. The reactor log and 194 Surefire XML files agree on 449 executed Java tests, including 251 acceptance cases, with zero failures and errors. The frontend passed 337 tests across 33 files. The Structurizr JSON export contains all six interactions of the comment view and labels the two browser interactions as planned.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-comment-write-red.log` | `4ff3d8af84ab07ea2ebecce980bdd23741f624f854590d5bf8891b66bc40dcc8` |
| `magrathea-comment-write-focused-final.log` | `334ca9f3ed90b8f6386a58da01394690bc4e1924e1f63dd82060a117d2b11df9` |
| `magrathea-comment-write-final-reactor.log` | `f22817edc4f18d5af27d4a94aaba684d5578916e40c453a902e890a60711353f` |
| `magrathea-comment-write-frontend.log` | `ffe09a54891f20329fff8144e0dfcc956ccfacc489722ab1554d271bc49cf09f` |
