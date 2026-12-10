# Repository clone and first-push onboarding

Date: 2026-11-19

Status: `implemented-and-validated` for REQ-WEB-033/034 at the local runtime boundary; affected reactor verification passed.

## Scope and classification

REQ-WEB-033 and REQ-WEB-034 are Story BDD: user-facing integration, runtime
availability, and security behavior. Their single feature source is
`src/test/resources/features/open-development-web-access.feature`. The existing
REQ-WEB-003 visual contract now distinguishes unavailable SSH from planned
capabilities while retaining its geometry, branding, accessibility and navigation
checks. No hand-written JUnit behavior test or domain specification is added.

A real first-push RED subsequently exposed a separate existing defect: the runtime's
route-based browser ACL consulted only the legacy `catalog_repository` table,
so an online-created repository could be pushed but its tree returned 403.
`StableRepositoryBrowsingUseCases` is a new stateless application service; it
reuses the stable catalog-context and current UUID ACL ports already used by ref
discovery. Its `Content<T>` record is an immutable per-request projection with no
independent identity, persistence, or lifecycle beyond one read. Context and
snapshot identities must equal the requested UUID; authorization is evaluated
lazily immediately before bounded hosted I/O. The production handler delegates
tree/file/history reads to this service. The legacy constructor and use case
remain available to their existing callers. No durable mechanism is added. The handler's injected
clone-link function is a stateless presentation mapping from an already authorized
canonical repository path to an optional transport URI. Bootstrap supplies the
running SSH server's existing mapper. No filesystem path, authorization rule,
Git policy, or storage operation is added to the HTTP adapter. Current READ
permission is resolved before clone metadata is advertised. SSH independently
requires its registered key and current grants.

`repository-onboarding.js` is a frontend projection with no identity or persistence.
Its inputs are the current authorized repository representation and bounded Git
ref discovery. An empty state requires the same repository identity and path, a
real unborn symbolic default branch, and complete empty branch and tag windows.
Unavailable discovery and an unborn HEAD alongside another ref are not empty
repositories. Shell commands quote all dynamic values, preserve an existing
local branch name, and push explicitly to the Git-authoritative default ref.

The existing catalog is a current-state repository; provisioning idempotency/WAL
and Git object/ref storage keep their separate ownership and lifecycle. No event
store, migration, key-management UI, or authorization bypass is introduced.

## Behavior

The authorized detail response advertises `urn:magrathea-git:rel:clone-ssh` only
when the same installation's SSH listener is running. The URL uses the configured
advertised endpoint, fixed `git` transport username, and canonical virtual path.
The UI never sends this URI through the HTTP HAL client. Code presents the URL,
a clone command, and clipboard actions. Without the relation, Code remains inert
and reports `Unavailable · SSH`; nine other planned widgets remain unchanged.

The router follows the advertised ref-query template with bounded windows before
loading an empty repository's tree/history. The empty state provides new-project
and existing-project POSIX shell instructions, registered-key and Git-identity
prerequisites, and a copy action. Reload after a real push returns to the normal
file tree, exact README/file views, and commit history.

## Evidence

Initial meaningful RED: `/tmp/magrathea-first-push-red.log` rejects the missing
clone relation before production changes. The initial sandbox-only attempt could
not bind sockets and was repeated with local test networking enabled. Subsequent
browser execution exposed a clipped copy target, corrected by placing its panel
outside the toolbar scroll container; the physical-click assertion was retained.

Additional meaningful REDs:

- `/tmp/magrathea-first-push-browser-3.log`: native Git push succeeded but the
  newly created repository returned HTTP 403 on tree reads through the legacy ACL.
- `/tmp/magrathea-first-push-focused-2.log`: the quoted non-main branch pushed and
  rendered its files, but history failed because the hosted adapter admitted only
  `refs/heads/main`. It now validates exact `refs/heads/*` names with JGit and
  retains direct-ref, commit-object, bounded-history and unchanged-ref checks.

Harness corrections are separate from production defects: the visual fixture now
composes the actual advertised refs route; local fixture HEAD editing uses the
production JGit reftable format; the history oracle opens a short-OID row before
asserting its full OID; CDP sends text-bearing Enter/Space events for native
summary activation. Invalid Git refs retain the existing concealed 404 mapping.
Physical pointer, real clipboard and exact-content assertions were retained.

Executed commands (from the repository root unless stated otherwise):

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb033AcceptanceTest,ReqWeb003AcceptanceTest,ReqAuth007AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
# In graphical-web-frontend/
npm test
# From the repository root
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome ./mvnw -o -B --no-transfer-progress verify
git diff --check
```

- Focused acceptance reactor: PASS, 26 projects. First push/boundaries: 6 scenarios,
  57 steps; existing visual contract: 1 scenario, 68 steps; open access/startup:
  7 scenarios, 34 steps. Log: `/tmp/magrathea-first-push-green-final.log`.
- Frontend: PASS, 28 files / 260 tests. Log:
  `/tmp/magrathea-first-push-frontend-final.log`.
- Full reactor: PASS, 26/26 projects, 392 executed Java tests, zero failures/errors
  (194 domain/spec executions and 198 acceptance scenarios). Maven reports 19,252
  selected/filtered entries including 18,860 skipped; those skips are not passing
  tests. Production frontend build and emitted-icon/path validation also pass.
  Log: `/tmp/magrathea-first-push-reactor.log`; duration 3 min 42 sec.
- Official Gherkin 36.1.0 parser: 22 features, 161 unique requirements, 2,275
  source steps, 244 concrete cases (138 plain; 106 rows in 23 outlines), F148/NF139.
  Status totals: 130 implemented-and-validated, 5 implemented-not-e2e-validated,
  9 partial, 1 placeholder, 16 not-implemented. Parser source and result are
  `/tmp/MagratheaFeatureInventory.java` and `/tmp/magrathea-first-push-inventory.log`.
- Real Chrome screenshots inspected: `/tmp/magrathea-first-push-mobile.png` and
  `/tmp/magrathea-first-push-populated.png`; code/empty screenshots are also retained
  under the same prefix. They complement the executable assertions.
- Java runtime is GraalVM 25 with source/release 21. Local browser/HTTP/SSH tests
  require socket access outside the restricted execution sandbox.

RefactorKit 0.7.0 was used for Java inspection and an imports preview. Its apply
attempt refused changed source/model inputs; that attempt made no refactoring
transaction and is not claimed as successful verification.

## Changed paths

Production:

- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java`
- `git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java`
- `git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java`
- `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java`
- `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java`
- `graphical-web-frontend/src/app/hal-client.js`
- `graphical-web-frontend/src/app/router.js`
- `graphical-web-frontend/src/app/repository-onboarding.js`
- `graphical-web-frontend/src/app/repository-widget-projection.js`
- `graphical-web-frontend/src/app/views/repositories.js`
- `graphical-web-frontend/style.css`

