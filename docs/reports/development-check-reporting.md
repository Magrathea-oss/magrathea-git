# Reporting a required check from the development pull request

In a governed no-login review, expand **Report a development check** under the required checks. Choose **Worktree path**, then **Copy worktree command**. Run it from the root of a clone containing the displayed source commit. Git checks out the source in the selected directory with a detached HEAD. Run your check there, choose its name and select the outcome you observed. Changing the check clears the previous outcome. **Copy command** copies a launcher invocation with the repository, pull request, source commit, check name and outcome. Stop the development server, run the command from the project directory with the same data-directory setting, then reload the review. [Desktop view](development-review-sample/check-report-desktop.png), [mobile view](development-review-sample/check-report-mobile.png).

For a sample prepared in `../magrathea-review-lab`, set the installation directory in the terminal that will run the copied command. The launcher starts the web service after recording the result.

```sh
export MAGRATHEA_DEV_DATA_DIRECTORY=../magrathea-review-lab
```

GitHub shows check runs on the pull request and provides details in its Checks tab. Magrathea places the required outcomes on the PR. In the development sample, the operator runs the test and reports its outcome. External CI execution and provider logs remain a separate roadmap item. [GitHub status checks](https://docs.github.com/en/pull-requests/reference/status-checks).

Git resolves the full tested commit in the local clone. If the commit is missing, fetch the source branch before running the worktree command. Choose an unused path for each worktree. If the branch moves, refresh the review to see the new tested source. The reporting command continues to check the source again before recording the result.

## Ownership and evidence

Code Review owns each named result for one repository and review. Its current-state row records the tested source, reporter and observed outcome. The application evidence projection lists names admitted for reporting from the current review write grant, the observed branch pair and the target’s verified declaration. The open-development browser builds the terminal command from the intersection of those names and the required checks. The terminal resolves the installation operator under the installation lock and checks current catalog access, review access, review lifecycle and source at execution. A stale command and a revoked grant leave the stored result intact. [Application projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewEvidence.java), [read admission](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [command entry point](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewCheckCommand.java).

The Web Experience adapter serializes the reportable names. The graphical web quotes each launcher argument and uses the same clipboard control as the clone workflow. The worktree path is transient browser input. The browser quotes it as a literal shell argument and pairs it with the same full commit as the reporting command. Git owns worktree creation and the local working state. A read-only or closed review, an unavailable revision, or a response lacking reportable names offers no command. The chooser appears only in the acknowledged open web posture. [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java), [browser projection](../../graphical-web-frontend/src/app/review-evidence.js), [controls](../../graphical-web-frontend/src/app/views/review-evidence.js).

## Verification

`REQ-WEB-062` is a Cucumber story. Its first run reached both missing checks on a protected sample and failed because the reporting instructions were absent. A second RED showed that changing the check retained the previous outcome. The passing story copies a command from Chromium, records the result through the stopped application, and sees the result against the tested source after restart. It then moves the source, retries the old command, copies the new command, revokes write access and checks that attempting it leaves the stale evidence intact. [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb062AcceptanceTest.java), [browser and terminal journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DevelopmentSampleJourney.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb062AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

A separate packaged run prepared a new installation in a directory containing spaces, opened a review on desktop and copied its command on mobile after an ordinary restart. Both viewports supplied the same arguments. Native Git verified repository integrity and the source tip. In this trial the operator used that check as the sample’s `build` result. The active installation lock rejected the copied command. After shutdown, the same command recorded `build SUCCESS` for the tested commit and started the service. Chromium then showed the current build, missing security check and zero of two approvals. The owner can now [enroll an external identity](external-reviewer-identity.md). The owner can then assign the pull request and the second reviewer can approve it. [Assigned review workflow](assigned-pull-request-review.md). [Development launcher](../../scripts/dev-web.sh), [sample setup](development-review-sample.md).

In a stopped copy of the final sample, the operator also verified that the source tree contained exactly the two expected regular Markdown files and recorded that observation as `security SUCCESS`. The launcher granted merge permission on the governed repository. Git reported a clean merge, both checks succeeded, and two submissions from the same operator counted as one of two approvals. The review withheld the merge action and retained the original target commit. The remaining prerequisite in that installation was one distinct eligible reviewer.

A separate packaged compatibility run restored a textual review ID containing spaces and an apostrophe. The copied command retained that exact ID, the selected `security` check and the explicit `PENDING` outcome. Changing from `build` to `security` cleared the previous success. Removing the open-shell marker in the browser hid local reporting on the next evidence read. This checks presentation mode at the browser boundary.

### Prepare a linked worktree

The extended `REQ-WEB-062` first failed because the check panel lacked a worktree command. The passing story copies the command by keyboard, preserves the literal selected path with spaces, quotes and a dollar sign, and checks out the full tested source through native Git. The new worktree is clean and detached. The original clone's branch, index, unstaged edit and untracked file still match their earlier values. Clearing the path removes the copy action. When the source moves, the worktree and reporting commands use the updated commit. The application still rejects stale and unauthorized reporting commands.

The executable JAR with SHA-256 `ad413089894b9baa9ef19d3365d9863f5fc2ecc6dc173bb21ed0df0c56723cac` includes all 20 frontend resources byte for byte. Firefox desktop at 1440 CSS pixels and Chromium mobile at 390 CSS pixels confirmed the keyboard copy from the packaged application. Chromium also verified the clipboard bytes. Native Git executed both commands against separate clones and confirmed their detached HEADs and intact original edits. The frontend passed 421 tests. The affected reactor passed across 27 projects with 57 selected Cucumber cases in nine runners, including all 49 architecture cases. Structurizr exported the updated `RevisionReviewEvidence` view. The default hosted theme remains `stale` following its end-of-life notice.

The run directory in `target/development-check-worktree-location` contains the RED, focused, reactor and package logs. The worktree changes are in the [report controls](../../graphical-web-frontend/src/app/views/review-evidence.js), [responsive field styles](../../graphical-web-frontend/style.css), [story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DevelopmentSampleJourney.java).

```sh
run=$(cat target/development-check-worktree-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb062AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Earlier check reporting runs

The first full reactor run had one failure in the pre-existing desktop/mobile repository journey, while navigating to `about:blank` between destinations. The new reporting story passed in that run. A focused rerun of `ReqWeb003AcceptanceTest` and `ReqWeb062AcceptanceTest` passed both stories, including pointer and keyboard navigation. The frontend passed 358 tests across 37 files. The C4 export includes eight interactions in `RevisionReviewEvidence`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb003AcceptanceTest,ReqWeb062AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
```

The final Maven reactor completed in 8 min 58 s. All 27 modules passed. Its 216 Surefire XML suites and the build log agree on 486 executed Java tests, including 274 acceptance cases, with zero failures or errors. The final run included the original navigation journey and the check-selection correction. Fifteen test shutdowns logged an SSH service warning. The executable JAR has SHA-256 `c8e3378d1479c875da2ece5c1b66d579f99119b8226543e67945fa31a35f9fe8`.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-web062-red.log | `b1f2f07e7dc6d5d1eb24c4cebaa62bb5169e0df0d76317b56ad1ba193340899e` |
| magrathea-web062-selection-red.log | `13aa8ebfe4a87d1affb71ddfc8aa444aaf218145635c90a960d1d9d845402d24` |
| magrathea-web062-selection-green.log | `bbcc8772ec1d319aaea26396553d3a51643000b702c99c974e294bc99c5391f1` |
| magrathea-web062-navigation.log | `77aab1cd29a909e59f76f28762ba244c72831764debf8aa53251d33e6833e6fb` |
| magrathea-web062-qualified-package.log | `00e9076b1193a22aa930a7c79988320a3f7ced41f7ef3b0d7440b6d8e218607d` |
| magrathea-web062-legacy.log | `48b2dfa89c78b84fc805b65242d1fee3f64c447d3396bb0780e020065ece059e` |
| magrathea-web062-one-reviewer.log | `e6f134722c201df288bc89e89bd4bdb73b1a66bf605e39cdc7052cd1ce0d0272` |
| magrathea-web062-ui-qualified.log | `c96dbc118ff3f8d328b0c91121ef007e19b65d2f5bca7a5695418d3833cd353a` |
| magrathea-web062-final-reactor.log | `32dd50021dbeeec931ad75b4fe4036876d767b92eda762339c0d696ca608a7f0` |
