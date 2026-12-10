# Validate the packaged catalog with an ephemeral test bearer

The active `REQ-WEB-020` browser scenario validates namespace management against the real WebFlux HAL routes and an initially empty SQLite catalog on one isolated HTTP origin. The harness prepares the current packaged frontend's existing ephemeral test bootstrap before each authenticated document loads. The startup script applies to the top-level test document at the fixture origin. The harness removes the script registration after startup and checks that the frontend has cleared the bootstrap property.

Chrome downloads the packaged script through its normal HTTP request. The harness measures the response bytes through the DevTools network observer and compares SHA-256 with the classpath resource on every new document, including reload and a fresh browser. The scenario exercises the live creation forms, desktop and mobile layout, and the current HAL navigation. The fixture checks authenticated API requests, public asset requests, browser storage, cookies and URLs. Reload and close lose the memory-only credential. Either needs a new test bootstrap before protected requests resume.

The previous catalog harness expected a fixed minified JavaScript fragment. The comparison against the previous JAR and the first copy-capable JAR found zero matches in each asset. The management scenario timed out on both bundles while waiting for the empty catalog. The repaired harness passed the 28-step scenario with the same packaged JavaScript SHA-256 as the copy-capable JAR. The focused evidence records 36 browser API requests, a live security probe group, 32 passing checks and both credential-loss checks. The canonical requirement retains its `@partial` status for the broader Repository aggregate and release evidence.

The affected reactor passed 92 Cucumber scenarios and 604 steps in 11 suites and 27 Maven projects. Frontend Vitest passed 514 tests in 48 files. The focused log SHA-256 is `82c46e68274a27a88d607033333b02d3d216f24e52d511b53ef045c0b81e55ed`. The affected reactor log SHA-256 is `621335938c18226abbe6c5b23393a83f9ca2ee23ea39f4e173e40ec1ffb9947c`.

```bash
run=$(cat target/bearer-browser-journey-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" first-current ReqWeb020AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb019AcceptanceTest,ReqWeb020AcceptanceTest,ReqWeb021AcceptanceTest,ReqWeb022AcceptanceTest,ReqWeb031AcceptanceTest,ReqWeb032AcceptanceTest,ReqWeb208AcceptanceTest,ReqWeb215AcceptanceTest,ReqWeb268AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
git diff --check
```

