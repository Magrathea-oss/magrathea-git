# Rehearse historical graphical cutover with the packaged application

`REQ-WEB-300` exercises one isolated restored installation through the packaged
operator commands, the no-login development browser, the LOCAL browser and
external Git. The fixture includes path-keyed Group grants, a published
VANILLA repository, a published GOVERNED repository and its private policy.

## Verified journey

1. Publish the historical VANILLA commit through the packaged SSH listener with
   the original administrator's enrolled OpenSSH key. Stop the service and
   reproduce the former hosted layout and historical catalog shape.
2. Capture a separate owner-only backup and restore it into a fresh directory.
   Compare every file hash and mode. Run the packaged Group migration, inventory
   and per-UUID repository admission. Check the stable hierarchy, converted
   grants, both kinds, exact replay, original repository UUIDs and the absence
   of an online creation receipt for historical admission.
3. Start the same JAR in the acknowledged no-login development posture on
   loopback. Chromium follows the actual Group cards and breadcrumbs. Code
   shows the original native tree, commit and literal README. An external Git
   clone uses the advertised SSH URL and pushes a new commit into the original
   UUID-addressed storage. The governed commit and its private policy tip survive
   convergence from the former storage layout.
4. Start LOCAL over the same restored directory. Reload the pinned historical
   URL to fetch the LOCAL document. Anonymous HAL discovery exposes the sign-in
   relation and the protected repository returns `401`. The original credentials
   reopen the old Git commit after the branch advances. The browser retains its
   address and keeps the bearer in memory.
5. Create a VANILLA sibling in the same migrated Group from Chromium. The
   catalog records a completed creation for the original administrator and
   stable parent. Native Git starts from the advertised unborn default and
   pushes the sibling's first commit. Another LOCAL restart requires sign-in
   again. The creation key returns the same response body and `Location`.
   Fresh native clones recover the updated historical branch, its original
   parent commit and README, and the sibling's commit. The frozen backup and
   private policy retain their original evidence.

## Packaged release checks exercised

| ADR-0017 behavior | Executable evidence in the affected reactor |
| --- | --- |
| Same-origin production SPA, anonymous login discovery and memory-held LOCAL credentials | `REQ-WEB-283`, `REQ-WEB-284`, `REQ-WEB-300` |
| Root and nested Group creation, current authorization and bounded hierarchy navigation | `REQ-WEB-283`, `REQ-WEB-284`, `REQ-WEB-300` |
| Exact Git snapshot in Code while a branch moves, with literal README and VANILLA navigation | `REQ-WEB-284`, `REQ-WEB-300` |
| Offline key enrollment for the original administrator and external SSH clone and push | `REQ-WEB-284`, `REQ-WEB-300`, `REQ-SSH-SVC-013` |
| Persistence, exact receipt replay and forward completion after a controlled storage failure | `REQ-WEB-284`, `REQ-WEB-300`, `REQ-REPO-009` |
| Stopped backup, restored Group grants, historical readiness and cutover through both browser modes | `REQ-SQLITE-019` through `REQ-SQLITE-025`, `REQ-WEB-300` |

## Verification

The initial run passed migration, no-login browsing and native push, then
timed out waiting for LOCAL sign-in. Changing only the URL fragment had kept the
previous document loaded in Chromium. The harness now reloads the packaged
document at the posture change and before testing loss of the memory-held
credential. The focused rerun passed one scenario and eleven reported steps.
The final reactor passed 141 scenarios and 1,140 reported steps across 31
runners and 27 Maven projects with zero failures or errors. It includes both
post-restart native clones and the original-content checks. All 17 ARC42
documents rendered, the C4 runtime view exported to JSON, and
`git diff --check` passed. The change adds a Story BDD acceptance check and
its operator and architecture documentation.

| Evidence | SHA-256 |
| --- | --- |
| Initial harness failure, `initial.log` | `96c7f187c0186423a48a4c5a1acc529bd59c74f4670d098334b71ab2ca195673` |
| Focused pass, `focused.log` | `ad7c218bb286f53a9174897fb82b1d23d8a9048c4169391dd9548fbdda2eff71` |
| Affected reactor, `affected.log` | `6238b784c03158a311b2f655b2ea38b8a96396247230c89f9bb6f3a6416a318a` |
| Executable JAR used in the affected reactor | `18609c224065150fbc23587ae9f9c65fded38d7ff033e09b25ba131ad929ca5d` |

```sh
run=$(cat target/graphical-historical-cutover-location)
bash "$run/verify.sh" initial ReqWeb300PackagedIT
bash "$run/verify.sh" focused ReqWeb300PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
git diff --check
```

The wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate Java and browser scratch directories. The runtime uses Java 21, Chromium 151 and Git 2.56.1.

## Rootless container check with the same executable

The production Dockerfile runtime stage was built with the exact JAR from the
affected reactor and cached dependencies. `REQ-SSH-SVC-012` verified the
embedded executable digest, non-root startup under Podman, trusted HTTPS,
strict SSH host-key checking, exact creation replay and native clone and push
after container replacement. This no-login bridge check passed one scenario
and eight reported steps. At that checkpoint the migrated fixture ran
separately in the direct packaged journey.

```sh
run=$(cat target/graphical-historical-cutover-location)
export MAGRATHEA_BRIDGE_TEST_IMAGE=$(cat "$run/image-tag")
export MAGRATHEA_BRIDGE_TEST_JAR_SHA256=$(cut -d' ' -f1 "$run/bridge-jar.sha256")
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$MAGRATHEA_BRIDGE_TEST_IMAGE" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/verify.sh" rootless-bridge ReqSshSvc012ContainerIT
```

| Container evidence | SHA-256 |
| --- | --- |
| Local OCI image ID | `a22475316e8063014362fd8e475069e4abefabf5ea004eb65192522591abf9fd` |
| Offline image build, `image-build.log` | `3a93e69d7022f962ea30e596f78529ac8d92653ce9b89f1e24bd7b4867428478` |
| Rootless bridge, `rootless-bridge.log` | `0357ae137b5e3b553d18f994c6cf60fc1651725d2f1beb7ca6a9f76963422b34` |

## Run the same cutover in the production image

Set `MAGRATHEA_HISTORICAL_CUTOVER_TEST_IMAGE` to a local image containing the
exact executable built by the reactor. The same `REQ-WEB-300` runner chooses
the image for both the stopped operator commands and the live runtime. The
container uses the production UID/GID `10001` and the selected owner-only
installation mount. The image fixture checks the embedded executable hash and
the image ID, bind source, published ports and storage modes of each live
generation.

The offline containers run without a network. The online generations reuse the
published loopback endpoints and replace the container across no-login and
LOCAL access. Chromium trusts the fixture certificate through an isolated NSS
store. The certificate and key live on a separate read-only volume and stay
outside the historical backup. Native Git uses the original pinned host key
and enrolled administrator key throughout.

The first selected run failed because the scenario still launched the direct
JAR. The first OCI attempt then reached the stopped sample preparation and
found the test TLS files inside the installation that must be fresh. Moving
fixture TLS to its own mount let the original installation initialize and run
unchanged. The focused scenario passed with 13 reported steps. The enclosing
scratch wrapper failed while recording that result after it was edited during
execution. The final run uses the complete wrapper and checks the exit status.

```sh
run=$(cat target/historical-cutover-image-location)
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
cp bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar "$run/image-build/"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-image.sh" image-final all-images 3 \
  works.magrathea.git.acceptance.ReqWeb300PackagedIT \
  works.magrathea.git.acceptance.ReqWeb284PackagedIT \
  works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
python3 "$run/audit-cutover.py" "$run/image-final-tmp"
git diff --check
```

The Maven wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with the selected runners and separate JVM and browser scratch directories. The image launcher runs the compiled Cucumber suites on JUnit Platform and requires exactly three passing scenarios. The image uses the production Dockerfile runtime stage with the exact reactor JAR as its build-stage input.

The affected reactor passed 120 scenarios and 689 reported steps in 15 suites
across 27 Maven projects. The final image passed historical cutover, LOCAL
creation recovery and the development bridge in three scenarios and 37
reported steps. A separate read-only audit matched the original and backup
hashes and modes, verified SQLite integrity and the completed creation row,
and ran strict `git fsck` on the original and restored hosted repositories,
the private policy repositories and both post-restart clones. Native Git
matched both clone graphs and the historical parent commit. ARC42 rendered
17 documents, the C4 view exported, and `git diff --check` passed.

| Integrated image evidence | SHA-256 |
| --- | --- |
| Initial packaging-mode RED | `2cce26010aeea0a62a7f998791efaaa7957678ca70b8761eb0a910c43ddd81e3` |
| First OCI attempt, `image-cutover.log` | `45b93a9da7c5f789af262d4a4a5a47ce703fb8aeac6779af35388ce616f87ceb` |
| Affected Maven reactor | `add90ea0201115dccb451832a5c051342414cfd395848065ac620324581e0f06` |
| Tested executable JAR | `aeff6a010ba042330a472428a940eee6b23e3457b06cfc9fe5d5d5e8bd3ffa1f` |
| Offline runtime-stage build | `cf8e6eaa70667c58b6f8014da902a43fa779fed727e77e0c7b6bfa07e01a222f` |
| Local OCI image ID | `f2a9cb61d9e5ec5d5e88ea08f92512df709e624506dd2151e88f068808f2b6f2` |
| Final image verification, `image-final.log` | `1a9c7db6bc9bd79eb08aff22441143657a154bd9e28eb1606b6c4b419f8945fd` |
| Independent Git and SQLite audit, `final-audit.log` | `964c0c9d433d8bc64b5e0fb492d96e5077bac38d39aea32100af6e3ca615f97d` |

