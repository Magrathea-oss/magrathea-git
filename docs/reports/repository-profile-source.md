# Opening the source of a repository's About excerpt

`REQ-WEB-042` is implemented-and-validated for the document provenance part of `ORV-003`. In development mode a reader can open Code without logging in, read an excerpt and follow **Excerpt from** to the complete file. The visible link names the file and the first twelve hexadecimal characters of its commit. Its accessible name and canonical URL carry the full object ID. A heading-only document gets a **Source document** link.

## Ownership and authority

About is a Web Experience presentation projection. Git owns the file, its path within the tree and its immutable content. Namespace Catalog owns the repository identity and lifecycle. The browser builds the link from the current repository UUID and the returned document's exact path and commit. The existing file application boundary checks current read permission on navigation and reload. An excerpt has no independent persistence or editing lifecycle.

The current READY creation coordinator authorizes creation against the stable parent and can replay the original creation result. The Git default-branch command independently requires current admission at the stable repository UUID, including an authoritative READY row. That command now has acceptance evidence for readable legacy-only repositories and missing UUIDs. The maintained description and topics still need an ownership and editorial permission decision. [Git write admission evidence](repository-default-branch-setting.md#validate-the-ready-write-boundary-for-the-about-prerequisite) · [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc#orv-profile-prerequisite).

## Verification

The first browser run failed with an excerpt and a plain filename in About. The browser had no link to the captured revision. The passing run used a real repository with both a README and `Project.md` on the default commit, and an earlier commit containing only the project document. It checked which paragraph was shown in each case. On a 390-pixel viewport a physical pointer followed the old link after the branch had advanced and both the filename and contents had been superseded as the source of About. The destination and a reload returned the full original file, including the paragraph omitted from the excerpt. Revoking the direct READ grant and reloading removed the file and its provenance from the page.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb042AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused browser scenario passed. Vitest passed 321 tests in 29 files. All 26 Maven projects passed with 427 executed Java tests, including 233 acceptance cases and the repository browsing architecture regressions. Surefire reported zero failures or errors.

| Local log | SHA-256 |
| --- | --- |
| `magrathea-about-source-red.log` | `dea1b396ab6b9f0ea52e60ee12812cd17a9bff95abaac61197f3210f2dd02bf7` |
| `magrathea-about-source-green.log` | `a4fa5f0523ef9708744382a43d664acc7fb5699367ebbbeb0b21dea1b78554c4` |
| `magrathea-about-source-frontend.log` | `5946f969ce826d15a370bf9a4c07a4fddcfda31c8d5244ee74fdc65d846d9e72` |
| `magrathea-about-source-reactor.log` | `d22c40fd4da1c2e13746171f73f994ab19cb8c6a654e63c765cb09b7140d13b6` |

## C4 evidence

The stable repository browsing view now uses Git Repository Service component scope and shows both calls to the external Namespace Catalog container. The startup view shows the three validator calls made during Spring initialization. The previous operator-to-validator messages had no corresponding runtime invocation. Structurizr 2026.06.28 parsed and exported the complete workspace. The exported dynamic views contain five browsing interactions and three startup validation interactions.

```sh
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-profile-c4
```

Full theme validation is `blocked`. The configured external default theme uses `static.structurizr.com`, which did not resolve from the host. [C4 workspace](../c4/workspace.dsl).

## Implementation and checks

- [Canonical requirement](../../src/test/resources/features/repository-profile-source.feature), [Cucumber suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb042AcceptanceTest.java), [browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [Git and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryProfileSourceJourney.java).
- [Widget projection](../../graphical-web-frontend/src/app/repository-widget-projection.js), [About rendering](../../graphical-web-frontend/src/app/views/repositories.js), [projection checks](../../graphical-web-frontend/src/app/repository-widget-projection.test.js) and [rendering checks](../../graphical-web-frontend/src/app/repository-v8-composition.test.js).

## Recover the About excerpt

When the selected source read fails unexpectedly, About shows a copyable
reference for the matching server log entry. **Try again** repeats the
advertised file relation for the same repository UUID, commit and path. Code
keeps its selected file listing. A typed Git outage also admits a retry.
The current READ check can deny a retry and clear the excerpt, source link,
full project document and old recovery actions.

Git Repository owns the immutable source bytes and path at the captured commit.
The browsing application reads them under current Namespace Catalog READ.
Web Experience selects a document from the authorized root snapshot, validates
the result against the captured identity and projects the first prose
paragraph. The request and reference live only in the current browser view.
[Browser orchestration](../../graphical-web-frontend/src/app/router.js) ·
[About rendering](../../graphical-web-frontend/src/app/views/repositories.js) ·
[Canonical story](../../src/test/resources/features/repository-profile-source.feature) ·
[Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryProfileSourceJourney.java).

The first `REQ-WEB-145` run received a real HTTP 500 from the file read and
failed because About omitted the associated reference. An intermediate
recovery assertion treated focus in the pending panel as completion. The
corrected assertion waits for both the restored excerpt and panel focus.
The passing scenario matches the clipboard to the server log, advances the
selected branch before retry, and verifies the old source link and exactly one
repository request. It exercises a typed HTTP 503 by moving the isolated Git
fixture after the root tree loads. It also verifies HTTP 403 after grant
revocation between attempts.

```sh
run="$PWD/target/web145.doVNxkQf"
bash "$run/story.sh" red 145
bash "$run/story.sh" green 145
bash "$run/story.sh" regression 042
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
java_tmp="$run/java-tmp"
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=ReqWeb145AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb139AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb144AcceptanceTest,FileReadReferenceAcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$java_tmp" \
  PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21/bin:$PATH" \
  python3 "$run/package.py"
bash "$run/story.sh" promoted 145
```

The affected reactor passed 59 acceptance cases across 11 suites and 27
modules, including 47 architecture cases. The frontend production build and
386 Vitest tests in 41 files passed. The C4 workspace exported to JSON and
reported a warning about the hosted default theme.

The executable JAR contains the 20 verified frontend resources. Chromium
matched the copied reference to one server log entry and restored the exact
excerpt, source link and focus without another repository read. This passed
at 1440px and 390px without login, and at 1440px with LOCAL authentication.
The LOCAL run also verified anonymous denial and byte equality for the
authorized file. [No-login desktop](repository-profile-source/about-error-reference-open-desktop.png) ·
[No-login mobile](repository-profile-source/about-error-reference-open-mobile.png) ·
[LOCAL desktop](repository-profile-source/about-error-reference-local-desktop.png).

| Evidence | SHA-256 |
| --- | --- |
| Story RED | `1fe3f8a5fe3796177e7f0e7f0c8d934b2ebc34cf4dc8674a558b47dc541cfb27` |
| Intermediate focus assertion | `ce46a8257d4791dcb1c00fb93cca7c791a4484875d05efb60c0052b3afda185e` |
| Story GREEN | `e812e28489248d80b3954d6711b163e2d41dfe5d1ce51d756e128f7cd8c06be6` |
| Original source-link regression | `3a519965ee8d2c45d0b757398a85703897d0ccba46a611fcbb3339ada1d2a1de` |
| Frontend build | `e29f4a681670419f9a34287b9a188cd3954db5a65032e04015414f316d7afd85` |
| Frontend tests | `7c513fc9d34be9bbfb2b431ccfdedb792a587431caa975d93e9cc418f5f3570b` |
| Affected reactor | `0343f3b2ff2a44106eee235a4ec9e8348352b8b7576b5215635bc26cd11ac7db` |
| Exported C4 workspace | `35be615efb09b4cfab711cf9dc0a3c92b3f4408475154a08568ecf5704e13d4d` |
| Executable JAR | `72375abeff315c401f29724afdbb0cdd825d92285b3f6bc918fee62e82f58e94` |
| Executable JAR browser probe | `4fc5fa9d8d6943194e864d509bc4567116c44b7621a2883c833592fad50f43e0` |
| Final focused story | `cb4338e9a1902cfb259ad90c29e42fc37d10437918472bbd8cba378b54f6b151` |

## Open a project document heading at its Git commit

`REQ-WEB-246` is `implemented-and-validated` for the Markdown project document in Code in the acknowledged no-login development web. The preview keeps the captured literal text and gives each CommonMark heading a link carrying the repository UUID, exact Git commit and source line. Source lines distinguish repeated titles. The link selects its heading on keyboard activation, direct open and reload. An unavailable heading shows its status while the captured document remains readable.

Web Experience obtains heading positions from the existing authorized document read. Git Repository owns the blob bytes and Namespace Catalog supplies the current READ decision at the stable repository UUID. The browser uses the pinned Code route to reopen that revision. The heading projection creates text and links with DOM APIs. The preview treats the repository's HTML as literal text.

The RED confirmed that the original preview had the Git text but lacked heading links. The Story BDD fixture creates native Git commits with ATX and Setext headings, repeated titles, a non-ASCII title, a fenced example and a literal HTML block. It compares the whole preview with `git cat-file`, advances the branch before activating the saved heading and verifies focus after reload and direct navigation. Current READ revocation conceals the document and its links.

The production build uses `mdast-util-from-markdown` 2.0.3 for CommonMark syntax and source positions. The first parser choice failed the existing emitted-output path checks. The final build passes those checks and emits the dependency notices as `/app/third-party-licenses.md`. [Parser documentation](https://github.com/syntax-tree/mdast-util-from-markdown), [exact release](https://github.com/syntax-tree/mdast-util-from-markdown/releases/tag/2.0.3).

The focused test passed one Cucumber scenario and nine source steps. Chromium at 390 pixels and Firefox at 1440 pixels verified keyboard activation, reload and a separate tab against the no-login JAR with SHA-256 `593e1e048b4dad2be5f5f3b780b02221773b45f0dbcf57b225d23e084eb15a77`. Its 21 packaged frontend resources matched the build, including the dependency notices. The production and visual preview builds passed, as did the 465 frontend tests in 48 files. Structurizr exported JSON with the existing external theme warning. The Gherkin inventory reconciles 60 features, 390 requirements, 4,471 source steps and 541 concrete cases.

The first affected reactor found that the About recovery fixture treated the independent Analytics and Activity links as links to the failed document. The fixture now identifies the actual source link, excerpt and full document. The targeted About recovery passed, and the final affected reactor passed 69 Cucumber scenarios across ten suites, including 60 architecture regressions.

### Heading link verification commands

```bash
run=$(cat target/document-heading-links-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb145AcceptanceTest,ReqWeb242AcceptanceTest,ReqWeb245AcceptanceTest,ReqWeb246AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb246AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend run build:visual-preview
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Heading link paths

- **Web Experience** · [Heading projection](../../graphical-web-frontend/src/app/project-document-headings.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [preview and focus](../../graphical-web-frontend/src/app/views/repositories.js), [heading styles](../../graphical-web-frontend/style.css), [package specification](../../graphical-web-frontend/package.json), [lockfile](../../graphical-web-frontend/package-lock.json), [license emission configuration](../../graphical-web-frontend/vite.config.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-profile-source.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb246AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ProjectDocumentHeadingJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [About recovery fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryProfileSourceJourney.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-246), [inventory](../../src/test/resources/features/README.md), [architecture index](../arc42/index.adoc), [component view](../c4/workspace.dsl)

## Open an oversized project document as Raw

`REQ-WEB-302` is `implemented-and-validated` for the packaged no-login browser.
When the exact project document read reaches the preview size limit, About
offers **Open Raw** beside the notice. Web Experience projects the current
repository UUID, captured commit and document path into the established Raw
route only when that repository advertises its Raw read affordance. Git
Repository still owns the bytes and verifies the exact commit and path. The
existing current READ check runs when the user opens or reloads Raw. The
preview and Raw responses retain their existing size limits.

The Story BDD RED reached the real preview limit and found the missing
link. GREEN verified the exact href, lazy loading of Raw on activation,
keyboard navigation after native Git moved `main`, all literal Git text
after reload, and concealment after revoking READ. The focused run passed
one scenario and ten reported steps. The affected reactor passed 95
scenarios and 476 reported steps across 27 Maven projects, including 87 DDD
architecture scenarios. The frontend suite passed 522 tests in 48 files.

The homelab independently reopened the already imported historical
`predecessor` destination. The packaged JAR was mounted read-only in the
isolated Docker Engine runtime. Chromium opened **Open Raw** directly from
About and matched every byte of the 7,350-byte historical README at its
captured commit without login. The first desktop probe encountered the
test driver's 96-Tab navigation cap on that 45-entry repository. The
successful historical probe used a native pointer click. The focused
Cucumber fixture covers keyboard activation.
[Historical import and initial Raw evidence](external-git-import-inventory.md#rehearse-importing-the-two-historical-archives-on-docker-engine).

The workstation's no-login user service restarted with the verified JAR.
It served the new frontend asset and reopened the existing test Repository
UUID. The installation ID and SSH host key matched their pre-restart values.
[Workstation launcher](open-development-web-access.md#run-the-launcher-as-a-workstation-user-service).

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" oversized-document-raw-red ReqWeb302AcceptanceTest
bash "$run/verify.sh" oversized-document-raw-green ReqWeb302AcceptanceTest
bash "$run/verify.sh" oversized-document-raw-affected \
  ReqWeb302AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb145AcceptanceTest,ReqWeb246AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb144AcceptanceTest,ReqWeb230AcceptanceTest,ReqWeb284PackagedIT,ReqArch001AcceptanceTest
npm --prefix graphical-web-frontend test
git diff --check
```

The wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` on Java 21. The homelab and official Gherkin parser logs are recorded in the directory named by `target/oversized-document-raw-location`.

| Raw project document evidence | SHA-256 |
| --- | --- |
| Meaningful RED, `oversized-document-raw-red.log` | `595718d5fe7d0e9b5b6b64a86fbc889366c7d87716a50c28a1ac81d05b839fe8` |
| Focused GREEN, `oversized-document-raw-green.log` | `b05e4111dcf69b6ecd728c6eafd4670944b492f098aa07fbb124bb79f37e63e4` |
| Affected reactor, `oversized-document-raw-affected.log` | `ef842ccfe53c3f5a276597030b9c5b66f7eca38f97222dcc1aaf765a858a5364` |
| Frontend suite, `oversized-document-raw-frontend.log` | `eed36e88d207d24ac5e8161d6ecfed28c672a19199310411a0db5211cddc0c96` |
| Homelab browser, `archive-browser.log` | `d7f7f489f8f585e9490c929da42b77bb7f0561aad5dcb0c8f178b895980eac34` |
| Workstation service handoff, `laptop-handoff.log` | `0d430a49162f87f7dd8245048465aae61c6f642dec17d970177d2367d03df234` |
| Official Gherkin inventory, `gherkin-inventory.json` | `17f2d41e5bb1422d61886f870950edf5aec18d776fe10e9eda47a6ac3f266c29` |
| Verified executable JAR | `c29e264297fccccd899214b728f7beb17ad1c2c9a1306bf7504a724561ed29aa` |

[Executable story](../../src/test/resources/features/repository-profile-source.feature) · [About view](../../graphical-web-frontend/src/app/views/repositories.js) · [Packaged Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb302AcceptanceTest.java).

### Skip the file list to reach About by keyboard

The historical 45-entry repository exceeded the browser driver's original
96-Tab budget for reaching **Open Raw** through the ordinary tab order. Code
now places **Skip files to About** before the file list when About has an
eligible **Open Raw** action. The command becomes visible on focus and moves
focus to the existing named About region. The current revision URL stays
the same. Raw still follows the authorized same-commit read on activation.

The first fixture run exposed an incomplete Git index. After staging all 53
entries, the semantic RED reached the Code view, found the preview notice and
failed because the shortcut was absent. The focused GREEN confirms that
sequential keyboard navigation reaches the visible control before the file
list, moves focus to About, and opens the captured Raw text after `main`
advances. Current READ still governs that saved address. The focused scenario
passed eleven reported steps.

On the already imported historical repository, Chromium reached the new
shortcut in nine Tab presses, focused About, and opened **Open Raw** entirely
by keyboard. It matched the exact 7,350-byte historical README without
login. The active workstation development service also served the new
frontend and reopened the existing sample repository after a restart.

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" project-document-keyboard-semantic-red ReqWeb302AcceptanceTest
bash "$run/verify.sh" project-document-keyboard-green ReqWeb302AcceptanceTest
bash "$run/verify.sh" project-document-keyboard-affected \
  ReqWeb302AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb145AcceptanceTest,ReqWeb246AcceptanceTest,ReqWeb070AcceptanceTest,ReqArch001AcceptanceTest
npm --prefix graphical-web-frontend test
git diff --check
```

The affected Maven reactor passed 93 scenarios and 509 reported steps across
27 projects, including 87 DDD checks. The frontend passed 522 tests in 48
files. `target/project-document-keyboard-location` identifies the browser
and workstation evidence. The executable built for this development
checkpoint has SHA-256
`bae795a129cda5f5c4bb46c2394a9945c28b533f875caebdaa4da3c196539e59`.
The updated offline release package contains this executable. Its checksummed
manifest records the archive, image identity and verification scope.
[Release package evidence](historical-graphical-cutover.md#package-the-keyboard-verified-candidate).

| Keyboard evidence | SHA-256 |
| --- | --- |
| Meaningful RED, `project-document-keyboard-semantic-red.log` | `e373594f978eec65bdb0fe80356ab91b53b6ded58fa824eeba28a963af5e56aa` |
| Focused GREEN, `project-document-keyboard-green.log` | `8fb9c514402a0b74a98b74c881b6a1cc9bbd0b332bc05e4b54acf9a2a1b6c938` |
| Affected reactor, `project-document-keyboard-affected.log` | `407f89634171f9128b2de50962a7d20419ec93cb0f9cf17bd391275c19bb6274` |
| Frontend suite, `project-document-keyboard-frontend.log` | `3eb55d433ebb8d9cb9fe0d4246e7a331f71aac00cab89dd92c5daac1b13236a6` |
| Workspace keyboard route, `archive-keyboard.log` | `3ba9556779d9279e02cb560995973008406d54a641c941c8da9842e704a4821a` |
| Workstation service handoff, `laptop-handoff.log` | `285f9410429b124e0b72506e96de8e1d99b042b44906d4e6b443c271c1a22db0` |
| Official Gherkin inventory, `gherkin-inventory.json` | `8ac6154c2a7c47f29634993131428348f5d90c769aa664c167405e391edba7ba` |
