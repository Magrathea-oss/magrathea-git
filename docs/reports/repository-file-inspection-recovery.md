# Recover a file history or blame window

**Try again** repeats a failed **File history** or **Blame** request when the application reports a typed transient outage or ref conflict. History retains its date bounds and cursor. Blame retains the starting line and the selected ignore-revision mode. Both stay at the same repository UUID, file path and commit. Keyboard retry restores focus to the first returned row, or to the view when no rows are available. The browser repeats the request in the current document and preserves browser history.

Stable Repository Browsing obtains current READ permission for each attempt. Git Repository owns the file lineage and line attribution. The browser displays the outcome for its current route and discards results for a different page. A denial keeps the requested location visible and clears returned rows, their links and continuation controls.

## Verification

Both initial scenarios observed a real storage `503` and failed on the missing explanation and retry. The initial log SHA-256 is `f0b644ddf7cbcdb5cb431955acb11dda8477043a92587e57857cbd9d59558c70`. The passing stories compare the recovered requests and locations, verify focus, and check real `403` responses after revocation. History checks the same dated continuation and ordered commit IDs. Blame checks the recovered window starts at line 65, includes the side branch's line 70 and retains repository ignore mode. The previous lineage and attribution requirements retain their broader native Git and bounded-read matrices.

The related run passed 45 acceptance cases, including 38 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.

The executable JAR with SHA-256 `066893cb800aca1ee7b08b02b64e688a91f4860fd426b758f8774b6c8ecb6ee8` ran on two isolated loopback installations. Chrome for Testing `151.0.7922.34` recovered File history from a real storage `503` on a no-login desktop using the keyboard. Authenticated LOCAL mobile recovered Blame from the same class of failure using a pointer. Both repeated the exact failed HTTP request in the same document and matched the recovered history commit or line origin to native Git. [History desktop](repository-file-inspection-recovery/history-desktop.png), [blame mobile](repository-file-inspection-recovery/blame-mobile.png).

The full reactor passed in 12 min 17 s. The Maven log and Surefire XML agree on 518 executed tests across 235 suites and 27 modules, including 306 acceptance cases and 212 other cases, with zero failures or errors. The verified log SHA-256 is `27ece276755fa7f4ba840ae4a41c0214a11e58876c506aebf46143f3dd64b2ae`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=FileInspectionRecoveryAcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=FileInspectionRecoveryAcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Manual screen-reader verification remains open. [HAL response handling](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [shared failure view](../../graphical-web-frontend/src/app/views/file-inspection-failure.js), [file history view](../../graphical-web-frontend/src/app/views/file-history.js), [blame view](../../graphical-web-frontend/src/app/views/file-blame.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js).

[History requirements](../../src/test/resources/features/repository-file-history.feature), [blame requirements](../../src/test/resources/features/repository-file-blame.feature), [history fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileHistoryAcceptanceJourney.java), [blame fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java), [recovery assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryReadRecovery.java), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/FileInspectionRecoveryAcceptanceTest.java).

## Find an unexpected file history or blame error in the server log

In the no-login development web, an unexpected **File history** or **Blame** failure shows a copyable **Error reference** for the matching `instance=` in the server log. The failed view clears its old results and their file or attribution links. **Try again** follows the same file history or blame relation at the selected Git revision. History repeats the original UTC dates and cursor. Blame repeats the starting line and attribution mode. Successful recovery restores keyboard focus to the first entry or line. A new READ denial removes the reference and keeps the results hidden. File history retains its date filters.

Stable Repository Browsing obtains current READ for the repository UUID. Git Repository owns the history and attribution queries and their bounds. Web Experience retains the validated problem instance for the active request and uses the shared status and copy controls. [Router](../../graphical-web-frontend/src/app/router.js), [file inspection failure view](../../graphical-web-frontend/src/app/views/file-inspection-failure.js) and [browser recovery checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryReadRecovery.java).

