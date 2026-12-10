# Commit graph for a captured history window

Open **Commit graph** from **Commits** after selecting a revision. A commit’s parent disclosure preserves Git’s parent order. Choose a parent to inspect its exact commit. Parents outside the displayed page carry an **Outside this page** label. **Older commits**, **Newer commits** and **View commit list** preserve the captured tip. Switching between the graph and list also preserves the continuation.

Git Repository owns the commit identities and parent relationships. Namespace Catalog supplies current READ. The browser follows the existing advertised history relation for the stable repository UUID, captured commit and optional cursor. Web Experience derives an ephemeral graph from those authorized rows. It places a child before its in-page parents even when Git timestamps suggest a different row order. Commit and parent links point to the existing exact commit view. The drawing uses edges whose endpoints are in the selected page.

The development history page contains up to 32 commit rows and replay stops at the existing 512-commit bound or an earlier Git read bound. The drawing can carry up to six simultaneous lanes and admits up to 64 rows in a window. Wider windows and windows above the drawing budget keep the semantic list. A disclosure lists up to eight exact parents per row and links to the commit for any additional parents. The drawing is hidden from accessibility APIs. The commit and parent links are keyboard reachable in both presentations.

## Verification

The initial RED found no graph destination on the selected commit history. The focused Cucumber scenario uses a real merge and checks its parent order with native `git show`. It opens the first parent, returns with Back, checks the exact older window after the default ref moves, and switches to the list at the same cursor. A temporary Git storage failure retries the graph request at the original cursor and restores focus. A seven-parent merge checks the list fallback and revocation. Frontend specifications check both merge lanes, their convergence with out-of-order timestamps, and an exact parent beyond the window.

The mobile RED caught a branch status on the captured graph. The shipped view presents the captured tip and keeps the merge node circular when the parent disclosure expands. The final executable JAR with SHA-256 `910fc00324eca0db5322b3aa0bba09d1d1535009c02fa0330c6d6a8e7a97e456` contains 20 frontend resources that match the build. Chromium 151.0.7922.34 and Firefox 148.0.2 verified both parent IDs, keyboard access and exact paging at 1440 and 390 CSS pixels. A second native Git push advanced the branch, and both browsers restored the original older graph window and its list. Vitest passed 401 tests in 42 files. Structurizr exported the C4 workspace with the existing default theme warning. [Desktop Firefox](repository-commit-graph/desktop.png), [mobile Chromium](repository-commit-graph/mobile.png).

The final affected Maven reactor passed 65 acceptance cases in 13 suites across 27 modules. These include 47 architecture cases, the graph scenario with the mobile correction, and the existing history, comparison, repository workspace and no-login first-push regressions.

```sh
run=$(cat target/web154-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb154AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/package/tmp" python3 "$run/package/probe.py"
git diff --check
```

| Verification log | SHA-256 |
| --- | --- |
| `red.log` | `c933a0836e92167404a9f75f6860eb4c05e7ead2c8ccf41237bfcfb269967747` |
| `mobile-red.log` | `024d938fd769bc2e038fa26857a6961a9dbc39d8dabd1b821693b4f196b8cc14` |
| `final-focused.log` before the mobile correction | `6dd29d22172dfaa49d092c527bcb43b867da2b0d6deb09af2ecdf577540b2948` |
| `final-reactor.log` | `f964da9b8c8ba7b558111d6bd3f9427ac9ffed3335d85d9633ecff373b916e3b` |
| `frontend.log` | `511546900f6b897064e356bf848f54ddb1ef31d67863ae877141cd38845803df` |
| Packaged browser `run.log` | `30e86c40f5bc2edc1f0208bf8af3a6d0bcfc4cfffc603c1b0b6397405e252200` |
| Structurizr `workspace.json` | `e1419559e810d5f0f42f2a5c75f4f77506dcfde78bbf5a3dd1253bb1247659e6` |

## Implementation paths

- [Graph presentation and lane projection](../../graphical-web-frontend/src/app/views/commit-graph.js), [repository workspace](../../graphical-web-frontend/src/app/views/repositories.js), [graph styles](../../graphical-web-frontend/style.css), [history navigation](../../graphical-web-frontend/src/app/router.js) and [canonical routes](../../graphical-web-frontend/src/app/route-codec.js).
- [Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb154AcceptanceTest.java) and [browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).
