# Git commit authors at a captured revision

Open **About → Commit authors** in the no-login development web. The report lists Git author names and commit counts for up to the newest 128 commits reachable from the selected revision. It shows whether older commits remain and when the report was read. The Code and Commits destinations keep the full commit ID, including after the branch and its tracked `.mailmap` change.

## Requirements and ownership

- **Git Repository** owns the read of objects and the Git history window. The existing stable-repository browsing application authorizes current READ at subscription time and admits the exact requested commit. The native adapter uses the admitted repository's objects in a temporary bare repository. Git `rev-list` counts up to 129 commits to detect older history. Git `shortlog -sn --max-count=128` supplies the groups and order with `mailmap.blob` set to the requested commit's `.mailmap`. The bounded worker applies its native output and resource limits and shares a six-second deadline across the commands.
- **Repository Analytics** projects the immutable Git observation, dates the read in UTC and records how many sampled commits have no displayable author name. Its inputs identify a stable repository and a full Git commit ID. The projection is computed on demand and uses no durable store. Rows contain only the author name and count. Catalog and Identity and Access retain their existing authority for repository metadata, access and membership.
- **Web Experience** declares the authorized HAL affordance and serves a non-cacheable report for the requested commit. The browser validates the returned repository, commit and counts before rendering. The dedicated route works on reload and in browser history. The About link retains focus while other Code panels load at the same revision. A retry repeats the same read and restores focus after recovery.

`GitCommitAuthors` is an immutable observation keyed by repository UUID and commit ID. Its row values have unique display names and positive counts whose sum fits the sampled history window. Each read records whether older commits remain. `RepositoryCommitAuthorAnalytics` is an application service and its `Report` is a presentation projection.

The source requirement is [REQ-WEB-185](../../src/test/resources/features/repository-commit-authors.feature). It is functional and non-functional Story BDD because it exercises visible behavior, Git integration, bounded reads, recovery and current authorization. The [architecture stories](../../src/test/resources/features/domain-driven-architecture.feature) cover application admission and rejection of a mismatched Git observation. ORV-043 remains partial, with time-series activity and membership views outside this author-count slice.

## Verification

The initial RED reached the missing authorized author-report relation. A later navigation RED showed that the captured report's tabs and current-ref copy did not describe its revision. A delayed Languages read reproduced keyboard focus loss before activation. GREEN exercises a short history with no mailmap, a 128-commit window, two aliases mapped to one author, two emails with the same displayed author name, the two captured mailmaps across a ref update, browser history and reload, exact Code and Commits destinations, a real storage outage and retry, and a revoked READ grant.

```sh
run=$(cat target/commit-authors-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb043AcceptanceTest,ReqWeb044AcceptanceTest,ReqWeb142AcceptanceTest,ReqWeb143AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb183AcceptanceTest,ReqWeb184AcceptanceTest,ReqWeb185AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/package/probe.py"
git diff --check
```

The selected acceptance reactor executes 69 cases across 17 runners, including 53 architecture cases. Vitest passes 434 tests in 45 files. The separate artifact check pushes commits and a mailmap change over SSH, checks both captured windows against native Git, matches 20 packaged frontend resources and exercises the report in Firefox at 1440 px and Chromium at 390 px. The independent browser check delays the real Languages request and confirms the focused author link survives its settlement and accepts Enter. The selected Cucumber run logs owner-only SSH fixture warnings while exercising web reads in its test context. The isolated JAR check verifies the SSH push path separately.

The tested executable JAR has SHA-256 `ff3f507c0dc14a23446d4f7c9ffda6eeedf9578e0ffee9f5fdab4a74454340e0`.

## Compare weekly activity

**Weekly activity** uses the same sampled commits as the author table. It shows twelve consecutive Monday-based UTC weeks through the selected commit's week. The initial view shows all sampled commits. Select one Git author to see their counts, with the same bar scale and numerical values in each view. The separate count below the table includes sampled commits with recorded dates outside these weeks. The history notice above the author table describes commits beyond the 128-commit sample.

Git Repository remains authoritative for objects, names and recorded committer dates. Under the existing process limits and shared six-second deadline, the hosted adapter runs `git log --use-mailmap -z --format=%ct%x00%aN --max-count=128` for the same commit and mailmap used for shortlog. The optional immutable date rows belong to that captured observation. They must match the sample size and named totals before Repository Analytics can project them. The weekly projection groups the recorded epochs in UTC and accounts for every sampled commit across the weeks and the outside bucket. It has an on-demand lifecycle and uses no persistent store. If a dated read exceeds its budget, the report keeps its shortlog table and identifies weekly activity as unavailable.

The [REQ-WEB-186 story](../../src/test/resources/features/repository-commit-authors.feature) failed RED on the missing twelve-week representation. GREEN matches all calendar counts and per-author counts against native Git. The fixture includes different author and committer dates, opposing recorded offsets straddling a UTC Monday, zero-count weeks, early and future-dated ancestors, a moved branch with a changed mailmap, and a native output limit triggered by repeated long author names. The mobile browser compares the normal and filtered results with native Git and the limit case verifies that the existing author table still renders. Revoked repository READ conceals the report.

