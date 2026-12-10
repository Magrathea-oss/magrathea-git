# Governed file changes in the development web

Status `implemented-and-validated` for [REQ-WEB-214](../../src/test/resources/features/repository-governed-web-files.feature), within roadmap item `ORV-034`. The acknowledged single-operator development web now supports text editing, creation, deletion, binary upload and replacement in initialized GOVERNED repositories.

The file editor shows permitted existing branches at the captured commit and available policy-authorized new branch names. An exact file deny takes precedence over a branch grant. A path-only grant can admit a change to an existing branch at that path. Creating a branch for a file change requires both the branch-level decision and the decision for that literal file path. A protected branch can supply the captured parent of an allowed new branch. Directory offers reflect potential grant coverage below the directory. Execution always evaluates the submitted literal path.

## Ownership and publication

Git Repository owns the command, branch and source guards, and resulting Git identities. Its governed admission port translates a stable repository UUID, actor, exact destination ref, literal file path and branch-creation intent into the operation-specific decision. The browser follows the governed relation advertised for the selected snapshot. Namespace Catalog supplies repository readiness, kind, READ and direct PUSH. Repository Governance verifies the immutable active profile and derives the branch and path decision.

Bootstrap reserves Catalog grants and re-verifies and reserves the same binding and profile while the bounded Git writer runs. Git compares the direct branch tip or the starting branch and destination absence under the established reftable transaction. The repository kind, captured state and policy decisions are separate inputs to the admitted operation. The response confirms the resulting commit. Policy provenance and authority remain in the owning contexts.

This is the editor for initialized GOVERNED repositories. Governed bootstrap follows the profile bootstrap workflow. Dedicated file mutation evidence and recovery are covered by [REQ-WEB-215](repository-web-file-audit.md).

## Verification

The semantic RED fails on the missing governed file relation. The story verifies existing and new branches, distinct rules on refs sharing an object ID, a protected default, exact path denies, an admitted path-only binary replacement, text creation and deletion, and a binary upload. Native Git confirms the parent, blob identity, final ref inventory and author. The story also verifies restart, denial via the VANILLA route, an unavailable or reserved profile, a newer binding, stale Git tips, withdrawn READ and direct PUSH, and the absence of writes for refused commands. The affected reactor passed 85 Cucumber scenarios and 674 steps across 27 projects, including DDD boundaries, governed branch and tag writes, branch audit and recovery, and earlier editor flows. The frontend passed 452 tests in 46 files. Structurizr exported the updated C4 workspace.

Firefox at 1,440 px and Chromium at 390 px exercise the packaged editor. Both published trees match the native Git 2.56.1 index. The separate JVM restart verifies exact bound choices and a native clone of the newly published branch. Git ref inventories, `git fsck --strict --no-dangling` and the verified profile ref agree. The verified JAR has SHA-256 `5b9bc197a0f7c6c04e63ca438a47245c25367baf2e11981a13765ee84fa8575f` and 20 frontend resources that match the production build.

