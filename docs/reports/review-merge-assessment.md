# Inspect a governed pull request before merging

Open an individually viewable pull request in the acknowledged single-operator development web. The summary shows the evidence required for the target. A governed target with an applicable rule also shows the operator's repository merge permission and the strategies permitted by that rule. An operator with merge permission can see whether Git can create a merge commit for the observed source and target. **Compare assessed commits** opens that exact pair. Reopen the PR or refresh **Review status** to read current facts. [Executable story REQ-WEB-057](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

| Situation | Operator sees |
| --- | --- |
| All required evidence is satisfied, operator has no merge grant | Requirements met, declared strategies and missing permission. Git preview is skipped. |
| Source is already in the target history | The target already contains the source. |
| Source and target diverged with independent changes | The exact commits combine cleanly. Outstanding evidence stays visible. |
| Both sides changed the same lines incompatibly | Merge conflicts and a bounded list of conflicting paths for the current pair. |
| A required object exceeds the work budget | An explicit preview limit. The previous clean result is removed. |
| A source branch is deleted | Permission and policy strategies remain visible. The Git result is unavailable and the comparison link is removed. |
| A new pinned profile permits only squash | The new strategy is displayed. No merge-commit verdict is offered for squash. |
| The operator loses the merge grant | The outcome is refreshed to missing permission. Withdrawing individual review access then removes the whole review. |

The packaged browser captures show a clean divergent pair on [desktop](review-merge-assessment/desktop.png) and a bounded preview on [mobile](review-merge-assessment/mobile.png). The mobile capture is centered on the assessment.

## Ownership and limits

Code Review owns the advisory projection. Its identity comprises the repository UUID, local review ID, principal, pinned policy and observed commits. The application reads the verified target declaration through Governance and observes the current merge grant in the same SQLite snapshot as review admission and evidence. The protected execution store uses the same repository and principal grant table. Ordinary development review enablement grants separate list and opening access. It confers no merge grant. The launcher creates vanilla repositories. The acceptance and packaged fixtures install a governed repository and explicitly grant and revoke the test operator's permission.

Git Repository owns the feasibility result for two exact commit IDs. After the SQLite reservation closes, a bounded Git worker runs the same JGit RESOLVE three-way algorithm as the existing protected merge command. Generated trees and blobs live in a request-local object map. Readers share a limit of 4,096 object operations, 2 MiB per object and 16 MiB of total object bytes. Limits count logical bytes read or generated, including repeat reads. Multiple merge bases or unavailable storage yield an unavailable preview. Unrelated histories have their own outcome. The query never moves a ref, creates a hosted repository, records an approval or changes a review lifecycle. The browser verifies the assessment is compatible with the policy, current pair and reported permission. It offers no merge mutation.

## Inspect conflicting paths

The merge assessment shows up to 32 distinct paths reported by the protected merge strategy's preview. It explicitly marks the list as partial when there are more paths or a path exceeds 4,096 UTF-8 bytes. A refresh after a Git budget failure or withdrawn merge permission clears the paths. **Compare assessed commits** opens the exact target and source used for the preview.

The Git application result is an immutable observation for one repository UUID and two commit IDs. Conflict paths come from the same in-memory merge as the verdict. Code Review translates that bounded observation into its authorized merge assessment after checking the repository and commit identities. The paths live for the current read. The server projects them only for a conflict result and the browser renders them as text. They describe the RESOLVE strategy used by protected execution.

The extended `REQ-WEB-057` first reached a real conflict and failed because the response contained only the verdict. The passing story compared a single conflict and a 33-conflict fixture with native `git merge-tree --write-tree --name-only --no-messages -z` in a separate repository. It checked the first 32 reported paths, the limit notice and removal of old paths after a read-budget failure and merge permission revocation. It also verified that the assessed refs, hosted object inventory and open review state survived each preview.

The affected reactor passed across 27 projects with 64 Cucumber cases in 15 runners, including all 49 architecture cases. The executable JAR with SHA-256 `36044a2bdb7fd88dfefe5f4506766a7e222133e4bb559f27dfd40fbd645185bd` contained all 20 frontend resources byte for byte. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels rendered 32 of 33 native conflict paths, including a literal path with angle brackets, and opened the assessed pair by keyboard. The packaged preview preserved the hosted refs and objects. Vitest passed 423 tests. The C4 export completed and emitted the existing end-of-life warning for the hosted theme.

