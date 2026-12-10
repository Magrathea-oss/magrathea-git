# Download the recorded pull request diff

In the no-login development web, open **Files changed** and choose **Download diff** from any populated file page. The attachment applies to the merge base of the opening source and target. It includes changes across all file pages, including supported binary changes. **Try again** requests the same review patch after a temporary failure. Each attempt checks current repository and individual review access.

## Ownership and bounds

The Code Review application query selects the review by stable repository UUID and exact review ID. Namespace Catalog reserves current repository READ. The Code Review SQLite adapter checks individual VIEW and restores the opening target and source from its current-state repository in the same snapshot. The bootstrap adapter translates the pair into Git Repository’s bounded merge-base comparison and checks the result’s repository, commits and method. Git Repository owns the objects, tree comparison and patch serialization.

The attachment is a request-scoped immutable document derived from Git. Its identity is the recorded review comparison and its consistency boundary is the recorded pair of commits. It has no separate store or write lifecycle. The file page is a read position. Every populated page with a resolved merge base links to the same review-scoped operation, including when the patch turns out to exceed the serialization limit. The operation serves a complete no-store attachment up to 128 KiB, subject to the existing 64 KiB blob and Git graph and tree traversal limits. Unavailable evidence or an oversized change withholds the entire patch. HTTP only delegates the request and serializes the attachment.

## Verification

The canonical Cucumber story is `REQ-WEB-172`. The RED run opened a real review with two file windows and failed at the missing attachment relation. The GREEN run verified the same relation on both windows, a binary change on page two and the Git-computed merge base of divergent branches. Native `git apply --index` reconstructed the opening source tree. Native reversal restored the merge-base tree. With both hosted branches moved, Chromium retried a temporary Git outage by keyboard and saved bytes identical to the original response. The scenario also verifies that a later binary just above the blob limit withholds the complete attachment, individual view denial conceals the browser workspace, and repository READ denial takes precedence over the download.

Vitest passed all 421 tests in 45 files, including acceptance of the current review's attachment relation and rejection of another review, origin or file-page query. The C4 workspace exported locally. The default hosted theme remains `stale` due to the reported end-of-life warning.

The affected Maven reactor passed across 27 projects with 65 selected Cucumber cases in 17 runners, including all 49 architecture cases. The executable JAR with SHA-256 `1403cc4d8f545ab5b8ad2fa5152f71e94e019f6f295f064601a629c8e620a098` matched all 20 frontend build resources. It served a review opened on branches pushed over Git SSH. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels saved the exact patch from the second file page by keyboard after byte-changing pushes advanced both refs. Withdrawing the individual view grant then denied the previously authorized attachment URL.

```sh
run=$(cat target/recorded-review-patch-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb172AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Implementation paths

- [Code Review read contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [SQLite admission](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [bootstrap configuration](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [Git translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java).
- [Git comparison port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [Git read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [review HTTP routing](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [repository HTTP routing](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [shared patch attachment response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/AttachmentHttp.java).
- [Browser route](../../graphical-web-frontend/src/app/router.js), [review file validation](../../graphical-web-frontend/src/app/review-files.js), [validation tests](../../graphical-web-frontend/src/app/review-files.test.js), [Files changed controls](../../graphical-web-frontend/src/app/views/review-files.js), [diff transport](../../graphical-web-frontend/src/app/hal-client.js) and [read recovery](../../graphical-web-frontend/src/app/repository-read-problem.js).
- [Canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb172AcceptanceTest.java) and [browser and Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

## Read the recorded patch totals

`REQ-WEB-279` is `implemented-and-validated` in the acknowledged no-login development web under `ORV-047`. Choose **Show patch totals** in any populated **Files changed** window to read added and deleted text lines from the complete downloadable patch. The calculation uses the opening target, source and merge base after either branch moves. A binary record contributes no text lines. **Retry patch totals** requests the same summary when Git becomes available, while the current file window remains open.

Code Review owns the recorded opening pair and review admission. The patch and its summary are request-scoped projections of the same authorized patch read. Their identity is the stable repository UUID and review ID with the recorded target, source and verified merge base. Git Repository owns the patch and the line totals. Bootstrap translates the verified Git facts into Code Review's immutable counts. The summary has no persistence and the ordinary file read continues to request only its bounded file window. An unavailable complete patch or an oversized required blob yields the typed 422 without partial totals. The summary response is uncached and carries the exact selection and counts. Current Catalog READ and individual review VIEW govern both actions.

The Story first failed because neither reviewed file window advertised the summary. The three-suite focused run passed 87 Cucumber scenarios and 402 steps, including the existing attachment journey and 85 architecture scenarios. Native Git 2.56.1 confirmed the totals with `git apply --numstat` on the byte-identical downloaded patch. The fixture spans two file pages, with binary and text changes in the source and a target-only file outside the merge-base diff. The browser made no summary request before the operator acted. It retried the exact request after a Git outage and kept the selected file page after both refs moved. With repository access retained, revoking the individual view grant concealed the review. Repository denial took precedence over an unavailable full patch.

The affected Maven reactor passed 112 Cucumber scenarios and 770 steps across 28 suites and 27 modules. The standalone executable contained 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px verified on-demand keyboard navigation and reload on the second file window. The package probe also matched the native totals and immutable Git IDs, confirmed the same attachment bytes and checked the oversized and access outcomes. Vitest passed 514 tests in 48 files. The visual preview and C4 JSON export passed. Structurizr emitted its hosted theme advisory.

```bash
run=$(cat target/review-patch-totals-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb279AcceptanceTest
bash "$run/verify.sh" focused ReqWeb279AcceptanceTest,ReqWeb172AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend test
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/review-patch-totals.0z8Lzu8K`. Maven log SHA-256 values are `a10db43b5acb390075ce08125111c29b0c1bbaf872263c3bf9f8a317d9a495fd` for `semantic-red.log`, `d54018c71a0ea7916fe0059f275091ffa58c5ad926230b735d33d9f15e44082c` for `focused.log`, and `34575179cf9ccc4f01741a5e71a362e46c31a5f58e21cbdf6d510613de0faf03` for `affected.log`. Packaged verification is in `package/probe.log`.

- [Product Story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb279AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- [Code Review application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [current-state admission](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [Git translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewDiff.java), [development assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [browser relation](../../graphical-web-frontend/src/app/review-files.js), [router](../../graphical-web-frontend/src/app/router.js), [review file view](../../graphical-web-frontend/src/app/views/review-files.js)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-279), [feature inventory](../../src/test/resources/features/README.md)