```bash
run=$(cat target/repository-governed-web-files-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb214AcceptanceTest
bash "$run/verify.sh" story ReqWeb214AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$run"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository and Governance** · [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [LocalBareHostedRepositoryReadAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [GovernedBranchPolicy.java](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/GovernedBranchPolicy.java)
- **HTTP and Bootstrap** · [RepositoryBrowsingRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [RepositoryFileEditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [RepositoryFileUploadRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileUploadRestHandler.java), [DevelopmentBranchAdmission.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentBranchAdmission.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [repository-file-edit.js](../../graphical-web-frontend/src/app/repository-file-edit.js), [file-editor.js](../../graphical-web-frontend/src/app/views/file-editor.js), [router.js](../../graphical-web-frontend/src/app/router.js)
- **Acceptance** · [repository-governed-web-files.feature](../../src/test/resources/features/repository-governed-web-files.feature), [ReqWeb214AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb214AcceptanceTest.java), [RepositoryGovernedWebFileJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedWebFileJourney.java), [BranchProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md) and earlier evidence for [editing](repository-web-file-edit.md), [file lifecycle](repository-web-file-lifecycle.md), [first commit](repository-web-first-commit.md), [upload](repository-web-file-upload.md) and [branch destinations](repository-web-file-destinations.md)

## Move a governed file

`REQ-WEB-228` is `implemented-and-validated` within `ORV-034`. **Move file** appears on an admitted file preview in an initialized GOVERNED repository in the acknowledged development web. It uses the existing file form and its captured branch choices. The request supplies an exact existing or expected-absent destination branch and a distinct path from the repository root. The source path must identify a tracked regular or executable file and the selected destination path must be absent. Git retains the blob and mode and publishes one single-parent commit. An admission refusal keeps the draft. [Git move manual](https://git-scm.com/docs/git-mv).

Git Repository owns the immutable move command and both affected paths. Repository Governance evaluates every affected path on the exact destination branch using one compiled verified profile. A new branch also needs branch-level permission. Bootstrap translates this decision and holds the same verified profile and current Catalog READ and direct PUSH through the bounded Git operation. The original Git Repository writer owns the guard against a stale branch tip. The existing file audit-evidence store retains both paths, the ref and the verified binding provenance under the attempt UUID.

The focused RED reached the admitted file preview and found the governed move absent. It ran one scenario with eight steps passed, one failed and five skipped. Focused GREEN passed the same scenario and all 14 Cucumber steps. The scenario compares both published trees with native Git 2.56.1 `git mv`. Chromium at 390 px verifies keyboard operation and draft retention. The scenario also exercises source and destination denials, a path-only existing branch, insufficient authority for a new ref, a stale Git tip, current grant revocation and a reserved or replaced binding. Denial preserves the hosted Git object and ref inventories and the file audit evidence.

The affected 27-module reactor passed 73 Cucumber cases and 433 steps, including the Repository Browsing DDD checks. The frontend passed 465 tests in 48 files. The C4 workspace exported successfully. An executable JAR probe ran two separate JVMs against the same scratch installation and verified both pinned Git snapshots, the governing binding and the matching native reflog witness after restart. The verified executable SHA-256 is `0c6e0d8871031257909ddaaf03c7c514acbfa259d367dea74da99a4529a77ea1`. The evidence covers one tracked file per commit in the acknowledged development web. Multi-file workspaces remain a separate roadmap item under ORV-035.

```bash
run=$(cat target/governed-file-move-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb228AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb228AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$run/reactor-tmp/magrathea-open-access-7954747286563173270"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Governed move paths

- **Application contracts and composition** · [Git Repository file command](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [Governance decision](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/GovernedBranchPolicy.java), [Bootstrap admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentBranchAdmission.java)
- **Web Experience** · [File preview links](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [file command route](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [development HTTP admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-governed-web-files.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb228AcceptanceTest.java), [browser and Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedWebFileJourney.java), [profile fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md), [VANILLA move](repository-web-file-lifecycle.md#move-a-tracked-file)

## Copy a governed file

`REQ-WEB-269` is `implemented-and-validated` for initialized GOVERNED repositories in the acknowledged development web. **Copy file** can start from a readable protected file. The form offers the existing or new branch choices that have potential destination write authority. The submitted destination must be a distinct absent path permitted on the exact selected branch. Creating a branch also requires branch-level permission. Git publishes one commit that adds the destination entry with the original blob ID and mode and retains the source entry.

Git Repository owns the immutable copy command and its exact parent and ref guards. Its preview combines one bounded observation of refs at the captured commit with candidate choices from one verified profile. Repository Governance checks the affected write path, which is the added entry. Bootstrap reacquires current Catalog READ and direct PUSH and reserves the same verified binding through Git publication. The copy audit uses the existing owner-only evidence store and records both paths, the expected and proposed ref states and the reserved profile provenance.

The semantic RED reached the protected readable source and found the copy command missing. The story checks an allowed existing branch and allowed new branch, including an exact source write denial. It checks destination and new-ref refusals, stale Git tips, withdrawn grants, a reserved binding and a newer profile. The denied policy requests preserve Git objects, refs and the audit inventory. The successful copies match native Git 2.56.1 trees staged with `git update-index --cacheinfo` and `git write-tree`.

The executable JAR SHA-256 is `29a53d386e06a6d89cc6068d30ced72f3957293f680f1f48c58893748da5034b`. All 21 packaged frontend resources matched. Chromium at 390 pixels copied a protected source to the existing branch. Firefox at 1440 pixels copied an oversized executable from the protected default to a new branch. Native Git verified both complete trees and the full ref inventory. The restarted JAR opened the captured source and copy, including both oversized previews. The audit rows matched both reflog attempt IDs and `git fsck --strict --no-dangling` passed. Vitest passed 514 tests in 48 files. The visual preview build and C4 export passed, with a C4 warning about the hosted default theme.

The focused reactor passed 85 scenarios and 397 steps. The affected reactor passed 97 scenarios and 617 steps across 15 suites and 27 Maven projects, including the 82 DDD cases and the catalog browser scenario. The RED log SHA-256 is `3cb7a06eed610fdf642d90336ee02f25c0581e20a586adcaa2b8b55fc5c02371`. The affected log SHA-256 is `2335c8322b91ba7442921496e18ac5115a4287c3635db58100e4deafe4867d63`.

```bash
run=$(cat target/governed-file-copy-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" semantic-red ReqWeb269AcceptanceTest
bash "$run/verify.sh" focused ReqWeb269AcceptanceTest,ReqWeb228AcceptanceTest,ReqWeb268AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Application and composition** · [Git Repository copy and preview choices](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [Governance choices and decision](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/GovernedBranchPolicy.java), [Catalog and Governance translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentBranchAdmission.java)
- **Web Experience** · [Authorized preview](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [copy command](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileEditRestHandler.java), [development routes](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [browser selection](../../graphical-web-frontend/src/app/repository-file-edit.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-governed-web-files.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb269AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedWebFileJourney.java), [policy fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-269), [feature inventory](../../src/test/resources/features/README.md)

## Upload several governed files

`REQ-WEB-271` is `implemented-and-validated` within `ORV-034` for initialized GOVERNED repositories in the acknowledged development web. **Upload file** accepts two to sixteen local files with at most 1 MiB combined and opens the selected directory at the resulting commit. A refused submission preserves the selected files and message.

Git Repository owns the immutable batch command and commit receipt. It submits all expanded literal destinations to the existing governed admission port. Repository Governance evaluates every path for the same exact destination ref using one verified profile. A new branch also requires branch-level permission. Bootstrap holds the current Namespace Catalog grants and the verified Governance binding and profile through the bounded hosted write. Git checks the captured tip and all absent paths, then publishes one native commit and ref transition. The existing audit-evidence transaction stores the ordered manifest and binding provenance under one attempt UUID before publication. Web Experience offers the mode-specific relation through the existing directory affordance.

The semantic RED reached an admitted directory and failed because its governed batch relation was absent. The focused GREEN passed one scenario and 14 step executions. The browser submitted the same files to two refs at one captured tip, retained the draft after an explicit denial and published on the branch whose path rules allowed both files. A separate new branch started from the protected default. The story checked that permission for different files on different branches could not be combined. It also checked the VANILLA route, branch creation, stale tips, withdrawn READ and direct PUSH, and reserved, unavailable or replaced profile evidence. Refused attempts preserved the object inventory, refs and audit. Native Git 2.56.1 independently staged both full trees and verified the parents, refs and reflog witnesses.

The executable JAR SHA-256 is `172a464e477257d0c13b1ee1a5cef4b8602eefc7c77a18d2edee0fdce6e209e8`. Its 21 frontend resources matched the production build byte for byte. Chromium at 390 pixels and Firefox at 1440 pixels published the full 1 MiB selection, including an empty file, into a nested directory and the repository root respectively. A controlled audit confirmation failure left one published commit pending with the exact binding and complete manifest. Restart recovered the same attempt from the native reflog, with its full manifest, exact ref, parent, expected old object ID and replacement object ID intact. Both SQLite integrity checks and `git fsck --strict --no-dangling` passed. The first standalone query omitted an order guarantee for manifest aggregation. The rerun used the stored path position and passed on the same JAR.

The affected reactor passed 98 scenarios and 630 steps across 16 acceptance suites and 27 reactor modules. Vitest passed 514 tests across 48 files. Visual preview verification and C4 JSON export completed. Structurizr reported an advisory about the existing hosted default theme.

```bash
run=$(cat target/governed-batch-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb271AcceptanceTest
bash "$run/verify.sh" focused ReqWeb271AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/governed-batch.jd8PJ5y5`. Maven log SHA-256 values are `35d20db6dfc5ec91d32833dcb871ac35df32086ddff01a0e6ed2bbb9304aac77` for `semantic-red.log`, `92b5e889345af240fa91f536dbb70d63ab76440db0ecc407ee09a88fc305bb23` for `focused.log`, and `891d0aa1a03d89ebdf11b18a4cd075bf66d7cfca86e7df9b336e7d7fd44c5171` for `affected.log`. The packaged evaluation output is in `package/probe.log`.

- **Production** · [Batch application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java), [upload route](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryFileUploadRestHandler.java), [directory affordance](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [development dispatch](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [browser selection](../../graphical-web-frontend/src/app/repository-file-edit.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-governed-web-files.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb271AcceptanceTest.java), [browser, Git and audit journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedWebFileJourney.java), [profile fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [scenario steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-271), [feature inventory](../../src/test/resources/features/README.md)