- [Executable catalog scenario](../../src/test/resources/features/vanilla-graphical-web.feature)
- [Active Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020AcceptanceTest.java)
- [Catalog browser harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementAcceptanceHarness.java) and [Cucumber steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb020ManagementSteps.java)
- [Existing frontend bootstrap](../../graphical-web-frontend/src/app/test-bearer-bootstrap.js) and [startup composition](../../graphical-web-frontend/src/app/main.js)
- [Canonical REQ-WEB-020 status](../arc42/appendix-requirements.adoc#REQ-WEB-020) and [initial timeout evidence](repository-web-file-lifecycle.md#copy-a-tracked-file)

## Sign in to the packaged LOCAL browser

**2026-11-26 · REQ-WEB-283 · implemented-and-validated**

An unauthenticated LOCAL document discovers the credential-exchange relation
through `GET /api`. The form follows the untemplated same-origin link.
Discovery, credential exchange, and protected HAL calls use same-origin fetch
with cookies omitted and redirects rejected. The exchange responses remain
outside the browser cache. On submission the form clears the password field.
Rejected credentials produce a generic message and server rate limiting gets
its own retry message.

The browser passes the returned bearer into the existing module-memory state
and starts the protected router at the original URL. The stateless admission
boundary continues to resolve the immutable principal and current grants.
Web Experience owns the form, feedback, and browser lifecycle. Identity and
Access owns credential verification and token issuance. Namespace Catalog
owns the repository and its creation result. Git owns objects and refs.

The meaningful RED reached the packaged shell and confirmed anonymous discovery
and protection of `/api/groups`. It failed at the absent form. The focused
GREEN passed one scenario and 13 steps. It verifies live invalid-credential
denial, keyboard sign-in, group and repository creation, an exact native Git
push, the plain-text README, and the exact history entry. Reopening the
commit after restart and signing out both exercise a new document on the
same URL. The browser observations check module-memory use with empty cookies
and browser storage and bearer headers confined to protected same-origin calls.

The independent executable run initialized a new installation and enrolled
an SSH key with the packaged `local-admin init` and `ssh-git provision`
commands. Chromium at 390 px signed in and created a nested catalog and ready
repository. Native Git 2.56.1 pushed through the browser's advertised SSH
address. After replacing the Java process, a fresh native clone verified the
same commit and README. Firefox at 1440 px signed in directly on that exact
commit URL, read the file content, and signed out. This proof covers the
packaged LOCAL runtime on loopback. The separate recovery test below shows
how this workflow handles a hosted storage failure.

The first affected run found that two older LOCAL fixtures omitted the
listener address. They now bind the existing cleartext tests to loopback.
The credential exchange assertion checks the exact anonymous HAL pair of
self and the credential exchange relation. The focused exchange and bearer
contract passed 14 scenarios and 256 steps.

The development launcher selects the separately acknowledged no-login
posture. For the authenticated loopback fixture, the executable starts with
`server.address=127.0.0.1`, a matching `server.port`, and
`magrathea.local-authentication.enabled=true` plus `mode=LOCAL`.
`magrathea.local-authentication.public-origin` is the exact browser origin.
The same prefix supplies the owner-only `data-directory`, persistent
`installation-id`, and bounded capacities. The packaged probe records that
configuration and the separate SSH listener parameters.

```sh
run=$(cat target/local-browser-release-location)
npm --prefix graphical-web-frontend test
bash "$run/verify.sh" browser-red ReqWeb283AcceptanceTest
bash "$run/verify.sh" local-final ReqWeb283AcceptanceTest
bash "$run/verify.sh" local-contract ReqAuth002AcceptanceIT,ReqAuth003AcceptanceIT,ReqAuth006AcceptanceIT
bash "$run/verify.sh" affected-final "$(cat "$run/affected-runners")"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am`
with Java 21, the specified runners and `-Dsurefire.failIfNoSpecifiedTests=false verify`.
All 514 frontend tests passed in 48 files. The JAR embeds 21 frontend assets
that match the current production build byte for byte.
The final affected reactor passed 144 scenarios and 1,275 steps across 20
acceptance runners, including all 85 architecture cases and the OIDC and
no-login regressions. All 17 ARC42 documents rendered and C4 exported to JSON.

| Evidence | SHA-256 |
| --- | --- |
| Browser RED, `browser-red.log` | `c73798f7dc6041db292317d2e41eea9cbccc0545f38d0e82bf67c56bf340562c` |
| Focused GREEN, `local-final.log` | `f2bd2694c6467b2510735d96aac39c2b52c35a5f4a42caa5304795780b5b72cc` |
| Frontend tests, `frontend-green.log` | `547e22cc6e4d5a9261f211e511d2a32ebf51f95f7dd0c06b55eeaaa80b2690c6` |
| Initial affected run, `affected.log` | `431abc312dbf7cd430bb5334216a47f0b26d41149c8781afe7580409d32833e7` |
| Focused LOCAL contracts, `local-contract.log` | `fa75365d6ddd9129dba779ccf1e0ad3a628ef2be378835626c6b29a58c2db6c6` |
| Final affected reactor, `affected-final.log` | `026b4abfc27629c1a65f1786dcf41cd209a4fcf62ea5b9ada7ae6569b3d61b7d` |
| Standalone browser and Git, `package/verified.log` | `a7ae2e51725ddab005cbeb18d907b09968ea3708975669014140b766a0da5f84` |
| Executable JAR | `34fb67e1872337be86bbed0af18a55ab056122ae593e16859b9f4e2be51f81d6` |

[Canonical story](../../src/test/resources/features/vanilla-graphical-web.feature)
· [Sign-in view](../../graphical-web-frontend/src/app/local-sign-in.js)
· [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb283AcceptanceTest.java).

## Recover an interrupted packaged LOCAL creation

**2026-11-26 · REQ-WEB-284 · implemented-and-validated**

The opt-in Cucumber runner starts the executable produced by the reactor in
a separate Java 21 process. It initializes the administrator with
`local-admin init`, records the administrator UUID, and enrolls the
test SSH key with `ssh-git provision`. Chromium opens the packaged LOCAL
shell, signs in through the advertised exchange and uses the create forms
to reach `development/testing/services`.

The fixture temporarily replaces its hosted storage root with a regular
file. Chromium sends the real repository creation POST and receives the
sanitized 500. The response instance identifies the correlated server log
record. The open form keeps its submitted name. A read-only SQLite check
captures the revision-one `INTENT`, exact repository UUID, stable parent,
name, request fingerprint, browser idempotency key, reservation, and the
creator's `REPOSITORY_READ` and `REPOSITORY_PUSH` grants.

After the failed response the fixture forcibly stops the original process,
verifies that the recorded state survives, restores the hosted root and
starts a replacement JVM with the same installation. The startup log
reports a READY result before the browser sends another creation command.
SQLite observes the same identity and grants at revision two with a
`COMPLETED` WAL result. Native Git sees the expected empty bare refs and
symbolic `HEAD`. The retained form replays the original route, name and key
and receives the READY receipt for that UUID. The refreshed group lists one
matching repository.

After reopening it and signing in from a fresh document, the operator
uses the SSH address shown by Code with strict host verification. Git 2.56.1
pushes one commit and a fresh clone reads the exact object ID and README.
Chromium displays the matching history record and README from the same
recovered repository. This is a validation-only extension of the existing
browser, catalog, reconciliation and SSH behavior.

The focused runner passed one scenario and 11 reported step executions.
The verification uses the committed creation intent and returned failure
as its recovery boundary. The deployment and release decision have
separate evidence.
The affected reactor passed 109 Cucumber scenarios and 857 reported steps
across 19 acceptance runners, including the 85 architecture cases and the
startup, separate-JVM and scheduled reconciliation regressions. All 17
ARC42 documents rendered and the C4 workspace exported to JSON.

```sh
run=$(cat target/packaged-local-recovery-location)
bash "$run/verify.sh" browser-recovery ReqWeb284PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
git diff --check
```

The wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am`
with Java 21, Chromium, `-Dtest` and
`-Dsurefire.failIfNoSpecifiedTests=false verify`. The reactor builds the
executable before the acceptance runner starts. The fixture launches both
processes on loopback and restricts its storage fault to the fresh test installation.

| Evidence | SHA-256 |
| --- | --- |
| Focused executable JAR | `b7d91b31302a2c28b65da937bb198fcc937f36dc195c4fa7c038c7c167ac61b1` |
| Focused acceptance, `browser-recovery.log` | `f7ab2c0e76f64878927d19b0749db6be0899dbf2ca4175d9f9dc51798c9ef308` |
| Affected reactor, `affected.log` | `4b50aed9233835b23b7f6bafed91172dfab49db6dc4ce9471045280741f2e0aa` |

[Canonical story](../../src/test/resources/features/vanilla-graphical-web.feature)
· [Opt-in runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb284PackagedIT.java)
· [Packaged fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLocalRecoverySteps.java).

### Keep one Code snapshot while native Git advances

The extended `REQ-WEB-284` opens the actual LOCAL executable on Java 21.0.11 in Chromium 151.0.7922.34 at 390 × 844 and uses native Git 2.56.1. The packaged key enrollment reports the same immutable administrator UUID as local sign-in and leaves hosted storage empty. The browser follows the nested group breadcrumbs and direct-child links. It then takes the existing recovery path through a failed create, process replacement, startup reconciliation, and exact form replay.

Native Git publishes the first commit through the recovered repository's advertised SSH URL. The browser fixture lets the real refs response capture that commit and delays its delivery to the page. A second native push moves `main`, and `git ls-remote` confirms the remote now serves the second commit. The fixture then releases the original refs response. The repository tree, escaped README and bounded history all use the first commit. A new document requires LOCAL sign-in again and shows the second commit with its new tree entry and README. The test observes real requests and responses and retains their original contents.

The first browser run that reached the captured snapshot failed because the repository detail advertised a review collection despite the absence of a Code Review grant. Web Experience now composes the admitted Namespace Catalog detail with Code Review's current collection navigation result for the same principal and stable repository UUID. The HTTP adapter maps that result to HAL. Code Review uses the same grant query as its collection reads. Busy review storage omits its navigation for that response. The collection's own admission still runs on direct requests. The no-login review regression exercises a VANILLA repository whose owner explicitly enables review.

The focused command passed `REQ-WEB-027`, `REQ-WEB-055` and `REQ-WEB-284`, with three scenarios and 59 reported steps. The packaged LOCAL scenario accounts for 16 of those steps, including hooks. The initial reactor uncovered two primary Spring beans for group authorization in the `REQ-REPO-011` fixture. Its completion process now selects the test observer by name and general application wiring uses the production primary. The isolated reconciliation rerun passed one scenario and 40 reported steps.

```sh
run=$(cat target/local-release-snapshot-location)
bash "$run/verify.sh" focused-v4 ReqWeb284PackagedIT
bash "$run/verify.sh" green ReqWeb284PackagedIT,ReqWeb027AcceptanceTest,ReqWeb055AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
JAVA_TOOL_OPTIONS=-Dlogging.level.root=ERROR bash "$run/verify.sh" reconciliation-isolated ReqRepo011AcceptanceTest
bash "$run/verify.sh" reconciliation-green ReqRepo011AcceptanceTest
bash "$run/verify.sh" affected-final "$(cat "$run/affected-runners")"
git diff --check
```

The local wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with Java 21, a local Chromium executable and workspace temporary directories. The final reactor passed all 27 projects and 135 Cucumber scenarios with 1,247 reported steps across 32 runners. The JAR contains the detail query and all 21 frontend assets match the production build byte for byte. The 17 ARC42 pages rendered, Structurizr exported the C4 workspace, and `git diff --check` passed.

| Evidence | SHA-256 |
| --- | --- |
| Browser RED, `focused-v4.log` | `739d8d51c9641877d21d9c0235e256d169c662e2c852ff6a089102a36eb8d1fd` |
| Focused GREEN, `green.log` | `28383fbac6b7c8a17e8a3a0540f941ae7a3797f42183d02c99d00083f26682e4` |
| Final affected reactor, `affected-final.log` | `914374b2ff39a3f78a5a146b0293e3249cf74b9cdcd08ec047e43d3d1be5bb7a` |
| Executable JAR | `11aa5c22851a5af05fc8d22bd8681fe8d1b966a7092f076b1d9505edeb0959bd` |

The first graphical release remains planned. Its representative legacy migration and backup-and-restore rehearsal are actionable release gates.

[Executable requirement](../../src/test/resources/features/vanilla-graphical-web.feature) · [Packaged fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLocalRecoverySteps.java) · [Web application query](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/application/ReadRepositoryWebDetail.java) · [First release decision](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md).

### Recover in the production image over trusted HTTPS and SSH

`ReqWeb284PackagedIT` runs the same Gherkin journey against the direct JAR
and, when `MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE` is set, against that local
OCI image. The image fixture checks the embedded JAR digest against the
reactor artifact. The packaged stopped-service commands initialize the sole
LOCAL administrator and enroll the client key in the same owner-only volume
later mounted by the service. Both runtime generations use UID/GID `10001`
and publish HTTPS and SSH on loopback through a private Podman bridge.
Chromium trusts the fixture certificate through an isolated NSS database.
The native client uses strict SSH host verification.

The first image attempt reached Spring startup and failed because the fixture
had omitted the LOCAL scheduler capacities required by explicit configuration.
The image and direct modes now supply the same bounded test capacities.
The packaged LOCAL image then passed one scenario and 16 reported steps.
The fixture forcibly stops the first container after the browser observes the
controlled failure and confirms the retained intent. Restoring hosted storage
and starting a different container over the same volume completes the same
UUID before the browser resends the original command. Git clones and pushes
use the SSH address from Code. A second native push advances `main` while Code
keeps the captured commit for its tree, README and bounded history.

A separate read-only volume audit found one READY VANILLA UUID and the exact
administrator grant pair with a `COMPLETED` revision-two receipt. SQLite
integrity and foreign key checks passed. Native Git verified symbolic `HEAD`,
the exact parent relationship of both commits, the cloned README bytes,
and strict `fsck` of the hosted repository. The same image passed the existing
`ReqSshSvc012ContainerIT` no-login HTTPS and SSH journey through another
container replacement, with one scenario and eight reported steps.

```sh
run=$(cat target/local-image-recovery-location)
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
python3 "$run/check-local-volume.py" "$run/image-local-tmp"
```

The Maven wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` on Java 21. The two image commands run Cucumber on the compiled Maven test classpath through JUnit Platform. The image uses the final stage of the production Dockerfile with the packaged Maven executable as its build-stage input.

The affected Maven `verify` passed across 27 projects and 18 acceptance
runners, with 139 Cucumber scenarios and 950 reported steps. It includes the
direct execution of the same recovery story, no-login browser navigation,
historical cutover, cross-kind contention and external native Git transfer.
All 21 browser resources in the embedded Web Experience JAR match the
production frontend build byte for byte. All 17 ARC42 documents render and
the Structurizr C4 workspace exports to JSON. `git diff --check` passes.

| Runtime evidence | SHA-256 |
| --- | --- |
| Executable JAR | `7885322d265d4fde26f00c4ff06dbfc498c7b2314ac7c34b9e7a21726a76254c` |
| Affected reactor, `affected.log` | `18e8c03f1efaf433b4e48b5e81c4598434ccc7aa5eddd6c0c1a219750c4dc107` |
| Local OCI image ID | `3375773de0069b6cfb2575a546c551a79c6e113059512116292b4809f5fa4b66` |
| Image build, `image-build.log` | `c4821c0764a0f0942019ea9e6372e02965ff3557768505de5bd893a5a4ccb508` |
| Initial LOCAL start, `image-local-first.log` | `3bd2484915a5eec3b6d6b7c58f75e46422b1cc4d3cb1cd404a6db7cea237c522` |
| LOCAL image, `image-local.log` | `17e52cc7d4ff56b060185e9fffe86b3d6d134a1a32ad1bc21d7079f6e8f34bfc` |
| No-login image, `image-open.log` | `d47c0f1ed8b4ac11c0fef66dfa27b604f41a7f6b8098e19e076f4e4299bbeecb` |
| Volume integrity, `local-volume-audit.log` | `1feb6f4b9c0b79b24c5b2772cbeb151fd18247eb7e93dffed4b098087a89c409` |

### Verify interrupted LOCAL creation on homelab Docker Engine

On 2026-11-27 a separate operational probe used a fresh owner-only fixture
volume on Docker Engine 29.1.3. Both container generations ran as UID `10001`
from image `sha256:353fbaec1d88af02f778a762d5877b0e0b4555cec69d5e33f43addb321905e36`
with executable SHA-256 `0bdc10177c26e227d69543c3356d4bfb1002e0837323818929d7fba37ba2ac51`.
The private bridge published loopback HTTPS and SSH. The workstation used an
SSH tunnel, Chromium's isolated certificate trust, and OpenSSH's pinned host
key. This probe repeats the key recovery assertions with separate Docker
orchestration. The canonical Cucumber runner still uses its original modes.

1. Chromium signed in and opened a nested repository creation form. A fixture
   replaced the empty hosted root with a private sentinel file. Submitting
   the form returned a sanitized HTTP 500 and kept the submitted name. The
   server logged the same problem instance. A read-only SQLite snapshot
   proved one `RECOVERY_REQUIRED` Repository UUID, an `INTENT` at revision 1,
   one stable sibling reservation, and the original principal's READ/PUSH
   grants.
2. `docker kill --signal KILL` stopped the first container with exit 137 and
   `OOMKilled=false`. The stopped catalog snapshot matched the pending state.
   Restoring the hosted root and launching a different container on the same
   volume completed the same UUID and command at revision 2 before any retry.
   The startup log recorded one READY result. Native Git verified an unborn
   `refs/heads/main` and passed strict `fsck` before browser replay.
3. The retained form resubmitted the original path, body, and idempotency key.
   A further replay returned the same `201`, `Location`, and response bytes.
   A read-only catalog audit confirmed the completed state and exact grants
   after replay. Chromium opened the recovered card and advertised the
   recovered Git-over-SSH address.
4. Native Git cloned, published and advanced `main`. A fresh clone contained
   both exact commits and matched the new README bytes. Chromium kept the
   original commit and literal README at its pinned URL and displayed the new
   commit on a fresh Code visit. The hosted repository and fresh clone passed
   `git fsck --full --strict --no-dangling`. Both temporary Docker networks
   and their containers were removed.

The first operational probe reached durable recovery and returned the exact
receipt, then failed when the probe opened a bare hash URL. A fresh run used
the application-generated repository card and passed the full probe. The
target-host recovery result applies to the isolated Docker bridge. The live
production installation and actual repository imports remain release gates.
[Historical cutover scope](historical-graphical-cutover.md#release-limits).

The workstation scratch evidence is recorded in
`target/docker-local-creation-recovery-location`. The affected Maven reactor
passed both packaged Cucumber scenarios, 29 reported steps, and 27 projects.

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" docker-local-recovery-regression ReqWeb284PackagedIT,ReqWeb300PackagedIT
git diff --check
```

| Homelab recovery evidence | SHA-256 |
| --- | --- |
| Docker and native Git orchestration result, `verification.log` | `7346c9dfc79bc12680de0784d861c4a35a845d22a9fc8d4f82f280966e349c32` |
| Browser creation, replay and pinned snapshot, `browser.log` | `a9bb18293a244f3985d3a323455211563a860468414c661712621c9d645750f9` |
| Original Docker termination, `kill.log` | `78e99b95c66c9f6ef8771c9f6245326014a5a86ffae9631b5986bddf5a8e713d` |
| Pending and stopped catalog states, `snapshot-pending.json` and `snapshot-killed.json` | `3c7af7aabd0417f944783570febff74f9baaaf75097a90910239da33105e66de` |
| Ready and replayed catalog states, `snapshot-ready-before-retry.json` and `snapshot-after-replay.json` | `62315fda2fe9bbebae34bf8189b34b33d83c9b3dc4c7a78641a22d9cb4773e83` |
| Exact HTTP replay, `recovered-commands.json` | `c07bf1cbe8eed83814716ac6b9bad7a4b5a65f25a1d69490cd8dbafc83a8775e` |
| Cleanup and incident correlation, `cleanup-audit.log` | `446b4fa9d2c542f90de2d1a8cc86a89c64d0b810efeceb5956ca227ca45e4632` |
| Affected reactor, `docker-local-recovery-regression.log` | `5ad45af7ce9c030e9e09c17f9051c656aa929c11fc2cd21cf613052c2bc6a833` |

[Canonical story](../../src/test/resources/features/vanilla-graphical-web.feature) · [LOCAL fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLocalRecoverySteps.java) · [Image fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLocalRecoveryContainer.java).