At this checkpoint the runtime logged JGit filesystem-attribute cache write
errors under the non-writable service home `/nonexistent`. The image now uses
private container-local storage for those measurements. The same cutover
scenario is part of the corrected image's verification. [JGit cache evidence](open-development-web-access.md#record-jgit-filesystem-attributes).

## Rehearse three historical installations on homelab Docker Engine

On 2026-11-27 SSH reached the homelab running Docker Engine 29.1.3. Three
stopped installation roots contained seven distinct UUID-addressed hosted
repositories. A read-only SQLite `PRAGMA quick_check` passed for each root.
Each original root was mounted read-only to make an independent pristine
backup and a separate trial copy. The trial work used Docker image
`sha256:353fbaec1d88af02f778a762d5877b0e0b4555cec69d5e33f43addb321905e36`.
Its ordered filesystem layers, platform and runtime configuration matched the
local OCI image. The embedded executable SHA-256 was
`0bdc10177c26e227d69543c3356d4bfb1002e0837323818929d7fba37ba2ac51`
and its native Git version was 2.53.0.

1. The packaged catalog identified three legacy entries as `CATALOG_UNVERIFIED`.
   On the trial copies, group migration assigned four stable group identities
   across two roots. The three candidates then reported `AUTHORITY_UNVERIFIED`.
2. All seven historical bare reftable directories lacked the two native Git
   discovery markers. The operator added `HEAD` and `refs/heads` on the trial
   copies using the content already written by current provisioning. SHA-256
   for `config`, `objects` and `reftable` matched before and after for all seven.
   Native Git recognized seven SHA-1 reftable stores with symbolic HEAD at
   `refs/heads/main`. Strict `fsck` passed on all seven. One repository had one
   ref and three reachable objects. The other six had unborn branches.
3. The restored discovery markers allowed the packaged inventory to report
   three VANILLA `ADMISSIBLE` entries. Per UUID, the first admission returned
   `ADMITTED`, the replay returned `REPLAYED`, and the post-admission inventory
   returned `ALREADY_ADMITTED`.
4. In a separate runtime copy of a trial, the populated historical repository
   returned HTTP 404 and denied native `git ls-remote` after the SSH key was
   accepted. The original administrator had neither a direct repository grant
   nor inherited group READ, and another principal had two direct grants.
   The rehearsal preserved those grants. It used a temporary recovered
   credential and a newly enrolled probe key for the original administrator
   UUID on that runtime copy.
5. An isolated Docker bridge published HTTPS and SSH on loopback. The no-login
   HTTPS client used advertised HAL actions to create a VANILLA repository.
   Native OpenSSH and Git pushed two commits. Chromium rendered the exact first
   commit and its literal README before and after replacing the container in
   LOCAL mode, even though the branch had advanced. Anonymous LOCAL discovery
   exposed the sign-in action and protected the repository route. LOCAL replay
   returned the original `201`, relative `Location`, and exact response bytes.
   A fresh native clone then contained both exact commits and README bytes,
   and passed strict `fsck`.

