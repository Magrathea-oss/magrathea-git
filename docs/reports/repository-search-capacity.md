# Large Git fixture search capacity in the development web

Status `implemented-and-validated` for the verification-only [REQ-WEB-207](../../src/test/resources/features/repository-search-capacity.feature).

The existing file finder and fixed-string source search were exercised at their Git traversal and source-byte limits. Native Git established an early and late match in both fixture commits. The application returned the early result under its current budget and explicitly reported `WORK_LIMIT`. The browser kept the result pinned after the default moved and displayed that other matches could be missing. Withdrawing READ concealed the results and cleared the reloaded browser.

## Workload and ownership

- The native fixture creates a 12,000-file commit across 120 directories and a separate commit with 400 UTF-8 source files totaling 18,896,278 bytes. A filename query and a literal source query hit the traversal budget in the first commit. The source query in the second commit hits the existing 16 MiB read budget. `git ls-tree` and `git grep -I -n -F` identify both markers and confirm which ones fall outside the application's bounded work.
- Git Repository owns source, revision, traversal and resource limits. Namespace Catalog authorizes every request under the repository UUID. Web Experience renders the captured results and their partial status. The tests exercise existing routes, readers, scheduling and browser behavior.
- The packaged workload uses eight distinct ready VANILLA repository UUIDs with independent copies of the two commits. The development profile configures two hosted Git read workers with 32 queued tasks per worker. Every HTTP response must match the requested repository, pinned commit, path, line and limit status where applicable. Repository detail participates as a separately checked concurrent read.
- Two separate Java 21.0.11 JVMs on the same AMD Ryzen AI Max+ 395 Linux workstation ran the loopback workload with Git 2.56.1. Each run warmed all repository and operation combinations, then took 24 serial and 24 mixed samples per operation. Mixed waves issued eight HTTP requests at once with two requests per operation. Latency includes local connection, HTTP response and body transfer. p50 uses the median and p95 uses nearest rank.

## Observed latency

Each cell shows p50 / p95 in milliseconds for one run.

| Operation | Serial run 1 | Mixed run 1 | Serial run 2 | Mixed run 2 |
| --- | ---: | ---: | ---: | ---: |
| Filename search at the tree limit | 7.29 / 9.25 | 13.54 / 42.70 | 7.12 / 8.67 | 18.67 / 80.43 |
| Source search at the tree limit | 15.09 / 17.41 | 45.53 / 55.67 | 14.62 / 17.71 | 22.12 / 65.85 |
| Source search at the byte limit | 33.58 / 34.94 | 39.33 / 61.67 | 42.28 / 44.53 | 54.51 / 87.66 |
| Repository detail | 2.48 / 5.38 | 6.11 / 6.93 | 2.42 / 5.53 | 6.08 / 8.02 |

These measurements apply to the warmed synthetic workload and host. Production load, other hardware, and manual screen-reader acceptance remain open. The workload defines no latency SLO.

## Verification

The first acceptance run reached the revocation check and exposed an incorrect fixture expectation of HTTP 404. The existing search contract returns 403 for revoked READ. The corrected scenario checks the exact problem status, absence of returned paths and reloaded browser concealment. This is verification of existing production behavior.

The focused reactor passed 59 scenarios and 283 steps, including the existing application architecture and search suites. The verified executable SHA-256 is `31d03a1bd7602f8a7f2a3b56f0446b3f249ffa2f0bbea3d3e6b0ee91a492a3e7`. Its 20 bundled web resources match the production frontend build. The measurement artifacts record both runs under the isolated package fixture.

The affected reactor passed 15 Cucumber suites, 71 scenarios and 463 steps. Frontend verification passed 452 tests and the C4 model exported successfully.

```bash
run=$(cat target/repository-search-capacity-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" final-focused ReqWeb207AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb178AcceptanceTest,ReqArch001AcceptanceTest
python3 "$run/package/probe.py" "$(cat "$run/package/fixture-source")"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Acceptance** · [repository-search-capacity.feature](../../src/test/resources/features/repository-search-capacity.feature), [ReqWeb207AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb207AcceptanceTest.java), [RepositorySearchCapacityJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositorySearchCapacityJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Quality scenarios](../arc42/10-quality-requirements.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Existing search evidence](repository-file-finder.md)
