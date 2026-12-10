# Change the VANILLA default branch through Settings

Status `implemented-and-validated` for [REQ-WEB-205](../../src/test/resources/features/repository-default-branch-setting.feature) in the acknowledged single-operator development web.

In a writable VANILLA repository with commits, open **Branches → Settings → Default branch**. Search or page through local branches, select one and review the change. The confirmation shows the existing and proposed branch names and both complete Git commit IDs. Cancel is initially focused. The browser refreshes the current default after submitting.

## Authority and consistency

- **Git Repository** owns the default selection. The application service takes the immutable current and target observations as a command value. Its receipt projects the verified repository UUID, new full ref and selected commit.
- **Namespace Catalog** remains responsible for repository identity, ready kind, READ and direct PUSH. The acknowledged development command reacquires that admission on the bounded worker. A governed repository cannot use the VANILLA command. Governed authorization and migration of branch-specific rules and automation remain an open part of [ORV-019](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).
- **Hosted Git** owns the setting as symbolic HEAD. The adapter verifies that both observations are existing direct local commit refs, then retargets HEAD while atomically comparing the old symbolic target and both exact tips. The branch guards reassert the same object IDs. The only logical ref change is symbolic HEAD. Detached or unborn defaults cannot be used as a captured current commit.
- **Web Experience** projects the branch inventory and same-origin command. The receipt and refreshed Settings view use the same repository and selected commit. Default Code and Commits resolve from Git. Pinned reads remain anchored to their object ID.

## Verification

The semantic RED reached the writable Branches inventory and failed because it offered no default Settings command. The focused GREEN covered keyboard search, cancel and confirmation on a mobile viewport, native clone and default and pinned reads after restart, both moved tips, a moved symbolic HEAD, the native reftable lock, an invalid tag target, a missing branch, foreign origin, revoked grants and governed denial. The separate regressions cover actual-default history, conditional merged deletion and branch mutation recovery.

Firefox at 1440 px and Chromium at 390 px exercised the packaged JAR on independent local copies. Each searched, reviewed both complete Git IDs, cancelled and confirmed through Settings. After separate JVM restarts, the symbolic HEAD and clone agreed with native Git 2.56.1's `git symbolic-ref HEAD refs/heads/release/stable` in an isolated comparison repository. The entire ref inventory and the default and pinned web reads also agreed. The executable SHA-256 is `960422d38890f7f1e3565bfeaeeee46d11564dbeb437f9f2d489eddb73382938` and all 20 bundled frontend resources matched the built assets.

The affected reactor passed 36 Cucumber suites, 97 scenarios and 998 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully.

