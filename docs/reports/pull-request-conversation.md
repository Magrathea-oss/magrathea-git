# Read a pull request conversation

## G01 individual navigation reconciliation

The current G01 candidate adds a repository-scoped HAL path template for an already-known pull request. The template is separate from the collection relation: its presence does not grant list access, and each detail and conversation request still resolves current repository and individual review permissions. The browser accepts the template only for the current origin and repository and validates links within the selected review. The REQ-WEB-048 browser story, including an individual grant without a list grant, passed on the candidate after a RED that exposed the missing template. Related navigation and recovery stories and the full reactor remain under verification; their results are not implied by this focused result.

The focused reactor subsequently passed REQ-WEB-048, 049, 056, 112, 113, 119 and 121 and the REQ-ARCH-001 suite on Java 21 with Chromium: 94 executed cases, 0 failures, with repeated Cucumber discovery accounting for 3,820 skips. The local parent navigation is a UI destination and does not advertise or fetch a collection relation. Vitest passed 524 tests, including wrong-origin, wrong-repository and malformed-template cases. The preceding wider attempt failed REQ-WEB-056 and 113 before the parent-navigation fix and REQ-WEB-110 at a separate collection-recovery boundary. The full reactor and image are not yet qualified. SHA-256: focused reactor `b129287e42a7b07ed4d1a2674755673c4510160835b894f99ca07863e1e3bc71`; Vitest `beb730ee962aeac5787a64f538227c82251f2b5f91331c2246282883574c0a66`; earlier affected attempt `7540e367aabce1e000a44f4e5e0ef8dd10208b866a08eeff3fc5b844f79fbf53` is recorded with its complete digest in the suite evidence.

