# Comment on a changed line in a development pull request

REQ-WEB-052 delivers single-line comments on the diff captured when a pull request opens. In the no-login development web, open a PR, expand **Files changed**, choose **Comment** on an added or removed line, and submit. **Conversation** retains the comment with its author, time, path, side and number. The development operator needs current repository access and an individual review grant. An open PR admits new comments. A viewable closed PR retains its discussion.

Choose **Try again** in **Files changed** to recover the current inline page after a temporary Git outage. [Recovery evidence](#recover-the-recorded-comparison). For reviews with more changed paths, the subsequent file-page story adds **Next files** with its own inline comment page. [Recorded file pages](recorded-review-file-pages.md).

The route from a PR to its changed files and from a changed line to its comments follows GitHub's documented review flow. This UI uses a keyboard-operable disclosure within the PR and an explicit line action. GitHub uses a dedicated tab and also supports multi-line comments, replies, resolving discussions and submitting several comments in one review. Those capabilities remain outside this increment. [GitHub review workflow](https://docs.github.com/en/pull-requests/how-tos/review-pull-requests/commenting-on-a-pull-request).

The subsequent REQ-WEB-053 increment delivered replies, resolution and reopening for these line comments. [Discussion evidence](review-discussions.md).

**View changed line** now opens the stored inline comment directly from **Conversation**, including when its file and comment are on later pages. [Recorded comment locations](recorded-review-comment-location.md).

## Authority, identity and limits

- Code Review owns the pull request, the lifecycle and individual grant. The immutable line anchor is a value object identified by its six values. The opening target, effective merge base, opening source, exact Git path, side and positive line number distinguish lines even when both sides have the same number. Left numbers refer to the merge base. Right numbers refer to the opening source.
- Git Repository owns commits and file contents. A Git comparison application port accepts the repository UUID and commit pair. A bootstrap translator numbers patch lines using hunk headers and reports the actual merge base. The comparison is bounded to 32 changed paths with an aggregate patch budget of 128 KiB, a 64 KiB blob limit and 4,096 displayed patch records. A path whose bytes cannot be reproduced does not offer line actions. Binary files, over-limit patches, mode-only changes and Git links have no text-line coordinates.
- The diff and its numbered lines are read projections. The browser follows only the advertised resource for the active review. The server admits writes only on an observed changed line. It rechecks current grants on fresh writes and keyed replays. An exact replay can return its saved receipt after closure. A new write also checks the aggregate lifecycle under the same SQLite write reservation as the comment.
- Namespace Catalog holds the repository-read reservation across the bounded operation. Code Review commits the comment, its optional position and the exact-result key in one transaction. The position is current-state data keyed by the stored comment identity. Earlier unanchored comments keep their original JSON shape. Inline pages use a scoped, indexed cursor and return up to 25 comments. The ordinary conversation includes both kinds of comment.
- Comments retain their recorded anchors as branches move. If their Git objects become unavailable the ordinary conversation still contains the recorded anchor. The recorded files route and comment submission are exposed in the explicitly configured single-operator development posture.

[Domain value](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/ReviewLineAnchor.java), [Code Review application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [Git port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [diff translator](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java), [transaction](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [position storage](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteInlineReviewComments.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java) and [browser view](../../graphical-web-frontend/src/app/views/review-files.js).

## Behavioral evidence

The first Chromium run opened a real review and failed when the detail lacked its scoped files action. JavaSpec first generated the value skeleton from the authored spec. The next two examples failed on invalid commit and path inputs before constructor validation made all three pass. The sealed trajectory records source, spec, plan, generator and run hashes. [Canonical Cucumber story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [JavaSpec examples](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/ReviewLineAnchorSpec.java) and [sealed trajectory](inline-review-comments/trajectory.json).

In the final story the opening branches have different commits and identical final trees. Git must use their earlier common ancestor to show the README deletion and addition. Desktop Chromium submits on the right side, loses the successful response and retries the same key. The ordinary conversation contains exactly one attributed comment. After both branch tips change and the service restarts, mobile Chromium finds the original note only on the original right-hand line. The test adds 25 left-side comments, reads both pages in the browser and checks their order and cursor. Further assertions cover coordinate conflicts, wrong positions, exact replay after closure, refusal of fresh closed-review submissions and denial after individual grant revocation. The final row count stays at 26. [Browser and HTTP assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/InlineReviewJourney.java).

The architecture suite detected an HTTP dependency on the domain position. The corrected adapter depends on the Code Review application protocol. Its existing architecture check then passed with all 26 architecture cases, alongside the 14-step inline review journey (including the lifecycle hook).

The first full reactor had one failure in REQ-WEB-038. Chromium timed out loading the initial development home page before the file-history fixture ran. The same test passed in isolation without code changes. The initial failure and rerun logs are retained separately. The cause of that timeout is unconfirmed.

## Verification commands

Run the browser commands with CHROME_BIN pointing to an installed Chromium executable. The recorded runs used the following commands from the project root.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb052AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb038AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl -format json -output /tmp/magrathea-inline-pr-c4
git diff --check
```

## Recover the recorded comparison

`REQ-WEB-111` is `implemented-and-validated` in the no-login development web. Code Review owns the recorded review commits, its inline comment cursor and the current individual grant. Git Repository owns the read of the recorded comparison. The existing Code Review response identifies temporary Git storage unavailability with the public `review-storage-unavailable` problem and HTTP 503.

Web Experience binds **Try again** to the failed request's inline cursor and active review. The pending and failed states replace the earlier diff, comments and editing actions. The browser restores keyboard focus to the retry control when the preceding action had focus. A successful retry restores the same comment page. Revocation before retry clears the selected review after the new admission decision. The unavailable review receives keyboard focus.

- The initial Cucumber RED received the real 503 from a temporary outage in the disposable hosted Git repository. The frontend offered no explicit retry for the requested inline page. Log SHA-256 `d6e8419fbc0b6dd31055947f02edc88ef6862c8ca02f2d1d1ebe1ff16c385777`.
- The isolated GREEN passed one scenario and 13 executions. It seeds 26 comments through the real write boundary, moves both refs, triggers an outage on the continued page and verifies both recovered line and comment ID. A subsequent first-page retry after revocation receives 403. Log SHA-256 `8066884dff0e9acc0becb2894c4e0f907e7af8f370562079356c68019a50a564`.
- The frontend passed 385 tests in 41 files and the production build passed the asset and path checks. Test log SHA-256 `590ee6a4840ff1cf9924acb9a82b5667326aed4a633556e0f1a3734564ddac04`. Build log SHA-256 `a63eb32ec4db499db7336a4f14bfac3e48b3077205c0edc4734486a50a16ac6b`.
- The focused Maven reactor passed all 27 modules and 53 cases in seven suites, including 47 architecture cases. It ran in a source snapshot beside the project. The changed sources, Java glue and canonical features match the working files. Log SHA-256 `629bf565bcbee0f89c4435b124827f45f95043fc3786c1c28657c398cfb771c4`.
- The standard Maven JAR contains the 20 verified frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34, desktop and mobile without login verified a real Git outage, keyboard focus on **Try again**, and recovery of the exact cursor. Archive SHA-256 `5d77c5cba1a36f0331b28b2f14fc1421917d00eb2292c32dc636504132ccb6e8`. Runtime log SHA-256 `77476b5eaca54a3864b6dabc4950573776a6f72fb89eedfbd1e4b8648500a75f`. [Desktop](inline-review-comments/files-retry-desktop.png), [Mobile](inline-review-comments/files-retry-mobile.png).
- The unfiltered REQ-WEB-111 reactor passed all 27 modules in 19 minutes 59 seconds. Maven reported 558 executed Java tests in 265 suites, including 346 acceptance cases, with zero failures or errors. Log SHA-256 `dec7d2dffc67b460cc8f3aa85f08a284856739ef334f35db6f547b4fe4058a57`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb111AcceptanceTest,ReqWeb052AcceptanceTest,ReqWeb053AcceptanceTest,ReqWeb050AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
```

## Verification results

The full reactor passed 27 Maven projects in 06:23 min. Its log and 200 Surefire XML suites agree on 463 executed Java tests, including 259 acceptance cases, with zero failures or errors. The frontend passed 344 tests in 35 files. Structurizr exported the eight interactions in RecordedReviewFiles. The feature inventory contains 189 unique requirements, 2,509 source steps and 305 expanded cases.

| Local evidence | SHA-256 |
| --- | --- |
| magrathea-inline-pr-red.log | `f6cedfa85d12bde7bdc7a172416f4f8644d715d9b889df3a4f94de872508ee4f` |
| magrathea-inline-pr-architecture.log | `813186ee48b640d865574fc14ab36ef6b83c113b5f9da21650e4ba89918794c6` |
| magrathea-inline-pr-ui-final.log | `25d1bba70da3ebd7678696090a6b592f5ba5da5f15930d0add484f1bd5fdd033` |
| magrathea-inline-pr-reactor.log | `d633b747b5d31f227da2b3ba8dbb2dc68736421d659380dbf4a7bf069148b481` |
| magrathea-inline-pr-file-history.log | `53a66d474d74d5a5476b700cc8d89718e186c358cb8ec196b42baff015880645` |
| magrathea-inline-pr-reactor-final.log | `06b87f0bdecb85fe974670afa1e7e97f170cc01f8b7bc7251357452e83f3b546` |
| magrathea-inline-pr-c4.log | `d0ccde39f979450b563e49d2b3bae8e4eb08f39bb1b61af57badc1d0792170d9` |

## Find an unexpected changed-files error in the server log

When an unexpected read fails, **Files changed** replaces the affected diff, inline comments and comment editor with **Try again** and a copyable **Error reference**. The reference matches one `instance=` record in the server log. Closing and reopening **Files changed** keeps the failed page selected. Retry requests the original recorded comparison and comment cursor under current access, then returns keyboard focus to the results. If the individual grant has been revoked, the denied read removes the entire review and its log reference at the current address.

Code Review owns the recorded comparison, bounded inline comment page and individual review grant. Namespace Catalog supplies repository admission, and Git serves the recorded objects. The view uses the already validated problem instance and the current **Files changed** application relation. [Evidence view](../../graphical-web-frontend/src/app/views/review-files.js), [canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/InlineReviewJourney.java).

`REQ-WEB-127` is `implemented-and-validated`. The RED temporarily renamed the line-anchor table in an isolated SQLite installation. The exact continuation returned HTTP 500 and the baseline lacked an operator reference. The GREEN passed 13 executions and verified the second inline page after both branches moved, keyboard focus, and denial during a later first-page retry. RED SHA-256 `437f4c95c4b10c683f71b8516465765695113ccd5572e405a46b91015342da0e`. GREEN SHA-256 `00ba0c9500b5627fa0171881f2d44e9a300f422ee407ebfb9ecd75575cad41c9`.

The packaged application on Java 21.0.11 and Chromium 151.0.7922.34 verified the copied log reference and exact continuation at 1440 and 390 pixels. All 20 built frontend resources match the contents of the executable JAR. Archive SHA-256 `2c82e807c10ffd44a24826ca6d02d763f6164ed14376529426205aed1a2575d2`. Browser log SHA-256 `521281a08de2f014348420a301c693938b1c333fc84fec73f63c66dcc682b4be`. [Desktop](inline-review-comments/error-reference-desktop.png) and [mobile](inline-review-comments/error-reference-mobile.png).

The guarded frontend build and 386 tests across 41 files passed. Test log SHA-256 `8f195725a5dd0db1fe47adc9f5d9d904627a3b4122d2758feab2704b283f4cb9`. Build log SHA-256 `9f573cd48d11024e69c0ab92a01994bfa9efab96301e2fae6999aa80752ef8dc`. The C4 workspace exported as JSON with SHA-256 `b5ed50945259bfa8504c94837e24c614d84ec79d4b3134842649f2b19831b984`. [C4 source](../c4/workspace.dsl).

The affected Maven reactor passed all 27 modules with 59 acceptance cases, including 47 architecture cases. Both new scenarios ran from the promoted Gherkin source. The reactor log SHA-256 is `b8dc0d2a594ee9a2eb0b69a886525608ffce02ba1900a3f0d9d248fe692b2e1f`.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb126AcceptanceTest,ReqWeb127AcceptanceTest,ReqWeb115AcceptanceTest,ReqWeb111AcceptanceTest,ReqWeb053AcceptanceTest,ReqWeb052AcceptanceTest,ReqWeb125AcceptanceTest,ReqWeb124AcceptanceTest,ReqWeb122AcceptanceTest,ReqWeb123AcceptanceTest,ReqWeb121AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```

## Conceal the review after a denied files read

The ORV-066 follow-up found that a real HTTP 403 on a retry in **Files changed** cleared the diff while the mounted workspace continued to display the review and its actions. The updated `REQ-WEB-127` reproduced that behavior with a revoked individual view grant on the disposable SQLite store.

Code Review owns the individual view grant and recorded comparison. Namespace Catalog contributes the current repository admission and Git Repository reads the recorded objects. Web Experience treats the selected detail as a temporary projection identified by the active repository and review. A denial invalidates that projection only while the same page generation, route and detail snapshot own the response. This uses the existing denial transition for review reads.

The retry retains focus within the pending Files changed panel. On success, focus returns to the scoped result or retry control. On a current denial, the entire review disappears and its unavailable state receives focus if it still owns the keyboard interaction. The location and browser history stay the same.

The focused `REQ-WEB-111` and `REQ-WEB-127` reruns passed 13 steps each. They cover denial after the Git outage and after an unexpected SQLite failure. The initial `REQ-WEB-127` RED passed 12 steps before failing on the retained workspace. RED log SHA-256 `79f48455ebd254d758ec22440caad6e41ab4993d28184bcb890dd3a81271dede`. GREEN log SHA-256 values `859930a2e94a795a32975dc56bdbde0b64d77703f8778bbad09b671d60d6e979` and `483031702ed6eef92d8ac0ae1dc9945c2814a3db50e7a3bb12f1566138629e13`.

[Collaboration acceptance and commands](repository-read-recovery.md#check-collaboration-recovery-in-the-packaged-development-web).
