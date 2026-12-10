# Open a conversation comment on its recorded changed line

In the no-login development web, open **Conversation** and select **View changed line** below an inline comment. **Files changed** opens on the stored comment with keyboard focus at its discussion. The link can reach a file and a comment beyond either first page. **Show file page** opens the ordinary file window at the same position. Back returns to the original conversation page. Forward, reload and a copied location restore the selected comment.

The link keeps the original target, merge base, source, path, side and line after the live branches move. If the line is unavailable, the page explains that state and links to the first file page. If current view access is withdrawn, the review and its contents are concealed. The familiar grouping of inline discussions in Conversation and Files changed follows GitHub's review navigation. [GitHub pull request comments](https://docs.github.com/en/pull-requests/how-tos/review-pull-requests/commenting-on-a-pull-request).

## Authority and behavior

Code Review owns each discussion opening and its immutable line anchor. The anchor remains the existing value object. The located result is a request-scoped read projection with the same comment and a bounded file window. The stable repository UUID, repository-local review identity and stored comment ID scope the lookup. Namespace Catalog reserves current repository READ. Code Review verifies the individual grant and reads the comment and anchor from the existing current-state repository in the same SQLite read. The constrained lookup uses the discussion opening's identity. Existing stored anchors work with their original rows.

Git Repository owns changed-path ordering and patch content. Under the existing storage reservation, the locator walks the recorded merge-base tree comparison within the existing bounds and identifies the window by matching the exact path bytes. It materializes only the containing file window. The bootstrap translator checks the comparison mode and numbers the patch rows. Code Review verifies that the returned anchor matches the exact stored target, merge base, source, path, side and changed line before emitting a result.

Web Experience links the selected comment's advertised address to the review's authorized child template. The browser validates the response identity, the selected comment and its correspondence to the displayed changed line. The review route is a read projection. The normal discussion actions apply current read and write grants independently. Existing line comments remain bound to the opening comparison. The focused discussion can now request an assessment of the line in a later comparison. [Current line assessment](current-review-line-location.md).

## Verification

The initial Cucumber run created a real authorized review with two file windows and 26 anchored comments. It reached the last comment from the second conversation page and failed because the link to its diff line was absent. The passing story verifies keyboard navigation, the exact stored comparison, missing-comment handling, history and reload after moving both refs, and concealment after withdrawing the individual grant.

The first compilation attempt found a missing import in the HTTP adapter. The next run passed the new story and all 49 architecture cases. Two existing browser journeys timed out during catalog setup or navigation in that run. The first packaged runtime separately recorded an explicit out-of-space error during SQLite native library extraction under `/tmp`. Subsequent runs use a disk-backed directory for JVM and browser temporary data. The cause of the individual CDP timeouts is unconfirmed.

The executable JAR with SHA-256 `a7c14a32a3a60bfb6875132cf02cbc959640bb9ead0cd8bacf71790bd4649a0f` embeds all 20 built frontend resources byte for byte. The packaged test opens a review from branches pushed over SSH and places 26 real inline comments on a later file with a Unicode name. After moving both refs, the browser reads the original text and focuses the selected comment. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels cover navigation, Back, Forward, native reload, and the missing-comment state. An independent first-page check retains the exact removed line on the left and a general conversation comment has no file location. A fresh JVM resolves the same stored anchor after the branch changes. [Firefox desktop](recorded-review-comment-location/desktop.png). [Chromium mobile](recorded-review-comment-location/mobile.png).

The affected Maven reactor passed all 27 projects in 5 min 33 s. It executed 77 selected Cucumber cases across 25 runners, including 49 architecture cases and the two browser scenarios that timed out in the first run. Three JavaSpec examples also passed. Two comparison recovery selectors in that run used requirement IDs as class names. The follow-up used the existing runner names and passed all four comparison and patch recovery cases. Vitest passed 419 tests in 45 files. The Gherkin inventory counted 307 requirements and 446 concrete cases. Structurizr exported the four-interaction RecordedReviewCommentLocation view. The configured hosted theme remains `stale` according to the export warning.

### Commands

```sh
run=$(cat target/web163-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -cp "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web163-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `2f81988579d468c1bdf1bbb73b6c2d9bbb684bcd192e0c76dbc72e5af3f28bf6` |
| `compile-first.log` | `723dca7dca758b906b77b4c2d745a326a939c7b5201217b42a332bcf3f280efb` |
| `focused-initial.log` | `ac79ae4d16491fc09f65fda12d27d6dac72ac1ea607565846c421028fe8f997c` |
| `final-reactor.log` | `95647f1ff13e134870c0a55c933fb1e1fd3ae85030644ee2bc19a454f15a3846` |
| `comparison-recovery.log` | `c0d9d6d691ea2ce8cc0f8f92a309ccbaa2cf1266ec4a39ef9749f7ec0eaeea70` |
| `frontend-final.log` | `c36f0d86f7a6acd1f26d612373bc37f18d461cfe0da74bec775c7e478c84ddbb` |
| `package/initial.log` | `62d77ce2b7202844d797490a2ef6a567ea67c6deb24971a5eced1431fbb548dd` |
| `package/run.log` | `f40d370e95a10bc6850b72fe6b634cdb2067a2f724bd5390c05080c3caa30b02` |
| `feature-inventory.log` | `84baeaffd4e5fa14cb3a79656673da909573ff22ae489416eb5328281804fb02` |
| `c4-json/workspace.json` | `80c12975023152a36723c3e5f225a2d06c7bd7151dec1945f501469e1c7c6daf` |

## Implementation paths

- [Code Review files contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [SQLite review admission](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java) and [discussion opening lookup](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewThreads.java).
- [Git comparison contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [changed-path traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java) and [review diff translator](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java).
- [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser contract](../../graphical-web-frontend/src/app/review-files.js), [conversation link](../../graphical-web-frontend/src/app/views/review-conversation.js) and [focused diff](../../graphical-web-frontend/src/app/views/review-files.js).
- [Canonical Gherkin](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb163AcceptanceTest.java) and [browser and grant assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewCommentLocationJourney.java).
