# Open an exact repository revision by hash

Choose **Go to commit** in the revision selector from Code or a directory. A separate button opens the same form when the ref catalog cannot supply choices. The form accepts a full 40-character hexadecimal Git object ID in either letter case and uses lowercase in the canonical link. Submitting a hash opens the repository root at that commit. Reload and browser history restore the same revision. An object can be opened while it remains in the authorized repository's Git storage.

Git Repository owns object identity and type. The existing stable repository browsing application service checks the current catalog context and READ grant for the UUID. Then the hosted reader resolves the exact commit in that repository. Tree and history responses must retain the requested UUID and commit. The browser delegates to the existing pinned Code route and its advertised resources. The form keeps its focus and draft while adjacent reads settle. It does not need the ref catalog to resolve an object ID.

A malformed hash or Git revision expression fails form validation. The later REQ-WEB-276 adds authorized abbreviated object lookup. A missing or non-commit object reports that the commit is unavailable and leaves the selected link intact. A repository with an unborn default shows the selected commit or its exact error on a pinned route. Back restores first-push guidance at the unqualified Code location. A later permission denial clears the content and control on reload. The lookup accepts full SHA-1 object IDs at the repository's existing storage boundary. [Related ref search pagination](repository-ref-search-pagination.md).

## Verification

The RED browser story loaded the default Code snapshot and timed out waiting for a hash opener. Its log SHA-256 is `6690a5318f2cef0c59ebde22832293bcb99c4060fe30283794d1a0494fb7c3bb`.

A subsequent packaged RED used a real commit from another repository. The target was empty and its exact tree request correctly returned 404, but first-push presentation hid the error. Its log SHA-256 is `8aeb644e9a14a150b9e391dc515d9258088f611dcdbd7918520c5c071cc761cc`. The initial reactor run was stopped after this case was reproduced. The final run includes the correction and the new empty-repository steps.

Related regressions also caught a move in the established Code workspace geometry and the loss of the storage-unavailable message on a selected revision. The final selector opens the hash form on demand within the toolbar. Only the first-push notice yields to pinned Code, and the existing storage-unavailable notice still appears when the Git reads fail.

The GREEN story uses an unlisted commit. It verifies the real tree response and the selected README, keyboard activation at mobile width, canonical lower-case URLs, reload, Back and Forward, and return to the Code root from a directory. Invalid text issues no tree request. Missing objects, blobs and annotated tags receive an exact 404 without a fallback. Current grant revocation conceals the content and opener. The related run passed 52 scenarios, including 40 architecture cases, the established Code geometry and six first-push cases. The frontend passed 385 tests in 41 files.

The executable JAR with SHA-256 `669ddcab01f084d9b89080be42e26f3dca0cb4918cf05f5c4c56659df784690d` passed with Temurin 21.0.13+9 and Chromium 151.0.7922.34. Desktop development without login opened the unlisted Git commit from a directory. LOCAL mobile used the same exact tree read while the browser received a controlled ref-catalog failure. Releasing two independent reads verified that the unavailable-catalog button retained keyboard focus and the opened form retained both focus and its draft.

A separate package check confirmed the foreign-commit 404 in an empty repository. After the fixture retained the exact object and removed its temporary branch, the same hash opened Code while the default branch stayed unborn. The initial native fixture transfer could not open the unborn reftable repository. The passing fixture used JGit for transfer. Structurizr exported the updated C4 workspace. [No-login desktop](repository-commit-hash-navigation/desktop.png), [LOCAL mobile](repository-commit-hash-navigation/mobile.png).

The full Maven reactor passed in 14 minutes and 16 seconds across 27 modules. The reactor log and Surefire XML account for 525 executed tests, including 313 acceptance cases and 212 other tests. The reactor log SHA-256 is `4f92f27fdca1002a861cea5c818ffbd947e43db04898e8e9f82d171a43fd05c6`.

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export CHROME_BIN
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb085AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb085AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb084AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Requirement](../../src/test/resources/features/repository-revision-selection.feature), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb085AcceptanceTest.java), [Chromium steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture regressions](../../src/test/resources/features/domain-driven-architecture.feature).

[Code view](../../graphical-web-frontend/src/app/views/repositories.js), [canonical navigation](../../graphical-web-frontend/src/app/router.js), [form styles](../../graphical-web-frontend/style.css), [existing Git read application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java).