```bash
run=$(cat target/repository-default-branch-setting-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb205AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb205AcceptanceTest,ReqWeb083AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb204AcceptanceTest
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

- **Git Repository** · [RepositoryDefaultBranch.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryDefaultBranch.java), [LocalBareDefaultBranch.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareDefaultBranch.java)
- **HTTP and Bootstrap** · [RepositoryDefaultBranchRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryDefaultBranchRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [repository-settings.js](../../graphical-web-frontend/src/app/views/repository-settings.js), [repository-branches.js](../../graphical-web-frontend/src/app/views/repository-branches.js), [repositories.js](../../graphical-web-frontend/src/app/views/repositories.js), [repository-branch-creation.js](../../graphical-web-frontend/src/app/repository-branch-creation.js), [route-codec.js](../../graphical-web-frontend/src/app/route-codec.js), [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-default-branch-setting.feature](../../src/test/resources/features/repository-default-branch-setting.feature), [ReqWeb205AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb205AcceptanceTest.java), [RepositoryDefaultBranchJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryDefaultBranchJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)

## Validate the READY write boundary for the About prerequisite

The December 2026 validation extends the existing `REQ-WEB-205` story in the acknowledged no-login application. Namespace Catalog supplies admission for the stable repository UUID through `VanillaRepositoryWriteAdmission`. It requires an authoritative READY VANILLA row and current READ and direct PUSH grants. Git Repository owns the symbolic HEAD change and compares the exact Git refs. The compatibility projection can still serve readable legacy records.

The scenario hosts an actual reftable repository behind a legacy-only catalog row with direct READ and PUSH. The detail and tree return the repository UUID and its current Git commit. The branch inventory omits the write relation. Sending the valid change directly returns HTTP 403. Repeating it with an absent repository UUID returns HTTP 404. Native Git confirms both existing symbolic HEADs and their full ref inventories. SQLite confirms neither attempted UUID gained a current catalog row, and the missing hosted repository path stays absent. The existing parts of the story cover a READY repository, withdrawn grants, and governed denial.

This changes acceptance coverage and documentation. Maintained About descriptions and topics still need an ownership and editorial permission decision. [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc#orv-profile-prerequisite).

The focused run passed one scenario and 15 steps. The affected reactor passed 27 projects and 97 scenarios with 518 steps across seven Cucumber suites, including all 87 architecture cases. The runs used Java 21, Git 2.56.1, Chromium and local loopback services. Asciidoctor rendered all 17 ARC42 documents.

```bash
run=$(cat target/ready-repository-admission-location)
export JAVA_HOME=/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest
export PATH="$JAVA_HOME/bin:$PATH"
export JAVA_TOOL_OPTIONS="-XX:-UsePerfData -Djava.io.tmpdir=$run/jvm"
export TMPDIR="$run/jvm"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb205AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
runners=ReqWeb205AcceptanceTest,ReqWeb222AcceptanceTest,ReqWeb223AcceptanceTest,ReqWeb042AcceptanceTest,ReqSqlite005AcceptanceTest,ReqSqlite015AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false -Dspring-boot.repackage.skip=true verify
asciidoctor --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
git diff --check
```

| Local verification log | SHA-256 |
| --- | --- |
| `focused-local.log` | `423668a40300a18c9d9a13b8253ccf1e2932f54195dcde21ca076b80eebfdb36` |
| `affected.log` | `124371e19662f04c0083de1beb4390857d9c5409e193fe1c8c68c2d342667b29` |

## Choose the first branch name

`REQ-WEB-222` extends **Branches → Settings → Default branch** to ready, writable VANILLA repositories whose symbolic Git default has no commit. Enter a new local branch name and review the change. Git redirects `HEAD` while both branch refs remain absent. Code displays the selected initial branch, and an empty clone follows it. Publishing the first file through the existing Code action creates the root commit on the selected branch. [Git symbolic references](https://git-scm.com/docs/git-symbolic-ref).

The application command carries the captured symbolic target and the proposed local branch. The two object ID fields are explicitly null for an unborn selection. Both are exact commit IDs for the existing born selection. The command uses the existing bounded application admission to reserve current Catalog READ and direct PUSH under the stable repository UUID. The receipt projects that UUID and the resulting Git target and optional tip. Git's reftable remains the authoritative current state.

Inside the admitted repository, the writer checks that both names are absent and that the target namespace is available. A raw reftable observation also rejects cycles that a dereferenced ref lookup can hide. The atomic batch compares the current symbolic HEAD target and both expected-absent refs. A busy or superseded stack rejects the selection. Once the first commit makes the selected branch born, the earlier unborn command conflicts even if the symbolic target still matches. The first-file command keeps its own expected-absent guard. [Git ref transaction semantics](https://git-scm.com/docs/git-update-ref).

The semantic RED reached the live branch inventory and failed on the missing Settings command for a writable unborn default. The final story cancels and confirms the name with keyboard input, reopens the installation, checks the empty clone using protocol v2 with a different local fallback, and publishes the exact root commit in Chromium. The negative cases check stale HEAD, invalid and mixed selection fields, foreign origin, namespace conflicts, dangling and cyclic refs, an active reftable reservation and withdrawn READ or PUSH. The born Settings and SSH regressions also pass.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb222AcceptanceTest,ReqWeb205AcceptanceTest,ReqWeb210AcceptanceTest,ReqWeb213AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb207AcceptanceTest,ReqRepo006AcceptanceTest,ReqSshSvc008AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The 26-project affected reactor passed 71 selected scenarios and 475 steps with Java 21, Git 2.56.1 and Chromium. Vitest passed 456 tests in 46 files. The C4 workspace exported to JSON. A separate probe started the executable JAR in two consecutive JVMs on the same isolated installation. It changed the empty name during the first run, verified it with a native empty clone after restart, and published one root commit with exact file content. The verified executable SHA-256 was `9fac4e23f3d77cedc2d305605e2ba8226914a155eae9330f1b349cb37919cfd2`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `abceddf4584942ea32c6251ef27a8337a7ea33bb7bb4ff5445c51971359fce3b` |
| `affected-verify.log` | `4582be5cbe505ce844f375257eec1c0c41d956db64ea28c9875906ec30ec46ce` |
| `frontend.log` | `32b279c9ce8e0717c29c6671338b443782be930097ac04ebadb084ea7a3df1cf` |
| `package/probe.log` | `9fd1ca89c2f681aaad7e4e1cfcaf042c3bb3e97e11241c54a90d08fe3f5a74b6` |

### Changed paths for the unborn default

- [Cucumber story](../../src/test/resources/features/repository-default-branch-setting.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb222AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryDefaultBranchJourney.java).
- [Application command](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryDefaultBranch.java), [hosted Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareDefaultBranch.java), [HTTP handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryDefaultBranchRestHandler.java) and [branch inventory discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java).
- [Settings form](../../graphical-web-frontend/src/app/views/repository-settings.js) and [browser router](../../graphical-web-frontend/src/app/router.js).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements table](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Adopt the branch from the first push

`REQ-WEB-223` covers a ready VANILLA repository whose first SSH push published a branch other than the unborn default. **Branches → Settings → Default branch** lists existing branches through the authorized search and paging contract. The review shows the exact target commit and names the original default. When the original branch is unborn, Settings also offers a separate name entry action.

The command submits the original symbolic target with a null object ID and the existing target with its exact commit ID. The stable repository UUID and current Catalog READ and direct PUSH still govern each write. The adapter checks that the original branch ref is absent and that the selected Git ref is a direct commit at the captured tip. The atomic reftable compares both expected branch conditions and the exact symbolic target before replacing `HEAD`. An existing descendant in the original branch's namespace can coexist with this exact-ref absence. The operation preserves the existing branch tips and commit objects. [Git ref transaction semantics](https://git-scm.com/docs/git-update-ref).

The semantic RED succeeded at the first native SSH push and stopped in Settings because the existing branch could only be typed as a new name. The passing story enters Settings from the Code toolbar, searches for the pushed branch and inspects the reviewed commit. A second SSH push advances the target during review. Git rejects the stale confirmation and the inventory reloads. A temporarily published original ref also prevents the captured unborn command. A third SSH push creates a descendant under the absent original name before the operator confirms the recovered default. After restart, Code, Commits and a fresh native SSH clone all use the same exact branch and tip. Replays and revoked grants leave Git unchanged.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb223AcceptanceTest,ReqWeb222AcceptanceTest,ReqWeb205AcceptanceTest,ReqWeb210AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb207AcceptanceTest,ReqRepo006AcceptanceTest,ReqSshSvc008AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The 26-project affected reactor passed 71 selected scenarios and 469 steps with Java 21, Git 2.56.1 and Chromium. Vitest passed 456 tests in 46 files and Structurizr exported the C4 workspace to JSON. A separate executable JAR probe used the populated fixture from the semantic RED. It recovered the default in the first JVM and confirmed the persisted Git target, file bytes and default reads from a second JVM and native clone. The artifact SHA-256 was `3c7e9db6bfa79bf76f98dfca35eb7322f5d4a497de618cc52181b599c5b6196a`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `3730284ffc0477048dcea34239f4f2e57e38ccffcc20c807d16d50e55c20c3ae` |
| `affected-verify.log` | `1b8ec68afb478d7190aa61ac39d4f70e287a9e47df64055408601b3bedba6278` |
| `frontend.log` | `77d340316050d3e0913615b102098059e86e0cfc61616ad6532a50a9f3537ed1` |
| `package/probe.log` | `04a9970e138cae7b8ab97bcb4c5adc6e4bcc86a7ac47495b998d39a4cf0eab98` |

### Changed paths for adopting an existing branch

- [Cucumber story](../../src/test/resources/features/repository-default-branch-setting.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb223AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [native SSH and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryDefaultBranchJourney.java).
- [Application command](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryDefaultBranch.java) and [hosted Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareDefaultBranch.java).
- [Settings form](../../graphical-web-frontend/src/app/views/repository-settings.js), [browser router](../../graphical-web-frontend/src/app/router.js) and [responsive styles](../../graphical-web-frontend/style.css).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements table](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).