Behavior and test infrastructure:

- `src/test/resources/features/open-development-web-access.feature`
- `src/test/resources/features/github-familiar-original-web-navigation.feature`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb033AcceptanceTest.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003RepositoryFirstAcceptanceHarness.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003V8BrowserAssertions.java`
- `graphical-web-frontend/src/app/repository-widget-projection.test.js`
- `graphical-web-frontend/src/app/repository-v8-composition.test.js`
- `graphical-web-frontend/src/app/repository-page-composition.test.js`

Documentation: root/frontend/feature READMEs; ADR-0006/0011; ARC42 current inventory,
building blocks, runtime, deployment, concepts, decisions, risks, glossary and
requirements/evidence appendices; `docs/c4/workspace.dsl`; this report. Pre-existing
working-tree changes outside these paths are retained and are not attributed to
this continuation.

## Remaining limits and documentation gaps

- `actionable`: route-based compatibility browsing still exists. This correction
  restores one production application boundary; it is not a repository-wide DDD
  conformance verdict. Existing context/read ports still carry ref-discovery names.
- `out-of-scope`: key enrollment UI and a development SSH provisioning launcher.
  Existing stopped-service provisioning, an enabled listener and a registered key
  matching the browser administrator's UUID remain prerequisites.
- `out-of-scope`: branch selection, file editing, full branch/tag browsers and the
  other planned widgets. This change validates original Magrathea controls and
  familiar repository structure, not GitHub visual or functional parity.
- `blocked`: Structurizr's installed wrapper requires the absent
  `structurizr-c4-2026-06-28` container. C4 source is synchronized but no successful
  Structurizr validation/default-view review is claimed.
- `unknown`: public deployment, packaged separate-process first-push replay,
  manual assistive-technology use and browser engines other than the tested Chrome.
  The acceptance runtime serves packaged frontend assets in a real Spring context;
  it is not a new deployment receipt.

README, ARC42, ADRs, glossary and requirement inventories are synchronized to this
bounded evidence. Historical receipts keep their original scope and results.

## Verify the SSH host before cloning

`REQ-WEB-150` is implemented-and-validated for first clone in the no-login development web. Open **Code** and read the verification guidance at the top of the clone panel. Compare the native client's SHA256 host fingerprint with the **SSH Git host key** entry for the advertised host and port in the installation's startup log. Continue when they match. A changed fingerprint calls for verification with the installation operator.

SSH Transport owns the listener configuration and loaded key. Fingerprint reporting is a transient startup observation of the existing public key and advertised endpoint. It uses the same key pair passed to the listener. The test replaces the public-key sidecar with a different key to establish that the reported value comes from the loaded key. The operator's independent reference stays in local startup output. Web Experience adds instructions to the existing authorized clone view. OpenSSH continues to apply its configured host trust, and SSH authorization still uses the registered client public key and current repository grants.

- The first RED started the actual loopback SSH listener and found the fingerprint missing from the startup log. Log SHA-256 `5aad55f198736df22bc57ba7d9900c8cd1d5a4c29d32d77370054d44adab73e8`.
- The mobile RED opened Code by keyboard at 390 CSS pixels and found the instructions below the visible region of the clone panel. Log SHA-256 `9cc4ff3d64b3ee5f2db4728c562a0e5c36014c9f0cee03ba50905879bd1d4d68`.
- The final focused GREEN verifies the OpenSSH fingerprint, visibility on keyboard open at 1440 and 390 CSS pixels, Escape focus restoration, and a strict native Git clone. One scenario and seven reported step executions passed. Log SHA-256 `d16bd3ccf8dc4327ca008e7d52b4910d99bad08f472ce8877c72fb31e382cbe8`.
- The guarded frontend build passed its 20-resource path and icon checks. Vitest passed 387 tests in 41 files. Log SHA-256 values are `d237639bb54c695c0cad6c1ad52dfadb36b9d24d19185efde05f5e53fda8b894` and `954b9b4d784a832bf8368dc73150f0dc426683232aebac1ab84906190f9132e6`.
- The affected Maven reactor passed 68 acceptance cases in 11 suites across 27 modules. Log SHA-256 `d6df2ade1d3e514ca079f34a2412203690ace8bc0ea19bef164e053931e1d4e9`.

The packaged probe initially used incomplete listener capacities and an offline legacy repository without a current parent group. It now supplies the configured scheduler bounds and creates the target through the no-login catalog application. One exploratory `git ls-remote` request on the empty repository was rejected by the existing narrow protocol-v2 empty-repository responder. The restart verification repeats the native clone supported by that responder.

The final executable JAR passed on Java 21.0.11 with Chromium 151.0.7922.34 and Firefox 148.0.2 at 1440 and 390 CSS pixels. Each browser verifies immediate visibility after keyboard activation, Escape focus restoration and the disabled-listener state. The native client rejects a different known-host key. The verified native clone succeeds before and after a process restart with the same startup fingerprint. The disabled listener emits no host verification line or clone relation. The package contains 20 frontend resources matching the production build. JAR SHA-256 `2e1f0d2121fd7cde43e56578f7a87ba0206908cf55bf58c1a61e13c7aab34e3b`. Runtime log SHA-256 `7464ff8d135dbc7e8a9f2dfced03c5ceddc44ce49d6f4367ed4456aef07651d7`. [Desktop Firefox](repository-first-push/ssh-host-verification-desktop.png), [mobile Chromium](repository-first-push/ssh-host-verification-mobile.png).

Structurizr exported the updated listener description. Workspace JSON SHA-256 `138fbcf6a7bd8cbd786689508f3c9ca5a0f91565ca550cf6a0a5f4c152188bbd`. The export reports the existing default theme warning.

```sh
run=$(cat target/web150-location)
bash "$run/story.sh" final-green
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/final-package/tmp" python3 "$run/final-package/probe.py"
git diff --check
```

[SSH listener startup](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ProductionSshGitServer.java), [Code clone panel](../../graphical-web-frontend/src/app/views/repositories.js), [canonical story](../../src/test/resources/features/open-development-web-access.feature).

## List and clone an empty repository over SSH

Before the first push, native Git can list refs through the SSH URL advertised by **Code**. There are no refs to print. A protocol-v2 clone uses the actual symbolic branch stored in the empty repository, even when it differs from the client's `init.defaultBranch`. Git Repository remains authoritative for that branch. The SSH adapter carries the validated target through its bounded packet response after accepted-key authentication and current repository READ admission. The same adapter delegates populated repositories to JGit `UploadPack`. [Git protocol v2](https://git-scm.com/docs/gitprotocol-v2#_ls_refs).

The existing empty-repository responder handles one `ls-refs` command with up to 64 KiB of request payload. It accepts optional arguments and multiple prefixes. It includes unborn `HEAD` only when requested and admitted by those prefixes. Listing and cloning leave the repository empty. This is a protocol projection inside the SSH adapter, with no independent identity, stored state, or extra write path. [Responder](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/EmptyRepositoryUnbornHeadV2Responder.java) · [Canonical story](../../src/test/resources/features/open-development-web-access.feature) · [C4 workspace](../c4/workspace.dsl).

In the meaningful RED, the live server rejected `git ls-remote` for `main`, and the clone of `work's-start` used the distinct client default. The corrected `REQ-WEB-033` scenario covers empty filtered listing and the exact cloned branch before each existing first-push case. The Git 2.56.1 reference fixture supplies the independent packet behavior and the expected local symbolic `HEAD`.

