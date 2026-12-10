# Approval and check evidence for the current pull request

A developer can open **Review status** on a viewable pull request, inspect and compare its current source and target commits, and choose **Approve this revision**. The panel shows who approved or reported each result, which commits it covers and whether it still applies. A missing branch disables approval. If a branch moves while the panel is open, submitting the old pair leaves the previous approval intact and asks the operator to refresh. [Executable web and merge stories](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

| Change since the evidence was recorded | Approval | Successful check on the source |
| --- | --- | --- |
| Both commits still match | Current | Current |
| Only the target changed | Stale | Current |
| The source changed | Stale | Stale |
| An old row lacks its required commit IDs | Unverified | Unverified |
| The live pair cannot be read and the stored IDs are valid | Unavailable | Unavailable |

The evidence page identifies whether the current viewer approved both observed branch tips. This fact is available on later pages and after a browser reload. The browser displays the recorded approval and offers the action again when the observed pair changes. Repeating the API submission for the same principal and pair remains idempotent. [Protected development sample](development-review-sample.md).

## Compare changes since your approval

Expand **Review status**. **Changes since your approval** offers **Compare source changes** or **Compare target changes** for each branch whose tip differs from the one you approved. Each link opens a direct Git comparison from the approved commit to the observed commit. The comparison uses those two trees even if the branch moves again or was rewound. An unchanged branch has no link.

Code Review reads the viewer’s exact approval from the existing current-state SQLite row keyed by repository, review and reviewer. It selects that row in the same admitted snapshot as the evidence window. The application retains the complete pair in its immutable read projection and derives the current-approval flag from it. Under current Catalog READ and individual review VIEW, the evidence representation includes the viewer’s previous pair only when it is valid and differs from the observed pair. The checks collection omits the pair. A missing branch observation or unverified approval offers no comparison. The browser uses the advertised Compare capability and Git Repository rechecks current repository READ before comparing the selected commits.

The extended `REQ-WEB-054` first failed at the missing previous pair. The passing scenario moves only the target, moves the source backwards, and opens the exact source comparison by keyboard after a further branch update. Native Git verifies the changed paths in both directions. The test also covers continuation past the personal approval row, an unverified historical row, another reviewer’s valid pair, a missing branch and revoked review access. Vitest passed 422 tests, including rejection of an invalid or contradictory previous-approval projection.

The affected reactor passed across 27 projects with 61 selected Cucumber cases in 13 runners, including all 49 architecture cases. The executable JAR with SHA-256 `6531cfc368c3a0a1416589d9da8471ca7d9e7e4e9b330de51c12a86f5a0f6a70` matched all 20 embedded frontend resources. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels opened both comparisons by keyboard and showed the changed paths reported by native Git. Structurizr exported the updated `RevisionReviewEvidence` view. The default hosted theme remains `stale` following its end-of-life notice.

```sh
run=$(cat target/review-since-approval-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb054AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- [Application projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewEvidence.java), [SQLite read](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java) and [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java).
- [Browser parsing](../../graphical-web-frontend/src/app/review-evidence.js), [browser validation tests](../../graphical-web-frontend/src/app/review-evidence.test.js), [review controls](../../graphical-web-frontend/src/app/views/review-evidence.js) and [repository navigation](../../graphical-web-frontend/src/app/views/repositories.js).
- [Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewEvidenceJourney.java).

## Comparison with the GitHub pull request workflow

This evidence captures the original combined figures and actions in **Review status**. The next increments added a summary of required evidence and a dedicated **Checks** tab with independent pagination, using the same stored results. The **Checks** destination follows the familiar pull request navigation in GitHub. [Required evidence summary](review-merge-requirements.md). [Recorded checks](review-checks.md). [GitHub pull request reference](https://docs.github.com/en/pull-requests/reference/pull-requests#working-with-pull-requests).

## Domain and persistence

Code Review owns the approval of a repository-scoped pull request by an identified reviewer. Each reviewer has one current approval. Each named check on that review has one current result. The immutable value object `ReviewedRevision` identifies the observed commits by value. It requires two canonical nonzero Git object IDs. Its validity rules are used by the read projection and by the protected merge repository. Git owns the actual objects and refs. The comparison captured at opening and the current branch observation serve different points in the review lifecycle. [Domain type](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/ReviewedRevision.java) and [domain examples](../../code-review-domain/src/test/java/spec/works/magrathea/git/code/review/domain/ReviewedRevisionSpec.java).

The Code Review application contract scopes each operation to a repository UUID, review ID and current operator. The current-state repository uses the existing approval and check tables. On upgrade it adds nullable commit and reporter columns and preserves old rows without inventing observations. Paged reads return at most 25 rows and validate the continuation against the current review. A duplicate approval of the same pair from one reviewer has no additional effect. The command rechecks the current catalog and review grants and open state under write admission. [Application contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewEvidence.java), [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java) and [web adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java).

Merge execution loads eligible evidence for the proposed revision and still checks the actor, current policy and actual Git tips. Its audit records the source, approval count and successful check names. The protected merge scenario composes the merge executor with its proposal store and real Git. The served development browser operates on lifecycle reviews. A web merge command connecting those paths, policy-backed mergeability, assigned reviewer roles and trusted external CI remain open. [Merge store](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java) and [protected merge assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/PullRequestLifecycleSteps.java).

## Local check reporting

In the open development PR, expand **Report a development check** and choose one of the declared checks and its observed outcome. **Copy command** includes the repository, PR, tested source and explicit outcome. [Browser and terminal verification](development-check-reporting.md).

Run the check on the identified source commit. Stop the development service and run the following from the project directory, using the selected repository UUID, review ID and full tested source commit. The example reports a successful check named `build`. The launcher accepts `PENDING`, `FAILURE` or `SUCCESS`.

```sh
bash scripts/dev-web.sh --acknowledge-single-operator \
  --record-review-check "$repo" "$pr" "$sha" build SUCCESS
```

The launcher records the outcome under the installation lock before starting the app. An old source fails with exit code 3 and leaves the stored result intact. Anyone who can use this acknowledged single-operator browser acts as the same development administrator. The result identifies the reporting operator and records that operator’s statement about the test. External CI execution, evidence history and independent reviewer identity require separate capabilities. [Launcher](../../scripts/dev-web.sh) and [packaged command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewCheckCommand.java).

## Verification

The first bound Cucumber run reproduced two defects. After source movement, the protected merge still counted both earlier approvals. In Chromium the review lacked a link to evidence. JavaSpec generated the value skeleton, reproduced acceptance of invalid commit identifiers and then exercised the pair, source-only, missing-commit and unavailable-observation rules. The sealed hashes bind the final Java source and specification to four successful examples. [JavaSpec trajectory](review-evidence/trajectory.json).

The Chromium story independently changes the target and the source, submits a stale approval, pages across upgraded evidence, removes a branch and checks the effects of closure and revoked grants. The merge story downgrades the fixture to the legacy evidence columns and reopens it through the real schema initializer. It exercises the protected ref with fresh and stale results, including unsuccessful checks and the final audit. A separate packaged launcher run created a repository, seeded two distinct Git commits, granted development review access, opened a PR, stopped the app, reported a check and read it back after restart. It verified that the running service excludes a second reporting process and that an old commit is rejected. [Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewEvidenceJourney.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqPr010AcceptanceTest,ReqWeb054AcceptanceTest,ReqGov013AcceptanceTest,ReqPr004AcceptanceTest,ReqPr005AcceptanceTest,ReqPr006AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

## Verification results

All 27 Maven projects passed in 06:39 min. The reactor log and 205 Surefire XML suites agree on 474 executed Java tests, including 262 acceptance cases, with zero failures or errors. The frontend passed 351 tests in 37 files. The Gherkin parser counted 192 unique requirements and 308 concrete cases. Structurizr exported the seven-interaction RevisionReviewEvidence view.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-review-evidence-red.log | `ee5b24f90617fc2d4f7ebc9ccbfa4d061487ad5ceaa4a85458edd0c5b0b97b08` |
| magrathea-review-evidence-final-focused.log | `95d2c6e6acdb6f3e02f895866b1bc9bf973efd6430d7d07013600a9a42e594b1` |
| magrathea-review-evidence-ui.log | `c65037c2dd5e5a02fd2f0acbc917070f526e45ae4676b2a1067340ffb9bd613d` |
| magrathea-review-evidence-launcher.log | `f7ae717ba2601beedbb2a597d58454292ebbe60e2045054ee97428acd32a67b5` |
| magrathea-review-evidence-inventory.log | `856eb46ac2acc9f9dbfe53c0a04c47bb33747601d3c4040dfdbb49e585380215` |
| magrathea-review-evidence-reactor.log | `47ae9aa46a96264f69147296ae07fc173ad62b18e0a5c1d7cd5696dafe97323c` |
| magrathea-review-evidence-c4.log | `81727d31839cfcda9d5b95d9193b8149f241d72e64fddacaad110ba72e2e2fac` |