## Resolve an abbreviated commit ID

`REQ-WEB-276` is `implemented-and-validated` for **Go to commit** in the acknowledged no-login development web, under `ORV-016`. The existing entry accepts full IDs and hexadecimal prefixes with at least four characters. The authorized lookup resolves an abbreviated input only when the selected hosted Git object database contains exactly one matching object and it is a direct commit. The Code address carries the lowercase full ID. An ambiguous prefix prompts for more characters and keeps the current Code view and keyboard focus.

Git Repository owns resolution within the authorized repository UUID. The prefix is an immutable application input value with 4 to 39 hexadecimal characters normalized to lowercase. The resolved commit is a request-scoped projection identified by the repository UUID and its full commit ID. Stable Repository Browsing obtains current Catalog READ, calls the hosted read port, and verifies the returned UUID and prefix. The shared bounded Git read scheduler runs the JGit loose and packed object lookup. Candidate discovery uses the Git object database across direct object kinds. A unique candidate is verified as a readable commit before publication. The lookup uses existing hosted storage, and its application value and result have no durable state.

Repository detail advertises the lookup relation after current READ. The GET returns no-store responses, and a 409 ambiguity problem contains neither the candidate IDs nor their kinds. Missing prefixes and non-commit matches yield 404. Current authorization gates both lookup and the subsequent exact Code read. The meaning of an abbreviation can change when Git receives or prunes objects. An already pinned Code address uses the captured full ID under current access. The lookup follows the existing hosted SHA-1 object format.

The Story first failed at missing lookup discovery. The focused Maven run passed 85 scenarios and 389 steps, including 83 architecture scenarios and the existing full-ID flow. Native Git 2.56.1 confirmed unique lookup of a commit after its branch and tags had moved or disappeared. The fixture confirmed an actual four-hex collision between a commit and a blob with `git rev-parse --disambiguate`. The tests also verified invalid input, absence, non-commit object kinds, current permission revocation, and rejection of a mismatched hosted result. Chromium verified retained keyboard focus and Code after ambiguity, uppercase abbreviated input, and reload at the full ID.

The affected Maven reactor passed 115 Cucumber scenarios and 839 steps across 33 suites and 27 modules. The standalone JAR contained all 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px verified the ambiguity and full-ID navigation flow. The LOCAL process rejected anonymous lookup, accepted a valid bearer, and rejected the same bearer after current repository READ was revoked. Native Git confirmed unchanged refs and objects and a successful `git fsck --strict --no-dangling` on the isolated repository. Vitest passed 514 tests in 48 files. The isolated visual preview and C4 JSON export passed. Structurizr emitted its hosted theme advisory.

```bash
run=$(cat target/commit-abbreviation-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb276AcceptanceTest
bash "$run/verify.sh" focused-admission ReqWeb276AcceptanceTest,ReqWeb085AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend test
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
python3 "$run/package/probe-local.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/commit-abbreviation.WciH2cKW`. The Maven log SHA-256 values are `b7490a6a0f569383f1a53f25c7ba1c02a7285002ea374d4f4ecbbda47d69af77` for `semantic-red.log`, `22b34762f714dcdc03a19bc0fddf045cbe6363a84752b632ebf86a5a2aaad11d` for `focused-admission.log`, and `b3e6ef1ea3842fd63bb455822fdd34393d770b520fbcdb7c97e3aeef45ec4bd6` for `affected.log`. Packaged verification is in `package/probe.log` and `package/probe-local.log`.

- [Story](../../src/test/resources/features/repository-revision-selection.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb276AcceptanceTest.java), [native fixture and browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture Story](../../src/test/resources/features/domain-driven-architecture.feature), [boundary checks](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- [Prefix input](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/CommitIdPrefix.java), [application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [result projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed failure](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [hosted Git reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- [Discovery mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [lookup handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [open access admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LOCAL admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java)
- [Code view](../../graphical-web-frontend/src/app/views/repositories.js), [router](../../graphical-web-frontend/src/app/router.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [problem mapping](../../graphical-web-frontend/src/app/repository-read-problem.js), [stylesheet](../../graphical-web-frontend/style.css)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-276), [feature inventory](../../src/test/resources/features/README.md)
