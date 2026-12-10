# Navigate the views of one pull request

In the no-login development web, open a pull request and use **Overview**, **Conversation**, **Commits**, **Checks** or **Files changed**. Each destination keeps the same review title, source and target branches, and lifecycle state. The selected view has one current-page marker. Back, Forward and reload reopen the selected address, including a continued page. Choosing a view in the shared navigation starts at its first page. Open **Overview** for review status, actions and the recorded comparison link. Checks joined the workspace after the original four-view verification recorded here. [Recorded checks](review-checks.md).

The review-level grouping follows the familiar GitHub Conversation, Commits and Files changed destinations. Magrathea presents its own Overview and original visual design. The mobile presentation uses two columns with targets at least 44 CSS pixels high. [GitHub pull-request navigation](https://docs.github.com/en/pull-requests/reference/pull-requests#working-with-pull-requests).

## Ownership and access

Web Experience owns the request-scoped navigation projection and canonical browser locations. The repository UUID and local review ID identify the current view. The router refreshes the matching individual detail before projecting the header or following the selected relation. The projection validates the advertised conversation, commit and file relations against the current review. The original `/reviews/{review}/conversation` browser address and continued cursor resolve to the same shared review context.

Code Review authorizes the individual detail and the selected resource with current repository admission from Namespace Catalog. Git Repository supplies the recorded file and commit observations. A missing conversation triggers a fresh individual detail read. A valid detail allows the browser to show the navigation with a conversation unavailable message. A withdrawn individual view or repository read grant clears the shared identity, links and comment controls, including when the detail was authorized earlier in the request sequence. An absent child relation omits its navigation link. The view model is transient. The existing Code Review repository remains authoritative for the stored review and grants.

## Verification

The initial RED opened an authorized review and found its shared navigation absent. The focused reactor passed 54 Cucumber cases, including the recorded diff, commit, conversation and dedicated review regressions. The new story uses a real review with two file pages. It activates the destinations by keyboard, checks the title and active link at each address, traverses browser history and reloads, and checks the navigation on a missing comment cursor. Its final step holds the conversation request after the authorized detail settles and withdraws the individual view grant or the repository read grant in two trials. The denied browser clears the shared review content in both cases. Vitest passed 417 cases in 45 files, including malformed, missing and wrong-review relation checks and continued-page markers.

The final executable JAR with SHA-256 `b054b579d0d8bffc35dfa164bf1f26b8cc102bec088d6ba1b9e2f6dd2734a12c` embeds all 20 frontend resources byte for byte. The isolated installation received the target and source via Git over SSH. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels used the same four views, verified the active marker and link dimensions, and restored the second file page with Back and reload. A missing conversation cursor retained the admitted review navigation. A second JVM reopened the review and the same selected file window. [Desktop screenshot](review-workspace-navigation/desktop.png), [mobile screenshot](review-workspace-navigation/mobile.png).

Structurizr exported the updated workspace and its navigation sequence. The existing hosted theme produced an end-of-life warning and its availability remains `stale`.

One reactor attempt passed the workspace journey and interrupted setup for the recorded-commit regression. JGit's detached maintenance removed `gc.log.lock` while the fixture was normalizing permissions in the temporary repository. The fixture's direct fetches now wait for their maintenance, using an in-memory JGit setting before the same permissions and behavior checks. The targeted rerun passed both scenarios.

The final Maven reactor passed all 27 modules. It executed 67 selected Cucumber cases across 19 runners, including 49 architecture cases and the revised navigation and access scenario.

```sh
run=$(cat target/web160-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb160AcceptanceTest,ReqWeb159AcceptanceTest,ReqWeb158AcceptanceTest,ReqWeb056AcceptanceTest,ReqWeb048AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb159AcceptanceTest,ReqWeb160AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web160-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `e9f916b9ba1aceb5d034d907e7a0f0dc105a83aa2916e8dcc1da3e9286e339e7` |
| `focused.log` | `f3444559a3b47ff41150bab5dc61c89a5951e9817b9ba088d07149f31b8d54f4` |
| `fixture-race-reactor.log` | `dce5089b3df9b2b11c7906511dfabbf06f7d0af84c27973dff218a19e37cb496` |
| `final-reactor.log` | `ac1883b34f41570baec3c09b1b3e2e2dd0291db910bbc6f5f59c3d962418b337` |
| `fixture-check.log` | `8bf52fa1ab8e03406fc3396aa827556ff04dea34087d592f3c3fbfbc54cba364` |
| `frontend.log` | `d8f55433e7449c6701187f8cc234aa84634e359655f4ef47ee47939951810568` |
| `package/run.log` | `c194989300ae85706f98368952f557aa4062786988c8159fe2810d4a7db85f76` |
| `feature-inventory.log` | `379529ad4c33f6b0b82d878b836e26682ba904e0b7494c98de6cec024b3bf544` |
| `c4-json/workspace.json` | `d3c7d1a98849eefa8dbf3da44659eba6eb0fb6f8c6be9a2a4e650148ee51b62f` |

## Implementation paths

- [Navigation projection](../../graphical-web-frontend/src/app/review-workspace.js), [canonical addresses](../../graphical-web-frontend/src/app/route-codec.js) and [current denial handling](../../graphical-web-frontend/src/app/router.js).
- [Shared header and navigation](../../graphical-web-frontend/src/app/views/repositories.js), [conversation content](../../graphical-web-frontend/src/app/views/review-conversation.js), [recorded diff](../../graphical-web-frontend/src/app/views/review-files.js) and [responsive targets](../../graphical-web-frontend/style.css).
- [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb160AcceptanceTest.java), [real browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewNavigationJourney.java) and [navigation projection tests](../../graphical-web-frontend/src/app/review-workspace.test.js).