The same affected-reactor command above was rerun with `run=$(cat target/commit-activity-location)`. It passed 70 executed cases across 17 suites, including 53 architecture cases and both author-report requirements. `npm --prefix graphical-web-frontend test` passed 434 tests in 45 files. The isolated `python "$run/package/probe.py"` used real SSH pushes and checked native Git and keyboard filtering in Firefox at 1440 px and Chromium at 390 px, including the captured calendar after the mailmap changed. The verified JAR SHA-256 is `cbc4b5e972ad5714478960d018c06298a0ba784a2f9f09b92f5168c3978f9388`. The Structurizr JSON export also passed with the existing external theme warning.

The author and weekly activity panels also appear in the dedicated Analytics destination beside the automatically refreshed default-branch language measurement. Project membership views remain on the roadmap. See [Analytics source and recovery](repository-analytics.md) and [the roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Implementation paths

- [Git observation](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GitCommitAuthors.java), [read application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [native Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeCommitAuthors.java)
- [Analytics application service](../../repository-analytics-reactive-application/src/main/java/works/magrathea/git/analytics/application/RepositoryCommitAuthorAnalytics.java), [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryCommitAuthorsRestHandler.java), [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java)
- [Weekly activity projection](../../repository-analytics-reactive-application/src/main/java/works/magrathea/git/analytics/application/WeeklyCommitActivity.java), [author and activity presentation](../../graphical-web-frontend/src/app/views/repository-commit-authors.js), [weekly table styles](../../graphical-web-frontend/style.css)
- [Local composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [open development route admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [authenticated route admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java)
- [Browser router](../../graphical-web-frontend/src/app/router.js), [canonical addresses](../../graphical-web-frontend/src/app/route-codec.js), [repository navigation and About](../../graphical-web-frontend/src/app/views/repositories.js)
- [Native Git, browser and HTTP acceptance journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitAuthorsJourney.java), [architectural component view](../c4/workspace.dsl), [runtime flow](../arc42/06-runtime-view.adoc)

## Recover analytics with an unavailable Git object

`REQ-WEB-240` is `implemented-and-validated` for Commit authors and Statistics in the acknowledged no-login development web. Native Git 2.56.1 supplies the expected author groups and reachable count. With a recorded mailmap blob removed, native `shortlog` reports the unreadable object on stderr and returns fallback names with exit code 0. With a required ancestor removed, `rev-list --count` fails while traversing the commit graph. The story first reproduced HTTP 200 with fallback names for the missing mailmap.

Git Repository owns the required read inputs. The native author reader captures the mailmap blob ID through `ls-tree` at the selected commit and checks the bounded diagnostics before publishing the shortlog observation. A revision with an absent mailmap entry uses the names recorded in Git. Statistics translates recognized JGit errors from its bounded history walk into the same typed snapshot outcome. Namespace Catalog supplies current READ for the repository UUID before reading Git. Repository Analytics derives its presentation from the authorized Git observation. Web Experience handles the existing problem and retry contract. These reads have an on-demand lifecycle.

Chromium verifies the unavailable author panel with the tracked blob removed, then restores its exact captured report by keyboard after the branch and mailmap move. The story also removes the selected tree and an ancestor in the admitted history window. Statistics withholds its measurements under the ancestor fault. Languages keeps returning the inventory of the intact current default tree. Keyboard retry recovers a fresh Statistics count from the open historical Code view. HTTP checks cover safe no-store problems and current READ denial. An independent limit in the optional dated Git read still allows the complete shortlog observation.

The fault matrix uses individual loose-object removal and restoration. Deployment, whole-repository integrity checking, packed-object fault injection and additional browser engines remain outside this validation. The fixture runs `git fsck --strict --no-dangling` after restoring its objects.

### Verification commands

The focused Cucumber run passed one scenario and ten source steps after reproducing the meaningful RED. The packaged loopback HTTP probe passed with Java 21 and executable SHA-256 `b475296427e4a33eb331aee6bf757b4d90e0b465d748ba4afffdd092a192e46a`. The frontend suite passed 465 tests in 48 files. The Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciles 60 features, 384 requirements, 4,413 steps and 535 concrete cases.

The final affected Maven reactor passed 69 executed Cucumber scenarios in nine suites, including all 60 architecture regressions. The Maven selection reports other feature cases as skipped.

```bash
run=$(cat target/statistics-object-recovery-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb043AcceptanceTest,ReqWeb044AcceptanceTest,ReqWeb046AcceptanceTest,ReqWeb142AcceptanceTest,ReqWeb185AcceptanceTest,ReqWeb187AcceptanceTest,ReqWeb188AcceptanceTest,ReqWeb240AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb240AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

### Git object recovery paths

- **Git Repository** · [Native author reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeCommitAuthors.java), [statistics history reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitStatisticsReader.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-commit-authors.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb240AcceptanceTest.java), [browser and native Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitAuthorsJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-240), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl), [Statistics](repository-statistics.md#statistics-with-an-unavailable-history-object)