The first affected reactor also found an intermittent key-exchange failure in the embedded SSH command acceptance client before the generic rejection was exercised. A separate classpath run reproduced it with the previous production adapter. The embedded fixture still uses its existing RSA host key and fixes the test key exchange to `diffie-hellman-group14-sha256`. All three rejection scenarios passed five consecutive isolated runs with that setting. The production listener uses its usual key exchange and the rejection assertions stay intact. [Embedded fixture](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/EmbeddedSshServerHarness.java).

The focused run passed seven Cucumber cases. The final affected reactor passed 27 modules and 85 selected Cucumber cases, including all 49 architecture cases. The final executable embeds 20 matching frontend resources. Firefox desktop with `main` and Chromium mobile with `work's-start` each show the captured branch and the live authorized SSH URL. Native Git lists zero refs, returns exit status 2 for a branch filter with no matches, clones the actual symbolic `HEAD` despite a different client default, and fetches zero commits. The packet traces confirm that the branch-only filter receives no `HEAD` advertisement. Structurizr exported the updated SSH Fetch view with the existing hosted-theme warning. The official Gherkin inventory has 310 requirements and 449 concrete cases.

```sh
run=$(cat target/unborn-v2-location)
bash "$run/verify.sh" red ReqWeb033AcceptanceTest
bash "$run/verify.sh" focused ReqWeb033AcceptanceTest,ReqSshSvc008AcceptanceTest
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
python3 "$run/package/probe.py"
git diff --check
```

| Empty SSH discovery evidence | SHA-256 |
| --- | --- |
| `red.log` | `05825e0221802dc59853e10745eed615000e3d56d28b63c9f8deb778ab6167df` |
| `focused.log` | `151b2d4b2f907657fb1d7b6bb27553b9623c53748be59c373dcb0dd5adcae8c9` |
| `first-reactor.log` | `b5c1e01e1cd067dabd05d480c5c29862a57147b0180daf876701c544d9bd1135` |
| `baseline/req004.log` | `7442c9106622d946d1dbd5f3e3bf42c594546eededed5a555adba59c3d8de577` |
| `final-reactor.log` | `b0e10c9e54bdd83a862d94a114b3477bee0eb005fed9e22a2a3f9946314566cb` |
| `package/final-jar.log` | `fd5276f74143d07e03389eb7a58963147c2db25d4c2e4ce823a54ca886f8b264` |
| `feature-inventory.log` | `911a5c084a24c23490a0c1142078c156127b238faa64770c118777ff206055f7` |
| `c4-json/workspace.json` | `ec3b12abd1f4b700eeedae7c9c3182a4b584d088c3bd5aab5c7119065f4ee4a6` |
| Executable JAR | `2b7e685b4738baf13db72042115d6f6b09f2d0ff815cd3dc5bf79e09e0b1ea7f` |

## Clone a repository with an unborn default and published refs

**2026-11-26 · REQ-SSH-SVC-011 · implemented-and-validated**

If a first push creates another branch while the server's default is still
unborn, a native protocol-v2 clone keeps the server's symbolic `HEAD` target
and downloads the published branch. The default remains unborn in the clone,
so Git reports that it cannot check out the default.