```sh
run=$(cat target/merge-conflict-paths-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb057AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- [Git result contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedMergePreview.java), [Git preview](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitMergePreview.java), [Code Review projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewMergeAssessment.java), [bootstrap translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java).
- [Browser parsing](../../graphical-web-frontend/src/app/review-evidence.js), [browser validation tests](../../graphical-web-frontend/src/app/review-evidence.test.js), [view](../../graphical-web-frontend/src/app/views/review-evidence.js) and [responsive styles](../../graphical-web-frontend/style.css).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewMergeAssessmentJourney.java).

## Resolve conflicts in a local worktree

In an acknowledged development review with a conflicting merge assessment, expand **Resolve locally**, choose an unused **Worktree path** and select **Copy resolution commands**. Run the commands at the root of a clone that contains both assessed commits. Native Git creates a linked worktree at the exact source, with a detached HEAD, then merges the exact target into it using the `resolve` strategy. The merge leaves the index and files available for resolution before a commit.

Resolve and commit in the linked worktree, then use the normal Git remote to push the resulting commit to the pull request’s source branch. Refresh the review to assess the updated source and read its applicable requirements. The copied command keeps both assessed object IDs when a branch moves. Use a fresh assessment when preparing a resolution for newer commits. Git's ordinary push rules apply at publication.

For the protected sample with a remote named `origin`, publish the resolved detached HEAD to `feature/navigation` from the linked worktree.

```sh
git push origin HEAD:refs/heads/feature/navigation
```

Web Experience projects the shell commands from the existing authorized Code Review observation. The chosen path lives in the browser and Git owns the linked worktree, index and source ref update. The development control appears only for a conflicting merge-commit preview with the operator’s current merge grant. The browser presents the command for a copy action.

The extended `REQ-WEB-057` first reproduced the missing local resolution control. The passing scenario copies the commands by keyboard and executes them in a native clone after another writer advances the source. It confirms the detached worktree’s `HEAD` and `MERGE_HEAD` still identify the assessed pair and that the original clone keeps its local edit. Git rejects a push over the competing source. The fixture then restores the original source, accepts an ordinary native push of the resolution and confirms that the web assessment is clean at the new source while review requirements remain outstanding.

The affected reactor passed across 27 projects with 64 Cucumber cases in 15 runners, including all 49 architecture cases. The executable JAR with SHA-256 `835d9f9c3a56f5db0d3cb28ecc856e6e198b3979aa88afa90bb3902ad2705174` included all 20 frontend build resources. Firefox desktop at 1440 CSS pixels and Chromium mobile at 390 CSS pixels copied the commands by keyboard. Native Git executed both commands in an isolated local clone and verified the conflicted worktree and preserved original checkout. A normal push to the fixture remote updated the source, and the packaged web service assessed it as clean. Vitest passed all 423 frontend tests. Structurizr exported the updated workspace with its existing hosted-theme end-of-life warning.

```sh
run=$(cat target/merge-conflict-resolution-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb057AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- [Browser controls](../../graphical-web-frontend/src/app/views/review-evidence.js) and [worktree field styles](../../graphical-web-frontend/style.css).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewMergeAssessmentJourney.java).

## Merge execution boundary

