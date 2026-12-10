# Inspect recorded commits in the pull request

The no-login development web offers **Commits** on an authorized pull request with recorded source and target commits. The view keeps the review title, branches and state above the commit list. The count and rows describe commits reachable from the recorded source and outside the recorded target's ancestry. Each page includes up to 32 commits with identity and available title, author and authored time. A commit title opens the repository's authorized inspection of that exact object. **Overview** returns to the review. The address and browser history retain the page.

Commits is part of the shared pull request navigation. The screenshots in this report capture the original recorded commit delivery. [Current review workspace](review-workspace-navigation.md).

## Authority and limits

Code Review owns the stored opening source and target and the individual review view grant. Its existing SQLite current-state repository resolves the review and its grant inside a read transaction. Namespace Catalog holds the current repository READ reservation through the bounded observation. A position is a transient application value, scoped to that review and its opening pair. The response is a transient projection with the repository UUID, review ID, pair and position. The bootstrap translator invokes the Git Repository range contract, and Code Review verifies the returned scope before exposing rows or links.

Git Repository supplies the ordered source-only range from the same bounded graph traversal used by revision comparison. The range path opens only commit objects and their metadata. Page positions are one through 64. When the graph budget prevents an exact observation, the first page explains that the count is unavailable. An unavailable page points to **First commits**. Temporary unavailability offers **Try again** for the same page. A revoked grant conceals the collection. Existing repository commit inspection applies its own current catalog access decision.

## Verification

The initial behavioral RED opened a review with 70 commits and found its recorded commit relation absent. The Cucumber story verifies 32, 32 and six rows against native `git rev-list`, with a divergent target. It visits the three windows and exact commit inspection with the keyboard, restores the selected window through browser history, changes both live refs, retries the same window after a real Git outage and verifies denial after withdrawing the individual grant. It rejects forged page coordinates and caller-supplied commit IDs. The focused reactor passed 52 Cucumber cases. Vitest passed 414 tests in 44 files, including scoped link and response validation.

The executable JAR with SHA-256 `2b2d5a030f30fa64d484b0bed60714aef11738ee0db92e447c9b23965a6e7373` embeds all 20 frontend resources byte for byte. An isolated installation received the opening refs and then two advanced refs over SSH. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels verified all three pages, keyboard navigation to the exact Git object, browser history, reload, the return from an unavailable page and the return to the review overview. A second JVM reopened the recorded range and returned its six final rows. [Desktop screenshot](recorded-review-commits/desktop.png), [mobile screenshot](recorded-review-commits/mobile.png).

The first test runner's Chromium process exited before opening its debugging port with the long temporary path. It ran with a short `TMPDIR`. The first packaged inspection also revealed a missing commit link, which the canonical route correction and the final browser journeys cover. Structurizr exported the updated workspace. The hosted theme produced an end-of-life warning and its availability remains `stale`.

The final Maven reactor passed all 27 modules. It executed 64 selected Cucumber cases across 16 runners, including 49 architecture cases and the final commit inspection and recovery story.

```sh
run=$(cat target/web159-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb159AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb158AcceptanceTest,ReqWeb152AcceptanceTest \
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

The run directory is recorded in `target/web159-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `eddb82882a9c0923cbe877b73cc937f0537361ae7f892db7d50fbe0a628277f4` |
| `focused.log` | `b803e59b595de9839bdd87dc9fcc253808f8bee90211dc47ba18152ce60df26b` |
| `final-reactor.log` | `a4ed8f9225362b991c80c42ba90c6a1299371e0a0b6422902cfa89b96969c757` |
| `frontend.log` | `48b903be74f77873e4a8e3173b873a9255797da5cbbe30c29c38173f3945a1ab` |
| `package/run.log` | `290378a3123ca90a859abecd42d3286ed1e1a08ebb35d97910bae5abcef3e466` |
| `feature-inventory.log` | `62db34b5aced1c434c12349a1fad074f4eb06a4137a700b2698e209528d5b838` |
| `c4-json/workspace.json` | `d091b4498dbc60a2c52c911b6e3ad282e335a35099ab5f12f79b98fb7ddf8e4c` |

## Implementation paths

- [Code Review application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewCommits.java) and [SQLite read and grant](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java).
- [Git Repository range contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitRange.java), [bounded Git graph](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) and [Code Review translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewCommits.java).
- [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewCommitsHttp.java), [browser protocol validation](../../graphical-web-frontend/src/app/review-commits.js), [canonical route](../../graphical-web-frontend/src/app/route-codec.js) and [commit page](../../graphical-web-frontend/src/app/views/review-commits.js).
- [Canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb159AcceptanceTest.java) and [production-bound browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewCommitPagesJourney.java).
