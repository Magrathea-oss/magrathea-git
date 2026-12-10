# Repository statistics in the development Code overview

`REQ-WEB-044` is implemented-and-validated for the Git counts in `ORV-007`. A reader opens **About → Statistics** on Code to inspect local branches, tags and the distinct commits reachable from the default branch. The panel identifies that branch, its captured commit when present, and the time of observation. On a historical Code route the selected revision stays in the URL.

## Ownership and bounds

Git Repository Service owns these facts. Its stable repository browsing service resolves the authorized catalog context and rechecks READ for the requested UUID before opening hosted storage. The immutable `GitRepositoryStatistics` record is an application read projection. Its identity is scoped to one repository and observation. It has no durable lifecycle, write permission or profile-editing role. The authorized repository detail advertises a separate statistics relation. The original revision selector keeps its existing bounded page contract.

One read-only JGit reftable stack holds the capture generation for symbolic HEAD, its immediate local target and the two namespace cursors. The cursor counts names under `refs/heads/` and `refs/tags/`. A non-commit tag counts as a tag. Other namespaces, including notes, contribute to neither count. The Git adapter walks every parent of the captured default tip and deduplicates commit IDs. Commits reachable exclusively from another branch or tag are outside this history.

| Observation | Bound | Representation |
| --- | --- | --- |
| Branch or tag names | 1,024 per namespace, one further entry detects overflow | An exact count through 1,024. The overflowing metric carries `limit-reached` without a count. |
| Default-branch history | 2,048 distinct commits, 128 KiB per commit and 8 MiB of commit objects per traversal | An exact count on exhaustion of the graph. A breached bound suppresses the history count. |
| Unborn default branch | No commit at the captured symbolic target | The ref counts remain measurable. History carries `unborn` and omits the commit and count. |
| Access denied or storage unavailable | Current authorization and hosted-storage availability | A failed statistics request supplies no counts. The successful HTTP representation uses `Cache-Control: no-store`. |

