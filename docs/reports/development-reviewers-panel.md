# Request a review from the development pull request

Open the protected pull request in the no-login web and find **Reviewers**. On desktop the panel sits beside the review. On a phone it appears immediately below the title and branch information. The panel lists the external subject and its provider. **Remove** withdraws that person's request for this PR.

## Prepare a reviewer

Stop the development listener. From the installation owner's shell, enroll the exact issuer and subject and grant the principal read access to the target repository. Supply the repository UUID from the PR URL. Keep the returned reviewer ID if the provider uses an opaque subject.

```sh
jar=bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
export MAGRATHEA_DEV_DATA_DIRECTORY="$(realpath ../magrathea-review-lab)"
reviewer=$(java -jar "$jar" oidc-binding enable --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" \
  --issuer "$issuer" --subject "$subject")
java -jar "$jar" reviewer-access allow-read --data-dir "$MAGRATHEA_DEV_DATA_DIRECTORY" \
  --repository "$repo" --principal "$reviewer"
bash scripts/dev-web.sh --acknowledge-single-operator
```

Choose **Request a reviewer**, enter the exact external subject or canonical reviewer ID and choose **Find reviewer**. An eligible match shows the provider. Choose **Request** to save the assignment. A new browser session reads it from the installation. A search with too many matching bindings can be narrowed by exact issuer. The panel shows up to 20 assignments per page. **Next reviewers** continues after the last displayed ID.

The external reviewer can now inspect the diff and approve its exact revisions using the separate OIDC listener. Withdrawing a request preserves earlier evidence. To repeat the whole development test without enrolling a real person, run the Cucumber scenario below. It provisions its own installation, HTTPS issuer, tokens and browsers. [Inspect, approve and merge the sample](assigned-pull-request-review.md).

## Authority and consistency