`REQ-WEB-134` and `REQ-WEB-135` are `implemented-and-validated` for these views. Both RED cases temporarily renamed the repository grant table in an isolated SQLite fixture, reached the genuine logged HTTP 500 on the continued request, and failed on the absent operator reference. Each GREEN passed eight executions. The file history case checked the ordered commit IDs at the exact dated continuation. The blame case checked the repository attribution mode and the matching content in the line window starting at 65. Both retried only the failed request, recovered keyboard focus and observed a real HTTP 403 after revocation.

| Requirement | RED log SHA-256 | GREEN log SHA-256 |
| --- | --- | --- |
| `REQ-WEB-134` | `1416c24c46fcdad019e7d324d3575f1725fecb603ab478308408137dc25bd40c` | `6048e08e1b9d02f91ccac56a3a7eff5add381bbfdc8a2a53c277219226bd43cc` |
| `REQ-WEB-135` | `ee95e85e1fded7b4ada53a47582b92cded2147d8a70858cce6dbc30a02e517c9` | `aa291fb779f0cae08dae4e85f00ca715c83244812180214e241bd03488989965` |

The guarded build and all 386 frontend tests across 41 files passed. Build log SHA-256 `962bce8eb7a865ef476bd2c8ca810a65c86b988cb12a4f1ade0643fe76a60b47`. Test log SHA-256 `4e2f861bb33d2f878eaad39a121dac888c33345a109907d227f80cbe1b85dd38`.

The affected Maven reactor passed 58 acceptance cases across 27 modules, including 47 architecture regressions, both promoted scenarios, the existing typed retry cases and the Git history and attribution scenarios. The reactor log SHA-256 is `2cc99d1351ba23ed30d831ee4e295621f13bccf8166284f9a78f8aa9ba657e49`. Structurizr exported the workspace JSON with SHA-256 `ac6075e0848ed70cf605043a55e601300862af217505f9fa71fb4b36eb9eca2f`.

The executable JAR contains all 20 frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified the actual log reference, clipboard value, original request and restored focus in both no-login views at 1440 and 390 pixels. Archive SHA-256 `6119d58696c1dfe34947cce705c6fe3a4f8c7e9f59490087bb2f0a7e25d70d07`. Runtime log SHA-256 `38bd8045bb80436e30a92b4fc5baf6e638a9fdd82cb21c6f2d244f12c5582196`.