**REQ-WEB-048 is implemented-and-validated for the single-operator development web.** Open a PR and select **Conversation**. The page shows comments in recorded insertion order, each with its author ID, timestamp and original text. **Next comments** advances up to 25 entries at a time. A page has its own URL for reload and browser history. **First comments** returns to the start. A viewable PR with no comments displays **No comments yet**. [Canonical browser story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [review view](../../graphical-web-frontend/src/app/views/review-conversation.js).

## Ownership and access

Code Review owns the conversation query. The service resolves current catalog access by stable repository UUID, checks the individual PR view grant and delegates to the conversation port on each subscription. Closing a PR preserves its discussion. An individual view grant can authorize reading that discussion when the repository-wide PR list grant is absent. The service checks the repository, review and requested cursor on the returned page. A denied or empty decision prevents storage access. [Read service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java) and [compiled-boundary and subscription stories](../../src/test/resources/features/domain-driven-architecture.feature).

The port represents a query over the existing current-state repository. Each immutable page belongs to a repository UUID, a textual review ID and an exclusive comment cursor. Each comment projects its existing positive SQLite ID, stored author, body and creation instant. The page checks strictly increasing IDs and its size limit. A page lives for one request. This increment adds an index to the existing database. The review lifecycle, comment writes and permissions retain their existing owners. [Page contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewConversationPort.java) and [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

## Paging and browser behavior

The detail representation advertises a concrete conversation relation. A GET checks the exact review, checks a supplied anchor against the same review, and reads the next 25 comment rows and one continuation probe. Both SQL reads share one read transaction on the bounded database scheduler. The composite index covers repository, review and comment ID. The next HTTP request sees current state. The bound applies to the number of comments. The existing write contract permits variable-length bodies, so the response byte size varies.

The HTTP representation sends 64-bit comment IDs as decimal strings and timestamps in UTC. A malformed cursor returns 400. A valid cursor absent from this review returns 404, including one stored under another review or repository. Successful responses use the shared no-store response builder. The browser validates the page identity, cursor, ordered IDs and next link. It renders author and body as text, preserves line breaks, and displays the stored instant in local time. Late results from an earlier navigation are discarded. [HTTP mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [page validation](../../graphical-web-frontend/src/app/review-conversation.js) and [router](../../graphical-web-frontend/src/app/router.js).

## Verification

The initial browser test reached the current review detail and failed because it lacked a conversation relation. The architecture case exposed a detail read in place of the conversation operation. After adding the application query and its real SQLite adapter, the REST assertions passed and the test reached the missing keyboard destination. The completed browser story exercises 27 comments inserted with reverse fixture order, tied timestamps and IDs beyond JavaScript's safe integer range. It compares each returned ID, body, timestamp and author. The first comment contains a line break and literal angle-bracket text. The scenario also covers a closed PR, an empty review, a second repository with the same local PR ID, revocation and restoration of the individual grant, and catalog revocation. After a restart on the populated pre-index schema the original last page is readable and the SQLite query plan uses the scoped index. [Acceptance fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewConversationJourney.java).

Desktop and mobile Chromium exercise opening the conversation, following its next link, Back and reload. Frontend regressions cover late responses, malformed and reordered pages, oversized cursor values, cross-collection links and canonical hashes. The application boundary rejects an incorrect page scope and dependency failures on repeated subscriptions. [Frontend contract tests](../../graphical-web-frontend/src/app/review-conversation.test.js), [navigation race](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js) and [application probes](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/PullRequestReadBoundarySteps.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb048AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqPr002AcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb048AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused reactor passed 29 cases, including 26 architecture checks. Vitest passed 337 tests across 33 files. Structurizr exported the revised C4 workspace. [Component views](../c4/workspace.dsl).

The final Maven reactor passed 27 projects in 05:44 min. The reactor log and 192 Surefire XML reports agree on 439 executed Java tests, including 245 acceptance cases, with zero failures and errors.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-conversation-red.log` | `9f9ce11965110011761fe5d44f68347c00bbf41eb148d722c76f4351b0d8c399` |
| `magrathea-conversation-api.log` | `e1080936941994c98fe564a8dc0628b8162bd7d5d98b924d22e6adc82f5f2e51` |
| `magrathea-conversation-upgrade.log` | `173eafb57a94a29e3d2297e84387746610b5f93ad761a6f024d1507d098141c4` |
| `magrathea-conversation-frontend-final.log` | `e6ef394e34c0d038540fea9e70988233acbf64c98af97026713a1ffdd0bef2ad` |
| `magrathea-conversation-reactor.log` | `bc038132c28091a54e5e49b563b5b078195f2af90fb47d2c464cbc46472118a9` |

The acceptance fixture supplies existing PRs, grants and comments. At the time of this read increment, creating reviews or posting from the browser, inline discussion threads, diff inspection, approvals and checks were outstanding. The roadmap records the outstanding aggregate lifecycle decision before new review mutations. [Collaboration scope](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

At the time of this read-only increment the comment command checked lifecycle and permission before opening a separate append connection. The subsequent [transactional comment increment](pull-request-comment-admission.md) closes that gap at the Code Review store. [Existing command](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/AddPullRequestCommentUseCase.java) and [SQLite append](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

The subsequent development browser increment permits an authorized operator to post to an open review and retry an uncertain submission. [Submission evidence](development-review-comment-submission.md).

## Retry the same conversation page

`REQ-WEB-112` is `implemented-and-validated` in the no-login development web. Code Review owns the review and comment identities, the current individual view grant and the authorized conversation query. Namespace Catalog supplies current repository access through the existing bootstrap translation. The existing SQLite current-state repository recognizes busy and locked results at the reads and admission used by this query. The application reports a temporary read failure and the HTTP adapter maps it to the public `review-read-unavailable` problem with HTTP 503.

The browser keeps the current review and cursor in the address. **Try again** reloads the review detail, follows the current conversation relation and reads the same page. The pending and failed views remove the earlier comments, pagination and composer. The conversation panel shows the read outcome. Repository navigation remains available according to its advertised links. Keyboard focus returns to the conversation after successful retry. A denied retry removes the retry action and conceals the comment data.

- The governed-repository RED returned HTTP 500 when the fixture held an exclusive SQLite lock during the authorized continuation. A second RED showed that the shared navigation marked unrequested sections as unavailable. The final GREEN passed one scenario and nine executions. It recovered both original 64-bit comment IDs, exercised the open review's reviewer admission under a competing write reservation and verified a 403 after revocation. Backend RED log SHA-256 `7d0762359949158a9fc6d82d6497d56de915e6118dec2ff166efb3a5da0fcfb1`. Navigation RED log SHA-256 `5d9d0f437c45f3bc258691dd7a8651bce3e79b4c1cd91e537799265de3f53c72`. Final GREEN log SHA-256 `b65a924b6a2380fd5aec97146a58abbee8898e53749de5ce090819d0073aad62`.
- Vitest passed 385 tests in 41 files. Maven validated the emitted icon inventory and path policy. Test log SHA-256 `98a8d1e1d3a91a8ff24e55dcf06ed61e7793f46c66d4cec5925821011b522575`.
- The executable JAR contains all 20 built frontend resources byte-for-byte. After creating an open sample PR and 26 comments through the web API, Chromium 151.0.7922.34 on Java 21.0.11 verified recovery of the same last comment, editor and keyboard focus at 1440 and 390 pixels. Archive SHA-256 `c0513c02fd95a99b2b1711ef947ff62685175bcd465835cb8ea70a3185bf0ed7`. Runtime log SHA-256 `cb11f998212d0ae19492a38786d2ba64f8d3848d5b1c23fc170a806385d55182`. [Desktop](pull-request-conversation/conversation-retry-desktop.png), [Mobile](pull-request-conversation/conversation-retry-mobile.png).
- Structurizr exported the current C4 model with the browser-to-Web-Experience relation for typed conversation retry. Workspace JSON SHA-256 `bb9a7c716cffd05a6b73cac4884690d65fce86f780406a55816034dc09672c9b`. [C4 source](../c4/workspace.dsl).
- The final focused reactor passed all 27 modules and 55 executed acceptance cases in nine suites, including 47 architecture cases and all 61 steps of the stable Group grant migration story. The first source snapshot lacked Git history, so the migration scenario could not read its immutable promotion document. The successful snapshot used the local repository's Git objects in read-only mode. Initial log SHA-256 `d87c18176b8174bf0d0af79a74c43518955fd1866a66928e90103307888eb1a4`. Final log SHA-256 `d03ed7c4e402163f6a95534e84dc4b17b8952a06308ba31d1eb8467448d5f7c5`.
- The unfiltered reactor started after the preceding Files changed verification passed. It reported failures in the Git fixture and Chromium while the system temporary filesystem was exhausted, including explicit `No space left on device` errors. The run was stopped after reporting those errors. A shared unfiltered rerun uses disk-backed temporary storage and covers this increment and the subsequent review reads. Interrupted log SHA-256 `05ee08b1bf03c09cd2da7e38067d2139de541d91ab2ea2528e659162002dd289`.

The standalone runtime evidence covers the no-login development installation and the selected conversation. Additional collaboration surfaces remain open in ORV-066.

The Code Review change uses the existing [repository failure](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ReviewStoreBusy.java), [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [query service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [reviewer admission](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/Reviewers.java) and [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java). Web Experience uses the [problem parser](../../graphical-web-frontend/src/app/repository-read-problem.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [conversation panel](../../graphical-web-frontend/src/app/views/review-conversation.js) and [repository navigation](../../graphical-web-frontend/src/app/views/repositories.js).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb112AcceptanceTest,ReqWeb048AcceptanceTest,ReqWeb049AcceptanceTest,ReqWeb063AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb111AcceptanceTest,ReqWeb056AcceptanceTest,ReqArch001AcceptanceTest,ReqSqlite013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
git diff --check
```

## Find an unexpected conversation error in the server log

**Error reference** can appear when the selected comment page or the prerequisite review detail fails unexpectedly. Copy it and find the matching `instance=` in the server log. The earlier comments and actions clear. **Try again** reads the prerequisite review again, follows its current conversation relation and preserves the exact cursor. A newly denied prerequisite clears the reference without making a comment-page request.

The browser reuses the validated internal problem reference and shared copy control from the review detail and collection. The failure can come from either authorized read. Code Review owns the review view grant and the comment page, and Namespace Catalog supplies current repository admission. The logs use the existing Web Experience failure record.

`REQ-WEB-121` is implemented-and-validated. The RED case observed a real 500 on the comment continuation and no reference. The promoted-source Cucumber run passed one scenario and eight steps. It correlated each failure to its own log record, restored the exact 64-bit cursor and original comment IDs, restored keyboard focus and verified current denial before any comment read. The selected reactor passed 53 acceptance cases across 27 modules. The frontend build and 386 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb121AcceptanceTest,ReqWeb120AcceptanceTest,ReqWeb119AcceptanceTest,ReqWeb112AcceptanceTest,ReqWeb113AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The selected reactor log SHA-256 is `fe03ca974979d10c27a7ec7b7b80fb02fc3a907f21746b1b7688c9ffea26b55e`. The direct check after promoting the Gherkin status has SHA-256 `73ee20f922bd46b39efb49277837661f77b728f57634f6554e28e2c70955ef69`.

The Java 21.0.11 executable JAR embeds all 20 frontend resources byte-for-byte. Chromium 151.0.7922.34 verified the reference, keyboard copy and recovery of the same second comment page at 1440 and 390 pixels. Archive SHA-256 `ff42bf6223c65584522c5dbe7d24921a6bee3c6af5cafbd04aeda0481a52cced`. Runtime log SHA-256 `807b64691f2425c3286b2fbad33a29e33b824058c39547d221ddd7b6a1559eb1`. [Desktop](pull-request-conversation/error-reference-desktop.png), [mobile](pull-request-conversation/error-reference-mobile.png).

[Canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewConversationJourney.java), [router](../../graphical-web-frontend/src/app/router.js), [conversation view](../../graphical-web-frontend/src/app/views/review-conversation.js) and [shared control](../../graphical-web-frontend/src/app/views/shell-components.js).

The unfiltered reactor through `REQ-WEB-121` passed all 27 modules in 25 minutes 47 seconds. It executed 568 Java tests, including 356 acceptance cases, with zero failures or errors. JVM and Chromium temporary files used the project volume because `/tmp` was full. Log SHA-256 `78950ae14e5925b419108dd2d9a6f081f367da97d1f45840f0b4763ffa2196f6`.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" verify
```