After the probe container and its network were removed, all three originals
and all three pristine backups matched their respective pre-test full-tree
SHA-256 hashes. The deployment rehearsal is `implemented-and-validated` for
the isolated Docker Engine bridge, the bounded admission matrix on the trial
copies, and the test repository's Web and Git journey. The stopped-copy
operator procedure for missing discovery markers has since passed on fresh
copies of all three pristine backups. Validation with authorized access to
the populated historical repository remains actionable.
[Tested reftable recovery procedure](historical-repository-admission.md#restore-reftable-discovery-on-a-stopped-trial-copy).

The operator commands ran in the packaged image with networking disabled and
the selected trial mounted at `/installation`. Native Git executed read-only
checks on each relevant store at `$bare`.

```sh
catalog inventory-legacy-repositories --data-dir /installation --limit 20
catalog migrate-legacy-groups --data-dir /installation
git -C "$bare" rev-parse --is-bare-repository --show-object-format --show-ref-format
git -C "$bare" fsck --full --strict --no-dangling
catalog admit-legacy-repository --data-dir /installation --repository-id "$repository_id"
```

The workstation evidence directory is recorded in
`target/homelab-historical-verification-location`.

| Homelab evidence | SHA-256 |
| --- | --- |
| Original read-only Git and SQLite inventory, `native-historical-audit.json` | `070a83a0a55eeb554c019dc5d8e2cae9e0ddac04072d2c2d11309f172adefc8b` |
| Strict native Git and admission inventory, `reftable-and-inventory.log` | `9837b6e37400e85150b941fbc1da1fee7888dfc758772d5ddccbc46ad4d44322` |
| Admission and exact replay, `admit-historical.json` | `721f2171c9f30ff2c2faafbd89899966b68903b733eea509ba9803898afea9e2` |
| Retained grants, `historical-grant-audit.log` | `6abb30c26fc9fe61c9230fb0e4849c966d27369069858ad98d336a6e322dc74b` |
| No-login browser, `open-browser-qualification.log` | `d38dca0800243964ef3451b2132854c01281b62c755c80482a6e6bd54fb91e7f` |
| LOCAL catalog replay, `local-catalog-qualification.log` | `96e26296a6e3996db7085916942222c96ca0ec520964f2d0c72050a7f3e4362a` |
| LOCAL browser, `local-browser-qualification.log` | `33ed7326f6aa294ac5dee9f49fe9134ee024c37209f38c87046bb60a6fc9ffdf` |
| Original and backup recheck, `source-backup-recheck.log` | `bd625424abcb9db09b2940018cc9b7b1f622721eb2fde8ce4d579e400129017f` |

## Qualify the current LOCAL candidate on copied historical data

On 2026-11-27 the workstation built a candidate OCI image from the
production Dockerfile runtime stage with the tested Java 21 executable.
The build used locally cached runtime layers with networking disabled. The
workstation and homelab agreed on the ordered layer digests, platform and
runtime configuration after transfer. Both images contained the exact
executable SHA-256 `c29e264297fccccd899214b728f7beb17ad1c2c9a1306bf7504a724561ed29aa`.
Rootless Podman reported image ID
`05ad598973a0dcf8ca037070cfceab64e3160a432c1ef0308423a1cfa74aca25`.
The homelab Docker Engine reported image ID
`sha256:0d5bca2611df5e0c788cabec819c0221bef568d79b74f8d6f8c23c0a233aff12`.

The same rootless image passed `REQ-WEB-300`, `REQ-WEB-284`, and
`REQ-SSH-SVC-012` with three Cucumber scenarios and 39 reported steps. The
direct JAR passed the packaged LOCAL sign-in story (`REQ-WEB-283`) with one
scenario and 14 reported steps. These suites used the current production
bundle and include stopped historical migration, interrupted LOCAL creation,
and the native Git bridge.

The homelab rehearsal used an independent stopped copy of the test
installation into which the two real historical archives had been imported.
The copy retained the same enrolled SSH key and LOCAL principal. The image
served the production browser bundle over trusted HTTPS in LOCAL mode and
published SSH only on loopback. The original staged installation and TLS
controls matched their pre-test full-tree SHA-256 after the rehearsal.

1. Anonymous discovery exposed only its self link and credential exchange.
   The two stable repository URLs refused anonymous API access. Chromium
   signed in and reopened both imported histories at their exact commits.
   The 7,350-byte predecessor README opened through **Open Raw** at its
   captured commit. HTTPS and native SSH resolved to the originally enrolled
   immutable principal.
2. The authenticated browser created a root Group, an immediate subgroup,
   and a new VANILLA repository. Breadcrumb navigation showed the root's
   exact immediate child. Code advertised the restricted SSH address. A
   native clone kept the unborn `main`, and native Git pushed twice to the
   same stable repository UUID.
3. Chromium captured the first commit. A second native push advanced `main`
   and added a tree entry before container replacement. After replacement,
   the same browser asked for credentials on reload. The captured tree,
   literal README and history API calls all used the original commit. A
   fresh Code visit showed the new tip. The browser retained no cookie or
   storage token and the new VANILLA repository exposed no Review, Policy,
   or Governance links.
4. Resending the original creation command under the same LOCAL principal
   returned the same HTTP `201`, relative `Location`, and exact body bytes.
   Fresh native clones matched the archived direct refs and reachable object
   sets and both new commits. A stopped independent audit matched the one
   LOCAL principal to the active SSH key, verified the exact creator grants
   and completed revision-two WAL, and ran strict `fsck` on the three hosted
   UUIDs. The temporary container and bridge were removed.

The workstation scratch directory is recorded in
`target/vanilla-release-candidate-location`.

```sh
run=$(cat target/vanilla-release-candidate-location)
TMPDIR="$run/build-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
prior=$(cat target/historical-cutover-image-location)
cd acceptance-tests
java --class-path "$(cat "$prior/bridge-classpath")" "$prior/RunAcceptance.java" 3 \
  works.magrathea.git.acceptance.ReqWeb300PackagedIT \
  works.magrathea.git.acceptance.ReqWeb284PackagedIT \
  works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
```

The three-suite invocation used the candidate tag in
`MAGRATHEA_HISTORICAL_CUTOVER_TEST_IMAGE`,
`MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE`, and `MAGRATHEA_BRIDGE_TEST_IMAGE`. The
bridge received the same `MAGRATHEA_BRIDGE_TEST_JAR_SHA256`. A separate
invocation selected `ReqWeb283AcceptanceTest` against the direct JAR.

| Candidate evidence | SHA-256 |
| --- | --- |
| Offline runtime image build, `image-build.log` | `4aad3ced04014b134595d98028af57a28314d4c32957de1b058bcd3bb5f093c6` |
| Docker image equivalence, `remote-image-equivalence.log` | `747dc39fde4a40da08d577ce99abafc74775ceac994519c344c88dc9843fbbb4` |
| Three Cucumber image suites, `canonical-image.log` | `1ddc84afdcb70efba90455bf758577ccdae4cd140767aed5c9d11ef1eb367da9` |
| Direct LOCAL sign-in suite, `canonical-credentials.log` | `5c6a78853292399d72d619c94978b9a184e3d200b57b892d9703c446c95f5d05` |
| Stopped copy, `volume-copy.log` | `150cb6ac8bc2baaee58c12602e4a735bc459d6299c409abe5aeec14700a67ad5` |
| Homelab LOCAL and native Git, `local-rehearsal.log` | `38ececaf4b461770564ee26b1e7eed2bdc0f730d56293ab6fd6aa74d9306176e` |
| Homelab Chromium, `local-browser.log` | `8d644d7226d8a54d729a35b9d168edbd23f738fc6674e18d4b5a23bbfca29c74` |
| Ownership, volume and cleanup, `ownership-audit.log` | `62a4f906fe805b8664ab4f3b54c1980bebc8b5b080d22ede3d1190c4d6a84ef6` |

### Prepare the verified candidate for offline loading

The candidate is available as a 212,809,525-byte, compressed Docker archive.
The package directory is recorded in `target/vanilla-release-package-location`.
It contains `magrathea-git-vanilla-rc-20261127.docker.tar.gz`,
`release-manifest.json`, and `SHA256SUMS`. The archive checksum is
`401f2d6dba49b017c6612db0bd763c80ef0aa64186fcbb5ab7a419c4bf2d8abf`.

An independent archive read verified the native image configuration, all ten
ordered root filesystem layer digests and the embedded executable SHA-256.
Reloading the exact compressed file on Docker Engine 29.1.3 reconstructed
`sha256:0d5bca2611df5e0c788cabec819c0221bef568d79b74f8d6f8c23c0a233aff12`.
An isolated offline process read the embedded executable hash again. The
archive load and hash verification completed without starting Magrathea.

```sh
release=$(cat target/vanilla-release-package-location)
(
  cd "$release"
  sha256sum --check SHA256SUMS
  gzip -dc magrathea-git-vanilla-rc-20261127.docker.tar.gz | docker load
)
```

The live target probe found the candidate image on the homelab and found
the known Magrathea service and rehearsal containers stopped. It also
observed a listener on LAN port 8080. The deployment still requires the
selected host, HTTPS origin and certificate, SSH port and installation volume.
The package records its tested scope and the pending deployment and import
checks. [Deployment inputs](../arc42/07-deployment-view.adoc#_open_deployment_decisions).

### Package the keyboard-verified candidate

The updated v0.1 candidate uses the same runtime stage and the executable
tested for `REQ-WEB-302`. Comparing the uncompressed entries of both
executables, including nested JARs, found changes in the graphical shell
HTML and its JavaScript bundle. The same bundle was verified byte-for-byte
on the active workstation development runtime.

| Identity | SHA-256 |
|---|---|
| Source image configuration | `59f19cf556f8129bfb23d4deadb67ea14012316304809bb2af3cd641f832ca6e` |
| Embedded executable | `bae795a129cda5f5c4bb46c2394a9945c28b533f875caebdaa4da3c196539e59` |
| Compressed Docker archive | `d7aa2bd8992897b0898d2718a7de6455c0cc4cc7dfa9b606957b1865bb301d29` |

On this candidate image, `REQ-WEB-300`, `REQ-WEB-284` and
`REQ-SSH-SVC-012` exercised historical cutover, LOCAL creation recovery and
native Git over SSH after a rootless container replacement. `REQ-WEB-283`
and `REQ-WEB-302` ran against the same executable on the workstation. The
five scenarios passed all 64 reported steps. The same executable also
passed the historical 45-entry tree and 7,350-byte README keyboard probe.
[Historical keyboard probe](repository-profile-source.md#skip-the-file-list-to-reach-about-by-keyboard).

The exact compressed archive reloaded into an empty rootless Podman VFS
store. The restore and independent archive read verified the image
configuration, all ten ordered layer hashes, runtime UID/GID `10001:10001`
and the exact executable. The new archive's homelab Docker Engine reload
requires transfer authorization. The previous archive's homelab verification
remains recorded above.

```sh
release=$(cat target/keyboard-release-package-location)
run=$(cat target/keyboard-release-candidate-location)
(cd "$release" && sha256sum --check SHA256SUMS)
python3 "$release/verification/verify-archive.py" "$run" "$release"
cat "$run/canonical-summary.log"
```

#### Recheck migration, contention and developer startup

The same executable passed 18 scenarios and 136 reported steps covering
SQLite migration and historical admission (`REQ-SQLITE-020` through
`REQ-SQLITE-025`), exactly one winner under sibling reservation contention
in LOCAL and no-login modes (`REQ-WEB-301`), key enrollment with the original
administrator (`REQ-WEB-287`), and the no-login launcher with native Git
after restart (`REQ-WEB-288`). The concurrency cases ran against both
SQLite DELETE and WAL journal modes. The enrollment case also tested live
installation exclusion and current READ after revocation.

`target/keyboard-release-native-import-location` identifies the supplemental
evidence directory. The direct executable's `operational-regression.log`
has SHA-256
`464b7eb69a778967a83cbbd1566a5c195d7a2f389411afa6def16940013fa039`.

The same candidate image also passed the standalone and sixteen-repository
native import rehearsals on the rootless bridge. Independent native Git
verified the exact ref and object sets; the completed manifest replay sent
zero pushes. [Candidate import evidence](external-git-import-inventory.md#recheck-native-import-on-the-v01-candidate).

#### Recheck packaged security startup

The candidate image rejected seven unsafe security and TLS configurations
and opened an isolated trusted TLS 1.3 listener in explicit LOCAL mode.
The canonical security suites passed 35 scenarios and 494 reported steps.
[Startup and authentication evidence](r101-security-startup-validation.md#verify-security-startup-on-the-v01-candidate).

### Package the LOCAL import candidate

The updated v0.1 package includes the image and the workstation transfer
script with `--local-bearer-origin`. The image retains the About keyboard
shortcut and enables the admitted native default-branch setting in LOCAL.
The archive restored all ten ordered image layers and the exact executable
in an empty rootless Podman store.

| Identity | SHA-256 |
|---|---|
| Image configuration | `9bd1b61e6dd663194e5ad2c349bf5377c299b525bde9a447e85c23a7e2216925` |
| Executable | `6fe7a7cb1cb544024e9b443a9d28fa65d2b41285e424a0f1f0eac9161dd7e862` |
| Transfer script | `aa7088ca8e1a8c89a96cb03d3299351c5f3893e023e8ff13b10e2f70a216bf69` |
| Compressed Docker archive | `62207280ff77629ea72164f940d82ae76ac17f2ba632b6660727eda5ae1d5077` |

The exact image passed six Cucumber scenarios and 78 reported steps in
the native import, historical cutover, LOCAL recovery and restricted Git
bridge suites. The startup probe repeated the seven fail-closed cases and the
trusted LOCAL TLS 1.3 control. The two real archived sources also passed
authenticated import, exact native verification and browser reopening across
replacement on this image. [Historical LOCAL import](external-git-import-inventory.md#rehearse-the-historical-archives-in-local-on-the-release-candidate).

On 2026-11-28 the authorized transfer loaded the checksummed archive on
homelab Docker Engine `29.1.3`. Docker reconstructed image
`sha256:ce9e1d4fe733764a5c8fc00603a2441d154dcfa6e3e08c23ee9d377179e6cf89`.
The archive and the Docker image matched all ten ordered filesystem layer
digests and the runtime configuration. A disposable networkless container
verified the embedded executable SHA-256 using `sha256sum` as its entrypoint.
The release manifest records the target image ID and evidence digests.
`target/local-import-homelab-load-location` identifies the transfer evidence.
The LOCAL loopback deployment is recorded below. The actual external repositories remain a release gate.
[LOCAL import evidence](external-git-import-inventory.md#restore-the-captured-default-in-local).

```sh
release=$(cat target/local-import-release-package-location)
(cd "$release" && sha256sum --check SHA256SUMS)
```

### Start the verified image in LOCAL

Use the selected installation host with the candidate archive already loaded.
Set `MAGRATHEA_IMAGE` to the loaded tag, `MAGRATHEA_CONTAINER` to the service
container name, and `MAGRATHEA_NETWORK` to the selected Docker bridge.
`MAGRATHEA_BIND_ADDRESS` is the host address to publish from.
`MAGRATHEA_HTTPS_PORT` and `MAGRATHEA_SSH_PORT` are its published ports.
`MAGRATHEA_PUBLIC_ORIGIN` is the exact browser origin including its port
when applicable. `MAGRATHEA_SSH_HOST` is the hostname clients use for Git.
These names must resolve to the selected host for its clients. Create the
selected bridge before starting the container. The LOCAL scheduler capacities
below are the values used in the rehearsal.

`MAGRATHEA_DATA` and `MAGRATHEA_TLS` are absolute bind-mount paths.
The runtime UID/GID is `10001:10001`. It must own the data and be able to
read `certificate.pem` and `key.pem` in the TLS directory. Use owner-only
regular TLS files. Set `MAGRATHEA_SSH_HOST_KEY_FILE` to the retained SSH private
key's path relative to the data directory. The example defaults to `host-key`.
`MAGRATHEA_INSTALLATION_ID` is the retained installation UUID. For a migration,
prepare and verify a stopped copy before choosing it as the data path.
[Stopped installation restore](stopped-installation-restore.md).

For an empty installation, the operator first provisions the one LOCAL
administrator and enrolls its SSH public key using the packaged stopped
commands. These commands use the same data mount and no network. The
administrator secret goes through the command's TTY or stdin interface.
[LOCAL initialization](../../README.md#sign-in-to-the-packaged-local-runtime) ·
[Packaged key enrollment](open-development-web-access.md#enroll-the-local-administrators-ssh-key-before-the-first-push).

```bash
magrathea_engine=${MAGRATHEA_ENGINE:-docker}
magrathea_user_namespace=()
if [[ $magrathea_engine == podman ]] &&
   [[ $(podman info --format '{{.Host.Security.Rootless}}') == true ]]; then
  magrathea_user_namespace=(--userns=keep-id:uid=10001,gid=10001)
fi

"$magrathea_engine" run --detach --pull=never --name "$MAGRATHEA_CONTAINER" \
  --network "$MAGRATHEA_NETWORK" "${magrathea_user_namespace[@]}" \
  --publish "$MAGRATHEA_BIND_ADDRESS:$MAGRATHEA_HTTPS_PORT:8080" \
  --publish "$MAGRATHEA_BIND_ADDRESS:$MAGRATHEA_SSH_PORT:2222" \
  --mount "type=bind,src=$MAGRATHEA_DATA,dst=/var/lib/magrathea-git" \
  --mount "type=bind,src=$MAGRATHEA_TLS,dst=/control,readonly" \
  "$MAGRATHEA_IMAGE" \
  --server.address=0.0.0.0 --server.port=8080 \
  --server.ssl.enabled=true --server.ssl.enabled-protocols=TLSv1.3 \
  --server.ssl.certificate=file:/control/certificate.pem \
  --server.ssl.certificate-private-key=file:/control/key.pem \
  --magrathea.open-access.enabled=false \
  --magrathea.local-authentication.enabled=true --magrathea.local-authentication.mode=LOCAL \
  --magrathea.local-authentication.data-directory=/var/lib/magrathea-git \
  "--magrathea.local-authentication.public-origin=$MAGRATHEA_PUBLIC_ORIGIN" \
  "--magrathea.local-authentication.installation-id=$MAGRATHEA_INSTALLATION_ID" \
  --magrathea.local-authentication.sqlite.thread-cap=1 \
  --magrathea.local-authentication.sqlite.queue-cap=16 \
  --magrathea.local-authentication.credential-verification.thread-cap=1 \
  --magrathea.local-authentication.credential-verification.queue-cap=16 \
  --magrathea.local-authentication.signing.thread-cap=1 \
  --magrathea.local-authentication.signing.queue-cap=16 \
  --magrathea.ssh-git.enabled=true --magrathea.ssh-git.bind-host=0.0.0.0 \
  --magrathea.ssh-git.bind-port=2222 \
  "--magrathea.ssh-git.advertised-host=$MAGRATHEA_SSH_HOST" \
  "--magrathea.ssh-git.advertised-port=$MAGRATHEA_SSH_PORT" \
  "--magrathea.ssh-git.host-key-path=/var/lib/magrathea-git/${MAGRATHEA_SSH_HOST_KEY_FILE:-host-key}"
```

On the selected host, confirm that anonymous discovery offers the LOCAL
sign-in affordance, anonymous catalog reads return 401, and the browser
opens an authorized repository after sign-in. Pin the retained SSH public
host key and use the address advertised by **Code** for a native clone and
write to the selected release-check repository. Replace the container on
the same installation and verify its original UUID, host key and Git commit.
Use a stopped verified copy for restore. [Deployment inputs](../arc42/07-deployment-view.adoc#_open_deployment_decisions).

#### Rehearse the deployment command locally

The exact command block above started the v0.1 candidate in rootless
Podman. Test clients mapped the distinct HTTPS and SSH names to loopback.
The HTTPS client verified the certificate's hostname and used the proper
LOCAL origin. Native Git pinned the host key advertised under the separate
SSH name and published a commit to the repository created by the LOCAL
operator. The probe exercised a retained key filename of `ssh-host-ed25519`.

The operator stopped the first container, copied the complete installation
to a backup, and verified a separate restore against the stopped data's
file hashes and modes. The same command started the restored installation.
The LOCAL client received the byte-identical creation receipt and `Location`.
A strict native clone using the original host-key pin matched the original
commit and README and passed `git fsck --full --strict`. The retained backup
matched its pre-start snapshot after the test.

The target host still requires its selected bind address, HTTPS origin and
certificate, SSH name and port, and retained data path and installation ID.
The rehearsal establishes parameterized startup and cold restore on a local
bridge. Live name resolution and reachability remain deployment checks.

```sh
run=$(cat target/local-deployment-handoff-location)
bash -n "$run/start-local.sh"
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The tested command block has SHA-256
`615a7e8321417e719777323cf9b10cdb2df6a1ee3f08c94cc43ad6fb79265e92`.
The deployment and cold-restore result has SHA-256
`e5be65914e02ac437d3b4137c9ddc715bf72d4e0217ab4553639500ef19c1d58`.

#### Rehearse startup and cold restore on homelab Docker Engine

On 2026-11-29, Docker Engine `29.1.3` ran the same documented command
block against the loaded v0.1 image
`sha256:ce9e1d4fe733764a5c8fc00603a2441d154dcfa6e3e08c23ee9d377179e6cf89`.
The test created its own bridge, a new owner-only installation and a fixture
TLS certificate. HTTPS and SSH were published on homelab loopback. The
probe used distinct test hostnames while resolving both to loopback and
verified the TLS hostname and the pinned native SSH host key.

The LOCAL operator created a VANILLA repository and published a Git commit.
After stopping the container the probe compared the full file inventory,
permissions and SHA-256 digests of the installation, backup and restored
copy. A replacement on the restored volume opened the same UUID and
returned the byte-identical creation receipt and `Location`. A fresh native
clone matched the original commit and README, and `git fsck --full --strict`
passed. The retained backup still matched its original snapshot.

A read-only follow-up confirmed the rehearsal container, bridge and temporary
working directory were removed. The deployment configuration and live DNS and
routing remain separate acceptance checks.

```sh
run=$(cat target/local-deployment-homelab-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| Exact startup command | `615a7e8321417e719777323cf9b10cdb2df6a1ee3f08c94cc43ad6fb79265e92` |
| Homelab probe | `d43e2a56de68c47eb89228ccb631516d0c3b8c1267b2264be7f6f5115d65528b` |
| Cleanup check | `0c3b70092cd7801f9cfa7a29aaeb458054d645793b2c000e889bef459227779a` |

#### Identify reusable settings from the stopped installation

The 2026-11-29 read-only audit found that the stopped `magrathea-homelab-combined`
container retained its installation UUID, advertised SSH address and the
original SSH host key in its bound data. The bound volume has an owner-only
catalog and identity database and two UUID-addressed bare repositories.
The container's previous web origin used cleartext and it recorded no TLS
configuration. The historical web and SSH ports (`8082` and `2222`) were
unbound at the time of the probe. The host already served another listener
on `8080`.

The retained UUID, host key and SSH settings are available if the operator
selects a restored copy of that installation. Selection of the installation
and the live HTTPS origin, certificate and private-key paths remains pending.
`target/homelab-live-input-audit-location` identifies the private read-only
observations and their checksums.


### Commission the new LOCAL installation on homelab loopback

The installation owner selected a new volume and HTTP over an SSH tunnel.
The verified v0.1 image now runs as UID/GID `10001:10001` in container
`magrathea-v01-local`. Its owner-only named volume is `magrathea-v01-local-data`.
Docker host networking lets both application listeners bind to `127.0.0.1`.
The container uses Docker's `unless-stopped` restart policy. The workbook's
previous TLS procedure remains applicable to installations that publish web
access outside loopback.

| Listener | Homelab and laptop loopback address |
|---|---|
| LOCAL web | `http://127.0.0.1:8082` |
| Native Git SSH | `127.0.0.1:2224` |

The laptop tunnel forwards both ports through the authenticated OpenSSH host
connection with strict host-key checking. Git SSH uses its own pinned host
key and a dedicated enrolled client key for the same LOCAL administrator.
Port 2224 avoids the existing listener on the laptop's port 2222.

The commissioning probe verified the mounted data mode, both loopback binds,
login-only anonymous discovery, successful credential exchange, the same
principal for web and the enrolled Git key, the empty fresh catalog and the
restricted SSH shell boundary. Chromium opened the running installation and
signed in through the tunnel. Reloading required another sign-in. The external
workspace import subsequently started from an inventory of 153 distinct
native Git stores. Its operational register records the verified transfers,
pending transfers, and source holds.

```
run=$(cat target/homelab-v01-local-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

### Rehearse the SSH fixes on an existing LOCAL volume

On 2026-11-30 the exact Java 21 executable from the SSH regression reactor
was added to the cached LOCAL runtime image. The image ran as UID/GID
`10001:10001`. The rootless Podman reactor ran the canonical bridge,
repository-name, runtime-permission, and interrupted-creation stories
(`REQ-SSH-SVC-012`, `REQ-SSH-SVC-015`, `REQ-SSH-SVC-016`, and
`REQ-WEB-284`). Four scenarios and 38 reported steps passed.

Docker Engine 29.1.3 on the homelab loaded the archive with all eleven
ordered filesystem layer digests and the same effective runtime settings.
A networkless container measured the executable SHA-256 after import.
The rehearsal started the former image with a new owner-only named volume
and opened LOCAL HTTP and restricted Git SSH on separate loopback ports. It
created sibling repositories, published the first ref, and replaced the test
container with the candidate on the same volume.

The replacement accepted the same enrolled SSH key and strict host-key pin.
The same stable repository IDs reopened through LOCAL. Native Git confirmed
both distinct refs and cloned their exact commits and README files through
the advertised addresses, including the name ending in `.git.git`.
`git fsck --full --strict` passed in both clones. Drifted Unix modes were
repaired and compliant file and directory change timestamps were
preserved. With 16,384 additional compliant files on that isolated volume,
the median of four native `ls-remote` requests was 410.1 ms on the former
image and 384.1 ms on the candidate. The fixture measures the isolated
volume. The active-volume rollout and timing remain pending.

The cleanup removed the two test containers and their uniquely labeled
volume. A final inspection matched the active import container ID and
start time to the values before the rehearsal.

| Evidence | SHA-256 or Docker image ID |
|---|---|
| Executable JAR | `1918a5ccae6ea2f6a0b2f553027c84487deeee611f06e2d1c923a62fa0c8a1ab` |
| Docker archive | `4bda6862e0e7489de19a179cd47eb112824eff16f5da45c24d379ae476aec9e3` |
| Homelab Docker image | `sha256:b9eede9e759ac27883248d0d0b734cb6ef1eaf8ffd6b0840233adaa640d3e79a` |
| Rootless reactor log | `cd0547e715b74346cfd5b656eeb99af3b51d01b0b95117cb9228e017fe27672f` |
| Homelab rehearsal log | `aad1eec83ecdacd21ea9bc41e6af5414060df668c077f7f3babcb6d3011ff2dd` |

The reactor used Java 21, the installed Playwright Chromium via
`CHROME_BIN`, the candidate tag in `MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE` and
`MAGRATHEA_BRIDGE_TEST_IMAGE`, and the exact JAR digest in
`MAGRATHEA_BRIDGE_TEST_JAR_SHA256`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc012ContainerIT,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqWeb284PackagedIT' \
  -Dspring-boot.repackage.skip=true -Dsurefire.failIfNoSpecifiedTests=false verify
run=$(cat target/ssh-runtime-image-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

#### Verify replacement settings and rollback before activation

Docker created a stopped candidate using the live command arguments,
environment, host networking, and `unless-stopped` policy with an isolated
substitute volume. Inspection matched the effective container settings.
The live `magrathea/git` reference check used the existing LOCAL repository
ID and pinned SSH host key and matched its symbolic HEAD and eight exact
refs to the original capture.

A separate process rehearsal paused dispatch and let in-flight descendant
processes finish before the test operation. The dispatcher resumed after
both the successful and failing test operations. On the homelab fixture,
the earlier container then restarted on the retained test volume after
the candidate had published its own ref. Both original repository IDs and
both exact refs were still readable. The active volume awaits an operator
maintenance window.

| Evidence | SHA-256 |
|---|---|
| Stopped candidate configuration comparison | `68063463a43d31621debc3e90e9bdcc2dfe83892d6426cd8daa4a08ca5fb34e0` |
| Isolated homelab rollback and post-rollback Git checks | `2762b4732afcad0eb484ec0a17555968569c45c9ced24a919dc362599e360320` |

```sh
run=$(cat target/ssh-runtime-image-location)
(cd "$run" && sha256sum --check CUTOVER-PREFLIGHT.SHA256SUMS)
```

#### Qualify the bounded-heap SSH candidate

The updated candidate packages the executable from the SSH storage reactor
and includes the timed-out-push diagnostic in the separate workstation
runner. The same `REQ-SSH-SVC-017` story passed directly and in a rootless
container. The rootless reactor also passed the bridge, distinct clone
address, exact permission repair, and interrupted LOCAL creation stories.
It reported five scenarios and 43 steps.

The homelab Docker Engine reconstructed all eleven ordered filesystem
layers and the effective runtime configuration. It verified the exact JAR
digest and ran the production layout with `-Xmx24m` and 196,608 private files
in a networkless, temporary volume as UID/GID `10001:10001`. Validation,
permission repair, and unchanged external symlink target mode passed.

With this candidate, the separate LOCAL HTTP rollout rehearsal matched the
live container settings, retained repository IDs and host-key pin, and
verified the two exact Git refs through replacement and rollback. The
active service kept its original container ID and start time. Activation
on the active volume awaits an operator maintenance window.

| Evidence | SHA-256 or Docker image ID |
|---|---|
| Executable JAR | `026041c33e527343b9828029b879ed3a01ac4c935cb38c684484ad8d455aa6cd` |
| Docker archive | `c5f1796e2c20742a882b974bea5740570399e27768b46806b930e52ba6fce3b1` |
| Homelab Docker image | `sha256:360279d8d8bd63377e5d42855a524c42c48c56e47204e13e9e4ab2a3f68bbe83` |
| Rootless reactor | `603397077a3479ac691dc5ca041dc95995f413c876d54e45c58430cf1b596d29` |
| Homelab heap probe | `99f1a5ab96ba744c6c97958f17d808cef4491f22bc728343814a1c1de378aef8` |
| Homelab replacement and rollback | `dd14749cbdb803a2b490b4744a582f4129f2b8a5f02ee854d02093e575928172` |

The rootless reactor used the candidate tag in
`MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE` and `MAGRATHEA_BRIDGE_TEST_IMAGE`, its
executable digest in `MAGRATHEA_BRIDGE_TEST_JAR_SHA256`, and the installed
Playwright Chromium through `CHROME_BIN`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc012ContainerIT,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqSshSvc017AcceptanceTest,ReqWeb284PackagedIT' \
  -Dspring-boot.repackage.skip=true -Dsurefire.failIfNoSpecifiedTests=false verify
run=$(cat target/ssh-layout-image-location)
(cd "$run" && sha256sum --check SHA256SUMS && sha256sum --check EVIDENCE.SHA256SUMS)
```

#### Qualify the candidate with the mobile Code correction

The updated Linux amd64 candidate combines the mobile Code layout with the
validated SSH fixes. A byte comparison covered 2,273 entries in the
executable and its application modules. The five changes were the frontend
HTML and the removed and added hashes for its CSS and JavaScript bundles.
The Docker archive retains the ten base layers and the effective runtime
configuration. The eleventh layer contains the new executable with UID and
GID 10001. Verification recomputed the digest of every archived layer.

The same immutable image passed 27 Maven projects and six Cucumber scenarios
with 56 steps. These exercised strict native Git over the container bridge,
distinct clone addresses, exact owner-only permissions, bounded heap layout
validation, recovery of an interrupted LOCAL creation, and the browser and
Git cutover from a legacy installation into LOCAL. The separate keyboard,
pointer and native clone evidence uses the same executable digest. [Mobile
clone verification](open-development-web-access.md#keep-the-mobile-clone-control-visible).

The Docker archive passed the deployment rehearsal below. The active
homelab volume still runs its commissioned release while the workspace
import is in progress.

| Evidence | SHA-256 or image ID |
|---|---|
| Executable JAR | `4d4b435b80e2e590ce64d085973a4888a2eac5fdf6f1c30e5816c6b4030bd1ec` |
| Docker archive | `eddd06a31dd57e2f0e834e92384d890b8f5f37b2e3994ead4abf141561631e6d` |
| Image and archive config ID | `sha256:2ceb493b9605aa933cec5dc082976e25de7be685bb91de3b6afdcc5f532e308c` |
| Rootless reactor | `7481be57d5cf71e909065b5cf72817bf1c43d11bb14dec31cb5b5819f0892202` |

```sh
run=$(cat target/mobile-release-candidate-location)
(cd "$run" && sha256sum --check SHA256SUMS && sha256sum --check EVIDENCE.SHA256SUMS)
```

The reactor command used the candidate for the bridge, LOCAL recovery and
historical cutover runtimes. The named `verify.sh` in the evidence directory
records the exact environment and command.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc012ContainerIT,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqSshSvc017AcceptanceTest,ReqWeb284PackagedIT,ReqWeb300PackagedIT' \
  -Dspring-boot.repackage.skip=true -Dsurefire.failIfNoSpecifiedTests=false \
  "-Djava.io.tmpdir=$TMPDIR" verify
```

#### Rehearse the mobile candidate on homelab Docker Engine

Docker Engine 29.1.3 loaded the verified archive as image
`sha256:3941031de29faed5f255b5ed675df34d774c507ca2e8ec011875218a5b00a684`.
Inspection matched all eleven ordered layer digests, the Linux amd64
platform and the effective runtime configuration of the archive. The
engine assigned its own image ID. A stopped replacement used the exact
arguments and container settings of the active installation with an
isolated substitute volume.

On a separate named volume and loopback ports, the candidate served the
exact mobile CSS and JavaScript from its verified executable. LOCAL access,
stable repository IDs, two distinct native SSH clone addresses and the
existing exact commit survived replacement. A strict native clone
verified the commit the candidate added. Rolling back opened both exact
refs from the same trial volume. Docker removed the rehearsal resources.
The active instance kept the same container ID, image and start time. The
live LOCAL control repository retained its original ID, symbolic HEAD and
all eight exact Git refs.

A separate process rehearsal exercised the maintenance procedure against
both the original import monitor and the queued retry worker. Their nested
transfer processes paused dispatch, an in-flight fixture request finished,
and dispatch resumed after both successful and failing maintenance commands.
A read-only observation identified the actual large-transfer dispatcher and
queued retry worker. The active installation awaits the maintenance window.

| Evidence | SHA-256 |
|---|---|
| Stopped replacement settings | `68063463a43d31621debc3e90e9bdcc2dfe83892d6426cd8daa4a08ca5fb34e0` |
| Isolated homelab replacement and rollback | `aafc4864c9bcd280689aab9fbe4efe13e17e47da806136b173fc464bc833f479` |
| Live Git control witness | `c628396483a66d8209090a02d2df00ab7c3217bc36a20677af6bcb5729effdfd` |
| Original monitor and queued retry rehearsal | `8cb3212657601d18fd27c389c22ef8575cf27a2e7e81eeef75a961b330f3d9cd` |

```sh
run=$(cat target/mobile-release-candidate-location)
(cd "$run" && sha256sum --check HOMELAB-SHA256SUMS)
python3 "$run/rehearse-retry-drain.py" "$run/drain-import.py"
```

#### Measure native Git on the isolated large layout

An isolated owner-only homelab volume had one seeded Git commit and
196,608 additional compliant files. Docker Engine 29.1.3 alternated the
active image, the mobile candidate twice, then the active image again. Each
phase warmed both protocol and repository access before timing three Git
ref reads and three expected-absent single-ref pushes. The measured pushes
pointed to the same object already held by the server.

| Median of six operations per image | Active image | Candidate | Reduction |
|---|---:|---:|---:|
| `git ls-remote --refs` | 2.762 s | 2.280 s | 17.44% |
| Single-ref push of an existing object | 2.779 s | 2.535 s | 8.78% |

The candidate kept the compliant witness file's `ctime` in both phases.
A strict SSH mirror verified the final 13 exact refs, symbolic `HEAD` and
commit and passed `git fsck --full --strict --no-dangling`. The rehearsal
removed its containers and volume and verified the active container ID,
image and start time. The measured latencies apply to this fixture. The
live import continues through its serial Git runner.

```sh
bench=$(cat target/homelab-native-transport-benchmark-location)
(cd "$bench" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The sample timings, exact image digests and cleanup result are in
`benchmark.log`, SHA-256
`dee13a67e0423520d167dd849313d586aeadeb0505612f7eb5731c98d463788e`.

#### Validate exact Unix storage modes

The SSH transport's installation layout reads the filesystem UID and full
Unix mode together for each entry without following links. Its private
`EntryMode` value describes one filesystem observation. Startup rejects
special permission bits on files and directories. After a request, the
layout repairs modes that differ and runs a separate complete tree
validation. The installation lock and existing per-entry ownership and
node-type checks govern both passes.

The focused RED opened an installation with an existing `04600` file.
The GREEN refuses that file and an existing `02700` directory, preserves
their modes, and then opens the restored private layout. It also exercises
correction after opening and the refusal of an external symbolic link.
The Java 21 fixture contains 196,608 files and runs with a 24 MiB heap.
The focused scenario passed six steps. The affected reactor passed 112
scenarios and 664 steps in 27 modules. The rootless reactor passed five
scenarios and 44 steps, including native Git through the bridge, the heap
scenario and interrupted LOCAL creation recovery.

On the workstation, six warm samples per executable on the same fixture
gave the following median layout timings. A separate homelab Docker test
used the same Git workload and fixture size as the earlier comparison.

| Measurement | Baseline | Exact-mode candidate |
|---|---:|---:|
| Workstation JVM validation | 1.100 s | 0.393 s |
| Workstation JVM repair and verification | 2.458 s | 0.791 s |
| Homelab native `git ls-remote --refs` | 2.774 s | 1.072 s |
| Homelab native single-ref push of an existing object | 2.752 s | 2.723 s |

The workstation baseline is the earlier mobile candidate. The homelab
baseline is its active image. The candidate's six push samples ranged from
1.030 to 12.477 seconds. The strict SSH mirror recovered all 13 exact refs
and passed `git fsck --full --strict --no-dangling`. The benchmark and the
configuration rehearsal both verified the active instance's ID and start
time. The loaded Docker image is
`sha256:768fd3e9f2a2ed6d73363bab146b5886900c5f0df5febb61df2db30b2cd5b2bd`.
Activation on the active volume remains pending.

```sh
run=$(cat target/ssh-layout-exact-stat-location)
(cd "$run" && sha256sum --check SHA256SUMS && sha256sum --check EVIDENCE.SHA256SUMS)
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc017AcceptanceTest -Dspring-boot.repackage.skip=true \
  -Dsurefire.failIfNoSpecifiedTests=false verify
```

The direct reactor used `-Dtest=$(cat "$run/affected-runners")`. The
container invocation is recorded in `verify-container.sh`. Both used the
GraalVM Java 21 installation and isolated temporary directories.

| Evidence | SHA-256 |
|---|---|
| Executable JAR | `92fee078ed75e4939b0d996298f46043548ce4fb0a956de3481c26154a4d361c` |
| Docker archive | `7a9a08bbdd581b65a4e88ae1adddc095901c053715b12c5530f5aa3c8004829a` |
| Meaningful RED | `ae70747a81c5f7b8dfcf675a05c8af36d71c1b5dc447c033dabfa60d720c13e0` |
| Affected direct reactor | `b1becd5113e0ecbcd500b4df03cb548070e45f7304f4731d5ef035a6f208c2ee` |
| Rootless reactor | `48a2e5bc801828f8b31beb81ef46ea9b07797b251f506d387193ff03b38a1f14` |
| Homelab native benchmark | `771d1793df0ebd87ca745968c0463736d4def0a57effb290d754000d9349734a` |

#### Profile the remaining native push time

A workstation diagnostic copy of the exact-mode executable timed
quarantine setup, admission, promotion, policy completion, cleanup and
post-request storage maintenance. Native Git used pinned loopback SSH
against a private installation with 196,608 fixture files. It checked the
exact ref map after each experiment and verified independent mirror clones
for the timed workloads.

The first existing-object push after starting with an empty JGit cache spent
3.011 seconds in object promotion. A second cold process reproduced it.
Java Flight Recorder recorded 3.001 seconds parked in JGit's
`FileStoreAttributes.getFileStoreAttributes` during a packed-object lookup
inside promotion. After restarting with the generated cache retained, the
first promotion took 5.893 milliseconds. In seven warm pushes of the original
small commit, median Git round trip was 890.616 milliseconds and median
storage maintenance was 816.502 milliseconds.

A follow-up test seeded a complete linear history through native SSH
and alternated four expected-absent refs per depth against objects already
present in that history. Promotion still walks the reachable set.

| Existing history | Reachable objects | Median promotion |
|---|---:|---:|
| 512 commits | 1,536 | 13.474 ms |
| 4,096 commits | 12,288 | 102.555 ms |

The final mirror matched all 20 refs, retained symbolic `HEAD` and passed
`git fsck --full --strict --no-dangling`. The diagnostic timings describe
these local workloads and separate first-use filesystem measurement from
repeated storage and history work. [Promotion implementation](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java).

```sh
probe=$(cat target/ssh-push-phase-probe-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The recorded runs used `run.sh`, `replay-jfr.sh` and `run-history.sh` in
that evidence directory. `jfr print --json --stack-depth 48` extracted
the recorded waits from the cold-push recording.

| Evidence | SHA-256 |
|---|---|
| JVM waits with stack traces | `5ebbc6a22745918914012db492b765e433fc36103ea8f5c8c88b53290e839e75` |
| Native history timings | `b021143a23e336ce00df99bafbcea3392a53e9afceb692e5f3114ba9a0560c2a` |
| Diagnostic summary | `8e89034b855bed8ce681b5f8c30b6059416f1ff17c8e14d95cf846f1c0f7d517` |

#### Qualify the SSH symbolic-ref image and rollback

The exact `REQ-SSH-SVC-018` executable was built into the verified runtime
base without network access. Docker Engine 29.1.3 loaded the separate image
`localhost/magrathea-git:v01-symbolic-refs-0f4f59b6e420` and verified the same
layer list, Java entry point, non-root account and executable bytes. The
homelab image ID is
`sha256:cb16ecd0dbbd45a5c198b5a93f164a773cedb777cd0bf0b09234242d5617bf92`.

A separate owner-only fixture volume started a LOCAL installation over
loopback HTTP and SSH. The current production image created seven READY
repositories through the normal application boundary. Once that fixture was
stopped, it copied the seven staged Git stores from two read-only volumes
after checking the package checksums. The fixture retained its own catalog
UUIDs, LOCAL identity, enrolled key and SSH host identity across all phases.

The candidate, the current image and the candidate again each served the
same 10,288 named refs and seven HEAD object IDs. The candidate matched native
Git for all eight symbolic records, including six non-HEAD links. The current
image served the two symbolic HEAD records during rollback. The underlying
symbolic targets still matched the source ref tables in all three phases.
The candidate also served a native Glaze clone that passed `git fsck --full
--strict --no-dangling`.

In all phases, the API returned the same creation receipts and exact commit
trees. The 221 combined root entries matched native Git by path and object
ID, including the 79 ROCgdb entries across two API pages. Checksums for the
21 pack, index and reverse-index files matched after the final stop. The
rehearsal removed its temporary volume and containers. The active service
retained its original container ID, image and start time. Publication on
that service remains pending the maintenance window.
[Guarded publication with partial LLVM state and interrupted recovery](external-git-import-inventory.md#rehearse-guarded-publication-for-all-seven-packed-archives).

The rootless Podman suite passed all five scenarios and 44 steps covering
the bridge, exact data modes, suffixed repository names and LOCAL recovery.
The bridge suite retains its trusted HTTPS fixture. The homelab rehearsal
used the operator's loopback HTTP posture.

```sh
run=$(cat target/ssh-symbolic-refs-image-location)
(cd "$run" && sha256sum --check SHA256SUMS && sha256sum --check EVIDENCE.SHA256SUMS)
bash "$run/verify-container.sh"
bash "$run/run-homelab-rehearsal.sh" "$run"
```

| Evidence | SHA-256 |
|---|---|
| Executable JAR | `0f4f59b6e4206751e0fad69937099a1b032c9d5de01a0ffb0023231aee439ca8` |
| Docker archive | `23bb2eb3949684abc36c2b86558f5c2b9413a7119b115de0c575d0b91ef33247` |
| Homelab three-phase rehearsal | `4cf13cc75a9a5db4851476e706bc91f0893f751574d5ff800ef832931076d68f` |
| Qualification receipt | `039a2cb6445af60d61ccd531d8697aa257664c788666957603afd8cff855fec5` |
| Rootless reactor | `623b27e3780c87ccb7ca51bc46c6ea3a27960894e65ee8c28a58667865c97b92` |

## Qualify the catalog pagination candidate against the release checks

Candidate `localhost/magrathea-git:v01-catalog-pages-76b3b8f49ebe` passed
97 scenarios and 480 steps in the 27-module affected reactor. The run
used Java 21, packaged Chromium, native Git and rootless Podman. The
direct LOCAL sign-in and no-login pagination tests used the exact JAR
embedded in the image. The production-image tests exercised the LOCAL
interrupted-creation recovery, the migration and historical cutover, and
the no-login bridge restart. The packaged assertions checked the same
administrator and enrolled SSH key, exact Git refs and pinned browser
snapshots, memory-only browser credentials, and retained creation after
restart. The reactor also covered all 87 DDD architecture scenarios,
strict storage permissions, suffixed repository names and symbolic refs.

On a fresh homelab volume, the exact image served the 149 available
archives and all 96 `synapse-linux` repository entries across two pages.
The native Git SSH comparison matched 14,183 named refs. A separate
stopped candidate used the active Docker command, loopback HTTP on 8082,
Git SSH on 2224, host networking and the same restart policy with its
own empty substitute volume. Inspection confirmed that the candidate
stayed stopped. Both rehearsals removed their temporary resources and
verified the active container identity and start time.
[Archive rehearsal](external-git-import-inventory.md#browse-the-complete-catalog-on-the-pagination-candidate).

The exact Docker archive restored into an empty rootless Podman store.
The independent archive inspection and the restored image matched all
11 ordered layer digests, the effective runtime settings and the embedded
JAR. The Podman image and the image loaded on the homelab matched those
layers and runtime settings. The local security probe rejected seven
unsafe startup configurations before HTTP was served. Its fixture
TLS 1.3 control admitted only the expected LOCAL credential exchange
and authorized catalog read.

The second 27-module reactor passed 53 scenarios and 630 steps on the
same JAR. It covered LOCAL authentication and recovery, startup denial,
legacy Group migration and historical admission, offline SSH enrollment,
the no-login launcher, and conflicting sibling claims in SQLite DELETE
and WAL modes. Asciidoctor rendered all 17 ARC42 documents after the
glossary table delimiters were corrected. Structurizr exported C4 JSON.

The two reactor commands selected their recorded suite lists with
Java 21 and `CHROME_BIN`. The image reactor also set
`MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE`, `MAGRATHEA_HISTORICAL_CUTOVER_TEST_IMAGE`,
`MAGRATHEA_BRIDGE_TEST_IMAGE` and `MAGRATHEA_BRIDGE_TEST_JAR_SHA256`.
The archived wrappers retain the exact environment. Both invoked
`./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am "-Dtest=$runners" -Dspring-boot.repackage.skip=true -Dsurefire.failIfNoSpecifiedTests=false "-Djava.io.tmpdir=$TMPDIR" verify`.

| Evidence | SHA-256 or Docker image ID |
| --- | --- |
| Executable JAR | `76b3b8f49ebe0340a894df9beba2e75d1422457b68d775ce13a5441c1f0325c5` |
| Docker archive | `6e9a78b0b0af4cdd03b6490ab2132a720516b3fbebd42212d7eddf4ef66491b1` |
| Homelab Docker image | `sha256:d2ca2d0cc7d8b00ed34fd7f5fe88d8ca4c00383f9b18147f3744fd4b90287329` |
| Affected release reactor | `fe6671fd54d16b0d0ef3ec3bffd9cd82e8479d1f48abeac6ee13f51fe49d1750` |
| Authentication, migration and launcher reactor | `3f68e1c575dbea05110e93e81fbdf362560241e1ae6a6094ce027462b2c5d285` |
| Independent archive verification | `e104f8ddce4ec91d8421c339fbde1e0bd5afc41659efc2acfb000b643799b2bd` |
| Image security startup | `ef232797ee2ab0a8df7ac00993a0931f7221004a583b5e3c2ded1a0364555a82` |
| Stopped replacement settings | `68063463a43d31621debc3e90e9bdcc2dfe83892d6426cd8daa4a08ca5fb34e0` |

The qualification is for the candidate. The active rollout and full
153-archive import are open. Publication of the seven packed archives
requires the maintenance boundary and a fresh ref comparison. Archive
004 has since been recovered with its original refs and staged in its
own volume. A later isolated trial served 151 archives, including 150
with its original detached HEAD and its verified complete history.
Archives 097 and 147 await the decision about their publication refs.
[Detached archive trial](external-git-import-inventory.md#rehearse-archive-150-with-its-original-detached-head).
[Live import and recovery limits](external-git-import-inventory.md#browse-the-complete-catalog-on-the-pagination-candidate).

```sh
run=$(cat target/v01-catalog-release-gates-location)
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
git diff --check
```

## Qualify the hosted shallow archive candidate

The `localhost/magrathea-git:v01-hosted-shallow-ac6d3c82b553` candidate
served archive 150 with its original shallow boundary and retained
detached HEAD. The affected reactor passed 133 scenarios and 844 steps
across 27 modules, including the LOCAL browser, historical migration,
SSH, no-login catalog and all 87 DDD scenarios. The isolated homelab
matrix verified 151 archives with native Git and HTTP, including 150's
original shallow graph both before and after restart.
[Hosted shallow evidence](external-git-import-inventory.md#preserve-the-original-shallow-boundary-for-archive-150).

An empty rootless Podman store verified a reload of the checksummed
Docker archive. It matched all 11 ordered layers, the runtime
configuration and the candidate JAR. The laboratory verified the
replacement settings on a stopped container with a separate volume.
The image is staged pending active deployment.

| Artifact | SHA-256 or image ID |
| --- | --- |
| Executable JAR | `ac6d3c82b553fbde71e3cac5f200ca8e620d6d4b703b8f4639efa2f02f830994` |
| Docker archive | `08c0014d814a526d97ecb89e4e6f78ff2803321a634fcdb7ac29717e4ec05870` |
| Homelab image | `sha256:1b86b5f628d4225ed29e9fc874537e24d4ba580e31bc066539e7a447f4850fad` |
| Isolated 151-archive matrix | `3f49057108eb293d9a198748669362179c61dd44b9b13d9a79ce5e37e7bdd759` |

The same image later served all 153 catalog entries with the original
unborn references of archives 097 and 147. The no-login browser opened
the exact archived commits. Native Git v2 fetched the two complete shallow
snapshots by exact commit ID after the missing payload objects for 147
were recovered. The rollout and the choice of ordinary clone refs remain
open. [Full archive matrix and snapshot recovery](external-git-import-inventory.md#rehearse-all-153-archives-with-the-original-unborn-references).

The current image also passed guarded publication and interrupted replay
for the seven packed imports and the four recovered sources in separate
installations. The previous runtime retained every tested store on
rollback. The native shallow operations for 097, 147 and 150 require
the current image. [Publication and rollback evidence](external-git-import-inventory.md#qualify-guarded-publication-of-the-eleven-staged-archives).

An isolated homelab trial restored the complete pre-publication snapshot to
a separate volume and started the previous image. The original catalog
receipts, repository identity and two existing commits survived. The
published fixture also reopened independently with the candidate image.
This cold rollback applies before reopening writes. [Restore evidence and
measured capacity](stopped-installation-restore.md#restore-the-pre-publication-volume-on-the-previous-image).

The live preflight confirmed 150 existing stable catalog UUIDs and three
vacant import names under admitted Groups. Eight pending transfers retain
existing destination UUIDs. The remaining three need catalog creation.
[Catalog and Git preflight](external-git-import-inventory.md#verify-catalog-destinations-before-live-publication).

The development laptop now runs the 153-archive copy on a separate
rootless Podman volume in the loopback no-login posture. The owner-only
storage candidate has replaced the original container on that volume.
[Development replacement and verification](external-git-import-inventory.md#replace-the-development-runtime-on-the-retained-volume).

### Qualify the owner-only storage candidate on the homelab

Docker loaded `localhost/magrathea-git:v01-ssh-storage-walk-a7f08411d63f`
with image ID
`sha256:9f7896ab6384fe28545b5ba89ddea80b3433bb3150386f54946c2faff242df91`.
The archive digest, all 11 ordered filesystem layers, runtime configuration
and embedded JAR matched the verified local package. The active application
kept its container ID, image and start time. [Local reactor and latency evidence](repository-first-push.md#reduce-metadata-reads-during-the-owner-only-tree-check).

While the native transfer workers were running on 2026-11-30, the
networkless read-only probe found 20 mode differences under the LLVM
store. A second scan eight seconds later found 12 of those same entries.
Ten loose Git objects had mode `0444` and two hosted Git metadata files
had mode `0644`. All 12 belonged to UID and GID 10001. Separate full
validation attempts on the previous and new candidates refused the
observed modes. This observation measures live admission during transfer.
The stopped volume's final mode state and homelab latency still require
verification.

The read-only Git preflight matched all 205 observed LLVM refs against
the staged map and found zero refs in the other six pending packed
destinations. A subsequent native snapshot captured 206 matching refs
for the isolated publication fixture. The new candidate completed both
isolated publication rehearsals on Docker Engine 29.1.3. The seven-pack
trial matched 10,288 named refs, preserved 17 pre-existing object or
configuration files, and recovered from interrupted publication. The
candidate served the four recovered sources through native SSH and
loopback HTTP before the cold rollback trial and again on replay, with
six named refs and the original shallow boundaries. All trial volumes
were removed.

Before taking the pre-publication backup, drain transfers under the
maintenance boundary and repeat the owner-only check. Apply any approved
mode-only repair on a verified disposable restore or working copy. Keep
the original backup and compare file bytes, owners and modes before
opening the listener. [Stopped restore permission rehearsal](stopped-installation-restore.md#verify-permission-repair-on-the-restored-copy).

After cleanup the Docker filesystem had 170,312,601,600 available
bytes. The live volume allocated 69,838,233,600 bytes. Using the
previous measurement of 17,445,470,208 bytes for the staged packs,
two full volume copies plus those packs were estimated at
157,121,937,408 bytes, leaving 13,190,664,192 bytes of observed
headroom. Recheck this estimate at the maintenance window.

| Evidence | SHA-256 |
| --- | --- |
| Candidate Docker load and layer verification | `a50bf6c1c2c81057287f2110c3cc96e6f408692c63c5ae966f648be34227afd9` |
| Live read-only mode observations | `1fa1c809bd42871fba358113875c45715dc979557c2c79f301a0a17052857091` |
| Read-only validation results | `0e8cde8b638881e4de3bde250f0acf08349916fab062d8ec5db6cacef65a36c1` |
| Captured LLVM fixture | `83bf06d64459efb07fb726e61d2351e5e05ffb56b4797307539e6d189e4ed07f` |
| Seven-source publication and replay | `7a445f68a8aa4a0781630c7c9e3ce88590adbe62e52491fbb637272d81b6c607` |
| Four-source publication, cold restore and mode checks | `fe95e788a84e612802fbde7514a2ef815d64b66ed03e5df87d079274f20bd4fe` |

```sh
probe=$(cat target/homelab-ssh-storage-walk-location)
bash "$probe/run-owner-modes.sh" "$probe"
bash "$probe/run-readonly-admission.sh" "$probe"
bash "$probe/seven/run-homelab-rehearsal.sh" "$probe/seven"
bash "$probe/run-stopped-restore.sh" "$probe"
bash "$probe/read-capacity.sh" "$probe"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

The follow-up rehearsal published all 11 archives on a single named
working copy. It verified rollback by starting the previous image on
the retained stopped source. The later capacity observation estimated
88.1 GB for the working copy and staged packs, with 81.3 GB of
observed headroom. [Retained-source evidence](stopped-installation-restore.md#retain-the-stopped-source-during-a-new-volume-cutover).

A subsequent read-only check matched the candidate executable and
verified all files listed by the five actual staging manifests. Its
capacity estimate includes the full staging footprint and one copy of
the active volume. [Staged input check](stopped-installation-restore.md#recheck-the-staged-inputs-before-maintenance).

The authorized 2026-12-01 live attempt retained the original installation
and stopped before the archive publication phase. The working volume
remained partial. The original container returned to service for LOCAL
browser access and SSH key authentication. A native Git read timed out.
[Maintenance record](stopped-installation-restore.md#record-the-2026-12-01-live-publication-attempt).

Native Git audited all 142 previously transferred archives on the
active volume. The recovery of three original aliases brings the
working-copy reconciliation to 64 archives, 57 symbolic aliases
and 34 detached HEADs. All 3,895 named ref object IDs matched.
The updated isolated fixture passed native Git verification, replay
and drift refusal. [Source recovery and rehearsal](external-git-import-inventory.md#recover-the-three-package-source-aliases).

The read-only archive publication check compares stable catalog identities
and receipts with all 153 native Git stores. The pre-publication homelab
observation confirmed 78 exact entries and quantified the remaining
metadata, publication and catalog work.
[Publication criteria and observation](external-git-import-inventory.md#verify-publication-of-the-complete-archive-collection).

On 2026-12-02 the candidate completed all 153 archive publications on
the new working volume. Native storage, Chromium and pinned SSH checks
passed before activation and on the active runtime. The retained original
stayed stopped after the source fingerprint matched at cutover.
[Live publication evidence](stopped-installation-restore.md#activate-the-verified-working-volume).

## Release limits

The fixture qualifies the integrated historical cutover journey on loopback.
The isolated homelab rehearsal qualifies the three observed hosted
installations within the bounds above. The earlier candidate also qualifies
the copied historical import through the LOCAL browser and native Git. The
populated repository from this rehearsal and another from the predecessor
installation have separately
verified native Git bundles. The live loopback archive publication is
`implemented-and-validated` for all 153 archives. ADR-0017 remains partial
and the first graphical release remains planned on the wider criteria it
defines. [Historical archive evidence](external-git-import-inventory.md#archive-the-populated-historical-git-stores-on-the-homelab).

[Canonical Story BDD](../../src/test/resources/features/vanilla-graphical-web.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb300PackagedIT.java) · [Packaged legacy fixture and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLegacyGroupMigrationSteps.java) · [Runtime and CLI harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedLocalRecoverySteps.java) · [Backup hash oracle](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedBackupRehearsalSteps.java) · [Release decision](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) · [C4 runtime model](../c4/workspace.dsl).