- File history. [Desktop](repository-file-inspection-recovery/history-error-reference-desktop.png) · [Mobile](repository-file-inspection-recovery/history-error-reference-mobile.png)
- Blame. [Desktop](repository-file-inspection-recovery/blame-error-reference-desktop.png) · [Mobile](repository-file-inspection-recovery/blame-error-reference-mobile.png)

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=FileInspectionReferenceAcceptanceTest,FileInspectionRecoveryAcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,FileReadReferenceAcceptanceTest,CodeHistoryReadReferenceAcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```

## Recover Blame with an unavailable object

`REQ-WEB-233` is `implemented-and-validated` for the acknowledged no-login development web under ORV-036 and the Blame read scope of ORV-032. Native Git can return attribution even when a required parent commit was unreadable. Magrathea withholds that result, then **Try again** requests the original commit, path, line window, ignore mode and movement option. Ordinary attribution remains usable with a missing configured ignore-list blob when all its required Git objects are readable. [Git blame](https://git-scm.com/docs/git-blame).

Git Repository owns the attribution inputs and the typed unavailable-object outcome. Its hosted reader separates an unknown selected commit or nonexistent path from a supported storage exception for a referenced tree, source blob or ignore-list blob. The bounded native blame passes check private diagnostic records before returning either porcelain or attribution markers. For recognized commit, tree and blob failures, the adapter checks that type and object against the authorized object store. A recognized incomplete native read with an object that has become readable in the meantime still discards the attribution. The parser uses the fixed 4 KiB diagnostic record bound and the same process deadline and output limits. The verified diagnostic forms are those emitted by native Git 2.56.1. Stable Repository Browsing checks current UUID-scoped READ before the hosted read and before the retry. Web Experience renders the established unavailable object problem without normalizing failure into attribution rows.

The semantic RED reproduced a zero-exit native attribution that reported an unreadable parent while emitting rows, then found that the application returned HTTP 200 for that partial result. Six Cucumber steps passed, one failed and three were skipped. Focused GREEN passed all ten steps. Chromium at 390 px withheld partial rows, restored focus after retry, and returned to the same traced second page after the default branch advanced. Both available modes matched native Git. The fixture verified distinct errors for missing selected and historical blobs, a historical tree and the configured ignore-list blob, while ordinary attribution still worked without that list. Current READ revocation concealed the captured input failure and original attribution.

The affected 27-module reactor passed 69 Cucumber cases and 352 steps, including the 60 Repository Browsing architecture cases. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model. An independent executable JAR run discarded the partial native result, verified the other unavailable objects and recovered the original traced window. The executable SHA-256 is `7ba64d71902fdb90d4356b59bec155079075f7e6b61d31422a06e786c4be9539`.

```bash
run=$(cat target/blame-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb233AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb233AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Blame object recovery paths

- **Git Repository** · [Hosted line attribution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileBlame.java), [native blame verification](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeBlameProcess.java), [bounded native diagnostic reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java), [existing archive diagnostic consumer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-file-blame.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb233AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileBlameAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Recover history with an unavailable object

`REQ-WEB-234` is `implemented-and-validated` for File history and Commits in the acknowledged no-login development web under ORV-031 and ORV-036. Native Git 2.56.1 supplies the reference history for the edited rename fixture. `git log --follow` verifies the order of the dated continuation's commit IDs, `git rev-list --objects --missing=print` confirms the withheld ancestors, and `git fsck --strict --no-dangling` verifies the graph after recovery. [Git log](https://git-scm.com/docs/git-log), [Git rev-list](https://git-scm.com/docs/git-rev-list).

Git Repository owns the history graph and the required-object failure. The hosted reader classifies unavailable inputs within the bounded walk as `snapshot-object-unavailable`. JGit still recognizes exact-ID renames without reading file content. When similarity matching requires a blob size, an unavailable size fails the history window. Commits distinguishes a Git-owned dangling ref target from an unknown commit supplied by the caller. Stable Repository Browsing obtains current UUID-scoped Catalog READ before each request. Web Experience uses its existing sanitized HTTP 503 response and exact retry. A caller-supplied unknown commit or absent path retains HTTP 404.

The first semantic RED withheld a required loose parent commit from a disposable repository and received HTTP 404 in place of the typed failure. An intermediate test found HTTP 200 when JGit treated the older blob for an edited rename as empty. The focused GREEN passes one scenario and eleven executions, including the setup hook. Chromium at 390 px verifies that unavailable history displays the problem without partial rows or graph nodes. Keyboard retry recovers the same commit history and the exact dated file-history request, including its cursor, after `main` advances. The page before the missing ancestor and the independent file lineage remain readable. Current READ denial conceals the failure in both views.

The affected 27-module reactor passed 72 Cucumber cases and 382 executions, including 60 Repository Browsing architecture cases. The standalone executable JAR passed loopback HTTP checks for the same dated continuation, a missing merge parent, a missing rename blob and dangling refs. Its SHA-256 is `c13582e196ede160329d1b37b19e5b569f667de62f2ddacc42b16161321c62e9`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model with an existing warning about its default cloud theme. The history evidence exercises required loose object removal and restoration. Packed object corruption, other Git versions and hosting modes outside acknowledged development are outside this fault matrix.

```bash
run=$(cat target/history-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=ReqArch001AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb106AcceptanceTest,ReqWeb233AcceptanceTest,ReqWeb234AcceptanceTest,FileInspectionRecoveryAcceptanceTest,FileInspectionReferenceAcceptanceTest,CodeHistoryReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb234AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### History object recovery paths

- **Git Repository** · [File history reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitFileHistory.java), [commit history reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitHistoryWalk.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-file-history.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb234AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileHistoryAcceptanceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)
