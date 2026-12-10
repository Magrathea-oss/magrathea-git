# Inspect recorded pull request checks

In the no-login development web, open a pull request and select **Checks**. The list shows the reported outcome, the tested source commit and the reporter when available. **Next checks** continues the list after 25 results. Back, Forward and reload restore that page. If a saved cursor is unavailable, **First checks** returns to the start of the same authorized review.

A result is **Current** when its tested commit matches the live source. Moving the target alone leaves that result current. Moving the source marks it **Stale** and preserves its original tested commit. A legacy outcome without its tested commit shows **Commit unverified**. When the live branch commits are unavailable, the page says so and preserves the available stored provenance.

The Checks destination sits alongside Conversation, Commits and Files changed, which are familiar destinations for GitHub users. Magrathea uses its own labels for provenance and the validity of its stored results. [GitHub pull request navigation](https://docs.github.com/en/pull-requests/reference/pull-requests#working-with-pull-requests).

## Ownership and access

Code Review owns the stored result for each named check within the repository and pull request. The existing SQLite table is current-state storage keyed by repository, pull request and check name. The application selects a check-only read through its existing evidence contract. Each returned page is a request-scoped projection. The selector filters by evidence kind before the adapter fetches up to 25 rows and one lookahead. The continuation is scoped to its authorized review and to a stored check name. The combined Review status panel still pages approvals and checks.

Namespace Catalog reserves current repository READ. Code Review checks the individual view grant inside the SQLite read transaction before observing the live Git pair and reading the page. Git Repository owns those live commits. The projection uses Code Review's existing source-validity rule. For a governed target, Repository Governance continues to supply the policy from which Code Review projects the required check states. Web Experience follows the advertised Checks relation and maps the result to the current canonical browser location. Withdrawing view access conceals the detail, navigation and results.

The scope is recorded results in the development installation. ORV-051 still requires an external provider admission and credential decision before the roadmap can expose provider-authenticated checks.

## Verification

The meaningful RED reached an authorized review and failed because the detail lacked the checks relation. The same canonical scenario verifies a 28-approval and 28-check history, a separate 25-result page, typed missing and invalid cursors, keyboard navigation, commit and reporter provenance, source movement, legacy results and grant withdrawal. The regression set covers the combined evidence view, governance requirements, unavailable states and the repository read boundary.

The executable JAR with SHA-256 `a922e299b2ae52fba245ccc242910d8b0b66dc13f7d7f7b2b5a59676a3a7e0e9` embeds all 20 frontend resources byte for byte. The isolated installation received Git branches over SSH and recorded a failure with the existing stopped-service CLI. Follow-up pushes moved the target and the source independently. A fresh JVM reported the CLI result as stale with the same tested commit. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels opened both pages, restored them with native browser history and reload, recovered from an unavailable cursor and showed the stale and legacy rows without viewport overflow. [Firefox desktop](review-checks/desktop.png). [Chromium mobile](review-checks/mobile.png).

The packaged governed sample initially returned two missing checks. After recording `build SUCCESS` through the stopped-service CLI and restarting, Checks showed the build as current and security as missing. The mobile browser generated the reporting command for security after the operator selected an outcome.

The initial Firefox harness used Playwright's reload command. A minimal page with fragment links reproduced the additional history entry created by that command. The package check used the browser's native reload and verified Back and Forward before and after it.

The focused Maven run passed 53 Cucumber cases. The final affected reactor passed all 27 modules in 7 min 2 s, with 87 selected Cucumber cases across 32 runners, including 49 architecture cases, plus 15 JavaSpec examples. Vitest passed 418 tests in 45 files. The Gherkin inventory counted 306 requirements and 445 concrete cases. Structurizr exported the eight-interaction RecordedReviewChecks view. The configured hosted theme remains `stale` according to the export warning.

### Commands

```sh
run=$(cat target/web162-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb162AcceptanceTest,ReqWeb160AcceptanceTest,ReqWeb054AcceptanceTest,ReqWeb055AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
node "$run/package/firefox-history.cjs"
python3 "$run/package/probe.py"
python3 "$run/package/governed.py"
java -cp "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web162-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `285d3f2ceebd546c7d38df94ebb70c2e003cdd8db76c7f7c3ee95bcf0c5da313` |
| `focused.log` | `8f75c08023e3b68fc081efcbda39cbd6e50a3ad1360209a75d32f81d1994e9eb` |
| `final-reactor.log` | `0adeee6a07010b8fb998b88e51b249ea1eb90be723df41e8035cac88dff1f244` |
| `frontend.log` | `6011cbeaee9308764c8b47227d2d916b6397c52599e53af56e95a242327458f3` |
| `package/run.log` | `7a02a82e5714d20972bdb338551ed6f511a62bc9fbe9dbb9e12cf100feb9a158` |
| `package/governed.log` | `8097fa905c06b8204578a4d6bcb13098e8e91a7fb457498f5e36dc39b296ef7b` |
| `package/firefox-history.log` | `e187a30adb9e795aff73b3fcdd12f78efb8e547bf14ba9d6b4def023897d3d56` |
| `feature-inventory.log` | `8a60393e2dc1d9e154dcd72e9a29d0ab98b5ab702171168de83598791fe56b32` |
| `c4-json/workspace.json` | `f89a079deab3a9d6b0ffe5a536ef320ef732bb29fa7f8d07b5e4b85ff9eacef9` |

## Implementation paths

- [Code Review evidence contract](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewEvidence.java), [authorized requirements read](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReadReviewRequirements.java), [read composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [SQLite projection](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java).
- [Pull request handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java), [HTTP evidence adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [review navigation](../../graphical-web-frontend/src/app/review-workspace.js) and [Checks view](../../graphical-web-frontend/src/app/views/review-evidence.js).
- [Canonical scenario](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb162AcceptanceTest.java) and [journey assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewChecksJourney.java).
