# Development web access without login

Date: 2026-11-18

Status: `implemented-and-validated` for REQ-AUTH-007 and REQ-SEC-003's bounded
local runtime behavior. Full reactor verification is recorded below; no deployment to an existing host is implied.

## Behavior and architecture

The explicit `magrathea.open-access.enabled=true` posture also requires
`magrathea.open-access.single-operator-acknowledged=true`. It cannot be combined
with an enabled LOCAL bearer or OIDC runtime. It uses LOCAL identity custody and
the same administrator and current catalog grants. There is no `NONE` fallback.

`LocalCatalogConfiguration` owns the shared installation lock, identity repository,
catalog orchestration, Git read/provisioning adapters and REST handlers.
`LocalAuthenticationConfiguration` retains LOCAL exchange and bearer admission.
`OpenAccessConfiguration` provides request-scoped singleton principal resolution
and an explicit route allowlist without exchange, bearer issuer, cookie or session.
SQLite principal reads run on the existing bounded identity scheduler.

The open shell contains a non-secret `magrathea-web-access=open` marker. The same
packaged JavaScript selects credential-free same-origin requests only for that
shell; the default HAL bearer transport remains strict. Responses are not cached.
Host, Origin, fetch metadata and JSON mutation checks constrain browser requests
to the configured origin. SSH keeps the fixed `git` username and registered keys.

The restart story exposed a real integration defect: a browser read could create
`pull-requests.sqlite` with process-default permissions, causing the next combined
SSH startup to reject its installation. Shared bootstrap now reserves that file
owner-only under the installation lock using the existing layout helper.

New type classification:

| Type | Classification and boundary |
| --- | --- |
| `LocalAdministratorPrincipalRepository` | Current-state repository port; zero or one existing immutable administrator UUID; no new store or lifecycle. |
| `LocalAdministratorPrincipalResolutionService` | Stateless application service; delegates current singleton resolution, without authorization bypass or cached identity. |
| `LocalCatalogConfiguration`, `OpenAccessConfiguration` | Runtime composition/inbound security infrastructure; context lifetime, no aggregate identity or durable state. |

Existing identity, catalog, grants, WAL/idempotency and Git storage retain their
respective ownership. No event store, outbox or event sourcing was introduced.

## Executable evidence

Story BDD source: `src/test/resources/features/open-development-web-access.feature`.
Runner: `ReqAuth007AcceptanceTest`; no new hand-written JUnit behavior tests.

The initial meaningful RED rejected the intended open runtime as security mode
`NONE` and admitted the conflicting open-plus-LOCAL configuration. Its temporary
raw log was overwritten during iterations. A separately retained restart RED in
`/tmp/magrathea-open-access-focused.log` demonstrates the owner-only file failure
before its production fix; it also records the mixed-OIDC diagnostic correction.

Focused verification:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqAuth007AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

Outcome: **7 scenarios / 34 steps passed**, including the packaged production
browser with no injected credentials and all three shell entries (`/`, `/index.html`, `/app/index.html`); root/subgroup/repository creation; exact
creator grant rows; browser reload; production context reconstruction over the
same data; registered-key clone against the same-process SSH listener; denial
after deleting the current creation grant; no exchange bean/route/discovery link;
foreign Origin, Host, fetch metadata and form rejection; and six invalid startup
configurations with the expected cause and no HTTP bind.

A later shell-entry RED is retained in `/tmp/magrathea-open-access-shell-alias-red.log`:
`/app/index.html` lacked the open marker. The shell handler now serves that alias consistently.
Combined browser regression passes **8 scenarios / 102 steps**, including the existing
REQ-WEB-003 bearer/preview boundary without weakening its assertions. Exact command:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqAuth007AcceptanceTest,ReqWeb003AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The SSH fixture prepares an empty catalog, owner-only hosted root, host key and
registered client key before runtime startup. It seeds no groups, repositories or
authorization grants; those are created through the real browser.

Frontend command: `cd graphical-web-frontend && npm test -- --run` —
**28 files / 260 tests passed**.

Full reactor command: `CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome ./mvnw -o -B --no-transfer-progress verify`.
Outcome: **BUILD SUCCESS across 26 reactor projects**, 386 non-skipped Java test
executions (194 outside acceptance plus 192 acceptance), zero failures/errors, 2m59s.
The acceptance aggregate reports 18,905 enumerated tests with 18,713 skipped because
requirement-tagged runners each discover the feature set; these are not 18,905 distinct
executed behaviors. Raw final log: `/tmp/magrathea-open-access-verify.log`.
Validation used Oracle GraalVM 25.0.3 with Java release 21 compilation; a Java 21 JVM
was not rerun for this change.

Executable launcher smoke: **passed** using `python3 /tmp/check-magrathea-dev-launcher.py`.
The actual executable JAR started through `scripts/dev-web.sh` with fresh isolated data,
created a group and READY repository over anonymous live HTTP, stopped and restarted as
a new process, and retained the same installation ID and repository. Starting the shipped
`development` profile without acknowledgement failed before HTTP bind. Evidence directory:
`/tmp/magrathea-dev-launcher-y29s6vk8`; summary: `/tmp/magrathea-dev-launcher-result.json`.
This smoke was repeated against the final executable after the complete reactor passed.
The temporary runtime was stopped; no persistent development service was left running.
`bash -n scripts/dev-web.sh` and `git diff --check` also passed.

## Limits

No active deployment, LAN/TLS browser deployment, multi-user authorization, web
login form, grant-management UI or SSH key-enrollment UI was added. The development
launcher enables web access only; SSH uses the existing separate provisioning
workflow. The browser/SSH story reconstructs a context in one JVM; executable
launcher restart is reported separately and must not be confused with crash recovery.

## Changed paths

Runtime entry points and configuration:

- `scripts/dev-web.sh`
- `bootstrap-application/src/main/resources/application-development.yml`
- `bootstrap-application/src/main/resources/application.yml`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/SecurityValidationConfiguration.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlyProvisioningDataLayout.java`

Identity resolution and web transport:

- `identity-access-reactive-repository-application/src/main/java/works/magrathea/git/identity/access/repository/application/LocalAdministratorPrincipalRepository.java`
- `identity-access-reactive-application/src/main/java/works/magrathea/git/identity/access/application/LocalAdministratorPrincipalResolutionService.java`
- `identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteLocalCredentialExchangeRepository.java`
- `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/OidcApiHttpAdapter.java`
- `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RestApiRootHandler.java`
- `graphical-web-frontend/src/app/main.js`
- `graphical-web-frontend/style.css`

Acceptance and developer guidance:

- `src/test/resources/features/open-development-web-access.feature`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqAuth007AcceptanceTest.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java`
- `acceptance-tests/src/test/java/works/magrathea/git/bootstrap/ReqWeb022LocalSecurityBridge.java`
- `.gitignore`, `README.md`, `graphical-web-frontend/README.md`, and `src/test/resources/features/README.md`
- ADR-0012/0018, ARC42 current inventory and runtime/deployment/authentication/glossary sections,
  and `docs/c4/workspace.dsl` are synchronized with the new bounded evidence.

The working tree already contained unrelated implementation and documentation changes before
this task. Those changes were preserved; the list above describes this task's executable scope.

## Recover a repository opening failure

The no-login web restores the catalog's **Code** link or a direct repository section only after the catalog resolves and admits the stable repository detail. When that read returns a validated internal failure, the browser shows **Error reference**, **Copy reference** and **Try again**. Retry sends the stored relation and keeps the selected URL and browser history. The reopened section restores keyboard focus to the repository heading.

Namespace Catalog owns repository identity and evaluates current READ on every attempt. The router waits for detail admission before requesting refs, files or any other repository content. The pending and failed opening views omit cached repository identity, breadcrumbs and actions. A denied retry also clears the prior error reference and action.

The Story BDD RED reached a genuine logged HTTP 500 on the detail request after temporarily renaming the read-grant table inside the isolated test installation. The browser omitted the reference. The GREEN checks the exact request, log and clipboard, keyboard recovery from the catalog, recovery at a direct Branches destination and a concealed HTTP 404 after READ revocation. The denial step holds the outgoing request while checking the pending view. An early frontend run caught seven expectations for existing internal navigation and fallback contracts. Those contracts are preserved. The final frontend run passed all 386 tests in 41 files.

The change to the opening view also changed the viewport position before the first-push journey opened the clone panel. At that position the panel scrolls inside a short window. The first reactor caught three clipped pointer targets. The adjusted journey reveals the command button in the panel before a physical click and still verifies the exact clipboard text and native SSH first push.

| Evidence | SHA-256 |
| --- | --- |
| Meaningful RED | `4cc60cbf14a3f5c23e41b27e26f4bc5f4a7a092889815cd2691c218c0a17d408` |
| GREEN | `cf239ef4f62a9ed9694e8bd2f4f55a634e2afe124ce5b50bc8afbff5e2a8fd2b` |
| First frontend run | `432f640b323fd8304d5ed095ad6c09fd12e3a2cf4a0ec03805f98b64fa8a6a8a` |
| Final frontend build | `dafa91be9f3004b3f5a4eed2953330ca4f42f1d870ee8ed6e4f8cf873f299d7b` |
| Final frontend tests | `dc7aeaec1fa71145211ac6ba0035eb2ba9400bacc124340759a22a892a0c8e5f` |
| First affected reactor | `6d26b391931e22b305874dd5e260b4007a6f75d10751d3747679dbe95b468352` |
| First-push comparison on the preceding frontend | `e3c085b5e98704117792af6136780fe6db146ef8e47cc4e6235e60c862641f63` |
| Reproduced clipped pointer on the current frontend | `91b9087aa7a3e18e156f730d17accd2509ca9da633aec4fb540433d9d73cf1e8` |
| C4 JSON export | `c1ebc2e95fd26f33d63c24c23525ea8f656038a61d345ba473c0e9cb7907cfd4` |
| Passing three-variant first-push check | `541c942cf78f96fe6c2628f4764d9c9447d8a442e85bd28db13eed60a771c4f7` |
| Final affected reactor | `5f9c92a41a8af5aade8a55c1b534385b0475dc03cf2dd3783558b9f594c1ac72` |
| Passing story after status promotion | `c2d47a67b3331461ba9ac94993bf86f5ec16d02263604dfd7d56913aeaaca4d0` |

`REQ-WEB-141` is `implemented-and-validated` for repository opening in the local no-login web. The final Maven reactor passed 67 executed acceptance cases in 10 suites across 27 modules. This includes all 47 architecture checks and all six first-push or unavailable-state scenarios. Structurizr exported the C4 JSON with a warning about the hosted default theme.

