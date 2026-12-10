# Submit a review comment in the development web

**REQ-WEB-049 is implemented-and-validated for the acknowledged single-operator open installation.** Open an existing viewable pull request, choose **Conversation**, enter a comment and choose **Comment**. The browser opens the page containing the stored author, time and text. A closed review remains readable under its view grant. The bearer and OIDC postures do not expose this development write. The acceptance fixture seeds the review and individual grant. The subsequent opening flow creates a review and grants its author individual visibility on an already enabled repository. [Opening evidence](review-opening.md). [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

## Ownership and admission

The application command identifies the operation with a stable repository UUID, an exact local review ID, the authenticated principal, and a client-generated UUID. The only JSON field is the comment body, limited to 4096 UTF-16 code units. The transport takes the principal from the open runtime and accepts one canonical UUID in the Idempotency-Key header. The browser follows the add-comment relation from the scoped review detail. The advertised action can become stale before submission. [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java) and [open runtime composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java).

Namespace Catalog resolves the stable identity and evaluates its existing current direct or inherited repository-read decision under a SQLite writer reservation. It holds that reservation through one synchronous storage operation on its bounded scheduler. Code Review then reserves its own writer and checks the individual review grant. For a fresh key it restores the aggregate and checks whether the lifecycle accepts new comments. The lock order is catalog followed by review. Only Code Review persists data in this operation. Closing the connections releases both reservations, including on exceptions. A competing catalog writer may wait while the review database is busy. [Catalog application contract](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RepositoryReadAdmission.java), [catalog adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) and [Code Review application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/SubmitReviewComment.java).

The existing comment table owns the immutable authored text and timestamp. The new exact-result table maps the scoped submission key to that comment and the previous conversation cursor. Both rows commit together. Existing comments require no backfill. A retry by a currently authorized reader returns the original receipt, even after closure. A new key on a closed review or a changed body under a used key returns 409. Revoking the individual grant returns 403 and repository revocation returns a concealed 404, including on replay. A new intentional submission can reuse the same text with a fresh key. [Code Review storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).

The client retains the pending key for the same destination and body until it receives a matching receipt. During an uncertain delivery the editor keeps the draft and offers a retry. Keys and drafts in the client are in memory. A full browser reload starts a new client. Stored comments and server-side replay with the original key survive application restart. [HTTP client](../../graphical-web-frontend/src/app/hal-client.js), [receipt validation](../../graphical-web-frontend/src/app/review-conversation.js), [router](../../graphical-web-frontend/src/app/router.js) and [editor](../../graphical-web-frontend/src/app/views/review-conversation.js).

## Executable evidence

| Exercise | Observed result |
| --- | --- |
| Original application after repository creation in a clean Chromium session | The open review had its individual grant but lacked a comment submission link. The story failed before any change to production behavior. |
| Concurrent identical HTTP requests | Both return the same ID, author, timestamp, body and cursor. SQLite contains one comment. A conflicting body, client-supplied author, blank or oversized body, malformed key and foreign origin each leave the row count unchanged. |
| Desktop and mobile Chromium | Each intentional submission of the same literal multiline text adds one comment. Mobile discards a successful response, keeps the draft, retries with the same UUID and displays the stored entry. Markup is rendered as text. |
| Restart and denial | A new application context returns the same recorded receipt. Closure prevents a new append and removes the affordance. Revoked review access denies both a fresh key and a replay. |
| Review writer held first | An independent SQLite writer delays the HTTP submission. A second catalog writer cannot obtain a reservation until Code Review can finish. The submission then commits and both databases release their reservations. |
| Catalog writer holds an uncommitted revocation | The concurrent HTTP retry stays pending. Rollback yields the prior receipt. Commit conceals it. A fresh connection observes the same stored count. |

The first full reactor detected that the HTTP adapter imported persistence refusal types. The keyed storage boundary now translates them into Code Review application outcomes. The HTTP adapter consumes those outcomes, and the existing architectural dependency rule remains intact.

The lifecycle rule is shared by the aggregate and the read projection. An isolated JavaSpec run retained the prior authored aggregate specification (SHA-256 `85dc22481226884a7e91826e7b13a2a338b6c26cfdc036e96917f8dfafc9dfdd`) and regenerated its test support with constructor preservation. The new run report has SHA-256 `1f8923ff5f4b0611c309f0e65fbfed7e43277b5cb8c58fe23676877c75bae649`. [Earlier sealed trajectory](pull-request-comment-admission/trajectory.json).

The focused run executed one scenario with eleven reported steps, including the Cucumber hook. Frontend checks reject empty or foreign submission links and mismatched receipts. The aggregate passes all 12 JavaSpec examples, including the comment policy for every lifecycle state. [Cucumber journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommentSubmissionJourney.java), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb049AcceptanceTest.java) and [frontend tests](../../graphical-web-frontend/src/app/review-conversation.test.js).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb049AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-submit-comment-c4
```

## Verification results

The full Maven reactor passed 27 projects in 05:41 min. The log and 195 Surefire XML files agree on 450 executed Java tests, including 252 acceptance cases, with zero failures or errors. The frontend passed 339 tests in 33 files. Structurizr exported all six interactions of the comment view.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-submit-comment-red-live.log` | `7fa7effe1cccca904ddc50af2a4e40d634ff42b1959d4388e3497554962bd4cf` |
| `magrathea-submit-comment-reservation.log` | `12fbdf46f01b33362881401e92ff9c770605a78ee71bc0dc188ad821bfca9526` |
| `magrathea-submit-comment-architecture.log` | `c0eb2a644565cf34a5eb7fe350e88a982b8334967e1824648fe7bb803274000c` |
| `magrathea-submit-comment-final-reactor.log` | `589c1360c7132e816fc8084957dc99e6f9e7e9e4f5a705f40a76bb6e167cb9f3` |
| `magrathea-submit-comment-ui.log` | `3ee9569366a7ad08efc0f4ec8534c49ba548cc4169d3cba8838a7c16d7170a39` |
