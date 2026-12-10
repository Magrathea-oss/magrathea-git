# Follow a recorded line through a file rename

In the no-login development web, open a discussion from **Conversation**, follow **View changed line**, and choose **Check current location**. When Git verifies a unique rename and the line still appears as a change, the result shows the destination path and current line number. **Open current comparison** opens the containing page for the captured commits. The original discussion stays on its recorded path and line.

The original path takes precedence when it still exists. An added copy does not redirect the discussion. More than one plausible source or destination produces the message **Git found more than one possible file correspondence**, with the original discussion still available. Missing objects and comparison limits produce an unavailable result.

## Authority and boundaries

Code Review owns the discussion, its original line anchor and the current view authorization. The assessment is a transient projection of that same identity. It records either the original path or a verified destination on the same diff side. The operation uses the existing repository READ reservation and the individual review grant. It adds no SQLite state or migration.

Git Repository compares the old and current source commits for an added line, or the old and current effective merge bases for a removed line. It proves ancestry before considering a cross-path match. A rename requires a deletion of the recorded path, exactly one plausible added path for that deletion, and exactly one plausible deleted source for the chosen addition. The existing JGit rename engine supplies the 60 percent similarity threshold. The Git read retains at most 128 changes in the rename comparison, uses the existing tree and traversal ceilings, and admits at most 64 KiB per candidate blob. Rename detection uses observed Git trees and can infer a correspondence between those snapshots. [Git rename detection](https://git-scm.com/docs/git-diff).

Git diff semantics are the requirements reference for file correspondence between commits. Native Git enables copy detection with `-C` and includes unchanged source files with `--find-copies-harder`. Code Review owns the original comment anchor and keeps the original path as the reference when it survives. [Git copy detection](https://git-scm.com/docs/git-diff).

The chosen file must still contain the verified line as an addition or removal on the original side. Existing line-content and patch bounds apply. The browser validates that a changed path has explicit rename evidence and follows the canonical page address. The first file window uses the ordinary comparison address. Later windows add an explicit file page.

## Verification

The meaningful RED recorded an inline comment on a later file and moved that file into the first comparison page. The current assessment failed to find the renamed path. The first implementation run resolved the correct path in the API and exposed an existing first-page URL bug in the browser. The corrected journey verifies the canonical address, exact repository and review identity, the renamed path, ambiguity when a second copy appears, and precedence when the original path is restored. Withdrawing the grant hides the original discussion and denies the current assessment.

The executable JAR with SHA-256 `5556b47ff1a98f1f442eb086dd80772ae8cfbf4db5054822ec9653586e8f1bf2` embeds all 20 frontend resources byte for byte. The packaged test uses native Git over SSH to advance both branches. Two edited renames move an added line and a removed line from line 1 to line 2. Native Git independently verifies the rename pairs and the new merge base. The renamed source file has a Unicode name and moves from the second file window to the first. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels follow the pinned comparison and return to the recorded discussion. Additional pushes prove ambiguity with either two plausible destinations or two plausible sources, and prove original-path precedence when copies remain. The final fresh JVM reloads both historical anchors and recomputes the current assessment. [Firefox desktop](renamed-review-line-location/desktop.png). [Chromium mobile](renamed-review-line-location/mobile.png).

During package development, two unrelated sample files shared most of their lines and correctly produced ambiguity. The final fixture separates their contents and preserves explicit ambiguous source and destination cases. A scratch harness variable also shadowed the SSH host fingerprint during restart. The final package verification uses distinct names for those observations.

The focused Maven run passed all 52 selected Cucumber cases. The affected reactor passed all 27 modules, including 88 selected Cucumber cases and 7 JavaSpec cases. The Cucumber selection includes all 49 architecture regression cases. Vitest passed 420 tests in 45 files. The official Gherkin parser counted 309 requirements and 448 concrete cases. Structurizr exported the updated CurrentReviewLine view. The configured hosted theme remains `stale` according to the export warning.

### Commands

```sh
run=$(cat target/web165-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb165AcceptanceTest,ReqWeb164AcceptanceTest,ReqWeb163AcceptanceTest,ReqArch001AcceptanceTest \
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

The run directory is recorded in `target/web165-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `ef61bd0628088d05c2231c5ab5518cd8c5d959e88491821f1525b0c4c6e45868` |
| `focused-initial.log` | `9c472f8929d7791855b363c36dc3107d656856a2b337e87d783fca21ece68f67` |
| `focused.log` | `8e9f61110e4f096f940096256747d62232bef11608016890c4453f6598079cee` |
| `final-reactor.log` | `4308787031f8468ef1793d1e61748f460f999b06a18c6e83f3a1a2e14f96a5c6` |
| `frontend-final.log` | `9ed8a729124c516b9ff3ee027e35f16b1af95b544558bbcd2290b857b748265e` |
| `package/diagnosis.log` | `fa2ecfb66593245ea27b387baeef2d5801081f4d6ced89391f6be53a25bb170e` |
| `package/focused-package.log` | `74fd0c076b51023192d8236155826f8306b9ad74238881667c6d766e03f5ef98` |
| `package/run.log` | `b2447a0ed81a1b05c664b681c99913e7a84717f50bec81525f501919306b4df9` |
| `feature-inventory.log` | `f99d1a37eb38b5b7b99b70cbd44bf506dd37d4e31f8983ad147ff5853edfd023` |
| `c4-json/workspace.json` | `15b239beca39985e6ef51860d434033bcda94229a8ee35e132e6272df9a9958f` |

## Keyboard navigation while checking

The `REQ-WEB-165` keyboard regression exercises the recorded discussion in the no-login web. It holds the current-location request and presses Enter and Space again. In the RED run, Chromium lost focus on **Check current location** as soon as the request started. The control now stays focused, exposes its pending state through `aria-disabled` and the existing live status, and issues one request. After a match, one Tab reaches **Open current comparison**. The Git correspondence and Code Review admission contracts still govern the result.

The focused reactor passed 52 Cucumber cases, including 49 architecture cases. The final affected reactor passed 27 modules, including 61 selected Cucumber cases and 7 JavaSpec cases. Vitest passed 420 tests in 45 files. The final executable JAR with SHA-256 `24ae979fd8e5f8f4c6569bbc9d3f2b64e241777b7af125518a5144f37767eab4` embeds all 20 frontend resources byte for byte. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels verify the visible focus, single request and Tab order on that artifact. The package also verifies Git rename evidence on both sides of the comparison and reloads both recorded anchors after restart. Manual assistive-technology acceptance remains open under ORV-069.

```sh
run=$(cat target/web165-keyboard-location)
bash "$run/verify.sh" red ReqWeb165AcceptanceTest
bash "$run/verify.sh" focused ReqWeb165AcceptanceTest,ReqWeb164AcceptanceTest,ReqWeb163AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
python3 "$run/package/probe.py"
git diff --check
```

| Keyboard verification record | SHA-256 |
| --- | --- |
| `red.log` | `bf462e00d5c73195550903f8b3aa8c5d49158187c0718289a905d50f5f08d1ab` |
| `focused.log` | `babf26b802f5a33b1050a4e2d48102e0091d1088181ecfbd0ba005b29f534a45` |
| `final-reactor.log` | `1dd308c62357d4da57772525747840aeb09ad27abcc4051f2ab5a987817505bf` |
| `frontend.log` | `1851c39bff7cebf4f1b47be29503124ae82487aebd3dc585e7cfdf43f96fedb9` |
| `package/final-jar.log` | `d3d46516e24e990dbd0a67b7f88309ecb87a3258211658b95d6d743296242c4f` |

## Implementation paths

- [Code Review assessment contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewFiles.java), [Git translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewLineMapping.java) and [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).
- [Git comparison contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [bare repository read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [side ancestry](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [bounded tree traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java) and [rename uniqueness](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRenameDetection.java).
- [Browser validation](../../graphical-web-frontend/src/app/review-files.js), [discussion control](../../graphical-web-frontend/src/app/views/review-files.js), [canonical Gherkin](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb165AcceptanceTest.java), [Cucumber glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewCurrentLocationJourney.java).