The executable JAR with SHA-256 `a41984316427e98c4149e48504c1b33f28a810d88a24fdee6cd88d9dc2b57229` contains all 20 built frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34 the no-login installation verified log correlation, copying, exact retry and restored focus in both entry paths.

- [Code via the catalog at 1440 pixels](repository-opening-recovery/code-error-reference-desktop.png)
- [Direct Branches URL at 390 pixels](repository-opening-recovery/branches-error-reference-mobile.png)

The report panels and Raw have their own recovery. [Statistics](repository-statistics.md#recover-the-statistics-panel), [Languages](repository-languages.md#recover-the-languages-panel) and [Raw](repository-raw-files.md#recover-the-raw-view).

```sh
run="$PWD/target/web141.kvRQt0aL"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export TMPDIR=$(cat "$run/chromium-tmp-location")
runners=ReqWeb141AcceptanceTest,ReqWeb140AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb017AcceptanceTest,ReqWeb003AcceptanceTest,ReqAuth007AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
bash "$run/story.sh" promoted 141
```

[Canonical story](../../src/test/resources/features/open-development-web-access.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb141AcceptanceTest.java), [browser steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [router](../../graphical-web-frontend/src/app/router.js), [repository view](../../graphical-web-frontend/src/app/views/repositories.js).

## Recover repository namespace context

Once the repository is admitted, a failed group read can leave its breadcrumb
incomplete while the independently authorized Code listing remains visible.
The workspace shows the validated server log reference and **Try again**.
Retry starts with the failed group and continues toward the root as needed.
Previously confirmed descendants remain visible. Focus returns to the
repository heading when the breadcrumb is restored.

Namespace Catalog owns the stable group identity and ancestry. The existing
group detail application boundary rechecks `READ_GROUP` on each read and
uses the same concealed 404 for absence and denial. Web Experience projects
the verified group responses into breadcrumbs. Its retry state lives for the
current repository destination and scopes responses by the active page token.
[Canonical requirement](../../src/test/resources/features/open-development-web-access.feature) ·
[Cucumber suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb146AcceptanceTest.java) ·
[Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryNamespaceRecoveryJourney.java) ·
[Router](../../graphical-web-frontend/src/app/router.js) ·
[Repository view](../../graphical-web-frontend/src/app/views/repositories.js).

The first run reached a real HTTP 500 on the owning group and failed because
the workspace omitted its log reference. The passing scenario copies the
matching reference and verifies the exact HTTP requests for both an owning
group and a higher ancestor. It checks that a previously confirmed child
stays visible, that Code and browser history survive retry, and that a late
successful response leaves a newer Branches destination intact. Removing an
ancestor inside the isolated fixture produces the concealed 404 and clears its
obsolete recovery actions. The repository admission regression verifies the
separate detail retry and current repository READ.

```sh
run="$PWD/target/web146.0dtgcvi3"
bash "$run/story.sh" red 146
bash "$run/story.sh" green 146
bash "$run/story.sh" regression 141
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
java_tmp="$run/java-tmp"
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=ReqWeb146AcceptanceTest,ReqWeb141AcceptanceTest,ReqWeb145AcceptanceTest,ReqWeb001AcceptanceTest,ReqWeb002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb017AcceptanceTest,ReqWeb025AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb039AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$java_tmp" \
  PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21/bin:$PATH" \
  python3 "$run/package.py"
bash "$run/story.sh" promoted 146
```

The affected reactor passed 57 acceptance cases in 11 suites across 27 Maven
modules, including all 47 architecture cases. The frontend build and 386
Vitest tests in 41 files passed. Structurizr exported the C4 workspace to JSON
and reported a warning about the hosted default theme.

The executable JAR contains all 20 verified frontend resources. At 1440px
and 390px without login and at 1440px with LOCAL authentication, Chromium
matched a real group read error to one server log entry, copied the reference
and restored the breadcrumb and focus with one group request. The LOCAL
probe also checked anonymous rejection and the authorized group identity.
[No-login desktop](repository-namespace-recovery/namespace-error-reference-open-desktop.png) ·
[No-login mobile](repository-namespace-recovery/namespace-error-reference-open-mobile.png) ·
[LOCAL desktop](repository-namespace-recovery/namespace-error-reference-local-desktop.png).

| Evidence | SHA-256 |
| --- | --- |
| Story RED | `24a2fd0741029c9ce81828338a6633ca38554bbc67c0f31bbc851b95f152630a` |
| Initial GREEN | `7967a031e863ada58319411a7e57702fa0f318d93b451565017e97a3e20324b1` |
| GREEN with late response | `b056a8de0fbbdfe893a884b23cfeb871bf516faf8e7f481b3840fd82bdb21350` |
| Repository opening regression | `b26bd369a4f1a2d8173527ab641b3b4010ec5c0d6b8d569c4a287f666439681a` |
| Frontend build | `2d62874bf7e424d2edc12b848187ed94a97ad5fe40f55f5688f1ada319657c4c` |
| Frontend tests | `150ca572afff788e9024690ef1a65176d8adeb1fcd8b4fdf2eab3ff750950fe0` |
| Affected reactor | `2c88d60e8bf22827b699b54841b7b3298a25f05d29bff778e83b2c9dd4fbe7f2` |
| Exported C4 workspace | `67ad1804919b55c1916257a5d2fb00d6f859a886637a876786e88cda661244f0` |
| Executable JAR | `344611652a195e4b944876835cffb7fe20c55ca9e86a0ec07abf16c55f865694` |
| Executable JAR browser probe | `b5cdb60db41395f6b8fba1ca873ca13083e6d3886263fd1191427b840dc77ad3` |
| Final focused story | `288b127869c15d400296787ecc25ecdc331e1f20308b4dff6f167fd69e4b068a` |

## Retry unconfirmed repository creation

In the no-login web, open a group, open **Create in this collection**, and submit **Create repository**. If the browser says **Creation could not be confirmed**, the form keeps the name. Submit it again from the same browser page. The retry can recover the original result even after the server restarts. A matching READY receipt refreshes the selected group and makes the repository available on its stable link.

Namespace Catalog owns the stable parent `GroupId`, repository identity, creation authorization and `READY` state. Its existing creation WAL holds the exact result under the original request key and reauthorizes before replay. Git Repository owns the bare repository and its symbolic HEAD. Web Experience keeps a transient pending request keyed by advertised link and exact JSON body. The form keeps the field read-only while sending, announces progress, and accepts another attempt if the receipt cannot be read. The client clears the key after verifying the complete READY receipt against the submitted request. In the no-login development shell, the pending name and key also survive a reload in the same tab. The selection guard keeps a late completion from refreshing a different group. [HAL client](../../graphical-web-frontend/src/app/hal-client.js) · [Router](../../graphical-web-frontend/src/app/router.js) · [Form](../../graphical-web-frontend/src/app/views/shell-components.js) · [C4 workspace](../c4/workspace.dsl).

In the story RED the real catalog had committed a `READY` repository before the browser reported an uncaught error while reading the lost body. The focused GREEN re-submits from the original group following an application restart. It compares the POST address, exact JSON bytes, UUID key and original 201 body. SQLite still contains the one original catalog identity and one revision-2 `COMPLETED` WAL row. The browser opens that repository from the same nested collection. [Gherkin](../../src/test/resources/features/open-development-web-access.feature) · [Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/NestedRepositoryCreationJourney.java).

The packaged probe found a separate Firefox failure in the same creation journey. Native Firefox sent `Origin: null` under the shell's referrer policy, so the open-access filter rejected the POST. The catalog POSTs now request the origin-only referrer policy and retain same-origin transport. The server still rejects foreign origins and keeps the original catalog authorization checks.

`REQ-WEB-166` is `implemented-and-validated` for this browser retry. The final executable JAR embeds 20 matching frontend resources. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels each replayed the exact 201 after a new JVM started, opened the one repository and read its unborn `refs/heads/main` through the application. The packaged probe verified the bare reftable configuration and stable-ID directory. Direct native Git directory discovery failed on this internal JGit reftable layout during probe development. The affected reactor independently passed native Git SSH clone and first-push scenarios through the supported transport.

The focused Maven verification passed 51 Cucumber cases. The final affected reactor passed all 27 modules with 75 selected Cucumber cases, including all 49 architecture cases. Vitest passed 420 tests in 45 files. The official Gherkin parser counted 310 unique requirements and 449 concrete cases. Structurizr exported the seven-interaction `NestedRepositoryCreationRetry` view with the existing hosted-theme warning.

```sh
run=$(cat target/web166-location)
bash "$run/verify.sh" red ReqWeb166AcceptanceTest
bash "$run/verify.sh" focused ReqWeb166AcceptanceTest,ReqWeb023AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
bash "$run/package/verify.sh"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

| Creation-retry evidence | SHA-256 |
| --- | --- |
| `red.log` | `cd0cf3d5bae6dbeae69e0d49323e5390f368e15e01c322e359f68bf179f62af7` |
| `focused.log` | `f28c356c306ad051011ceadd7bb12bb86800a3c4c327fefec49ef731bf13cdbe` |
| `package/origin-red.log` | `4c3695d1dbcfb856d7c95dbe985103d3285a0052ce4e83b9f48c9c2792e63921` |
| `final-reactor.log` | `40918e659605f000f4e1d1b1a91941c9d629476ca3e4a6afeae094d320192213` |
| `frontend-final.log` | `95b36417a05cc750139e0c1996eb6d7e6693262130a2216f6acc85b87ae5e52f` |
| `package/final-jar.log` | `a5831f7efcd7b0a9bd2c2d8988cf2971d3e91fdb9df1caa7b438f2d9240677e5` |
| `feature-inventory.log` | `d423e312d59536a98dc08b6f5573f6319bebaa024e126f541bf5823a6460068e` |
| `c4-json/workspace.json` | `fb5d857e5e38b909b6c3881c2c765b5b6e1cbab937ab275b7055226ec3276757` |
| Executable JAR | `109a187123cfb5ad2d3623435100248071d953bb6659ba9fc62cc0ee6d8ab4f7` |

## Discover provisioned reftable storage with native Git

Native Git could not recognize the earlier browser-created repository directory. The JGit path had created the reftable stack, configuration and objects directory. Native Git also needs the conventional `HEAD` and `refs/heads` discovery files. Adding only the discovery files to a copy of that earlier repository made `git symbolic-ref HEAD` return `refs/heads/main`, with identical `reftable/tables.list` bytes. [Git reftable layout](https://git-scm.com/docs/reftable).

Git Repository owns these files at its existing bounded provisioning adapter. For the exact stable repository UUID, it checks compatible bare format, symbolic `HEAD` and owner-only storage, then creates missing owner-only discovery files. A complete marker is linked into place atomically and existing regular markers are preserved. The real `HEAD` and ref transactions remain exclusively in reftable. Reprovisioning an older compatible directory fills in the missing markers. An existing repository reached only by ordinary reads continues to use its stored layout.

The `REQ-SSH-SVC-009` Story BDD regression reached the real adapter and failed on the absent files. The corrected story checks owner-only modes, native Git's actual symbolic `HEAD`, an empty tenant ref and object namespace, and an unchanged reftable stack after reprovisioning the old layout. A Git version with reftable support is required for the native ref assertions. The marker and JGit checks also cover the storage shape on older clients. [Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) · [Acceptance glue](../../acceptance-tests/src/test/java/works/magrathea/git/reqsshsvc009/acceptance/HostedStorageOwnerOnlyLayoutSteps.java) · [Provisioning adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryProvisioningAdapter.java).

The focused run passed three Cucumber cases, including all 13 executions of the amended owner-only scenario. The affected reactor passed 27 modules and 74 selected Cucumber cases, including all 49 architecture cases, repository recovery, first clone and push, and blame. The executable JAR contains 20 matching frontend assets. Firefox desktop and Chromium mobile each created a repository through the no-login form and recovered its original receipt after a new JVM started. Native Git 2.56.1 recognized both bare directories, resolved `refs/heads/main`, listed no tenant refs and passed `git fsck --no-dangling`. Both read-only checks left `reftable/tables.list` unchanged. Structurizr exported the updated provisioning description with its existing hosted-theme warning.

```sh
run=$(cat target/reftable-native-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/java-tmp" "-DargLine=-Djava.io.tmpdir=$run/java-tmp" \
  -Dtest=ReqSshSvc009AcceptanceTest,ReqRepo005AcceptanceTest,ReqRepo007AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
bash "$run/package/verify.sh"
for browser in Firefox Chromium; do
  probe_repository=$(find "$run/package" -path "*/$browser-*/data/hosted-repositories/*.git" -type d -print -quit)
  git --git-dir="$probe_repository" rev-parse --show-ref-format
  git --git-dir="$probe_repository" symbolic-ref HEAD
  git --git-dir="$probe_repository" fsck --no-dangling
done
git diff --check
```

| Reftable evidence | SHA-256 |
| --- | --- |
| `red.log` | `8ab6bad7a5a33f16157a43b87ce2f728ab3cc4141895628bfd95cdd717104833` |
| `focused.log` | `889c8b41ada1140c7a68aa6b8d4c3cc165fb21a171229cde86cf1978385ea323` |
| `final-reactor.log` | `4d1ea470216f6073103dbfc323262ba36b55175ae17aabd4e326639941ab87d4` |
| `package/final-jar.log` | `6a588bfa0454a1d6aab0ffbc418a4a452997c1764b2348bf1e9987be08523169` |
| `feature-inventory.log` | `9e0eeaa1dc005f0aa8b339a3f10f5af0f3b74a47ac660edbef163ad530eb9755` |
| `c4-json/workspace.json` | `ffee5070ff44da45d889099631bc63123aebf5e574f71f72b5dd7513c5c3b5be` |
| Executable JAR | `c30258098f77ea2ab387ed6b72f7f74dd0a09f87ac2ecebfff8cdf370cad2dee` |

## Browse an offline-provisioned repository

**2026-11-26 · REQ-WEB-281 · implemented-and-validated**

The stopped-service command provisions an empty Git repository and reports
its stable UUID. The no-login browser creates its root and subgroup
and then creates an online sibling. The subgroup lists both repository UUIDs.
An exact offline replay returns the same UUID.

The first Cucumber RED showed that a subgroup could take a name already
reserved by an online repository. A second RED showed that stopped-service
provisioning could also claim the same name and allocate a second UUID.
Namespace Catalog now inserts the subgroup reservation under the stable
parent `GroupId` in the same transaction as the subgroup and creator grant.
The route-keyed entry remains for compatibility. Stopped-service provisioning
resolves its legacy parent route to check stable occupancy before claiming the
name. A collision leaves the catalog, grants, both reservation tables and
creation WAL intact. New commands preserve case-sensitive admitted names.

Git 2.56.1 used the SSH URL advertised by Code, pushed `refs/heads/main`,
resolved that ref via `git ls-remote`, and cloned the exact commit after
restart. The browser displayed its README bytes and the history entry.
The test asserts that the browser sends no bearer and stores no credential
in cookies, session storage or local storage.

Focused Cucumber passed **1 scenario and 9 steps**. The affected reactor
passed **113 scenarios and 988 steps** across 23 acceptance runners, including
the 85 `REQ-ARCH-001` cases. Raw evidence is under
`target/offline-online-namespace.FkPFfb6V` in this workspace.

```sh
run=$(cat target/offline-online-namespace-location)
bash "$run/verify.sh" focused-fixed ReqWeb281AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

Both Maven runs use Java 21 and
`./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with
`-Dsurefire.failIfNoSpecifiedTests=false verify`. The wrapper supplies the
selected test runners, a writable temporary directory, and Chromium.

The standalone executable probe ran the actual `local-admin init` and
`ssh-git provision` commands on a fresh directory. Chromium created the
hierarchy and the online repository and read the SSH URL. The probe supplied
explicit bounded SSH request, upload-pack and receive-pack capacities for the
development profile. Firefox reopened the namespace after process replacement,
selected the exact Git commit in history, and showed the stored message and
README. Both displayed the local data without a browser login.

The C4 workspace exported to JSON and all 17 ARC42 documents rendered
with Asciidoctor's error-level check. The glossary render also required
completing five existing rows with their ownership and scope cells.

| Evidence | SHA-256 |
| --- | --- |
| Initial cross-kind RED, `focused.log` | `aaa34e5385ef85c3dfa39e41e00c73af0043c5c5ca9f4603980fb15e6dafe783` |
| Stopped-service RED, `offline-red.log` | `5a6b17335677c03a5e2c19577dc7945251f39526ef808cd6ab2feed459a5b2ce` |
| Focused GREEN, `focused-fixed.log` | `c7ab386474995448aed55d70c9214339876bde869ce29e1ac038b80c2235a4f0` |
| Affected reactor, `affected.log` | `acb0820ad77253e91a9b47fb4e4af6885c20c1ec7369b800995a49dfff62deda` |
| Standalone browser and Git, `package/verified-exact.log` | `85bc38daed4359eb2a3c06073af985fa0d60fde54a3f6966c61ca5e76e93821e` |
| Executable JAR | `d4aaf3f7f6e931e68f82e4c6cd4b326bda774408e6263b7af3080700c12771af` |

The historical R-108 data remains a separate evidence gap. Its legacy
reservation rows were left in place. The mixed development journey uses a
fresh isolated catalog and grants. The LOCAL-bearer release journey still
has its own acceptance criteria.

## Verify the rootless container bridge

**2026-11-26 · REQ-SSH-SVC-012 · implemented-and-validated**

The production runtime stage from `Dockerfile` ran the current executable
as UID/GID 10001. The acceptance fixture pins the image ID and compares
the embedded JAR SHA-256 with the supplied build artifact. It runs
`local-admin init` and `ssh-git provision` as stopped-service image commands.

The rootless Podman 6.2.0 fixture binds the owner-only installation with
`--userns=keep-id:uid=10001,gid=10001` and creates a dedicated bridge.
It publishes both ports on host loopback. The Java HTTP client trusts the
fixture certificate and verifies its loopback IP. HTTPS offers the packaged
no-login shell, creates a ready VANILLA repository alongside the offline
repository, and advertises the host SSH port. The installed directory and
hosted repository root retain mode 0700 and the SQLite catalog retains 0600.

Git 2.56.1 and OpenSSH 10.6p2 use the advertised port and the original pinned
`known_hosts` entry. An empty clone keeps the server's symbolic default,
the first push advances `refs/heads/main`, and a second clone matches the
commit and README. A replacement container reuses the mount and both port
bindings. Replaying the original HTTPS creation request returns the same
status, location, content type, and response body with one retained READY
catalog row and COMPLETED WAL result. A new clone, descendant push and
`git pull --ff-only` verify the same Git history through the replacement
container. HTTPS history reports the same commit as native Git.

The focused container runner passed one scenario and eight steps. It validates
the existing production listeners and durable state using rootless Podman in
the development posture. Docker Engine bridge evidence remains open.
A later packaged test verifies LOCAL browser sign-in and native Git.
[Packaged LOCAL browser evidence](browser-catalog-bearer.md#sign-in-to-the-packaged-local-browser).

The initial reactor exposed a stale REQ-WEB-022 expectation after the shared
sibling reservation change. The creation fixture now checks the full
stable-ID reservation for the existing subgroup and the separate
reservation for the repository. The focused creation/replay suite passed
three scenarios and 91 steps, including changed-name and malformed-key
regressions.

The final reactor passed 130 Cucumber scenarios and 981 steps across
23 executed acceptance runners and 27 Maven projects. The run includes the
85 DDD architecture cases and `REQ-SEC-003` via `ReqAuth007AcceptanceTest`.
All 17 ARC42 documents rendered and the Structurizr workspace exported to JSON.

The reusable runner is opt-in because it requires a local image, rootless
Podman with bridge publishing, Git, OpenSSH and OpenSSL. Build the executable
on Java 21, then build the production runtime stage with the exact artifact.
The build below uses an existing local Temurin runtime base.

```sh
./mvnw -pl bootstrap-application -am -DskipTests package
run=$(mktemp -d -p "$PWD/target" bridge-ssh-release.XXXXXXXX)
mkdir "$run/image-build" "$run/reactor-tmp"
jar=bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
cp "$jar" "$run/image-build/"
cat > "$run/image-build/Containerfile" <<'EOF'
FROM scratch AS build
COPY bootstrap-application-0.1.0-SNAPSHOT-executable.jar /workspace/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
EOF
sed -n '/^FROM eclipse-temurin:21-jre$/,$p' Dockerfile >> "$run/image-build/Containerfile"
export MAGRATHEA_BRIDGE_TEST_IMAGE="localhost/magrathea-git:bridge-$(date +%s)"
export MAGRATHEA_BRIDGE_TEST_JAR_SHA256=$(sha256sum "$jar" | cut -d' ' -f1)
podman build --pull=never --layers --tag "$MAGRATHEA_BRIDGE_TEST_IMAGE" \
  -f "$run/image-build/Containerfile" "$run/image-build"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqSshSvc012ContainerIT -Dsurefire.failIfNoSpecifiedTests=false verify
```

For the verification captured in this workspace:

```sh
run=$(cat target/bridge-ssh-release-location)
export MAGRATHEA_BRIDGE_TEST_IMAGE=$(cat "$run/image-tag")
export MAGRATHEA_BRIDGE_TEST_JAR_SHA256=$(cut -d' ' -f1 "$run/jar.sha256")
bash "$run/verify.sh" bridge-exact-replay ReqSshSvc012ContainerIT
bash "$run/verify.sh" catalog-replay-focused ReqWeb022AcceptanceTest,ReqWeb031AcceptanceTest,ReqWeb032AcceptanceTest
bash "$run/verify.sh" affected-final "$(cat "$run/affected-final-runners")"
git diff --check
```

| Evidence | SHA-256 |
| --- | --- |
| Executable JAR | `f8454f180e8496316ea459614e7813dd6735f1fe8a90d4e8f32a3ef221d1908e` |
| Local OCI image ID | `0affa2d6ed4306abdf9ccd94ffc014af6af4270dba59659c6c7bd410fa9d7108` |
| Image build, `image-build.log` | `291b74e8d3038c765df6a99a5cb5884dbe0170e13080fb1bfe24524f71b34e3a` |
| Focused bridge and replay, `bridge-exact-replay.log` | `e12865b22295ef9b0d168dee30315fc2926f17132faddc7bcbb2400177ab373b` |
| Initial affected check, `affected.log` | `85ed11c1f48329057a703d904910a9100525dc8fb21a4ebb0d7c21a39c28d7f0` |
| Catalog replay regression, `catalog-replay-focused.log` | `4a6723c7a552fb1b6109194d02b33aebdd05dd00d2ce9f3465996f20850c3604` |
| Final affected reactor, `affected-final.log` | `4f50ab7b42e3170e18e4901a8cff14d142db19dc0ff05ef06e7aa87d89c03c24` |

[Cucumber story](../../src/test/resources/features/vanilla-git-over-ssh.feature)
· [Opt-in runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSshSvc012ContainerIT.java)
· [Container fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqsshsvc012/ContainerBridgeSteps.java).

### Record JGit filesystem attributes

The rootless image runs as UID/GID `10001` with a non-login account. JGit's
filesystem probe uses `XDG_CONFIG_HOME` for its measured properties. The
previous image fell back to `/nonexistent/.config/jgit` and logged a lock
creation failure during a real Git exchange. The image now sets
`XDG_CONFIG_HOME=/var/cache/magrathea-git` and creates that directory with
mode `0700` for the service user. JGit writes `jgit/config` on the container's
writable layer. The durable installation uses the volume at `/var/lib/magrathea-git`.

`REQ-SSH-SVC-012` now reads the generated JGit configuration with native Git
after the first real push and after replacement. It verifies the filesystem
timestamp measurement, directory ownership and mode, and checks the runtime
logs for cache write failures. The original clone, push, startup, replay and
post-restart fast-forward assertions also run. The focused bridge check passed
one scenario and ten reported steps.

```sh
run=$(cat target/runtime-jgit-cache-location)
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
cp bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar "$run/image-build/"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-image.sh" image-final all-images 3 \
  works.magrathea.git.acceptance.ReqWeb300PackagedIT \
  works.magrathea.git.acceptance.ReqWeb284PackagedIT \
  works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
git diff --check
```

The Maven wrapper uses `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with its JVM and browser scratch directories. The image launcher reads the embedded JAR digest and runs the existing Cucumber sources on JUnit Platform.

The affected reactor passed 110 scenarios and 591 reported steps in nine
suites across 27 Maven projects. The final image passed the no-login bridge,
LOCAL recovery and historical cutover in three scenarios and 39 reported
steps. A separate log audit found zero JGit cache write errors. A fresh
container had an empty cache directory, and the image declares only the
installation volume. A read-only offline run produced the same Git bundle
inventory as the direct JAR, including the notes ref. Native Git and SQLite
checks also confirmed the restored cutover histories and backup. All 17
ARC42 documents rendered, C4 exported and `git diff --check` passed.

| Runtime storage evidence | SHA-256 |
| --- | --- |
| Bridge RED on the previous image | `c703f6144722f9d4cee43754450a696b773a604910d4553f460d5ab1500daffb` |
| Focused bridge GREEN | `900b10adc6deff422f123af66ad16b020e97fb2e4d59251203c8ecd6854ce4e4` |
| Affected reactor | `01e46c6c8eacf198ef968adefb13c09f2048294778c53dd8e93dcb9619c3e337` |
| Exact executable JAR | `84dab0b0829402d65579dc50cf26c3133b2ac7b89bd4030de5354c60cc61dfd5` |
| Local OCI image ID | `af94675ca8f212bb6eadb5ab74ea9cbc04e2c0cb57cb4a06765c3da5168f7f3e` |
| Final image run | `d3e903426803ec6a154895d12b62319dd21800970640cdcb6d58fee15d18b3a2` |
| Cache and runtime log audit | `51f42d24fa6d56f8811fc0749d48c4f6053c97076a6bf390952ae1ebd3ca767b` |
| Read-only inventory comparison | `6bada3c2e7a84b80d70b8d63ce6f3cd9c38ebe9d8b7026532e5f6f84f5c55997` |

## Open an offline repository after creating its web namespace

**2026-11-26 · REQ-WEB-286 · implemented-and-validated**

A stopped-service `ssh-git provision` followed by native SSH clone and push can publish a real repository before its parent exists in the web catalog. A saved browser URL to that repository and commit shows **Repository unavailable**. Create the groups with the exact spelling used on the command line. The same pinned URL then opens the original Git commit. A differently cased group leaves the repository unavailable.

Namespace Catalog owns the post-authorization repository detail projection. For a legacy-only record, zero matches for the stable parent produce an absent projection only when the stopped-service provisioning evidence matches the repository UUID and exact canonical path. The stable parent is required for inherited grants. The direct SSH grants and original Git repository remain effective. Available repository detail still requires current READ. Existing integrity failures remain typed for missing parents of authoritative rows, ambiguous parents, and legacy rows with missing or mismatched provisioning evidence. This read creates no group, reservation, grant, repository row or Git ref.

The semantic RED published `refs/heads/main` over SSH and reached the running development service. The saved repository identity produced an internal error logged as `PARENT_GROUP_MISSING`. The passing story compares the public problem fields with the ordinary missing-repository response, checks concealment both with and without direct READ, and confirms no catalog or Git ref changes. A deliberate mismatch in the test catalog retains a sanitized internal error. The browser checks the case-different group, creates the exact parent and restarts. The original link, UUID, README and advertised SSH address remain exact. Native `git ls-remote` and a fresh clone confirm the same commit.

```sh
run=$(cat target/offline-web-parent-location)
bash "$run/verify.sh" green-contract ReqWeb286AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Maven wrapper uses Java 21 and `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the selected runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify`. The semantic RED is recorded in `semantic-red.log` with SHA-256 `2e561106e643dd6e9f9af5d7405618e8b271a5f4dd13c3fee2991228e8e006e3`. The focused GREEN passed one scenario and ten step executions.

The affected 27-module reactor passed 123 scenarios and 908 step executions across 21 suites, including all 87 repository browsing architecture checks. The `final.log` SHA-256 is `e0eb80ba3af6e8d296adbdc667f080ea806e81109915f9731284569e6e871433`. All 17 ARC42 documents rendered, C4 exported to JSON, and the Cucumber inventory matched the requirements appendix with 431 requirements and 609 concrete cases.

The packaged test used Git 2.56.1 and the Java 21 executable JAR with SHA-256 `b60e3ddc3fae0d93d153b7f11a624593af1b95c690cf028a1a0003dadf50bd1d`. All 21 embedded frontend resources matched the build. An isolated installation ran the real stopped-service CLI. Chromium at 390 pixels checked concealment and created the exact parent. Firefox at 1440 pixels reopened the original revision after JVM replacement. Both browsers used the development profile without bearer, cookies or browser credential storage. The catalog retained one legacy repository UUID and no authoritative repository row. Historical production reservations in R-108 still require separate evidence.

The packaged probe log SHA-256 is `893c5e31292e285b90ba9f641fdf81cfcffa0ecfaa2ab73e33b1489e4b576893`.

- **Namespace Catalog** · [Projection port](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RepositoryDetailProjectionPort.java), [stable-ID detail and grant lookup](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java) and [inherited permission adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java).
- **Acceptance** · [Story](../../src/test/resources/features/open-development-web-access.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb286AcceptanceTest.java) and [Git and browser steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

## Enroll the local administrator's SSH key before the first push

**2026-11-26 · REQ-WEB-287 · implemented-and-validated**

With the service stopped, use the executable from an initialized LOCAL installation and supply the path to one OpenSSH public key. For the default development directory and an existing Ed25519 key, run the following from the checkout.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  ssh-git enroll-local-key \
  --data-dir "$PWD/.magrathea-development" \
  --public-key-file "$HOME/.ssh/id_ed25519.pub"
```

The receipt prints the existing administrator UUID. Repeating the command with the same active key prints the same receipt and leaves the key database byte-for-byte unchanged on the tested installation. The command prepares the owner-only SSH catalog and hosted directory. It creates no repository, group, or repository grant. For an initialized installation with a persistent host key and the configured SSH listener, create the repository in the no-login browser, copy the address from **Code**, and use standard `git clone` and `git push`. The listener still resolves the public key through the fixed `git` transport account. The application's current repository grants authorize the requested Git service.

Identity and Access owns the enrollment application service and the current-state key binding. The immutable administrator UUID is resolved from the existing singleton identity, and the adapter holds the stopped-service installation lock across enrollment and preparation. One SQLite transaction inserts an absent fingerprint or reads the exact active binding, including the algorithm, public-key bytes and principal. An inactive or conflicting binding is refused. Preparation after a committed binding can be retried with the same command. The CLI accepts the existing owner-validated OpenSSH input format. SSH Transport consumes the binding and does not mint repository authority. The browser uses the existing creation and clone affordances.

The semantic RED reached the real launcher in an initialized stopped installation and returned the provisioning command's invalid-request result for the missing enrollment subcommand. The focused GREEN passed one scenario and ten steps. It covers exact receipt and durable replay, empty catalog state before browser creation, Git clone and push, pinned browser and fresh Git clone after restart, live installation exclusion, current READ revocation, and refusal of both a revoked key and a key bound to another principal.

```sh
run=$(cat target/local-key-enrollment-location)
bash "$run/verify.sh" green ReqWeb287AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The wrapper uses Java 21 and `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the selected Surefire runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify`. The affected 27-module reactor passed 123 scenarios and 855 step executions across 21 suites, including 87 repository browsing architecture cases. The semantic RED log SHA-256 is `d072aff3acf1204a332f5a2283b9256aa4b43acc961252ea5487695c627f5005`. The final reactor log SHA-256 is `2e7b04b1dcfe412cd0ab4819524634af8bc375101dc7110c0f0522e3bd112d74`.

The standalone test used the executable JAR with SHA-256 `445304ca1624db8c929daad75f7b7f11f9369712ca498aaf7483f52fa3f8f604` and verified all 21 embedded frontend resources. Separate JVMs initialized the administrator, enrolled and replayed the key, and tried enrollment while a live development JVM held the installation lock. Chromium at 390 pixels created the repository and displayed its exact clone address. Native Git 2.56.1 cloned and pushed through SSH. After JVM replacement, Firefox at 1440 pixels opened the pinned commit without browser credentials, and a clean native Git clone verified the same commit and README. The standalone log SHA-256 is `677c048213f8a9f18cf305839adb28727f2475de13153d3eeb649ac6316e3026`.

- **Identity and Access** · [Enrollment use case](../../identity-access-reactive-application/src/main/java/works/magrathea/git/identity/access/application/EnrollLocalAdministratorSshKey.java), [key repository port](../../identity-access-reactive-repository-application/src/main/java/works/magrathea/git/identity/access/repository/application/SshPublicKeyRepository.java) and [transactional SQLite adapter](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/SqliteSshPublicKeyRepository.java).
- **Bootstrap** · [Command dispatch](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/MagratheaGitApplication.java), [entry point](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/SshGitEnrollLocalKeyCommand.java), [stopped-service composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/StoppedServiceLocalSshKeyEnrollment.java) and [shared OpenSSH input parser](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/SshGitProvisionCommand.java).
- **Acceptance** · [Canonical story](../../src/test/resources/features/open-development-web-access.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb287AcceptanceTest.java), [browser and Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/LocalKeyEnrollmentJourney.java) and [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

## Start the no-login web and Git SSH together

**2026-11-26 · REQ-WEB-288 · implemented-and-validated**

Build the executable and pass one existing OpenSSH public-key file to the development launcher.

```sh
./mvnw -pl bootstrap-application -am -DskipTests package
bash scripts/dev-web.sh --acknowledge-single-operator \
  --ssh-public-key "$HOME/.ssh/id_ed25519.pub"
```

The default web address is `http://127.0.0.1:8080` and the opt-in Git listener is `127.0.0.1:2222`. Set `MAGRATHEA_DEV_PORT`, `MAGRATHEA_DEV_SSH_PORT`, or `MAGRATHEA_DEV_DATA_DIRECTORY` to use separate local ports and state. Create the repository in the browser and copy the address from **Code**. Git uses the registered client key and the server host fingerprint reported in the startup log. The default development invocation without the key option starts the web on the default configuration.

The launcher delegates public-key input and binding to the existing stopped-service enrollment command. Identity and Access keeps the initialized administrator UUID and exact active public-key binding. The launcher publishes the generated development installation ID and private Ed25519 host key from owner-only temporary files without replacing an installed file. The persistent host key lives at `ssh-host-ed25519` inside the development data directory. The opt-in starts both listeners on loopback and selects bounded SSH request and Git service capacities. Namespace Catalog supplies the current repository grants when the operator creates a repository. Git Repository remains authoritative for refs and content.

The Story BDD RED reached the real script and returned its usage error before opening either listener. The focused GREEN started an empty isolated installation with the packaged executable. Chromium created the group, subgroup, and repository without credentials. Native Git cloned with a strict known-host file, received the unborn `main`, and pushed the first commit to the exact browser-advertised URL. A replacement runtime retained the host key, installation ID, active key database, pinned browser link, Git ref, and README bytes. The same story checked malformed key refusal before startup and the default web-only installation. The loopback checks supplied conflicting inherited bind addresses to exercise the opt-in's explicit address selection.

```sh
run=$(cat target/local-ssh-launcher-location)
bash -n scripts/dev-web.sh
bash "$run/verify.sh" green-default ReqWeb288PackagedIT
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
python3 "$run/launcher-concurrency.py" "$run"
git diff --check
```

The Maven wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the specified Surefire runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify` with Java 21 and Chromium. The focused story passed one scenario and ten step executions. Git 2.56.1 supplied the external client. The executable SHA-256 is `ba0ba224d8b0b3018d6b7b4b5306ee09d58bda20cbcf6429e3764f596c95d151`.

An independent process probe rejected a port above 65535 before creating installation state. Two concurrent starts on a second new data directory admitted one live packaged runtime. After restart the installation ID, host key and key database matched byte for byte. The probe log SHA-256 is `5a697b9e76f737a098bbb1dc5bc00e8369f99af260fd7ec29df870e3d14b99c7`. The semantic RED SHA-256 is `e729c33d01ae56b597e4de00d65dd5a2e684f34d1a0ca305dd5e83a1bd9a6861`. The focused GREEN SHA-256 is `29a7d6215cdfa693cfaef8cf4b095a4db7137967637747f4641f285006e319b3`.

The affected 27-module reactor passed 119 Cucumber scenarios and 823 step executions in 20 suites, including 87 Repository Browsing architecture checks. The final log SHA-256 is `a9141ebe0d5fbf30764afd22c1d28b7a23622230c0b6afc6c6976472f5babe33`. `bash -n` and `git diff --check` passed. The official Gherkin inventory reported 433 requirements and 611 concrete cases. All 17 ARC42 documents rendered and the C4 workspace exported to JSON.

[Development launcher](../../scripts/dev-web.sh) · [Canonical Cucumber story](../../src/test/resources/features/open-development-web-access.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb288PackagedIT.java) · [Launcher, browser and Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DevelopmentSshLauncherSteps.java)

### Run the launcher as a workstation user service

The Linux workstation rehearsal on 2026-11-27 used the existing launcher
with Java 21 and executable SHA-256
`a557a6e388bf023c2cfb2c42f00a3565536d1d944357b4af1dbd831c7479fd10`.
Use the repository root as the working directory and put Java 21 on `PATH`.
The service is transient. The owner-only development directory persists
across service restarts.

```sh
systemd-run --user --collect --unit=magrathea-development.service \
  --working-directory="$PWD" --property=Type=exec --property=UMask=0077 \
  --setenv="PATH=$PATH" --setenv="MAGRATHEA_DEV_DATA_DIRECTORY=$PWD/.magrathea-development" \
  --setenv=MAGRATHEA_DEV_PORT=8080 --setenv=MAGRATHEA_DEV_SSH_PORT=2222 \
  /usr/bin/bash "$PWD/scripts/dev-web.sh" --acknowledge-single-operator \
  --ssh-public-key "$HOME/.ssh/id_ed25519.pub"
systemctl --user status magrathea-development.service
```

Open `http://127.0.0.1:8080`. The live probe found web and Git SSH listeners
at `127.0.0.1:8080` and `127.0.0.1:2222`. Chromium created the
`development-smoke/sandbox/hello-git` VANILLA repository with a stable `201`
receipt and no browser authorization header. OpenSSH pinned the service host
key, and Git cloned the unborn `main` branch and pushed its first README
commit. `systemctl --user restart magrathea-development.service` replaced the
process while retaining the installation ID, host key and UUID. A new browser
opened the exact commit and README. A fresh native clone matched the commit
and README bytes and passed `git fsck --full --strict --no-dangling`.
SQLite `quick_check` passed and the stable repository had one completed
revision-two creation record. The development service remained running
after the verification. Stop it with `systemctl --user stop magrathea-development.service`.

The local evidence directory is recorded in
`target/laptop-development-live-location`.

#### Recheck the running workstation service

On 2026-11-30 the existing user service served the recorded test repository
at `http://127.0.0.1:8080`. Fresh Chromium sessions at 390 and 1440 CSS
pixels opened its Code view, showed the exact recorded commit and README,
and made repository API requests without authorization headers or cookies.
The advertised SSH address matched a fresh native clone with the existing
host-key pin. The clone matched the recorded commit and README and passed
`git fsck --full --strict --no-dangling`.

At 390 CSS pixels the initial Code control extends past the visible portion
of the horizontal toolbar. Scrolling that toolbar made the control fully
visible, and an actual pointer click opened the SSH clone panel. The
document width stayed at 390 CSS pixels. The 1440 CSS pixel Code control
was visible at its initial position. The mobile placement in that running
build is addressed by the packaged correction below.

| Evidence | SHA-256 |
|---|---|
| Chromium click and repository checks | `a724b721e0bd29e822c087e952940845fdcff3d2db280ce0b8b1ed1f17e0497d` |
| Initial viewport geometry at both widths | `2ab86fe5efc3367d65a828cc660311bdf5c06b19bfe8ac39a6ee93181c7b267b` |
| Native workstation clone and strict fsck | `2779e37146fb41dee9f6dea8a2fe27d5e918923c7d436654e3b0512d843079e7` |

```sh
run=$(cat target/live-development-recheck-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The affected Maven reactor passed both launcher and key-enrollment Cucumber
scenarios, 21 reported steps, and 27 projects.

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" laptop-development-regression ReqWeb287AcceptanceTest,ReqWeb288PackagedIT
git diff --check
```

| Workstation evidence | SHA-256 |
| --- | --- |
| Chromium creation without credentials, `browser-create.log` | `32d4d64e467917d904b41e0c0676a9cd84848d7bbd3f894f0ccb08f337aba2de` |
| Process replacement and identity, `restart.log` | `1ba15dca2d4077535255015a3985814d0a3de43ab0aa10b58b3368bcee5d5fa2` |
| Strict native clone, `native-after-restart.log` | `d39e1580b38a027fe7b5dd21f1f022298e05291d6e776a558fc104e72ac4358a` |
| Fresh Chromium after restart, `browser-reopen.log` | `3aca62e48f2f99eb44f592b913296d6640c04c142b80a7bd56cffae1c4f95316` |
| Bound loopback endpoints, `listeners-final.log` | `d10a3fa75cdd5bed4353d35e517b473c30b0ffba2a47bd7ba82af3ba931f79eb` |
| Read-only SQLite audit, `catalog-audit.log` | `fb4270ba64afa1e33ed088ae12e200de77c2969edcfdcf7b07e1b4e136220fdf` |
| Affected reactor, `laptop-development-regression.log` | `e565e2a3fe325d107bd3e1d2f84cf615aa01256e1923d451c2d7cfa90b86e92c` |

#### Keep the mobile clone control visible

`REQ-WEB-150` is `implemented-and-validated` for the packaged development web.
The packaged correction places the live **Code** disclosure outside the
scrollable strip. At narrow widths it has a 44 CSS pixel target and opens
before the strip scrolls. When the two ref links need the full width of the
strip, Code moves above it and the strip label wraps beside Code. The desktop
button keeps its 97 by 31 CSS pixel size and its right alignment. Web
Experience owns the layout of the clone projection. Availability and the URL
come from the repository's current authorized `clone-ssh` relation, and the
SSH listener applies the current Git access policy.

The focused `REQ-WEB-150` scenario failed on the original build with Code
at `571–668` CSS pixels in a 390-pixel viewport and a 31-pixel target. The
next run caught the label extending beyond its grid column at 320 pixels.
With the correction, its nine steps passed. The browser checked the entire
label and opened Code by pointer at 320 and 390 pixels with the strip at
`scrollLeft=0`. The story exercised keyboard activation and Escape at 390
and 1440 pixels and cloned with a verified host key. The frontend passed
522 tests in 48 files and the production build passed its icon, provenance
and package-path checks.
The affected Maven reactor passed 27 projects and 110 Cucumber scenarios
with 727 executed steps. This includes all 87 architecture regressions and
the packaged no-login launcher scenario.

The independent executable probe compared the embedded frontend bytes with
the production build. It created a repository through the no-login browser
and published a commit using native Git over SSH. Fresh Chromium sessions
at 320, 390 and 1440 CSS pixels opened the advertised clone disclosure by
pointer at the initial scroll position. The probe checked the strip label,
both ref links, the file finder and zero document overflow. A strict native
clone recovered the same Git commit and README and passed
`git fsck --full --strict --no-dangling`.

The probe ran the executable on separate loopback ports with a new data
directory. The workstation shell still served `index-CYBhXaQr.css` while the
verified executable included `index-DxMBGZHl.css`. The homelab still uses its
prior release.

```sh
run=$(cat target/mobile-code-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The recorded runs used these commands.

```sh
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
run=$(cat target/mobile-code-location)
bash "$run/verify.sh"
bash "$run/final-packaged-browser/run.sh"
git diff --check
```

| Evidence | SHA-256 |
|---|---|
| Original browser failure | `41e8eeaafe835ff8274ac346166061bb218ed4c44f2c2568fd1455a78091c634` |
| 320-pixel label failure | `93baccbe693e735bc5d5cede90dbec692c919ec0fdfb3b25f8e71e22819fa4d3` |
| Focused acceptance | `7267fdef0d9345e6f1a167b6847e5df60a64a294a70097e64ee16773319a307f` |
| Frontend tests | `6d351f307270a6ed63511c8c57ecd461f949bf10df3622a84fbcccbe88dd4920` |
| Frontend build | `206fbdba80aca61a8c9e30dd4f564c7a6bbc048bd7888c4c2f872cb73da67931` |
| Affected Maven reactor | `de59a42deb4b7ea7e68f446df3c680f4857c450146fde2d912ce8d0ae5c128d5` |
| Executable JAR | `4d4b435b80e2e590ce64d085973a4888a2eac5fdf6f1c30e5816c6b4030bd1ec` |
| Packaged browser and native Git probe | `82601c8a85a489665e9fd3c96bf78094cb3a3afada73effa040daee5c050320b` |
| Running workstation shell | `7a00ba27e51257e196e56d8a8240287e6aaae80364e44d532866201ee4e67a28` |

#### Start the current no-login package for workstation tests

The `magrathea-development-current.service` user unit serves the pinned
executable on HTTP `127.0.0.1:8081` and Git SSH `127.0.0.1:2223`. The unit
uses the existing development launcher and enrolled public key. Its separate
owner-only data directory and executable are under the workspace's ignored
`.cache` directory. Both listeners are loopback-only. The CSS and JavaScript
served over HTTP match the bytes in the pinned executable.

Chromium created a root group, subgroup and test repository without credentials.
A native Git push copied the previously verified sample commit
`0bf74ea0050349554dc93ee22d679546c4b4e1aa` into the new repository. A fresh
strict-host-key clone recovered the exact commit, symbolic `HEAD` and README
and passed `git fsck --full --strict --no-dangling`. At 320, 390 and 1440 CSS
pixels, a populated Code page opened the clone control at its initial
scroll position. [Sample Code view](http://127.0.0.1:8081/#/repositories/786613e2-0829-45f6-857d-3c926aaaccb0/code).

After restarting the current user unit, Chromium reopened the same
repository, the installation ID and pinned SSH host key matched, and the
native Git ref map was identical. The existing 8080 unit kept its original
process ID and start time during the rehearsal.

```sh
r=$(cat target/laptop-development-current-location)
(cd "$r" && sha256sum --check EVIDENCE.SHA256SUMS)
systemctl --user show magrathea-development-current.service -p ActiveState -p MainPID
```

| Evidence | SHA-256 |
|---|---|
| Served executable assets | `7e966e2a8472ebf475bfbc4a467b7ca04bf660f6b582c6980e4e4ce83c6aedca` |
| Native Git push, clone and fsck | `340250629d2a2aff081b11e8da4346d9322924f09153afa65a8cc78a14a3c48a` |
| Chromium after restart | `ca7eef66f4b13aedb38aae8b2f2f99d35f98b5d69ecefe7f185322855c7248af` |
| Native ref map after restart | `5d39c125b524ab0e96bcc7f57c7cf40e92472a70bb8493914ec12072521b8e4a` |

## Inspect historical sibling reservations

**Implemented and validated for REQ-SQLITE-017.** On an owner-only copy of a stopped installation, the installation owner can list route-keyed compatibility reservations that lack a matching recorded catalog owner. The JSON output contains `unmatched` entries with `parentScope` and `siblingSlug`, ordered by those exact stored fields, plus a `truncated` flag. The report contains at most 100 entries. Use it as evidence for reconciliation.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog inspect-sibling-reservations --data-dir /absolute/path/to/installation-copy
```

Bootstrap handles this command before HTTP and enforces the existing installation lock and owner-only checks for the catalog and any SQLite sidecars. A running installation or a missing catalog returns exit 4 with a generic diagnostic and no key output. Namespace Catalog owns the query contract and its immutable projection. One read-only SQLite snapshot checks the exact compatibility keys against recorded groups, legacy repository rows, authoritative repository rows and stable sibling reservations. Older catalogs can omit the two newer tables. The check uses the stable parent relationship when reading current rows. The query reads committed WAL records and skips schema initialization. [SQLite URI modes](https://www.sqlite.org/uri.html) · [SQLite WAL behavior](https://www.sqlite.org/wal.html)

```sh
run=$(cat target/historical-sibling-reservations-location)
bash "$run/verify.sh" semantic-red ReqSqlite017AcceptanceTest
bash "$run/verify.sh" green ReqSqlite017AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqSqlite017AcceptanceTest
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 Maven wrapper ran `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the named Surefire runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify`. The semantic RED fell through to web startup because the command was absent (`c1e91f89980454693b064ed84be5006dbb3b4376f15173ee08b128e44699bd1c`). Focused GREEN passed one scenario and seven step executions, including the legacy-only catalog and byte comparisons of the file and its committed WAL (`19cebe705b2784cd1aefe76b5cf58ba1e8f65493e68d5f1d4eadd22fbe405eeb`). The affected reactor passed 27 modules, 17 Cucumber suites, 113 scenarios and 737 step executions, including the Repository Browsing architecture checks and the development web journeys (`659cc0b7f2405ab3c57538d3332d51aa806e8a29f8e2c59c8ac815fc824ef22c`). Digests are log SHA-256 values.

The standalone executable (SHA-256 `c13db1cebad21fd6b1b8be954e3aad73ffcbbf04f635a8b503e757d4ad005234`) refused inspection while the service was running. On the isolated stopped installation, repeat inspection returned the two exact injected keys and preserved the catalog and hosted Git bytes. After restart, both historical names still returned HTTP 409 and new root and child names returned 201. A fresh native Git 2.56.1 SSH clone and the development web commit endpoint both returned the previously pushed commit. The probe log SHA-256 is `a19399f3ab0a04b783fd38749b8f90d821468016df6fc898fce8a24d937f7d8b`.

The focused scenario passed again after status promotion. Gherkin inventory validation found 61 feature files and 441 requirements. Asciidoctor rendered all 17 ARC42 documents and Structurizr exported the updated workspace to JSON. All seven source links resolve and `git diff --check` passed.

An unmatched key is a candidate for review. The stopped-service release
rechecks current ownership before changing a selected row.
[Release verification](#release-a-historical-sibling-reservation).

[Story](../../src/test/resources/features/namespace-sibling-reservation-inspection.feature) · [Runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite017AcceptanceTest.java) · [Cucumber steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reservations/SiblingReservationInspectionSteps.java) · [Bootstrap dispatch](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/MagratheaGitApplication.java) · [Command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogInspectionCommand.java) · [Application contract](../../namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/SiblingReservationInspection.java) · [SQLite adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteSiblingReservationInspection.java)

### Inspect homelab snapshots for unmatched reservations

On 2026-11-27 the packaged inspection ran on owner-only copies of three
stopped homelab installations, before and after Group migration. Docker ran
each inspection with networking disabled. All six runs returned
`{"unmatched":[],"truncated":false}`. The SQLite catalog, its sidecars, and
hosted Git storage matched their pre-inspection hashes on every copy. An
independent SQLite read of each snapshot checked integrity and matched each
compatibility key to a recorded Group, Repository, or stable reservation.

Docker also identified two older stopped installation paths under `/var/lib`.
The predecessor catalog had one retained compatibility key and returned no
unmatched keys. The old REQ-WEB-020 staging catalog had mode `0644` and the
command refused it with exit 4. On a separate copy with its catalog set to
`0600`, the same command returned no unmatched keys. An independent SQLite
read matched all 63 fixture keys. The original catalog retained mode `0644`
and identical bytes. The documented October R-110 temporary directory was
unavailable.

| Snapshot | Compatibility keys before Group migration | Compatibility keys after Group migration | Unmatched |
| --- | ---: | ---: | ---: |
| Homelab A | 19 | 21 | 0 |
| Homelab B | 2 | 4 | 0 |
| Homelab C | 2 | 2 | 0 |
| Older predecessor installation | 1 | — | 0 |
| Older REQ-WEB-020 staging catalog | 63 | — | 0 |

The exact-key release on the migrated A copy returned `CLAIMED` and exit 3
on both attempts for the populated historical repository. A nonexistent
control key returned `ABSENT` and exit 0. The catalog, sidecars and Git tree
hashes matched before and after the release checks. The observed snapshots
support zero deletion candidates. The earlier R-108 snapshot with 17
compatibility rows remains unavailable, so reconciliation of those original
rows is still open. [R-108 evidence history](../arc42/11-risks-and-technical-debt.adoc).

On a separate runtime copy of A, the no-login API returned the typed
`sibling-conflict` HTTP 409 for the historical root name. A new root and
subgroup both returned 201. Following their returned HAL `self` links
confirmed both stable Group UUIDs and the exact parent ID. Repeating the
historical name still returned 409. The first probe tried to use a `Location`
header for the Group entries and stopped after creating them. The successful
probe followed the advertised links. Its Docker bridge and runtime were
removed afterward.

```sh
catalog inspect-sibling-reservations --data-dir /installation
catalog release-sibling-reservation --data-dir /installation \
  --parent-scope magrathea/homelab --sibling-slug import-bootstrap
```

The workstation scratch evidence directory is recorded in
`target/homelab-historical-reservations-location`. The affected Maven
reactor passed seven scenarios and 62 reported steps across 27 projects.

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" historical-reservations-homelab \
  ReqSqlite017AcceptanceTest,ReqSqlite018AcceptanceTest,ReqWeb281AcceptanceTest,ReqWeb301PackagedIT
git diff --check
```

| Homelab reservation evidence | SHA-256 |
| --- | --- |
| Six packaged inspections and hashes, `inventory.log` | `858f0010bcfde159f19cc96fe06af6adef1bf687166a176b2c1a81ee1dd6172a` |
| Two older mounted snapshots, `older-roots.log` | `e50133726953a8de1b140c60f56f2a2dbb2c38a463cfe2e1c4a80f7b3929c151` |
| Eight independent SQLite snapshots, `sqlite-audit.jsonl` | `1892ad6ba82d262a8496d11bcd574191eb11d6a160b817d0c0c8334ac874fa60` |
| Owner-only guard and source comparison, `mode-guard.log` | `f5478fcdf2c1d7a48e03da1276d9a4201a154a9f0d588cc76bb78f9a6bbbb2d5` |
| Claimed and absent outcomes, `release-guard.log` | `02af571612e6ddc5bcc85aecc2bae95e6ecef922798247a714d693300c11bd4e` |
| Typed conflict and successful Group writes, `live-name-check.json` | `c20e2d6b27fbc8a4441b35eda4c378fa20a0a64cec8bef608005a5894636155d` |
| Affected reactor, `historical-reservations-homelab.log` | `d0e7082ada74e49656e7adeeca859f10d4d7b568d55f1b083fe6da7584166935` |

## Verify deep repository placement

**REQ-WEB-023 is implemented and validated.** The no-login web can create `engineering/platform/security/key-service` and `engineering/platform/key-service` as separate VANILLA repositories. Each direct group listing returns the UUID and derived canonical route of the repository in that group. Each Code view advertises its own exact SSH clone address.

The Cucumber scenario drives the existing stable-parent create command through the real WebFlux route and ready coordinator. A fresh read-only SQLite connection checks that each READY Repository aggregate, stable sibling reservation and completed creation record agree on the exact RepositoryId, parent GroupId and admitted name. The canonical route derives from the stored ancestor slugs. The separately read details return the same identities and placement. This increment adds durable and packaged evidence to the existing production behavior.

```sh
run=$(cat target/deep-repository-placement-location)
bash "$run/verify.sh" baseline ReqWeb023AcceptanceTest
bash "$run/verify.sh" focused ReqWeb023AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqWeb023AcceptanceTest
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with isolated temporary directories. The original scenario passed one case and 14 step executions (`ef1fd246d18e82d3b629c6661d308bafdca07bbc3212fcfa3c23105eb36e5cc0`). The extended scenario passed one case and 17 step executions (`8e8942c18c25b0f24976aca1d91afbb91d6fdf379ad9e9ee927def9db3cf3c9f`). The affected reactor passed 27 Maven modules, 24 Cucumber suites, 110 scenarios and 762 step executions, including the 87 Repository Browsing architecture scenarios (`aafd6c29693423a1ff25a10fd003d44f9c92698296d4c969cf4ec21022a49007`). Digests are log SHA-256 values.

The isolated executable JAR (SHA-256 `a954bb7249b412a01c834663ed5cd917780579ea920e5be6fd16eb0f5c7837ef`) contained 21 matching frontend resources. Chromium at 390 pixels followed the live group links and submitted the two repository forms without a bearer or credential exchange. Native Git 2.56.1 cloned from the addresses displayed in Code and pushed a different file to each repository. A replacement JVM started over the same installation. Fresh native clones returned the original Git commit and file for each SSH address. Firefox at 1440 pixels opened each exact commit and displayed its file and the same clone address without login. The probe matched the two catalog placements before and after restart. Probe log SHA-256 `6e78fb0db9dc8ad252741163083aa49c3e00f08e46c06214ac40645abb1e1eb7`.

The focused scenario passed again after status promotion. The inventory reconciled to 443 requirements, 621 cases and 413 validated requirements. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 workspace, all four local source links resolved, and `git diff --check` passed.

[Canonical story](../../src/test/resources/features/vanilla-graphical-web.feature) · [Runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb023AcceptanceTest.java) · [REST and listing checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/RepositoryRestSteps.java) · [Durable catalog checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/NamespaceCatalogRestAcceptanceHarness.java)

## Retain the key until a creation receipt matches

**REQ-WEB-298 is implemented and validated.** The no-login browser keeps the original idempotency key when an HTTP 201 body describes a different stable parent. Web Experience checks the JSON media type, submitted parent and name, READY VANILLA state, canonical path suffix, and the agreement between repository UUID, Location and self link. The previous name and retry stay available in the same page until a matching receipt confirms the request. Namespace Catalog owns the authoritative identity, creation state and replay authorization.

Cucumber delivers a well-formed JSON response that substitutes the actual ancestor GroupId while the real server commits the original request. The browser retains the name and exact key. A genuine POST using that key against the other stable parent gets the typed 409 conflict and leaves its direct listing empty. After restarting the service, the pending form uses the same method, link, request body and key. It returns the original 201, media type, Location and byte-identical body and opens the original repository. A read of the WAL before and after retry finds one completed revision-two result.

```sh
run=$(cat target/repository-creation-receipt-location)
bash "$run/verify.sh" semantic-red ReqWeb298AcceptanceTest
bash "$run/verify.sh" focused-green ReqWeb166AcceptanceTest,ReqWeb298AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqWeb298AcceptanceTest
(cd graphical-web-frontend && npm test)
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper starts the selected Cucumber runners with `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The semantic RED reached the real create route and confirmed that the browser accepted the wrong-parent receipt without offering a retry (`ccabeda8a9c916d668b4a099e08a17347cf5e77dbf29221f7cc57e1fcaa3af9a`). Focused GREEN passed the lost-body and wrong-parent scenarios with 17 step executions (`a91cb6a7ed802d4f7b18b5d94b0b3513213189c9db853faa12b8b675a590efab`). Seven receipt-validity frontend tests failed before the fix (`72f592153c4e37747ca557e10280ac5722578e04e49678329a96ad66c8e02d62`). After the fix all 521 frontend tests passed across 48 files (`1071a557ce9cc02deab0d0306249f51fc3edeb34bbb27f4a7399a882caf9f0ec`). Digests are log SHA-256 values.

The affected reactor passed all 27 Maven modules and 32 Cucumber suites with 118 scenarios and 916 step executions, including 87 Repository Browsing architecture scenarios and the packaged LOCAL recovery regression (`3ef9294d27c2ad1677b69c7497078e611f273873674b6ae1b46ce4326145e9cf`).

The isolated JAR (SHA-256 `199fbeed109d12c46a4b5496be575b1160469ff12b37808d88185074ba0a9fa8`) contained 21 matching frontend resources. Chromium at 390 pixels created the nested repository without credentials. The replacement JVM returned the byte-identical receipt and refused the changed-parent request. A fresh read-only catalog connection confirmed the same READY aggregate, exact reservation and completed WAL. Git cloned the SSH address displayed in Code, pushed a README, and retrieved the same commit and bytes in a second native clone. Probe log SHA-256 `4046375557621755301d5bd19c3698593024ce84acf6b7ddb3fc90691cf7aa92`.

The focused scenario passed again after promotion. The inventory reconciled to 444 requirements and 622 cases. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 workspace, all six local source links resolved, and `git diff --check` passed.

[HAL client](../../graphical-web-frontend/src/app/hal-client.js) · [Frontend receipt tests](../../graphical-web-frontend/src/app/hal-client.test.js) · [Canonical story](../../src/test/resources/features/open-development-web-access.feature) · [Focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb298AcceptanceTest.java) · [Browser and replay assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/NestedRepositoryCreationJourney.java) · [Alternate-parent route check](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)

## Restore an unconfirmed creation after reload

**REQ-WEB-299 is implemented and validated.** Reloading the same no-login development tab restores the repository name in the original group's create form. The browser opens the form and waits for explicit submission. The retry uses the original path, request body and idempotency key. A matching READY receipt removes the pending entry.

Web Experience stores the pending retry in `sessionStorage` by the advertised POST path and name. This browser projection holds the path, name and key. The application still obtains current creation admission from Namespace Catalog and resolves the durable result through the existing creation WAL. The form reads the pending attempt only through the currently advertised create affordance. If tab storage is unavailable, the active document can retain and retry the attempt in memory. Authenticated shells use their existing in-memory transport and retry state.

```sh
run=$(cat target/reload-creation-attempt-location)
bash "$run/verify.sh" red ReqWeb299AcceptanceTest
bash "$run/verify.sh" focused ReqWeb166AcceptanceTest,ReqWeb298AcceptanceTest,ReqWeb299AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqWeb299AcceptanceTest,ReqAuth007AcceptanceTest
(cd graphical-web-frontend && npm test)
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The pre-change RED reached the real committed create operation and observed that reload cleared the name (`b06235961623ddbb6601dffbc77b564223ac3a38110abaafef7aee6bf1b1ab0c`). Focused GREEN passed all three creation-retry stories with 29 step executions (`24ad4e7bbcde83da13b15964d7e479207fd52f05c57f70307024689dd5829882`). The affected reactor passed all 27 Maven modules and 33 Cucumber suites with 119 scenarios and 928 step executions (`1fbe0f1c4f4ace4afb3fd012da2c31bfc76abc9563a3d2e2cac44ea3be550604`). Vitest passed 522 tests in 48 files, including the active-document fallback when a confirmed tab entry cannot be removed from storage (`da4119488a37ebec77558f8c0da2a8b91ffbc6d3a7dc89f6837e620c563baab7`). Digests are log SHA-256 values.

The isolated JAR (SHA-256 `a136cdb57af9bac7cfbea59bf534aeef36354123534e300f9e45a5e5e426c4eb`) contained 21 matching frontend resources. Chromium at 390 pixels committed a repository without credentials while the test dropped the response. After JVM replacement and reload, Chromium offered the pending name only in the original group. The manual retry returned the original HTTP 201, Location and byte-identical receipt and cleared the tab entry. The probe checked the same completed creation in SQLite, used the displayed SSH URL to publish a README, and cloned the same commit and file using native Git. Probe log SHA-256 `a6be3d0a1c95df6c12ab2e882b894b83926c3db8754d43c372ce05bc466f30e7`.

The promoted requirement and the no-login access regression passed eight scenarios and 53 step executions (`0a5e98ee2fb46354cb69e95aab612562d0d8fcf0992689cd9ed0be6643781f70`). The Gherkin inventory reconciled to 445 requirements and 623 cases. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 workspace, all ten local source links resolved, and `git diff --check` passed.

[Development shell](../../graphical-web-frontend/src/app/main.js) · [HAL client](../../graphical-web-frontend/src/app/hal-client.js) · [Group form](../../graphical-web-frontend/src/app/views/groups.js) · [Form controls](../../graphical-web-frontend/src/app/views/shell-components.js) · [Router](../../graphical-web-frontend/src/app/router.js) · [Frontend tests](../../graphical-web-frontend/src/app/hal-client.test.js) · [Cucumber story](../../src/test/resources/features/open-development-web-access.feature) · [Focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb299AcceptanceTest.java) · [Browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/NestedRepositoryCreationJourney.java) · [Cucumber bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)

## Reauthorize a retained repository creation link

`REQ-API-002` is `implemented-and-validated` for online VANILLA repository creation. Identity and Access supplies the immutable principal and the current `REPOSITORY_CREATE` grant. Namespace Catalog owns the stable parent `GroupId` and the READY creation lifecycle. The shared LOCAL runtime uses the existing exact grant adapter for HAL projection. Creation and completion check the grant independently. The HAL relation is a presentation projection. The creation WAL remains the idempotency and exact-result store. Git owns the bare repository, refs and symbolic `HEAD`.

The semantic RED returned the expected 401 without a bearer and identical safe 403 problems with the withdrawn grant. Fresh HAL still contained the creation link. The focused GREEN passed eight scenarios and 53 step executions, including the LOCAL socket journey and the no-login suite. It checked fresh link removal, unchanged catalog and WAL rows, unchanged Git paths and refs, and the same command succeeding after grant restoration. Git 2.56.1 verified the single new bare repository and its unborn `main`.

```sh
run=$(cat target/stale-mutation-affordance-location)
bash "$run/verify.sh" red ReqApi002AcceptanceTest
bash "$run/verify.sh" focused ReqApi002AcceptanceTest,ReqAuth007AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/reactor-runners")"
python3 "$run/package/probe.py"
git diff --check
```

The Java 21 wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The RED and focused log SHA-256 values are `8c184c587d54ba25235f2a3b179f2ce42a76d9b5c8680cd9013e890096a39b93` and `cb826ca8f9a9de1fda78cf7d6b227c8f2c816b26bd46584ac51ecb781807fd9e`.

The affected reactor passed 27 Maven modules, 23 Cucumber suites, 118 scenarios and 1,084 step executions. It includes the stable-ID DDD scenarios and the packaged development browser. The log SHA-256 is `1692653b67e60cb97b5eb7b80c1fe11d1bd5209dfc51508db0cfd416a6f3a98d`. Asciidoctor rendered all 17 ARC42 documents and Structurizr exported the C4 workspace. The Gherkin inventory records 417 validated requirements out of 447.

The isolated packaged-JAR run repeated LOCAL credential exchange, both 403 paths, fresh link removal, unchanged SQLite and Git state, and verified a single READY bare repository after grant restoration. The executable SHA-256 is `3af29dd638db20f67b01e7cba1d492ca3e63ee5010ccc0e52e8b82b53bb2080a` and the probe log SHA-256 is `3de72c4005da8807b2796772cde1182d38fd1b52de3c44680006becb07cd54aa`. The live evidence covers loopback and the online VANILLA creation route.

[Executable story](../../src/test/resources/features/rest-hal-api-and-safe-problems.feature) · [Authorization composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalGroupCatalogAuthorizationPort.java) · [Exact grant adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java) · [Live-socket harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CatalogMutationReauthorizationJourney.java)

## Release a historical sibling reservation

**REQ-SQLITE-018 is implemented and validated.** The installation owner can release one exact compatibility key on an owner-only copy of a stopped installation with the current catalog schema. The existing read-only report supplies candidates. The release independently checks current evidence under the SQLite writer reservation.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog release-sibling-reservation --data-dir /absolute/path/to/installation-copy \
  --parent-scope development/testing --sibling-slug failed-child
```

Bootstrap holds the owner-only installation lock through the command result. Namespace Catalog owns the compatibility key and its release lifecycle. The key identifies a route-keyed current-state reservation row. The command returns the immutable outcome `RELEASED`, `ABSENT` or `CLAIMED` as a single JSON status. The first two outcomes exit 0. A claimed key exits 3. An unavailable catalog, active installation or held SQLite writer exits 4 with a generic diagnostic. An invalid invocation exits 2.

The Catalog adapter uses one bounded worker and an immediate SQLite writer transaction. It checks foreign-key links and current stable-parent matches, compatibility and authoritative rows, descendant routes, legacy provisioning records, stable reservations and retained creation results before committing at most one exact deletion. It treats multiple matching stable parents as a claim. An unexpected extra row change rolls the transaction back. The creation WAL remains the existing idempotency and exact-result store. Git Repository continues to own objects and refs.

The semantic RED reached the packaged command dispatcher and returned usage for the previously missing operation. Focused GREEN passed two scenarios and 16 reported step executions. The acceptance fixture proves exact scope and case, preservation of legacy and current owners, protection of stable reservations and recorded recovery routes, a no-op retry, refusal with incomplete catalog evidence or concurrent ownership writes, and rollback of an injected extra row change.

The Java 21 packaged probe ran on isolated owner-only data across three JVM generations. The selected name returned 409 before release. The command refused while the listener was running, preserved an existing repository claim and deleted only the named compatibility row when stopped. A fresh Chromium page at 390 pixels created the released subgroup without login and received HTTP 201. The unrelated reserved name stayed blocked. Git 2.56.1 cloned the exact earlier commit and README, and the web commit API returned the same commit ID. Historical production-data execution remains open.

```sh
run=$(cat target/sibling-reservation-release-location)
bash "$run/verify.sh" focused ReqSqlite017AcceptanceTest,ReqSqlite018AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
export PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The affected reactor passed 27 Maven modules, 20 Cucumber suites, 116 scenarios and 803 reported step executions. The RED, focused and affected log SHA-256 values are `380e01d111041b4eb3c35c8a007a6e322449f9ab6e930de2dc4978e45c43444f`, `f549e0664f02a5a18559a4aa86517923a63ace279c5ae0c03d9d7734e73ff9c5`, and `1268dfd2aee138673ea64a78871a3ad642545d586d5f79daa6bce0b90e8d5d2a`. The reactor JAR SHA-256 is `d0966a7cd682d033b35d8c18b3d6179518821415f708c1e3de1315744b2fc5e0`. The browser and Git probe log SHA-256 is `e28321f4e8f57217f9e6867e69e1ef7b1457f4f1d5c2c1627d71c76dca07217c`.

The executable inventory contains 420 validated requirements out of 448. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 workspace, and `git diff --check` passed.

[Executable story](../../src/test/resources/features/namespace-sibling-reservation-inspection.feature) · [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite018AcceptanceTest.java) · [Command adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogReservationReleaseCommand.java) · [Application port](../../namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/SiblingReservationRelease.java) · [SQLite adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteSiblingReservationRelease.java)

## Page through a large group

The original 96-repository trial returned 50 rows for `synapse-linux` and
marked the page truncated. The continuation story `REQ-WEB-303` reached
the same RED in the packaged application. Namespace Catalog owns this
read. The stable group UUID identifies the collection. SQLite orders its
current authoritative and retained legacy
projections by repository name and stable repository ID. Each page reads
one bounded window with lookahead under the same SQLite snapshot.

The continuation is an immutable protocol value identifying a position
within that group. Its scope is validated after the current listing
authorization check. It carries the last repository name and ID and
allows a bounded query strictly after them. The browser follows the
group-scoped HTTP relation and uses the existing history mechanism to
restore the page address. It can also follow the advertised first-page
link. The cursor holds a position in the current catalog and therefore
can reflect intervening repository additions or removals.

The Cucumber and Chromium journey verifies the 50 and 46 rows in order,
foreign or malformed cursor rejection, keyboard activation, Back,
Forward, reload, and opening the exact last repository. The broader
regression caught the loss of the existing truncated-page notice. The
notice appears with the new navigation.

**REQ-WEB-303 is implemented and validated.** The focused RED failed on
the missing continuation relation after reading the first 50 rows. The
focused GREEN passed one scenario and nine steps. The affected reactor
passed 102 scenarios and 701 steps across 27 modules, including all 87
scenarios in the DDD architecture suite. The final package passed both
catalog browser scenarios and all 40 reported steps. Frontend tests
passed all 522 cases across 48 files. Structurizr exported the updated
C4 workspace.

```sh
run=$(cat target/group-repository-pagination-location)
export JAVA_HOME=/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest
export PATH="$JAVA_HOME/bin:$PATH"
export JAVA_TOOL_OPTIONS=-XX:-UsePerfData
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B -ntp -pl acceptance-tests -am "-Dtest=$(cat "$run/affected-suites")" -Dsurefire.failIfNoSpecifiedTests=false package
./mvnw -o -B -ntp -pl acceptance-tests -am -Dtest=ReqWeb020AcceptanceTest,ReqWeb303AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
git diff --check
```

| Evidence | SHA-256 |
| --- | --- |
| Focused RED | `77c0d334b167c9bdba876dd3e332bf65d567f0e6bc94378bf4b2fd9de75a4223` |
| Focused GREEN | `ac970ebda8bfa4cfbbcec44d850d707deedad7f03f42a17cd000cb3fbd561ad3` |
| Affected reactor | `8f66673c8c61db676a4365cfd6aa7b18087dd65f04587c77778439856592f1c3` |
| Final Maven package | `08d8e66de671bb3a233c66db8f17e94bee9682beaba2a80117fef6eda10950ab` |
| Frontend suite | `2ec0e37568dbe627e412850c5eadf8600460e5c64337d9826c1ebb42b74dfa85` |

The packaged candidate also passed a laboratory trial on a fresh
volume with 149 available archives. It followed the continuation
relations for all groups. Both setup and the no-login restart returned
all 96 `synapse-linux` repositories in ordered pages of 50 and 46.
The image is staged on the laboratory host pending active deployment.
[Archive and deployment evidence](external-git-import-inventory.md#browse-the-complete-catalog-on-the-pagination-candidate).

[Executable story](../../src/test/resources/features/open-development-web-access.feature) · [Application service](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/GroupCatalogService.java) · [Cursor codec](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RepositoryPageCursor.java) · [SQLite catalog adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) · [HAL adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java) · [Browser route codec](../../graphical-web-frontend/src/app/route-codec.js)

