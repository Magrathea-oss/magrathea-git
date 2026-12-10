# Reply to and resolve a review discussion

In the single-operator development web, open a PR, expand **Files changed**, then open **Discussion** under a line comment. **Reply** appends to that discussion. **Resolve discussion** closes it to new replies and **Reopen discussion** makes it writable again on an open PR. A resolved discussion displays its status while collapsed. The PR conversation also identifies the opening comment of each reply and opens its original discussion.

## Ownership and behavior

Code Review identifies a discussion by its opening line comment within the repository and pull request. Two opening comments on the same line start separate discussions. The anchor belongs to the opening comment. Git still owns the objects that supply the diff. Reading replies and changing resolution use the stored discussion identity and require no new Git observation.

The pure domain value object DiscussionProgress contains resolution state and version. It starts open at version zero. Every accepted reply, resolution or reopening advances it exactly once. A reply requires an open discussion. Resolution and reopening each require their respective previous state. Each operation requires the version the operator observed, so resolving a discussion after a concurrent reply requires reading that reply's version. The application also checks the pull request lifecycle. The open development operator uses current repository-read and individual review-view grants for all three actions. A closed PR admits reads and exact retries.

The local current-state repository stores resolution and version by root comment. Existing line comments begin at open, version zero without a backfill. Reply text, author and time are stored once in the ordinary conversation. Each reply has an indexed association to its root. A separate exact-result store records the key, principal, root, intent and original result. The transaction checks the review, scope and key under a write reservation and commits the reply, membership, version and result together. A matching retry returns its original result even after later updates. Reusing a key for a different intent or supplying a stale version yields a conflict. Reads and replays both recheck the grants. Read pages contain at most 25 replies in insertion order and accept cursors from that discussion.

[Domain value](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/DiscussionProgress.java), [application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewThreads.java), [SQLite storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewThreads.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewThreadHttp.java), [browser view](../../graphical-web-frontend/src/app/views/review-thread.js) and [C4 runtime view](../c4/workspace.dsl).

## Verification

The first browser run reached a committed inline comment and failed on its missing discussion relation. A second behavioral RED caught the absent resolved label on a collapsed discussion after restart. JavaSpec generated the value skeleton, rejected its initial acceptance of impossible state and verified all four final examples, including stale and incompatible transitions. [Canonical browser story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser and concurrency assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewThreadJourney.java), [domain spec](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/DiscussionProgressSpec.java) and [sealed trajectory](review-discussions/trajectory.json).

The browser exercises the existing opening, a lost successful reply and its exact retry, resolution, branch movement, restart, mobile restoration and reopening. The upgrade fixture retains a stored root and its existing comment and removes only the three empty discussion tables from the stopped test installation. Restart runs the real schema initialization. A fixture-only direct Git fetch needs the same owner-only file finalization used by the other restart journeys. The first upgrade run exposed that missing fixture setup, which was corrected before the final verification.