The Cucumber story creates an online VANILLA repository in the packaged
no-login browser and pushes `refs/heads/release/stable` via its advertised SSH
URL. It uses a separate native Git server with the same commit as the oracle.
The client deliberately uses `init.defaultBranch=master`. The meaningful RED
showed that the application's listener cloned to `refs/heads/master` while
native Git selected `refs/heads/main`. The focused run passed 10 scenarios
and 138 steps, including the empty clone, first push and default branch
recovery regressions.
The affected reactor passed 122 scenarios and 795 steps across 24 acceptance
runners in 27 Maven projects, including all 85 architecture cases.

SSH Transport adds the opt-in unborn record to protocol-v2 discovery after
current stable-ID read admission. Git Repository supplies the symbolic name
from the existing bare repository. The adapter honors ref prefixes, retains
JGit's published refs and packet delivery, and avoids emitting an unborn
record when JGit's snapshot already includes a published `HEAD`. The adapter
bounds the `ls-refs` exchange to 64 KiB and keeps its framing state for the
session. The existing truly empty upload path continues to share the same
validation of the symbolic branch name.

The standalone Java 21 executable probe used Git 2.56.1 and strict OpenSSH
host-key verification. The packaged clone and the native oracle matched the
unborn branch name, remote-tracking tip, README and annotated tag identity.
After a process restart, Git resolved the exact branch and the peeled tag,
cloned the explicitly selected branch through protocol v0, and fetched the
same branch with a one-commit shallow boundary through protocol v2.
The test verified the online UUID in authoritative catalog state.

Commands and evidence under `target/ssh-unborn-parity.gwEesc9I`:

```sh
run=$(cat target/ssh-unborn-parity-location)
bash "$run/verify.sh" focused ReqSshSvc011AcceptanceTest,ReqSshSvc008AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb223AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Maven wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am`
with the named runners and `-Dsurefire.failIfNoSpecifiedTests=false verify`.
The C4 workspace exported to JSON and Asciidoctor rendered all 17 ARC42
documents. The packaged evidence is scoped to the isolated development runtime
on loopback. A later test covers the rootless Podman bridge. Docker Engine
bridge verification remains open. [Published container ports](open-development-web-access.md#verify-the-rootless-container-bridge).

| Evidence | SHA-256 |
| --- | --- |
| RED, `red.log` | `341da00733054144dd8260aec35621cb4d945603f9bf3b4b91f71976b05696ab` |
| Focused GREEN, `focused.log` | `8aee323c1376d5883281fa9b0ed1826909102cbddeab615bca8df63104008b1a` |
| Affected reactor, `affected.log` | `500eaa81590bd4e072b6f3d9381e3375d9a4e57b7b363e1ea5bbffe776fb32c3` |
| Standalone Git probe, `package/probe.log` | `fd5c6e60a9ccf7945412d8353b928b316dc1093d4d3c536aede0491beb0b92b6` |
| Native wire trace, `package/native.packet` | `18e9b638f0db3c22215819234ba148fd0989b2b8fe9a37d9639784bec3c65b74` |
| Packaged SSH wire trace, `package/ssh.packet` | `1a5d17655984384240a545ea67cab333e3f2a33dd26451b8fce1834121ec624e` |
| Executable JAR | `fb32cb8bfd1cf09c8bcabe4160e008d51c6b6e1f585b8e637ef04b5b7b362e93` |

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature)
· [SSH adapter](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/UnbornHeadUploadPack.java)
· [C4 workspace](../c4/workspace.dsl).

## Push an existing project with its origin configured

In the empty repository's **Push an existing repository** section, copy and run the commands inside the local project that already has a commit. The snippet asks Git whether `origin` is configured. For an existing `origin`, it pushes the current commit to the advertised Magrathea SSH URL using the exact remote branch ref. For a local project without `origin`, it adds the advertised URL and sets the new upstream with `git push -u`. [Git push semantics](https://git-scm.com/docs/git-push).

Web Experience renders the commands from the current HAL clone relation and the authorized Git ref projection. Git Repository owns the destination ref and Git on the client owns the local remote and upstream configuration. The page adds no stored state or server-side command execution. [Command projection](../../graphical-web-frontend/src/app/repository-onboarding.js) · [C4 workspace](../c4/workspace.dsl).