The Git adapter runs on the existing bounded Git scheduler. The browser requests statistics on opening the disclosure. Closing and opening again issues a fresh read. A late response after closing or changing repositories cannot reopen the panel. [Stable browsing boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [Git projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GitRepositoryStatistics.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitStatisticsReader.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) and [statistics disclosure](../../graphical-web-frontend/src/app/views/repository-statistics.js).

## Acceptance evidence

The first browser run failed when the authorized repository detail omitted the statistics link. The final acceptance fixture publishes the same refs and objects from a files-format Git oracle into the production reftable store. Native `git for-each-ref` reports 66 branches and 66 tags. Both selector pages have more results after their first 64 entries. Native `git rev-list --count refs/heads/main` reports four commits, including a two-parent merge sharing one ancestor. An unrelated tip, a tree tag and a notes ref exercise the boundaries of each metric.

Chromium opened Statistics with a desktop pointer and a mobile keyboard. The mobile view kept a historical URL while showing the current default commit. After the default history grew beyond 2,048 commits it removed the history count, kept both ref totals and showed the newer tip. The fixture then read exactly 1,024 branches and 1,024 tags. Adding one tag suppressed only its count. Adding one branch suppressed both ref counts while the shortened history still measured one. Revocation concealed the resource and removed the affordance on reload. [Canonical feature](../../src/test/resources/features/repository-statistics.feature), [browser and Git fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryStatisticsJourney.java), [boundary scenarios](../../src/test/resources/features/domain-driven-architecture.feature) and [late-response tests](../../graphical-web-frontend/src/app/repository-statistics.test.js).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb044AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb044AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused run passed 23 architecture cases and the three browser stories. The statistics story passed again with the additional ref-limit checks. Vitest passed 330 cases in 31 files. The C4 workspace exports the revised Git read boundary. [Architecture](../c4/workspace.dsl).

Full Maven verification passed all 27 projects in 4 minutes 55 seconds. Surefire XML and the reactor log agree on 431 executed Java tests, including 237 acceptance cases, with zero failures and errors.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-statistics-red.log` | `73b324ba5ece0d5905102b364ba4c53438e0711bab6dac4ee890a3f9ef370d19` |
| `magrathea-statistics-focused.log` | `3c934101cacfdb006ca41a6965cd64c5f6b599fb1b3bceabe27745a0855570b4` |
| `magrathea-statistics-limits.log` | `a0e5ee013528a004ea660909664af2ea3021bfb5f3f5751870cc945439b30b31` |
| `magrathea-statistics-frontend.log` | `df855153cfda636c9af88bda64bbe3a065eab77fc5cace8d19bf0cbe13137fb6` |
| `magrathea-statistics-reactor.log` | `5e53e881542598983377cd50bb0cb6baaf96047d86851824bbe210ff8e24c4d9` |

Stars, forks, releases and environments still require facts from their own contexts. Maintained descriptions, topics and their editing authority remain open in the [profile roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Recover the Statistics panel

`REQ-WEB-142` is `implemented-and-validated` in the no-login development web. A logged internal failure shows **Error reference**, **Copy reference** and **Try again** in Statistics. A typed Git storage failure also offers retry. The retry replays the advertised report relation under current repository READ and restores keyboard focus to the report. Code retains its selected commit and the browser history stays in place.

Git Repository owns the measured ref, history and storage results. Namespace Catalog supplies the repository identity, current grant and independent creation instant. The panel keeps that catalog instant during a temporary Git failure. A denied retry clears the measures, the creation instant and the obsolete reference and retry action.

The RED reached a real logged HTTP 500 after temporarily renaming the grant table in the isolated browser fixture. The assertion failed on the absent reference. The GREEN passed nine executions and confirmed the log, clipboard, exact authorized request, a genuine typed Git 503 and a denied retry. The selected Code tree stayed in place.

| Evidence | SHA-256 |
| --- | --- |
| Statistics RED | `8778dd4a47b2eb5bd7f86514e2202f633e06d833aa112b591a10bc2288a29c55` |
| Statistics GREEN | `fd97a44184c1470abd6b4a70e1e1e004e96efc47d3cf0842f16e1c10ffc6c2cd` |
| Affected Maven reactor | `d4556270ae3aa38008b19768246a41887ee7fa0e04dba8be239e69eabcbe28ff` |
| Frontend build | `89f0f057d879d9f13d90dab165a4ed2762ffd15d3e237a0e177c09110e51239a` |
| Frontend suite | `7a36c248a98b4963eed0a42c0420160039b9d5ca4f6671e6f676639582945b3c` |
| C4 JSON export | `93ea02bfdfc1d1d7a85df74e112ad3c21f760c669d2e2f1b0c31167dd0d456d3` |

The story passed again after status promotion. Log SHA-256 `488fe9cb5baf654fb697a2a63cae9380d6afcfd1c68cfe8d8a793e46812beeab`.

The Maven reactor passed 58 executed acceptance cases in 11 suites and all 27 modules, including 47 architecture cases. The frontend passed 386 tests in 41 files. Structurizr exported the C4 JSON with a warning about the hosted default theme.

The executable JAR contains all 20 built frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34 the no-login fixture matched the server log and clipboard and recovered the report and focus at 1440 and 390 pixels. The executable SHA-256 is `f1ada1d2bdfd4c56be090f8f1a7ee84235ffd20d7d7c1354f38340e518e4856c`.

- [Desktop](repository-statistics/statistics-error-reference-desktop.png)
- [Mobile](repository-statistics/statistics-error-reference-mobile.png)

```sh
run="$PWD/target/web142-143.ToJKDpby"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export TMPDIR=$(cat "$run/chromium-tmp-location")
runners=ReqWeb142AcceptanceTest,ReqWeb143AcceptanceTest,ReqWeb043AcceptanceTest,ReqWeb044AcceptanceTest,RepositoryCreationDateAcceptanceTest,ReqWeb046AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
bash "$run/story.sh" promoted 142
bash "$run/story.sh" promoted 143
```

[Canonical story](../../src/test/resources/features/repository-statistics.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb142AcceptanceTest.java), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryStatisticsJourney.java), [Statistics view](../../graphical-web-frontend/src/app/views/repository-statistics.js).

## Statistics with an unavailable history object

`REQ-WEB-240` covers an unavailable commit required by the default branch history count. The result uses the existing snapshot problem, and the keyboard retry stays in the selected Code view. The retry reads the current default and repeats repository READ. See [native Git comparisons and recovery evidence](repository-commit-authors.md#recover-analytics-with-an-unavailable-git-object).