Two concurrent HTTP requests use the same observed version to submit a reply and a resolution in a second discussion on the same line. Exactly one commits, its receipt agrees with the reloaded state, and the first discussion remains unchanged. The scenario also checks a different admitted PR, an invalid root and cursor, 26 ordered replies, mobile pagination, closed-review behavior, and current-grant revocation on read and replay. Reanchoring on a later diff, approvals, check providers, and collaborative role administration remain outside this development increment.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb053AcceptanceTest,ReqWeb052AcceptanceTest,ReqWeb048AcceptanceTest,ReqArch001AcceptanceTest,DiscussionProgressSpec -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb053AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl -format json -output /tmp/magrathea-thread-c4
git diff --check
```

## Verification results

The full reactor passed 27 Maven projects in 06:18 min. Its log and 202 Surefire XML suites agree on 468 executed Java tests, including 260 acceptance cases, with zero failures or errors. The frontend passed 347 tests in 36 files. Structurizr exported the six interactions in ReviewDiscussion. The feature inventory contains 190 unique requirements, 2,524 source steps and 306 expanded cases.

| Local evidence | SHA-256 |
| --- | --- |
| magrathea-thread-red.log | `9f87c02f4bd203b40589b1dde1c4c149d6bafce70bee9a9eabebba941ea3f243` |
| magrathea-thread-summary-red.log | `1707fb6c5c47b271a92b9d3ecea20052456f27b50cbaf307ac58b8e199f12275` |
| magrathea-thread-final-focused.log | `67400744c399e9d203bb9daa0eb18b58e289693392888090bfbad060a723682d` |
| magrathea-thread-upgrade-final.log | `a75fbebf695eeec55f82e1a5e655cc989a14256c1ae24cfa125561ed90988e34` |
| magrathea-thread-ui-final.log | `8c42240d81ceebaecf8ad673c58d87fe6c1d86dcfb6281e926d72a7d0c06237d` |
| magrathea-thread-reactor.log | `78c57ad8bf09a37af25786eca41706b5d11f6e862138d379a40a49b0a24741e3` |
| magrathea-thread-c4.log | `fc0590cf1f00bdc3e3447337784d58f419a5ba29e901a0715044cbab5f10dc00` |

## Retry the same discussion page

`REQ-WEB-115` is `implemented-and-validated` for line discussions in the no-login development web. Code Review owns the discussion root, the exclusive reply cursor and the current individual view grant. The application translates busy and locked results from the existing SQLite read to the public `review-read-unavailable` problem and HTTP 503. Each retry reserves current repository access and checks the individual review again.

While the selected window is unavailable, the browser removes earlier replies, progress text and editing actions. **Try again** reads the same advertised discussion and the same reply cursor. Collapsing and reopening the disclosure preserves that retry. The browser returns focus to the recovered results. A 403 received by an active discussion clears the parent review projection and, when opened from **Conversation**, clears the conversation and composer. [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [Code Review outcome](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [development composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [router](../../graphical-web-frontend/src/app/router.js) and [discussion view](../../graphical-web-frontend/src/app/views/review-thread.js).

- The baseline returned HTTP 500 for a real active SQLite lock. GREEN passed one scenario and 14 executions. It publishes 26 replies through Code Review, verifies the exact decimal cursor above JavaScript's safe integer range, restores the original reply from **Files changed**, and checks real revocation on that discussion from **Conversation**. The direct fixture logged the existing owner-only SSH storage warning during shutdown. RED log SHA-256 `44a64148785454ff8e413d2fc05b7cd4d84fa8c4f580123c985bc63f0abf1933`. GREEN log SHA-256 `e922047b984ea1cf9ec3a7d977660ecadb81431cfbc6907d0a036507fb85ae61`. [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewThreadJourney.java).
- The affected Maven reactor passed all 27 modules in 3 minutes 40 seconds, with 54 executed acceptance cases including 47 architecture cases, the existing discussion write scenario and the stable Group grant migration. The standalone frontend passed 385 tests in 41 files. Reactor log SHA-256 `0d5eacc35a6d84c7560333e44377be3db76fc804cad1b8d65bec7b648a26b1b8`. Frontend log SHA-256 `458202a8dd6fc4aa304925a5610f8eb6e9a6dbb4c8943f506513119f43199c5b`.
- The standard executable JAR contains the 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified recovery of the exact second reply page and keyboard focus at 1440 and 390 pixels. Archive SHA-256 `d9b4efc858fa5cbbba85da1144326a65f18d2a5455b2ca7361383a21afff1cbf`. Runtime log SHA-256 `bae72ead5dcfeb12c15b4bdfe0e17c99eeb4272cffea4fdd2981016f49ca911e`. [Desktop](review-discussions/discussion-retry-desktop.png), [Mobile](review-discussions/discussion-retry-mobile.png).
- The C4 export records the discussion read and retry relationship. Workspace JSON SHA-256 `744c74fa45a174728fddba7083d0630ed2a3af1d116e7e041af741bdff8b8963`. The unfiltered reactor is queued after the review evidence verification. [C4 source](../c4/workspace.dsl).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb115AcceptanceTest,ReqWeb052AcceptanceTest,ReqWeb053AcceptanceTest,ReqWeb111AcceptanceTest,ReqWeb112AcceptanceTest,ReqWeb114AcceptanceTest,ReqArch001AcceptanceTest,ReqSqlite013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
git diff --check
```

## Find an unexpected discussion error in the server log

An unexpected reply read replaces the affected discussion's replies and editing controls. **Copy reference** copies the opaque identifier for one `instance=` record in the server log. **Try again** reads the very same root and reply cursor under current repository and individual review access. The retry stays available after closing and reopening the discussion. A fresh denial conceals the parent conversation and clears the reference. A successful retry restores focus to the reply results.

Code Review owns the root identity, reply sequence and individual view grant. Web Experience uses the advertised typed discussion relation, the validated internal problem instance and the shared error control. [Discussion view](../../graphical-web-frontend/src/app/views/review-thread.js), [canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewThreadJourney.java).

`REQ-WEB-126` is `implemented-and-validated`. An isolated SQLite installation with its reply table temporarily renamed returned a logged HTTP 500 at the original cursor. The RED observed the failure with no operator reference. The GREEN passed 14 executions, including the exact cursor `9007199254741017`, its original reply and keyboard focus. The second failure came from View conversation and its retry observed the revoked grant. RED SHA-256 `3c09d8532a8d39a88210de91fd1c9bcc2a49bc04a0fddb2dd2bbb59a75da944c`. GREEN SHA-256 `beed7df77fdc492cf00e28d2046b4fded26346ce9398901bf05fa6a2b0c60350`.

The packaged Chromium run copied the exact logged reference and restored the same reply page and focus at 1440 and 390 pixels. The archive, verification commands and shared reactor are recorded with the changed-files result. [Shared verification](inline-review-comments.md#find-an-unexpected-changed-files-error-in-the-server-log), [desktop](review-discussions/error-reference-desktop.png) and [mobile](review-discussions/error-reference-mobile.png).
