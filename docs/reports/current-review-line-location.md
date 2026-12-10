# Check a recorded discussion in the current comparison

In the no-login development web, open a pull request, choose **Conversation**, and follow **View changed line**. In the selected discussion, choose **Check current location**. A verified result shows the side and current line number. **Open current comparison** opens the containing file page for the exact commits observed by the check. The link uses the page after Compare groups renames. If the line is unchanged in the grouped diff, the check shows that the location is outdated. The original discussion remains at its recorded line. Returning to that discussion lets you check the latest branch pair again. [Grouped comparison evidence](repository-revision-comparison.md#group-renames-before-paging).

When file content changes, repeated candidate text produces an ambiguity message. Replaced text or a path absent from the complete current change set produces an outdated message. Missing Git facts or a bounded read that cannot verify the row produces an unavailable message. These states preserve the original discussion and omit the current comparison link. This distinction follows the review vocabulary of separately recorded and current positions. [GitHub pull request review comment fields](https://docs.github.com/en/graphql/reference/pulls#pullrequestreviewcomment).

## Authority and bounds

Code Review owns the existing discussion and immutable line anchor. The current location is a request-scoped projection of the same repository, review and comment identity. Namespace Catalog reserves repository READ. Code Review checks individual view and reads the anchor from its existing SQLite current-state repository under that reservation. It then observes the named source and target together through Git Repository. The assessment does not persist a new line coordinate or rewrite the comment.

Git Repository verifies the recorded and newly observed merge-base comparisons. The mapper uses the same exact Git path and side in both. The right side refers to the source, and the left side refers to the effective merge base. Identical blob identities preserve the coordinate. When a blob has changed, a bounded graph read must establish ancestry, the byte-matching line must be unique in each blob, and the Git edit sequence must keep it outside a replaced range. Text mapping reads at most 64 KiB and 4,096 lines per blob. The translated current patch must still show the matching line as an addition or a removal on the same side. A link pins the observed target and head object IDs and the containing file page.

The initial assessment covered same-path comparisons. The subsequent increment extends the same check to uniquely verified renames and reports competing copies. Each check obtains fresh admission. A revoked grant conceals the recorded discussion and current assessment. The existing repository comparison boundary independently checks permission when the browser follows a link. [Rename verification](renamed-review-line-location.md).

## Verification

The meaningful RED stored a discussion on a later file, advanced the source with an insertion and failed at the absent **Check current location** command. The passing browser story checks that line 1 maps to added line 2 on the containing current page, uses the exact pinned link, and returns to the original discussion. It distinguishes duplicate text and a replaced line, and checks concealment after individual grant withdrawal.

The executable JAR with SHA-256 `7005e4c6198c03f888a460aee564852882403fdcd1b81e2c80dd7981e9f466d4` embeds all 20 frontend resources byte for byte. The packaged test advances both branches by Git over SSH and verifies the new merge base independently with native Git. The old removed line and old added line both map from line 1 to line 2. The right-side path contains Unicode and appears in the second file window. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels follow the current comparison and return to the original discussion. The same executable also checks duplicate text, replaced content, an over-limit blob and removal of the changed path. A fresh JVM retains the original anchor and recomputes the assessment. [Firefox desktop](current-review-line-location/desktop.png). [Chromium mobile](current-review-line-location/mobile.png).

The first package browser attempt queried the raw path as the entire heading. The rendered heading includes the change type. The corrected browser assertion checks the complete heading in the actual changed-files panel.

The focused reactor passed 51 Cucumber cases. The final affected reactor passed all 27 Maven projects in 6 min 1 s, with 84 selected Cucumber cases across 30 runners, including 49 architecture cases, and seven JavaSpec examples. Vitest passed 420 tests in 45 files. The official Gherkin parser found 308 unique requirements and 447 concrete cases. Structurizr exported the four-interaction CurrentReviewLine view. The configured hosted theme remains `stale` according to the export warning.

### Commands

```sh
run=$(cat target/web164-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb164AcceptanceTest,ReqWeb163AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -cp "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web164-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `9925311523bd3c8ff04be35e64ab401fb8128c5c43dc5c8b34a9a6522cc81f6d` |
| `focused.log` | `b04694f23b717add504a7ac37f42f3892d8a56bc038c8eafeb2126f37c1d2829` |
| `final-reactor.log` | `fa3f68fc404c0f09d99454be4a2d344722eff1397c36fa26a4253dee06d3fa6d` |
| `frontend.log` | `b38d0f21719091b6c4ce2d9411fb378248fced077865f65ec4adb6454083d0b2` |
| `package/initial.log` | `108485e5bdcb3ae35c1ae67a134df6f9db7970084e8741ed996192f56bfecef9` |
| `package/run.log` | `e04b9b13268c66d82a56b45aa00ece80a1e6fa1232c24ea5bd626da84c3ef17d` |
| `feature-inventory.log` | `fbdd74c2dc51d70639b46c9c0509b451f0a5bda067a6367bddb74a71c78e8902` |
| `c4-json/workspace.json` | `a893b587e1a9ad0bb311bc95b866c0f66ee07fab4e22b9561ca3836950615dd2` |

## Implementation paths

- [Code Review application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [stored scope and read admission](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java) and [runtime composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java).
- [Git comparison contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [bounded Git line mapping](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitChangedLineMapping.java) and [Git translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewLineMapping.java).
- [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser contract](../../graphical-web-frontend/src/app/review-files.js) and [discussion control](../../graphical-web-frontend/src/app/views/review-files.js).
- [Canonical Gherkin](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb164AcceptanceTest.java) and [browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewCurrentLocationJourney.java).
