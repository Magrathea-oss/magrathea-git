# Repository and Git snapshot share links

**REQ-WEB-193** is `implemented-and-validated` in the acknowledged no-login development web.

Open **Share** in the repository header. **Copy repository link** opens the repository's current default branch. **Copy snapshot link** opens Code at the full Git commit confirmed by the displayed read. The URLs can also be selected directly, and Escape closes Share and returns focus to its trigger.

## Source and admission

Namespace Catalog supplies the stable repository UUID. The authorized detail advertises the web shell at the configured public origin. Web Experience checks that the shell and detail refer to the same origin. The existing route codec constructs the canonical browser locations from the repository ID and, for a snapshot, the full commit ID. The title, owning group path and incoming shell alias are presentation data.

The snapshot option requires a successful Git representation matching the displayed repository and selection in Code, a directory, a file or an exact commit. An unborn repository or unavailable snapshot can still present the repository URL. The recipient follows the ordinary catalog and Git read paths under their current access. An unavailable Git object produces the ordinary unavailable Code state.

Public repository visibility and external access management remain separate roadmap contracts. ORV-057 remains `partial` at that scope.

## Verification

The semantic RED reached an authorized unborn repository and failed at the missing Share control. The GREEN story enters through an alternate shell URL. It copies the canonical repository link through Chromium's clipboard, verifies the exact snapshot against native Git, exercises the clipboard-refusal fallback and keyboard focus at 390 px, and follows both links in a clean browser after native Git changes the default ref. The original commit stays pinned while the repository link follows the moved ref. A fresh read of each URL after revocation conceals the workspace.

The existing repository layout scenario caught an overlap in the initial mobile disclosure. The adjusted layout displays the open controls in the header flow. The layout scenario and all 56 architecture scenarios passed with the new story.

An isolated packaged browser probe exercises Firefox at 1440 px and Chromium at 390 px. It delays the Git tree read, opens Share from an alternate shell, and verifies that the menu keeps focus as the matching snapshot becomes available. It also verifies manual copy and Escape. The mobile panel leaves the Code workspace below its visible controls. The tested executable had SHA-256 `a5a7197089fdc73c34476ab9572ef299c44c7a09db1564675ef25a84e7c8044b` and contained all 20 frontend build resources byte for byte.

```bash
run=$(cat target/repository-sharing-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" layout ReqWeb003AcceptanceTest,ReqWeb193AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
```

The focused Maven run passed 58 scenarios and 335 steps. The affected reactor passed 92 scenarios and 773 steps across 36 runners. The frontend passed 452 tests, and the Structurizr workspace exported successfully.

## Changed paths

- **HTTP** · [NamespaceCatalogRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java)
- **Browser** · [share link projection](../../graphical-web-frontend/src/app/repository-share-links.js), [projection tests](../../graphical-web-frontend/src/app/repository-share-links.test.js), [header menu](../../graphical-web-frontend/src/app/views/repository-share.js), [repository workspace](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css)
- **Acceptance** · [requirement](../../src/test/resources/features/repository-share-links.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb193AcceptanceTest.java), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryShareJourney.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)
