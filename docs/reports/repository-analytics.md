# Repository Analytics

Open **About → Analytics** in the no-login development web. **Languages** shows the current default branch with byte shares, its measured commit and the analysis time. **Commit authors** shows Git author counts and weekly activity at the captured revision. When Code has a selected commit, its link includes the full commit ID. A direct default Analytics location follows the current default branch when opened. Before the default branch has a commit, the page explains the empty state and leaves the activity relation unread.

Both panels keep their own loading, empty, limit, data and failure states. An unexpected failure includes the matching server log reference. Retrying the failed panel keeps the browser location, author selection and successful panel. An explicit current READ denial clears Analytics, including any previously displayed data from the other panel.

## Ownership and scope

The dedicated destination is a Web Experience projection. Its canonical address identifies a stable repository UUID and optionally an exact Git commit for activity. The language panel's source stays independent of that commit. Its result must describe the authorized repository. Activity must match the repository and the exact requested commit. An unpinned address obtains an activity commit from the authorized default-branch ref snapshot. The shared browser lifetime discards results from superseded navigation.

Git Repository remains authoritative for refs, object contents and recorded commit dates. Repository Analytics continues to own the independent measurement and activity projections. Each request uses the existing Git Repository application READ admission. The combined browser view follows the advertised language and author relations and uses their existing limits. The browser holds the current filter while the view is open. Both reports carry their observation times.

## Verification

[REQ-WEB-187](../../src/test/resources/features/repository-analytics.feature) starts RED at the missing authorized Code link before the first commit. The packaged-shell Cucumber story opens a real SQLite and Git installation, checks the unborn state with no author request, then advances a real default ref while preserving a historical activity commit. It compares the two visible sources against native Git and the authoritative byte report. It exercises Back, Forward and reload at the captured route, a direct default route, mobile width, and keyboard interaction.

The recovery fixture holds an exact HTTP read until its sibling succeeds. It induces a real internal catalog read failure and verifies the displayed server log reference. When Languages retries, the browser retains the selected author, focuses the recovered panel, and omits a second activity or Code tree request. A separate activity failure leaves Languages visible until a fresh exact activity retry receives repository READ denial.

```sh
run=$(cat target/repository-analytics-location)
bash "$run/verify.sh" red ReqWeb187AcceptanceTest
bash "$run/verify.sh" recovery-focused ReqWeb187AcceptanceTest,ReqArch001AcceptanceTest
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/package/probe.py"
git diff --check
```

The selected reactor passes 71 Cucumber cases across 18 runners, including 53 architecture cases. Vitest passes 436 tests in 45 files. The separate JAR run exercises an isolated installation after native SSH pushes. It compares the language report with `git cat-file`, the author report with `git shortlog`, and the activity with Git commit dates. Firefox at 1440 px and Chromium at 390 px restore the pinned destination and follow the direct default route. The C4 workspace exports successfully with the current external theme warning.

The verified JAR has SHA-256 `2544bb037b83a9f9cc100c4776be2641998ed3f8a4304102999ccfc36349a284`. The package comparison matches all 20 frontend resources to the built frontend.

## Automatic language freshness

[REQ-WEB-188](../../src/test/resources/features/repository-analytics.feature) adds background measurement for recently read repositories and automatic Languages updates while Analytics is open. The activity commit and author filter remain captured even when the default branch moves. The time in Languages belongs to its published measurement and stays stable when the Git source stays the same.

Git Repository supplies a read-only value for the symbolic default branch, identified by repository UUID, ref and optional commit ID. Repository Analytics owns the bounded in-process projection. It remembers up to 32 repositories for five minutes from their last successful foreground read. The worker checks up to four repositories per cycle, in rotation. It uses the recorded principal to repeat current authorization and probes the inexpensive default selection before measuring a changed source. A refresh publishes only if its starting observation is still the current entry. Expired entries leave the rotation. Bootstrap waits ten seconds after each cycle by default and closes the subscription at context shutdown. The local setting `magrathea.repository-analytics.refresh-delay` accepts a positive ISO-8601 duration.

An HTTP request still authorizes and captures the complete bounded inventory for its current source before reuse. Reuse requires the same repository, branch, commit and inventory status. This keeps empty, limited and unavailable reads distinct. The browser waits fifteen seconds between settled Languages reads, with one active refresh at a time. It aborts the request on navigation or disposal. An outage hides the previous Languages measurement and permits scheduled recovery. A current READ denial clears the page.

The RED run waited for an automatic request that the previous browser never made. GREEN holds that request at its boundary and proves the new commit was measured by the server before the request could run. The story verifies native Git bytes, captured activity and keyboard focus, actual Git storage outage, scheduled recovery, request cancellation, and authorization revocation. The Cucumber fixture accelerates the server delay to 250 ms. The final affected reactor ran 73 cases across 19 runners including 54 architecture cases. Vitest ran 436 tests. The isolated JAR probe uses the default interval and exercises Firefox at 1440 px and Chromium at 390 px with an actual SSH push while Analytics is open. It compares the updated measurement and captured activity with native Git.

The commands above also apply with `run=$(cat target/analytics-freshness-location)` and the runner set stored there. The focused rerun uses `bash "$run/verify.sh" focused ReqWeb188AcceptanceTest,ReqWeb187AcceptanceTest,ReqWeb043AcceptanceTest,ReqWeb143AcceptanceTest,ReqArch001AcceptanceTest`. The verified JAR SHA-256 is `23342dec4e8501bb9fc1cefe16834d7c0f6e22052917f21c3f4db3cd75f1bdc6`. The C4 export passed with the existing external theme warning.

Project membership remains on [the roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Implementation paths

- [Canonical routes](../../graphical-web-frontend/src/app/route-codec.js), [independent reads and retry](../../graphical-web-frontend/src/app/router.js), [Code About and page integration](../../graphical-web-frontend/src/app/views/repositories.js)
- [Analytics presentation](../../graphical-web-frontend/src/app/views/repository-analytics.js), [language panel](../../graphical-web-frontend/src/app/views/repository-languages.js), [author panel](../../graphical-web-frontend/src/app/views/repository-commit-authors.js), [responsive styles](../../graphical-web-frontend/style.css)
- [Browser and Git evidence](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryLanguagesJourney.java), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb187AcceptanceTest.java), [architecture model](../c4/workspace.dsl)
- [Git default source application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [language application service](../../repository-analytics-reactive-application/src/main/java/works/magrathea/git/analytics/application/RepositoryLanguageAnalytics.java), [bounded observations](../../repository-analytics-reactive-application/src/main/java/works/magrathea/git/analytics/application/RepositoryLanguageObservations.java), [subscription lifecycle](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/RepositoryLanguageRefreshLifecycle.java), [freshness acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb188AcceptanceTest.java)