Code Review owns the existing current assignment keyed by stable repository ID, PR ID and immutable reviewer ID. The web operator must have current catalog access to the ready governed repository, individual PR view and repository review permission on an open review. The detail advertises the panel only after these checks. Every list, search and mutation repeats admission. On a new assignment, Identity and Access must still recognize an active external binding and Namespace Catalog must still authorize the candidate to read the repository. Catalog uses its normal direct and inherited read decision. The application holds catalog admission through the PR transaction. Repeated requests and removals converge on one stored state. The CLI and the browser share the same assignment rows and SQL mutations. [Code Review application](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/Reviewers.java), [SQLite assignments](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [catalog admission](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java).

The checked binding store supplies display labels. An installation with no binding store has an empty candidate search. Missing labels for an existing assignment fall back to the principal ID. Search reads a maximum of 21 matching bindings to detect whether the issuer is needed. The ordinary open listener holds the installation lock and keeps enrollment and repository grant administration on the stopped-service boundary. Requesting a review issues no token and contributes no approval. [Binding directory](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalReviewerDirectory.java), [composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenReviewersConfiguration.java), [HTTP translation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewersHttp.java).

## Interaction compared with GitHub

Both workflows start on the PR and keep requested reviewers visible in a **Reviewers** sidebar. GitHub offers usernames and teams. Magrathea's development web searches a previously enrolled subject or reviewer ID. The operator can disambiguate a subject by provider, see an existing request after reload and withdraw it in the same panel. The external reviewer's diff and approval still use the OIDC API. Browser-based review submission, invitations, team review requests and notification delivery remain outside this increment. [GitHub's review request flow](https://docs.github.com/en/pull-requests/how-tos/create-pull-requests/requesting-a-pull-request-review), [panel view](../../graphical-web-frontend/src/app/views/reviewers.js).

The packaged development sample shows one requested reviewer beside the PR at 1440 × 900 and above the merge requirements at 390 × 844. [Desktop screenshot](development-review-sample/reviewers-desktop.png), [mobile screenshot](development-review-sample/reviewers-mobile.png).

## Verification

The initial Cucumber run failed because the open review advertised no reviewers resource. The production browser story now tests a same-subject identity from another provider without catalog access, reload, duplicate requests, withdrawal of the recipient's read permission, withdrawal of the operator's review permission, sibling PR isolation, OIDC admission after assignment and denial after removal. An additional sequence tests issuer disambiguation and reads 21 assignments across two real pages, with neither gaps nor duplicates. Frontend checks cover cross-origin and wrong-review links, mismatched response identities, incomplete candidate data and invalid continuations. [Gherkin](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/AssignedReviewSteps.java), [Chromium interactions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewerPanelBrowser.java).

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb063AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
```

On a temporary copy of the protected sample, the packaged application returned 404 before the external reviewer had repository read access and 403 before assignment. The operator requested the review with the desktop keyboard. After restart the external reviewer read the exact diff and approved both commit IDs. Repeating that approval left one vote. Withdrawing the request in the mobile browser made the next OIDC read return 403. The previous vote remained visible, and confirming the merge on mobile produced commit `52c60c5a5c76714e1aca6061f4c4c8eafc5f797c` with the expected two parents. Native Git verified the result with `git fsck --full`.

The same run exercised a second reviewer who inherited repository read access from the parent group. The two exact identity lookups used SQLite index searches without a temporary sort. The installation owner creates the search indexes when enabling a binding. A database created before these indexes can serve the same query, with a possible scan until the next enable operation. The focused OIDC regression run passed eight scenarios and 165 steps.

The full reactor passed all 27 modules in 9 minutes 21 seconds. The Maven log and 219 Surefire reports agree on 489 executed Java tests, including 277 acceptance cases, with zero failures and zero errors. The frontend passed 360 tests in 38 files. The reactor log SHA-256 was `43ac8b6c684f9b8c217309693aa7e6cb32287344a3ea7dfbf6c770abf95030f5`.

## Retry reviewer reads

`REQ-WEB-116` is implemented-and-validated in the single-operator development browser. If the store is temporarily busy, **Reviewers** clears the affected results and offers **Try again** in their place. The retry uses the original assignment cursor or the exact subject and issuer. It preserves the selected PR and returns keyboard focus to the recovered results when the operator activates the retry. A later edit to either search field invalidates the earlier search.

Code Review owns the existing current-state assignments and the rules for reading and managing them. Its application service translates a typed store contention outcome into the existing temporary read failure. The HTTP boundary returns `application/problem+json` with status 503 and type `urn:magrathea-git:problem:review-read-unavailable`. Each read obtains fresh admission. If management has been withdrawn, the browser reads the selected detail again. The review stays open when view permission still applies, and the server omits the reviewer relation. The browser then removes the panel and its actions.

The RED run acquired SQLite `BEGIN IMMEDIATE` and received an HTTP 500 on the assignment page. The GREEN run passed one scenario and six steps. In Chromium the busy store blocks an assignment continuation and an exact same-subject lookup narrowed by issuer. Both retry the identical request after release. The test also revokes only management while the phone-size browser shows a retry. A fresh request through the no-login listener returns 403 for the lookup while the selected detail returns 200 without its reviewer relation.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb116AcceptanceTest,ReqWeb063AcceptanceTest,ReqPr014AcceptanceTest,ReqWeb115AcceptanceTest,ReqWeb112AcceptanceTest,ReqWeb113AcceptanceTest,ReqArch001AcceptanceTest,ReqSqlite013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The affected reactor passed all 27 modules and 54 selected acceptance cases after the layout correction. The frontend build passed and 385 tests passed across 41 files. The focused reactor log SHA-256 is `9184527ccca812b0cda04cd35c8a3f776c8007744c451a86ef218559201b3344`. The preceding unfiltered run failed the attachment and TAR scenarios. The TAR log contained `SQLITE_FULL`. The fixture directories existed under the saturated `/tmp` filesystem even though the Maven user property pointed elsewhere.

The next unfiltered run passed the disk-backed temporary directory at Surefire JVM startup. The attachment and TAR scenarios passed, and all 27 modules passed with 563 executed Java tests, including 351 acceptance cases. It covered the reviewer recovery behavior before the layout correction. The Maven log SHA-256 is `31bb44cf88bb0fb2f9ae560bda1af42f608392b1da54c253748bc15e873489b1`.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" verify
```

The desktop screenshot exposed broken words in the narrow sidebar. A new check failed with the action beside the message and passed with the action on its own row. Chromium repeats that check for assignment reads and exact searches. The executable JAR embeds 20 built frontend resources byte-for-byte. A separate Java 21.0.11 and Chromium 151.0.7922.34 run seeded 21 assignments in a disposable sample store and confirmed exact assignment-page recovery and keyboard focus at 1440 and 390 pixels. Archive SHA-256 `c1dedd8500b9b39eae4175724ddcf6a802486e459e433f448f7ed4ed6d8464dd`. Runtime log SHA-256 `3e0ab6bdee7d769794ed3f18b2ea86d468fd5428a2de5c5924e97c81a85dd18f`. [Desktop](development-review-sample/reviewer-retry-desktop.png), [mobile](development-review-sample/reviewer-retry-mobile.png).

The official Gherkin parser verified 33 feature files, 260 unique requirements, 3,198 source steps and 397 concrete cases. Structurizr exported the workspace JSON. Full theme validation remains blocked by the external default theme recorded in the architecture index.

## Find an unexpected reviewer read error in the server log

An unexpected failure on an assignment page or exact reviewer search shows **Error reference** in that part of **Reviewers**. Copy it and find the matching `instance=` in the server log. **Try again** repeats the exact cursor or subject and provider search. Changing a search field clears the old search reference. A denied management retry reloads the detail and removes the panel while the admitted review remains visible.

The Web Experience view uses the shared validated internal problem reference, copy control and local guidance. Code Review retains current management and view admission. Identity and Access supplies the exact binding matches, and Namespace Catalog supplies current repository read. The operator reference is scoped to the logged failed read.

`REQ-WEB-124` is implemented-and-validated. The RED case received a real 500 on the assignment continuation and found no reference. The promoted Gherkin passed six steps. Chromium matched the actual logs from the assignment page and search, verified exact keyboard retry and focus, cleared the old search after a provider edit and rechecked management independently of review view. The selected reactor passed 54 acceptance cases on all 27 modules. The frontend build and 386 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb124AcceptanceTest,ReqWeb116AcceptanceTest,ReqWeb063AcceptanceTest,ReqWeb119AcceptanceTest,ReqWeb122AcceptanceTest,ReqWeb123AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The selected reactor log SHA-256 is `0f9daa486652a96fd6671cb5d917268067c6b1fd520c22dc4fb51777faf314e6`. The direct check from the promoted feature has SHA-256 `c67cad1a7314710fc3116f88b66c5c67107b129c9d4d98c0c68ff03099c13776`.

The Java 21.0.11 executable JAR included all 20 built frontend resources byte-for-byte. Chromium 151.0.7922.34 verified assignment-page reference, copy and restore at 1440 and 390 pixels. Archive SHA-256 `8b49839bdba41960458edaee359f0e678ba0448ee4cd0fb4a8cb6ddda1dc7e92`. Runtime log SHA-256 `c5fb75f66c01b0d79334ed7c1c5bef82c08c124e974e0f4559b82c9ef15fb7b0`. [Desktop](development-review-sample/reviewer-error-reference-desktop.png), [mobile](development-review-sample/reviewer-error-reference-mobile.png).
