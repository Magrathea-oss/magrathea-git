# Close a pull request from the development browser

Open a pull request, choose **Close pull request**, then choose **Confirm close**. The confirmation keeps both branch tips unchanged. **Cancel** restores focus to the close action. If the reply is lost, **Retry close** confirms the same review. The updated review remains readable and moves from **Open** to **Closed**.

## Ownership and consistency

Code Review owns the pull request aggregate, its repository-scoped review identity, its lifecycle and the individual view and close grants. In the acknowledged development web, a new opening records the opener’s view and close grants in the same transaction as the review and its opening receipt. Earlier reviews keep their stored grants. The action appears on a currently viewable open review with both individual grants and no pending publication.

The web handler delegates the server-resolved principal and the stable repository and review IDs to the application service. Namespace Catalog reserves current repository READ through the existing application contract. Code Review enters a SQLite writer transaction, restores the exact review and checks its individual grants and the existing merge publication. It applies the aggregate’s closure transition and commits the status. Closure changes only the current-state review row. Both Git branch tips and the current merge audit are preserved. A pending merge retains its reserved publication and a merged review retains its terminal status.

Closure uses the exact review’s current state to confirm a retry while permissions remain current. The command and immutable receipt identify the same repository and review. The browser verifies the receipt’s status, identity and recorded target ref, then reads the review again. An unreadable repository or review is concealed. A visible review with a revoked close grant refuses the command. A pending or completed merge returns a conflict. This increment covers the acknowledged single-operator development web.

## Verification

The browser story initially failed because the live detail omitted the close affordance. It now opens a review from two actual Git branches, cancels by keyboard, and tests foreign-origin, catalog, view and close denials. It drops the first successful HTTP response, confirms that the database already holds CLOSED, repeats the exact command and verifies the retained Git tip and closed collection after restart. The protected merge recovery story attempts closure with a real persisted publication awaiting completion. It receives a conflict and then recovers the original publication.

The first retry test caught a confirmation notice that the existing view refresh skipped. The closed detail now renders that notice and moves keyboard focus to it. The first packaged Firefox attempt sent `Origin: null`. The close request now supplies an explicit origin referrer policy, and the browser check verifies the exact origin header against the existing server guard. Vitest passed 406 tests in 43 files.

The verified executable JAR has SHA-256 `c7b44f35217a5739c5c44bdffa0f3cccb6d2f6c20496d8b008d00ce22a72a09c` and embeds 20 resources matching the frontend build. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels passed keyboard confirmation and cancellation. A second JVM reopened both closed results. Native Git checked each branch tip through the SSH listener before and after closure. Structurizr exported the current C4 workspace with the existing hosted theme warning. [Desktop confirmation](development-review-closing/desktop.png), [mobile result](development-review-closing/mobile.png).

The final affected Maven reactor passed 75 acceptance cases in 20 suites across 27 modules. This includes 48 architecture cases and the existing separate-JVM merge recovery cases. The Gherkin inventory contains 300 requirements and 438 concrete cases.

| Evidence | Run file | SHA-256 |
| --- | --- | --- |
| Canonical RED | `red.log` | `8748354e7f9f72955d751dcf67dea45a0603602ca33a900410f92ed1bd741169` |
| Retry notice RED | `retry-ui-red.log` | `e803ee9b4ee15150cb18205945fbce2c4cb5640a5a2e6161125e70e0a50e3148` |
| Packaged Firefox origin RED | `package/firefox-origin-red.log` | `1cf5a020abf1c821faf3cba75dff0f052fb81ee6da9f9bf328bcbf09f7b3d7ba` |
| Focused reactor | `focused.log` | `ff8e761a9c236d5b6dbe03c805805e23a1d295d7a65253565c7bed01db7145b4` |
| Final affected reactor | `final-reactor.log` | `7c15df034e0ac00aadd2be250b7d62e0b4be01dbd6acd85edbc47b250a964906` |
| Vitest | `frontend.log` | `b4bfc0a7c623a10c92df673fc47d567468de44524507a1f779bf972d3b4b86e6` |
| Executable package run | `package/run.log` | `fef96facca2e2c8d8daabc5ff20684c2c7f6219ba7eaa9eec7d748efb3d7f8a5` |
| C4 JSON export | `c4-json/workspace.json` | `c7575ff7685a9b714d99cd97af7483abe1961220d4987e769c46b5b1b8ccae45` |

```sh
run=$(cat target/web156-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb156AcceptanceTest,ReqPr003AcceptanceTest,ReqWeb059AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Implementation paths

- [Application boundary](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ClosePullRequestUseCase.java), [repository port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/ClosePullRequestPort.java), [current-state transaction](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewClosing.java) and [publication evidence](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteMergePublication.java).
- [Development composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).
- [Browser scope and receipt](../../graphical-web-frontend/src/app/review-closing.js), [browser workflow](../../graphical-web-frontend/src/app/router.js) and [confirmation](../../graphical-web-frontend/src/app/views/review-closing.js).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestClosingJourney.java) and [pending-merge fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/WebOpenedMergeJourney.java).
