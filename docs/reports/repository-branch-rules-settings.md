# Inspect verified branch rules in repository Settings

Status `implemented-and-validated` for [REQ-WEB-206](../../src/test/resources/features/repository-branch-rules-settings.feature).

Open **Branches → Settings → Branch rules** in a readable governed repository. Search by branch name or page through the authorized inventory. Expand an exact branch to see its verified direct push decision, declared review requirements and merge strategies, and the current availability of merged web deletion.

## Authority and disclosure

- **Namespace Catalog** owns repository visibility and current grants. A repository reader can inspect verified branch rules. Current direct PUSH separately contributes to the existing web mutation admission. Settings loads a fresh admitted branch inventory on navigation and reload.
- **Repository Governance** owns the exact-ref direct push and pull request merge projection. Two branch names can carry distinct decisions at the same Git commit. Settings uses the same bounded projection and formatting as Branches. It displays requirements and counts without exposing the private binding or check declarations.
- **Git Repository** owns the actual symbolic default and exact bounded ancestry. The Settings view interprets the same advertised merged-deletion command, ref eligibility and graph evidence as Branches. It distinguishes the protected current default, a policy denial, missing write admission, unmerged history, unavailable ancestry and an eligible merged branch. The display is advisory. Execution still uses Branches and verifies current Catalog, Governance and Git authority.
- **Web Experience** owns the read-only Settings presentation. Rule rows belong to the exact inventory window and are replaced after search or reload. Unverified authorities show an unavailable state and withdrawn READ conceals the repository. Independent force-update and deletion policies remain open in [ORV-020](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Verification

The semantic RED reached a readable governed Branches inventory and failed because keyboard navigation could not reach Settings. The focused GREEN checked two same-tip branches with different rules, a verified profile revision changing approval counts, current direct push admission, the protected default, a permitted branch moved to unmerged history, keyboard search for a name containing an apostrophe, restored focus, missing rule authority, READ revocation and unchanged native refs. Existing regressions cover the Branches rule disclosure, governed branch mutations and the VANILLA Settings mutation.

The focused run passed four scenarios and 51 steps. Firefox at 1440 px and Chromium at 390 px used isolated copies of the Java 21 executable. Firefox verified the read-only grant case and Chromium verified a direct writer's deletion availability. Both navigated, expanded exact rules and searched by keyboard. Native Git 2.56.1 verified shared tips and ancestry, and every ref and reftable file matched after inspection. The executable SHA-256 is `dd7c9b8362dae9b7b57bea3a7c3583298d0e7f3781ebde5ee878e93c060f5211` and all 20 bundled frontend resources matched the built assets.

The affected reactor passed 37 Cucumber suites, 98 scenarios and 1011 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully.

```bash
run=$(cat target/repository-branch-rules-settings-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb206AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb206AcceptanceTest,ReqWeb205AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb202AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture-source")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Browser** · [repository-settings.js](../../graphical-web-frontend/src/app/views/repository-settings.js), [settings-branch-rules.js](../../graphical-web-frontend/src/app/views/settings-branch-rules.js), [branch-rules.js](../../graphical-web-frontend/src/app/views/branch-rules.js), [repository-branches.js](../../graphical-web-frontend/src/app/views/repository-branches.js), [repository-branch-creation.js](../../graphical-web-frontend/src/app/repository-branch-creation.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-branch-rules-settings.feature](../../src/test/resources/features/repository-branch-rules-settings.feature), [ReqWeb206AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb206AcceptanceTest.java), [RepositoryBranchRulesSettingsJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryBranchRulesSettingsJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Branch inventory evidence](repository-branch-inventory.md)

## Browser readiness in the G01 candidate

The full G01 reactor and an exact-source focused repeat failed because the browser fixture dereferenced a branch rule before it appeared after reload. The fixture now waits for the exact rule's summary and tolerates a redraw while retaining the keyboard activation and every policy, authorization and deletion assertion. The focused REQ-WEB-206 story passed after this test-only change. The earlier full-reactor failure remains part of the evidence; the changed candidate still requires its own full verification. Focused log SHA-256 `badddfb5e065aacc9e8397b1d73cbc27cac277c8dc5b36940d1b2bc8d8422656`.