This is a read-time observation. The protected command rechecks the binding, merge grant and submitted commits. On success Git advances the target ref. Code Review changes the proposal lifecycle to merged and records the exact old and new target in its audit in one SQLite transaction. Reopening SQLite preserves the source and target submitted for that merge. [Protected merge story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

The development web captures the opening commits for recorded comparisons and line discussions. Protected execution uses the same review lifecycle and accepts a newer submitted revision. Historical standalone merge rows may already contain a later target. The current development workflow rechecks catalog admission at publication and recovers interruptions using the exact Git witness. Shared-user reviewer eligibility and external check-provider provenance remain open. [Development merge evidence](development-web-merge.md), [publication recovery](protected-merge-recovery.md).

[Application query](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReadReviewRequirements.java), [assessment contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewMergeAssessment.java), [current-state snapshot](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java), [shared grant query](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java), [protected execution grant](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java).

[Git application port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedMergePreview.java), [Git object overlay](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitMergePreview.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [governance translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernedReviewPolicy.java) and [development composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java).

[HTTP presentation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java), [frontend validation](../../graphical-web-frontend/src/app/review-evidence.js), [review view](../../graphical-web-frontend/src/app/views/review-evidence.js) and [browser verification](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewMergeAssessmentJourney.java).

## Verification

The initial RED reached a real governed review with a pinned policy and found no operator assessment. A subsequent RED deleted the source and found that the independent permission and strategy disappeared. The executable journey reads the evidence resource, renders it in Chromium, and checks that the source and target refs, stored objects and open review lifecycle survive the assessment.

A separate disposable Git experiment changed different lines of one file on the two branches. The preview reported a clean merge without adding any hosted objects. Executing the existing two-parent merger in the disposable repository then created the combined blob, tree and commit. The experiment also exercised unrelated roots, multiple best bases and a missing commit.

The protected completion regression used a real target ref and reopened its SQLite store after the merge. It first failed because the review returned the merge result in place of its submitted target. After the fix, five Cucumber cases (42 steps) passed for authorized completion, source and target movement, permission revocation, and refreshed evidence. The exact target in Git and the audited result still agree. [Completion contract](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/CompletePullRequestMergePort.java), [restart assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/PullRequestLifecycleSteps.java).

The first full reactor run also found a browser measurement race. A README request from the preceding Code page could enter the individual review's request log. The browser now unloads that document, records requests from a direct navigation, and holds the ref response in the newly loaded review. The focused Maven run passed six cases (55 steps), including the checks for unrelated reads, keyboard focus, Back, Forward and mobile reload. [Direct-link scenario](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PullRequestBrowsingJourney.java), [browser navigation fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb057AcceptanceTest,ReqWeb055AcceptanceTest,ReqPr010AcceptanceTest,ReqGov013AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqPr004AcceptanceTest,ReqPr005AcceptanceTest,ReqPr006AcceptanceTest,ReqPr010AcceptanceTest,ReqWeb056AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

## Results

All 27 Maven projects passed in 07:15 min. The reactor and 208 Surefire XML suites agree on 477 executed Java tests with zero failures or errors, including 265 acceptance cases. The architecture regression contributed 26 passing scenarios. The focused web merge-assessment scenario passed all 15 executed steps. The frontend passed 354 tests across 37 files. The Gherkin parser counted 195 unique requirements and 311 concrete cases. The C4 workspace exported successfully.

The reactor logged 13 SSH shutdown warnings in 13 fixtures. The merge assessment scenario closed cleanly. The packaged launcher stopped gracefully.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-merge-assessment-red.log | `ab1c830c2e273c6d01efa4b434dc74e51236ba04a073f46e2489348cbd63c69f` |
| magrathea-merge-assessment-focused2.log | `c3d6c61f518b7a401ee9d5090c1b0b24cd1b64fc891dd18b368fd04af233c3ec` |
| magrathea-merge-assessment-missing-red.log | `4649c3954ab44887f3bf8118a70c65547d47e340209d89b47617ce25d0dbbae4` |
| magrathea-merge-assessment-missing-green.log | `4fda5b750a24f5cf386ad2989424e90477e210fb9d850299afe62e8568a5c950` |
| magrathea-merge-assessment-ui.log | `aef6c666b8f633cfa95c2c4320d27d911fcf935f7469f35edd52b00803dd7aa3` |
| magrathea-merge-assessment-jar.log | `e584c8e0d25e9e8c1edd49155449ad2eaa6f3d83a76701e3b14c957da60e5ed8` |
| magrathea-merge-assessment-oracle.log | `c3802ff8b35fe88b56ed1769554754277133b2b0e5ef32891b112bdc0fa443eb` |
| magrathea-merge-assessment-inventory.log | `3a1049971a9807e5cb17744c91cbb7f3ca2d5032c193c9e27560bddee5d64511` |
| magrathea-merge-assessment-c4.log | `24f06ad9dbc9786ce1f253917327180f526d72299d8e097e3444feb6cb7821e8` |
| magrathea-merge-assessment-reactor.log | `94d5490d5a4e942b7199ed5e6fe6e3b81a6ad883740d1c013876ffa58a48b09c` |
| magrathea-submitted-pair-red.log | `ed733aaeafac6bf0ccc0e6f52e823b8153547a3ee4166d7aaff20ee53f4bd688` |
| magrathea-submitted-pair-green.log | `bbf4d362a552273017f4bb94719ad1e154e1897e850b80fa886c9b9648c3f687` |
| magrathea-individual-review-direct-red.log | `1641e1f513d25ba448ccdc9dd8a8d83b5dd2e804ca6f559eda348670599a947d` |
| magrathea-submitted-pair-focused.log | `d74d2ca2320b4395a5922858da8b1d81dbc05410a52b052fc6fb51d2e9ec3641` |