The added `REQ-WEB-033` example copied the existing-project snippet from the actual browser and reproduced `remote origin already exists`. The corrected scenario creates a real previous origin, tracks its branch and prepares a distinct newer local commit. After the push, the original origin and upstream are still present, the local Git configuration bytes and previous remote tip are identical, and the exact latest local commit appears on `work's-start` in Magrathea. A fresh SSH clone verifies the published content. The no-origin example also verifies that Git sets upstream tracking. [Canonical story](../../src/test/resources/features/open-development-web-access.feature) · [Browser and Git assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

The focused run passed all seven onboarding cases, including four first-push variants. The affected reactor passed 27 modules and 70 selected Cucumber cases, including 49 architecture cases. Vitest passed 420 tests. The final executable JAR contains 20 matching frontend assets. Firefox desktop rendered the command for a project without `origin` and Git established its remote and upstream. Chromium mobile rendered the command for `work's-start` and Git published the exact commit with the original remote configuration and tip preserved. Structurizr exported the updated SSH Push view with the existing hosted-theme warning. The official Gherkin inventory now counts 450 concrete cases.

```sh
run=$(cat target/first-push-origin-location)
bash "$run/verify.sh" red ReqWeb033AcceptanceTest
bash "$run/verify.sh" focused ReqWeb033AcceptanceTest
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
python3 "$run/package/probe.py"
git diff --check
```

| Existing-project push evidence | SHA-256 |
| --- | --- |
| `red.log` | `35d8a14455eb56ce650374392aa31b1d5c4cdb146b6bbcfb09fe86397b3aa328` |
| `focused.log` | `a8b79dd399660a343962bb06e250175f1435ea80c4f2e74172dee240847745c7` |
| `final-reactor.log` | `3ab3843c51c1df55eacc1125e0a7fca71a7065a737ed702da158f25845ad091a` |
| `frontend.log` | `93c995694be04b5a6a9afc1d74baa31d004b0157f6251a3a65d6a9b19c978730` |
| `package/final-jar.log` | `8828b605c817105fc325407a92c87914ac7fea7d20445c464b6ea03e0a3fbca8` |
| `feature-inventory.log` | `df297a49e420c0eecde88c3bb74c687a9df8c1dbdb2b467931586f098f679336` |
| `c4-json/workspace.json` | `de400012ea5f7dde38dbfff9e7085058402f73d3726af77581d679752639fdeb` |
| Executable JAR | `d48a2a04ca2bba6e5ae1f231b60cf189ecc87d87f8c42a9c1889c926b9acdd97` |

## Clone shallow and fetch complete history

**REQ-SSH-SVC-014 is implemented and validated.** It covers protocol-v2 shallow clone, absolute depth and unshallow fetch through the SSH address advertised by the no-login web. A native `git clone --depth=1` retains the exact selected branch and tip. `git fetch --depth=2` sets an absolute boundary. `git fetch --unshallow` restores the complete history of the tracked branch from the complete hosted repository. [Git clone](https://git-scm.com/docs/git-clone) · [Git fetch](https://git-scm.com/docs/git-fetch)

The Cucumber installation publishes a four-commit default branch and a separate topic branch from native Git. The shallow clients prove the exact client-side marker, commit IDs, checkout and remote-tracking ref. After restart, the default client recovers all four hashes in order and the no-login web shows the same commit list. The hosted symbolic HEAD, refs, shallow state and reachable objects remain consistent. Revoking the current direct READ grant causes the next native fetch to fail and preserves both the hosted graph and the local client boundary. This is validation of the existing hosted read path.

The independent relative-depth requirement uses the same authorized SSH address. [Relative-depth verification](#deepen-an-existing-shallow-clone).

These scenarios start with a complete hosted graph. A separate requirement
verifies clone from a hosted store that already records a shallow boundary.
[Hosted shallow archive evidence](#clone-an-archive-that-is-already-shallow).

```sh
run=$(cat target/shallow-ssh-history-location)
bash "$run/verify.sh" focused ReqSshSvc014AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqSshSvc014AcceptanceTest
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The supported focused runner passed one scenario and eleven step executions (`2540e755e523e49269fdd4c450f705d04d4e6d996a1acb2efa4860ecda22f7e2`). The wrapper uses Java 21 and invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`.

The isolated JAR (SHA-256 `aab4cb6af1167a14f7c79362864344aa36e0b45a375756d9e3bbb74009670d2e`) contained 21 matching frontend assets. Chromium mobile created the repository without login and read the advertised address. Native Git 2.56.1 confirmed the same shallow boundaries and recovered the complete default history through the replacement JVM. Firefox desktop matched all four recovered IDs without login. Probe log SHA-256 `4dc146497ac9bbe03c3f68ba9fe81a7adb16904d730770c5f8b2e6e1e829233e`.

The affected reactor passed 125 scenarios and 876 reported steps across 25 Cucumber suites and 27 Maven modules. Its log SHA-256 is `916586e8adc58e157c434df47af71de82992d7f79646dcbb9446fc732f0b3513`.

The supported scenario passed again after status promotion. The executable inventory reconciled to 447 requirements and 625 cases. Asciidoctor rendered all 17 ARC42 documents, Structurizr exported the C4 model, all five local source links resolved, and `git diff --check` passed.

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) · [Absolute depth runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSshSvc014AcceptanceTest.java) · [Native and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ShallowCloneJourney.java) · [Cucumber bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)

## Clone an archive that is already shallow

**REQ-SSH-SVC-019 is implemented and validated.** A hosted shallow
archive controls the history boundary of an ordinary clone. The listener
honors the captured Git boundary for protocol v0 and v2, including an
archive whose only ref is a detached HEAD.

SSH Transport resolves the stable repository identity and checks current
READ before opening its hosted Git store. On the existing bounded upload
worker, the adapter uses Git's shallow metadata to select the native
upload-pack bridge. Git owns the boundary, HEAD, refs and objects. The
bridge streams the original admitted conversation from the initial
advertisement and starts Git directly in the admitted repository. The
same bridge resumes the existing relative-depth path after JGit's v2
advertisement. Receive-pack continues through its own application boundary.

The meaningful RED completed each native file-transport clone and matched
the SSH HEAD advertisement. Both restricted SSH clones then failed with a
missing parent beyond the shallow boundary. The focused GREEN passed two
scenarios and 18 reported steps. For each protocol, the client retained
the exact detached HEAD, one-commit boundary and three fixture objects,
checked out the original blob and passed strict fsck. The hosted Git state
matched the original observation. Revoking the direct READ grant denied
the next native request under the same key.

On the laboratory, the corrected image served 151 archives in an
isolated installation. Archive 150 used its original shallow pack and
boundary. Git v0 and v2 both cloned the exact detached commit with one
commit, zero named refs and all 1,156 original objects. Chromium opened
the same commit and exact Raw README without credentials. The separate
complete recovery copy of 150 also cloned successfully.
[Laboratory archive evidence](external-git-import-inventory.md#preserve-the-original-shallow-boundary-for-archive-150).

The focused command ran Java 21 and the packaged production executable.
The exact affected reactor environment is recorded by `verify-affected.sh`
in the evidence directory. It starts the hosted shallow, bridge, LOCAL
recovery and historical migration fixtures from the candidate image.

```sh
./mvnw -o -B -ntp -pl acceptance-tests -am -Dtest=ReqSshSvc019PackagedIT -Dsurefire.failIfNoSpecifiedTests=false verify
run=$(cat target/hosted-shallow-ssh-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The RED and focused logs have SHA-256 values
`e88d1131b980aebf372b4ba610d81dd2dfbcb25556d43b50c0d5ced002f9a7f1` and
`82134a6ceeefcc5ebdc25e4a030e9d5af52f37888298ca4b23f5cdbf9ed304fb`.
The affected reactor passed 23 suites, 133 scenarios and 844 steps across
27 modules, including 87 DDD scenarios and both protocol versions on the
rootless image. Its log SHA-256 is
`fab1f0f3a8434d2f9c0e520fcdfc94a498d70cf18f2dad5f6d90ff83cda306dd`.
[Executable story](../../src/test/resources/features/vanilla-git-over-ssh.feature) · [SSH transport adapter](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) · [Native upload-pack bridge](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/NativeUploadPack.java).

## Deepen an existing shallow clone

**REQ-SSH-SVC-013 is implemented and validated for protocol v2.** Git treats `--deepen=1` relative to the client's current shallow boundary. The no-login development browser provides the authorized SSH address. The listener authenticates the key, resolves the canonical name to the stable repository ID, and checks current READ before any upload. [Git fetch](https://git-scm.com/docs/git-fetch) · [Git protocol v2](https://git-scm.com/docs/gitprotocol-v2)

The SSH infrastructure adapter tracks fetch arguments while JGit handles negotiation. On `deepen-relative` it hands the exact request and remaining stream to native `git upload-pack`. It starts the child directly in the already admitted bare directory with fixed arguments, a clean environment, one pack thread, and a bounded replay prefix. The installed Git must read the hosted repository's ref format. The child and its input pump are scoped to the existing bounded upload slot. Git owns the graph and computes the shallow boundary. The client owns its shallow marker.

The semantic RED successfully deepened through the native file-transport control. The actual SSH listener returned an internal error at the first relative fetch. The replacement passed against the same control. Starting at depth one, both clients have the same exact two commits and boundary after the first `--deepen=1` and the same three after restart and another `--deepen=1`. Disconnecting a paused client terminates the observed native subprocess and releases the sole upload slot. Revoking READ refuses the next relative fetch and preserves the hosted graph and the client's three-commit history. The independent package probe repeats relative fetch and READ denial with host Git 2.56.1 and container Git 2.53.0 under UID 10001 across two rootless container generations on loopback.

```sh
run=$(cat target/relative-shallow-fetch-location)
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/package/probe.py"
git diff --check
```

The wrapper runs Java 21 and invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The historical RED and focused disconnect GREEN logs have SHA-256 values `82e99910a3a6d042cc3ad1af46779123e7700341e6a5d5496d2a6a15bc9a8436` and `4ae01af8b9289212374650e2a4b520d005790a59b39f97335d77428144f47bb4`. The focused disconnect run passed one scenario and eleven Cucumber step executions.

The affected reactor passed 27 Maven modules, 30 Cucumber suites, 136 scenarios, and 965 reported step executions. Its log SHA-256 is `8f7652eabc6ebf2c6dddd6b562010c666ab2d1e5496bb3f53095a4077d4e7d7b`. The exact reactor JAR has SHA-256 `5027fc6908cdec6c63e306fbe684cbfd3518f54a501fd0c553892207d333e9e0`. The final rootless probe log has SHA-256 `dc9e5991b846060a5e09eba4fad357044c6d8362b5d7e033ada3f4fadde6d0df`. The canonical inventory records 418 validated requirements and 15 not implemented. Asciidoctor rendered all 17 ARC42 documents and Structurizr exported the C4 workspace.

[SSH adapter](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) · [Native relative upload-pack](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/RelativeDepthUploadPack.java) · [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSshSvc013AcceptanceTest.java) · [Native Git assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ShallowCloneJourney.java)

## Clone an authoritative online-created empty repository

**REQ-SSH-SVC-008 is implemented and validated.** Namespace Catalog owns the online VANILLA lifecycle and the stable parent `GroupId`. Creation and completion use the exact current group grant supplied by Identity and Access. The creation WAL retains the exact READY result. The restricted SSH listener authenticates the key, resolves the stable repository ID from the authoritative READY row and completed result, then checks fresh direct READ before Git opens the existing repository.

The acceptance fixture formerly composed the role-based creation adapter. The focused RED observed it begin creation without the exact group grant. The fixture now composes the current production grant adapter for creation and completion. It proves that denied creation leaves the aggregate table, reservation rows, direct grants, creation WAL and hosted tree unchanged, then completes creation with the exact grant. The listener records one authoritative resolution and one direct READ query. The package sends the Git protocol version through the existing SSH boundary. Protocol v2 advertises unborn `HEAD` and Git chooses the server's `main` even when the client defaults to `master`. The positive Cucumber clone leaves the complete owner-only installation unchanged after shutdown. This continuation changes the acceptance fixture and documentation.

The rootless package probe uses the no-login API to create groups and the empty repository. It denies creation with only an ancestor grant. It restores the exact grant, verifies the READY row, the COMPLETED revision-2 result and the two direct repository grants, then replaces the container with staged owner-only storage. The new process migrates an unrelated former-root bare repository and three quarantine attempts, deduplicating the byte-identical same-path pair. It uses the advertised SSH address from the READY repository detail with strict host-key verification. Native Git 2.56.1 compares the SSH clone with a separate empty bare reference served over native file transport. Both clones select `refs/heads/main` and the SSH clone leaves catalog rows, accepted keys, the host key and hosted storage unchanged. The image's Git version is 2.53.0.

```sh
run=$(cat target/online-ready-clone-location)
bash "$run/verify.sh" green ReqSshSvc008AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/package/probe.py"
git diff --check
```

The Java 21 wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The RED and focused GREEN log SHA-256 values are `5b2ebf51f2eae57cb98d0cbedf3f5a412fac1a6a76c92764e45a91be9279322e` and `28c07ffbca1a501cf05351e98b716d59de625ebb95a9715563d253d75579ae69`. The focused run passed one scenario and 45 reported step executions.

The affected reactor passed 27 Maven modules, 32 Cucumber suites, 138 scenarios and 1,076 reported step executions. Its log SHA-256 is `4965e08ec2b648363207526adafebb36a80c1fcb0211468305594fe4e0797fe1`. The rootless probe ran the exact reactor JAR with SHA-256 `ff3ee5c6bf194d108e61388962aeb707abeeac324a4151927288811e3bb61555`. The final probe log SHA-256 is `5f3636e6efb094537dbc306f27f38c127bf6bdaa6971130c38829af8c6cdc66c`. The evidence covers isolated loopback and the named online VANILLA empty clone. The executable inventory now records 419 validated requirements out of 447. Asciidoctor rendered all 17 ARC42 documents and Structurizr exported the C4 workspace.

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) · [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSshSvc008AcceptanceTest.java) · [Runtime assertions](../../acceptance-tests/src/test/java/works/magrathea/git/reqsshsvc008/acceptance/OnlineReadyRealSshCloneAcceptanceHarness.java) · [Exact current grant adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java)

## Keep suffixed repository names distinct over SSH

**REQ-SSH-SVC-015 is implemented and validated.** During the homelab import,
an online-created archive named `upstream-objects.git` advertised a clone
address ending in a single `.git`. The packaged Story BDD RED reproduced
the resulting alias by creating both sibling names. Native Git pushed to
the first repository and found its ref at the second repository's
advertised address.

Namespace Catalog owns the immutable repository name, derived route, and
stable repository ID. SSH Transport uses `SshRepositoryPath` as an immutable
routing value. Its value is the exact canonical route and its constructor
admits only canonical segments. Its command parser removes one optional
transport suffix before constructing the value. The running listener
appends a transport suffix to the complete catalog route for advertisement.
Current authorization and Git storage use the stable repository identity
resolved from the route.

The Java 21 executable verification creates both READY VANILLA siblings
over the no-login HTTP path and checks distinct stable IDs. Git 2.56.1
pushes to the first advertised address, confirms the second address still
advertises an empty ref set, and pushes to the second address. Fresh native
clones through both advertised addresses verify the respective exact ref,
commit, and checked-out README. The suffixed name uses `.git.git` in its
advertised URL.

The isolated executable and workstation Git/OpenSSH clients establish the
packaged loopback boundary. The same story passed in rootless Podman. Docker
Engine on the homelab also verified the two advertised routes across a
replacement on an isolated volume. [Host rehearsal](historical-graphical-cutover.md#rehearse-the-ssh-fixes-on-an-existing-local-volume).

The focused verification reproduced one failing native scenario before
the change and passed it after the change. The affected reactor passed
113 scenarios and 726 reported step executions across 17 Cucumber suites,
including the restricted command, stable-identity architecture, and
packaged import journeys.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc015PackagedIT -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc*AcceptanceTest,ReqSshSvc015PackagedIT,ReqArch001AcceptanceTest,ReqGitImport006PackagedIT,ReqGitImport016PackagedIT' \
  -Dsurefire.failIfNoSpecifiedTests=false verify
git diff --check
```

The combined run used Java 21 and the local Playwright Chromium through
`CHROME_BIN`. The reactor log SHA-256 is
`b3caa7c69db5840bbf3600871948586c7888a52dff54c740f093b5cecdae3f38`.
C4 CLI validation is blocked by the missing local Structurizr container.

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) ·
[Packaged assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/AdvertisedSshRepositoryNameSteps.java) ·
[SSH route value](../../ssh-transport-reactive-application/src/main/java/works/magrathea/git/ssh/transport/application/SshRepositoryPath.java).

## Repair only drifted SSH runtime permissions

**REQ-SSH-SVC-016 is implemented and validated.** A read-only count during
homelab import found 2,929,692 installation nodes. SSH runtime maintenance
was applying a mode write to every node after each completed request.

The SSH runtime storage boundary owns the installation's file ownership and
mode invariant. Its authority is the filesystem under the held installation
lock. The Unix repair pass checks current ownership, node type, and the full
permission mask including special bits. It applies `0700` to directories or
`0600` to regular files with different modes. Validation after repair still
checks the complete tree. The portable POSIX path uses the existing mode
repair for providers without a Unix mode view.

The packaged RED ran `git ls-remote --refs` to successful completion and
observed an updated Unix change timestamp on a compliant directory. The
GREEN preserved the timestamps of both a compliant directory and a
compliant file. It repaired a broadened directory, a broadened file, and
a file with a set-user-ID bit while native Git observed the empty ref set.

A local filesystem probe called the same repair and validation code on
16,417 compliant nodes. The median of eight measured runs per variant
was 247.69 ms before and 209.95 ms after the change. The probe measures
local implementation cost. The same story passed in rootless Podman.
The homelab rehearsal measures native-request time on its separate volume.
The active-volume rollout and timing remain pending. Request cost still
grows with the size of the installation tree. [Host rehearsal](historical-graphical-cutover.md#rehearse-the-ssh-fixes-on-an-existing-local-volume).

The affected reactor passed 18 Cucumber suites, 114 scenarios, and 732
reported steps. It covered the restricted SSH, architecture, and packaged
import journeys. The commands used Java 21 and the installed Playwright
Chromium through `CHROME_BIN`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc016PackagedIT -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc*AcceptanceTest,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqArch001AcceptanceTest,ReqGitImport006PackagedIT,ReqGitImport016PackagedIT' \
  -Dsurefire.failIfNoSpecifiedTests=false verify
git diff --check
```

The affected reactor log SHA-256 is
`617042015f34f8aba9ff4cc6f03c9f59830edaf20d19de43f5546a4f20b31182`.

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) ·
[Packaged assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedSshPermissionSteps.java) ·
[Runtime layout](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlySshGitRuntimeLayout.java).

## Validate a large SSH installation with bounded heap

**REQ-SSH-SVC-017 is implemented and validated.** Namespace and repository
identity are resolved before Git service execution. The SSH runtime storage
boundary enforces the independent owner-only filesystem invariant under the
installation lock. Startup validation and post-request repair consume the
native tree walk one path at a time, retaining the final whole-tree
validation after repair. An invalid owner, node type, or symbolic link
still prevents a successful check.

The RED opens the production layout from a separate Java 21 JVM with
`-Xmx24m` and 196,608 private fixture files. The JVM exhausts its heap in
`validateTree` while collecting every path. The GREEN opens the same
fixture, repairs a broadened file and directory, then validates the tree.
A separate repair on that installation refuses an introduced symlink.
The exact external target mode stays `0644`.

The evidence covers this filesystem boundary and heap size on the isolated
fixture. The exact executable also passed in rootless Podman and on the
homelab Docker Engine with a separate volume. Whole-tree disk work scales
with the number of entries. Verification on the active homelab volume
remains pending. [Container evidence](historical-graphical-cutover.md#qualify-the-bounded-heap-ssh-candidate).

The focused test passed one scenario. The affected reactor passed 116
scenarios and 747 reported steps across 20 Cucumber suites. It covered
restricted SSH, startup, restart, namespace resolution, and native import.
The commands used Java 21 and the installed Playwright Chromium through
`CHROME_BIN`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc017AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc*AcceptanceTest,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqArch001AcceptanceTest,ReqGitImport006PackagedIT,ReqGitImport016PackagedIT,ReqGitImport017PackagedIT' \
  -Dsurefire.failIfNoSpecifiedTests=false verify
git diff --check
```

The affected reactor log SHA-256 is
`e474f19e46dbda52c4deb9585a2614a24af3f161ac2019f8844215bf82aeb7b7`.

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) ·
[Constrained child JVM](../../acceptance-tests/src/test/java/works/magrathea/git/bootstrap/OwnerOnlySshLayoutHeapProbe.java) ·
[Production runtime layout](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlySshGitRuntimeLayout.java).

## Reduce metadata reads during the owner-only tree check

The SSH runtime storage boundary inspects each directory before
opening its entries. The repair pass checks the installation owner,
node type and exact mode before descending. It restores an
owner-only directory's missing read bit before enumerating its
children. It retains the independent validation pass over the
complete tree. The traversal retains the open ancestor directories
and resolves children through their parent streams without
following links where the filesystem provides secure streams.

The expanded `REQ-SSH-SVC-017` fixture removes read permission from
a private directory and broadens a regular file inside it. The
baseline failed with `AccessDeniedException` while opening the
directory. The candidate repaired the directory and child within
the same 24 MiB process, then passed symbolic-link refusal and
special-bit startup refusal. The packaged `REQ-SSH-SVC-016` also
passed native SSH, exact mode repair and preservation of compliant
inode change times.

| Observation | Baseline | Candidate |
| --- | ---: | ---: |
| No-follow metadata lookups per regular file in each full pass | 2 | 1 |
| Median repair plus validation on 163,840 fixture files, eight runs | 681 ms | 505 ms |
| Median single validation on the 153-archive development volume, three runs | 3.655 s | 2.700 s |
| Median native SSH ref listing on the isolated runtime, four runs | 9.716 s | 6.407 s |

The fixture counted native `lstat` calls for named regular files in
one startup validation and eight complete repair and validation
runs per variant. The development measurement invoked read-only
validation from each exact packaged image with the same named
volume mounted read-only. A separate disposable runtime used its
own writable test installation and mounted that volume read-only
under the checked data tree. Native Git and pinned SSH listed the
same one-ref repository on both images. The fixture retained its
stable repository ID, exact ref contents and SSH host key. The
installed development service kept the same image, identity and
start time. The command remains proportional to installation
size, and latency on the active homelab volume remains actionable.

The affected reactor passed 27 projects, 25 Cucumber suites,
135 scenarios and 869 reported steps. It exercised restricted SSH,
shallow and symbolic archive discovery, owner-only startup and
repair, kept installation identity, native import, the production
browser and the historical cutover. The exact candidate JAR SHA-256
is `a7f08411d63f75be53f994735fcaed79f626da1be5b62d44409c496b065a284f`.
The Docker archive reloaded in empty rootless Podman storage, with
all 11 image layers and the executable verified. The archive SHA-256
is `552b457f679caeaf13de421eed412f92b4a6c07f1c4d09148995a5ff7f091ab6`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc017AcceptanceTest,ReqSshSvc016PackagedIT \
  -Dsurefire.failIfNoSpecifiedTests=false verify
probe=$(cat target/ssh-storage-walk-location)
bash "$probe/verify-affected.sh" "$probe"
python3 "$probe/measure-ssh.py" "$probe" \
  "$(cat target/hosted-shallow-ssh-location)" "$(cat target/dev-open-persistent-location)"
bash "$probe/package-candidate.sh" "$probe"
git diff --check
```

| Evidence | SHA-256 |
| --- | --- |
| Executable RED | `d1267b4e9835adeb9d99dbd3ac4ab2edc23c15323223fc6f186fa8356b5fccba` |
| Focused GREEN | `bb23a20f27a562eb503f5f3c411bbb64129924bfaa207c9c7efba56de2593017` |
| Affected reactor | `5eef798c5a8074c76b8e2820c5be6871c92bb6f40d2a8a3a1b4cbc69709e3541` |
| Isolated native SSH comparison | `df24b7032648934ac83c741a0c80de722fbe3d6aac6f5b2ba81ce476b4d77a4f` |
| Archive verification and clean-store reload | `71b2c4b07581fad416750d40da676e041d07eaabdace2771f936e310bdd8750e` |

[Canonical story](../../src/test/resources/features/vanilla-git-over-ssh.feature) · [Development volume and previous SSH timing](external-git-import-inventory.md#run-the-complete-archive-collection-on-a-standalone-development-volume).
