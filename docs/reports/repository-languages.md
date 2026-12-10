# Default-branch languages in the development web view

`REQ-WEB-043` is implemented-and-validated for the Languages section of the Code overview sidebar (`ORV-008`). In the acknowledged single-operator development installation a reader can see the leading language without logging in. Expanding the summary shows the percentage of classified bytes for each language, the default branch, its captured commit and the computation time.

## Ownership and source

Git Repository Service supplies an immutable source document for one stable repository UUID. Each subscription resolves the authorized catalog context, rechecks READ and verifies the UUID in the hosted result. The Git adapter captures symbolic HEAD and its commit once, then reads the tree on its bounded Git scheduler. Repository Analytics translates the file inventory into a dated, versioned projection on a separate bounded scheduler. Web Experience advertises the link on authorized repository detail and serves the JSON response with `Cache-Control: no-store`.

The source and measurement records have the lifetime of one read. The Git commit, tracked attributes and blob sizes determine the result under a given algorithm. A reload can observe a newer default commit even on a historical Code route. The selected browsing revision stays in the URL. Profile editing, contributor identity, historical trends and long-lived indexing remain open roadmap work.

## Comparison with GitHub

The GitHub Linguist repository places Languages in the overview alongside About, Releases, Packages and Contributors. GitHub documents default-branch statistics and reports language totals in bytes. Magrathea uses the same placement and unit. It keeps the first share visible and puts the full distribution, captured commit and timestamp behind a native disclosure. The supported language list and traversal budget are specific to Magrathea, so the percentages can differ for the same repository. [Linguist repository overview](https://github.com/github-linguist/linguist), [GitHub repository languages](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-repository-languages) and [GitHub language totals](https://docs.github.com/en/rest/repos/repos#list-repository-languages).

## What the percentages measure

`language-bytes-v1` groups regular and executable files by supported name or extension. It counts the uncompressed Git blob size once per included path and divides each language total by the sum of classified bytes. Equal totals are ordered by language name. The Git adapter uses object metadata for ordinary source files. The classifier does not inspect content to identify file formats.

Tracked root and nested `.gitattributes` supply the recognized Linguist attributes. A supported `linguist-language` value overrides the filename. The classifier skips unknown overrides and files marked generated, vendored, documentation or undetectable. It also skips unmatched names, attribute files, symbolic links and submodules. Host-local and global Git attributes have no authority over the result. The supported extensions, special names and weights are defined in the [Analytics application service](../../repository-analytics-reactive-application/src/main/java/works/magrathea/git/analytics/application/RepositoryLanguageAnalytics.java).

| Git input | Maximum per measurement |
| --- | --- |
| Tree entries, including directories | 2,048 |
| Tree-entry depth, root entries at depth zero | 32 |
| Path length | 4,096 bytes |
| Captured commit size | 1 MiB |
| Combined tree object sizes | 1 MiB |
| Combined tracked attribute file sizes | 64 KiB |

An unborn branch has no commit or counts. A completely measured tree can have zero classified bytes. A budget violation returns the branch, captured commit and a limit status and omits every count. A denied or unavailable source supplies no distribution. [Git inventory adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitDefaultBranchInventory.java).

## Executable evidence

The first Cucumber run failed because the authorized repository detail lacked its Languages relation. The browser journey creates a repository without login and checks the unborn state. It then commits 10 Java bytes, 20 Python bytes and 30 Rust bytes, with a nested tracked override that disagrees with the root override. A contradictory host-local rule and excluded files leave those totals intact. Desktop pointer and mobile keyboard input open the breakdown and Chromium verifies 50% Rust, 33.3% Python and 16.7% Java.

The next commit raises Java to 50 bytes. Reloading the old revision displays 50% Java, 30% Rust and 20% Python for the new default commit. Opening the selected history omits the default-branch summary. Reloading history and returning to Code restores the measurement for the default tip. A 65,537-byte attribute file produces the limit state, and revoking the repository read grant conceals the API data and browser panel. The architecture outline checks the new inventory operation for identity, authorization, cold subscription and failure handling. [Canonical story](../../src/test/resources/features/repository-languages.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryLanguagesJourney.java) and [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb043AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused run passed the new browser story, the repository layout and revision-selection journeys, and 22 architecture cases. The frontend suite passed 326 tests in 30 files.

The original layout regression caught a 15-pixel scrollbar shift at 1440 × 900. The compact disclosure restored the approved content axis. The first full reactor run also caught default-branch provenance appearing in the historical Commits view. Restricting the summary to Code restored the existing selected-history assertion. A new step exercises the return from reloaded history to pinned Code.

The final full Maven verification passed all 27 projects in 4 minutes 51 seconds. The reactor log and Surefire XML agree on 429 executed Java tests, including 235 acceptance cases, with zero failures and errors.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-languages-red.log` | `7b0a9c9f6e5c7a2a53386328ca8de2da77295743d229c67efb809d43e4df535f` |
| `magrathea-languages-final-focused.log` | `07c6e46fa92aa08dd1f638e48bbda15295f8c9b4988c2a47ac39e207276e0bed` |
| `magrathea-languages-frontend-final.log` | `80c1a170da9f2746c618bf7744f39c911ba8c43e14d984f9c58f43f0ff14d0de` |
| `magrathea-languages-reactor-final.log` | `07e7c500eb6811e618b3a50ea34f3250395c6f62b7ec9cbe5b6cac16aa6da3e3` |

The C4 workspace exported successfully. Its RepositoryLanguageAnalytics component view contains Web Experience, the Analytics service and the authorized Git read boundary with two application calls. External theme validation is `blocked` because the host could not resolve `static.structurizr.com`. [C4 workspace](../c4/workspace.dsl).

## Recover the Languages panel

`REQ-WEB-143` is `implemented-and-validated` in the no-login development web. An unexpected Languages read shows its validated log reference in the panel. **Try again** repeats the existing report relation and restores focus to the panel. Repository Analytics measures the current default-branch tip under current repository READ, and Code retains the commit in the browser location. A denied retry clears the report and obsolete error actions.

The RED reached a genuine logged HTTP 500 after temporarily renaming the grant table in the isolated fixture. The assertion failed on the absent reference. The GREEN passed eight executions. It matched the log and clipboard, advanced the default branch before retry, checked the new byte shares and the older selected Code revision, and verified a denial after grant revocation.

| Evidence | SHA-256 |
| --- | --- |
| Languages RED | `59383c5e406c7b5d31923185e9e740ee498de00807867b564c208ff8b75ba2ba` |
| Languages GREEN | `0b81f59cd6d9dbc4cf7dd4eb214d45e41a2e76193290e3800d7e4dfbbedcece5` |

The story passed again after status promotion. Log SHA-256 `abd75172141f3beb3a4541c14e54ded3adc5777652563f5e6e0f2a4a618c958b`.

The executable JAR contains all 20 built frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34 the no-login fixture matched the server log and clipboard and recovered the report and focus at 1440 and 390 pixels. The executable SHA-256 is `f1ada1d2bdfd4c56be090f8f1a7ee84235ffd20d7d7c1354f38340e518e4856c`.

- [Desktop](repository-languages/languages-error-reference-desktop.png)
- [Mobile](repository-languages/languages-error-reference-mobile.png)

[Shared Maven, frontend and C4 verification](repository-statistics.md#recover-the-statistics-panel), [canonical story](../../src/test/resources/features/repository-languages.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb143AcceptanceTest.java), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryLanguagesJourney.java), [Languages view](../../graphical-web-frontend/src/app/views/repository-languages.js).

## Recover Languages with an unavailable Git object

`REQ-WEB-241` is `implemented-and-validated` in the acknowledged no-login development web for the required default commit, subtree, source blob and committed attribute cases. Native Git 2.56.1 supplies the fixture's object IDs, blob sizes and committed attribute values. The older root rule classifies the fixture asset as JavaScript. At the current commit the nested rule changes it to Kotlin. Removing the nested attribute blob makes native `git check-attr --source=<commit>` return the JavaScript fallback with exit code 0. The healthy inventory and the recovered browser show the Kotlin share from the restored rule.

The focused RED received the generic storage problem for the missing committed attribute blob. Git Repository now translates recognized required-object errors from the inventory and committed-attribute reads into its existing snapshot outcome. The `GitSourceInventory` application projection records the repository UUID, captured default branch and commit, status and immutable file observations. Repository Analytics classifies these facts and can reuse a matching recent projection only after Git supplies an authorized capture. Namespace Catalog supplies current READ. Web Experience presents the typed no-store failure and existing retry action.

The fixture warms the measured report before withholding each required object. During the fault, the HTTP response withholds language shares, totals and object or path details. The older captured author report remains readable. Statistics still counts the default history when the fault affects only tree inputs. The mobile Code retry recovers exact native bytes without reloading the pinned tree. The Analytics retry leaves captured activity and the selected author in place. Revoking READ before retry conceals Analytics during the same object fault. The fixture runs `git fsck --strict --no-dangling` after restoring its objects.

The evidence uses Chromium and individual loose-object removal and restoration. Packed-object corruption, additional browsers and production deployment remain outside this validation.

### Verification commands

```bash
run=$(cat target/language-object-recovery-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb043AcceptanceTest,ReqWeb044AcceptanceTest,ReqWeb142AcceptanceTest,ReqWeb143AcceptanceTest,ReqWeb185AcceptanceTest,ReqWeb187AcceptanceTest,ReqWeb188AcceptanceTest,ReqWeb240AcceptanceTest,ReqWeb241AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb241AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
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

The focused GREEN passed one scenario and ten source steps. The packaged loopback probe passed with executable SHA-256 `8fa7e9fcc4ef53b032fb8016ea90f10848735e396b320598553eabeee0547b78`. The frontend suite passed 465 tests in 48 files, and the Structurizr JSON export passed with the existing external theme warning. The Gherkin inventory reconciles 60 features, 385 requirements, 4,423 source steps and 536 concrete cases.

The affected Maven reactor passed 70 executed Cucumber scenarios across ten suites, including 60 architecture regressions.

### Language recovery paths

- **Git Repository** · [Hosted default branch inventory](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitDefaultBranchInventory.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-languages.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb241AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryLanguagesJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-241), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)
