# Inventory staged Git bundles before repository import

The installation operator can inventory one external Git artifact with the
packaged executable. Use an absolute path to a regular staged bundle file.

```sh
git -C /absolute/path/to/source bundle create /absolute/path/to/staging/repository.bundle --all
git -C /absolute/path/to/source symbolic-ref -q HEAD
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  git-import inspect-bundle --bundle /absolute/path/to/staging/repository.bundle
```

The UTF-8 JSON report contains `bundleBytes`, `objectFormat`, `history` and `refs`.
Each entry keeps the exact native name and direct object ID. The `kind` field
distinguishes `BRANCH`, `TAG`, `HEAD` and `OTHER`. An annotated tag keeps its tag
object ID. A bundle's `HEAD` entry records an object ID. Capture the original
symbolic target separately from the source repository, especially when more than
one branch has the same tip.

| History status | Native header evidence |
| --- | --- |
| `STANDALONE_HEADER` | Native verification accepts the unfiltered header against an empty scratch repository. |
| `FILTERED_HEADER` | Native verification reports a filter that can omit payload objects. |
| `PREREQUISITES_UNVERIFIED` | Native verification reports missing prerequisite commits in the empty scratch repository. |

An inventory can report SHA-1 and SHA-256 sources. Hosted format eligibility
and destination identity are decided by the eventual import operation. Transfer
size measures the bundle file. Full payload validation uses native Git in a
separate freshly created bare mirror.

```sh
git clone --mirror -- /absolute/path/to/staging/repository.bundle /absolute/path/to/inspection.git
git --git-dir=/absolute/path/to/inspection.git fsck --full --strict
```

Namespace Catalog retains destination identity, admission and grants. The
command operates on the staged file and an empty private scratch repository.
Git subprocesses have a bounded deadline and output budget. Inventory accepts
up to 10,000 advertised entries and up to 2 MiB of native output per process.
A malformed file, unsupported native output, exceeded limit or non-regular
input produces a bounded diagnostic and exit status 4. Invalid arguments
produce status 2. Exit status 0 means a header inventory was produced. Review
its history status and complete payload validation before using the staged data.

## Capture a native Git source

Use the packaged `capture-source` command with the exact local worktree or
bare repository root, a new bundle path, and an existing verification
scratch directory. The output and verification directories must be outside
the source's Git metadata, including a linked worktree's common Git directory.
Keep the original JSON receipt at a new path for optional default restoration.

```sh
java -jar "$JAR" git-import capture-source --source "$SOURCE" \
  --bundle "$NEW_BUNDLE" --scratch-dir "$SCRATCH" > "$CAPTURE_RECEIPT"
```

Git records the full direct ref map and the native `HEAD` posture, creates a
standalone `--single-worktree --all` bundle in a private directory beside the
output, and uses the same payload verifier as `verify-bundle`. The executable
compares the advertised ref map with the initial source observation and reads
the source again before publication. Only a matching, fully verified bundle is linked
into the new filename. Publication uses a same-filesystem hard link that
fails if the target already exists. The output filesystem must support hard
links and have room for the staged bundle. The verification filesystem must
have room for the temporary pack and index. The native commands share a
five-minute deadline.

The UTF-8 receipt contains `sourceHead` and `payload`. The head record retains
the immediate `symbolicRef` and the resolved commit `objectId`. For a detached
source, `symbolicRef` is null. For an unborn symbolic head, the object ID is
null and the bundle can still capture other existing refs. The `payload`
contains `inventory`, `bundleSha256` and `advertisedObjectsChecked`. Use that
digest when planning or entering the bundle in a transfer manifest. Capture
can verify SHA-1 and SHA-256 sources. The current VANILLA transfer planner
admits SHA-1.

Exit `0` reports a published capture. Invalid command arguments exit `2`.
An unavailable source, existing output, changed ref or HEAD, metadata alias,
or a failed verification exits `4` with a bounded diagnostic. The command
observes the source through Git and cleans the private capture and verification
directories before returning.

The first packaged RED reproduced the absent command in seven cases. The
initial GREEN passed 25 scenarios and 176 reported steps, including the
existing inventory and payload verification regressions. The source
mutation fixture switches `HEAD` between branches with the same object ID
while native Git writes the bundle lock file. The comparison detects the
changed symbolic target before publication.

A separate probe exposed an unguarded output selection. The old build could
publish a bundle over the initially absent `.git/packed-refs` path in an
isolated fixture, and native ref reading then failed. The revised adapter
resolves both native metadata directories before staging and refuses output
or verification scratch under either. A direct verification of the revised
adapter refused both the direct source and linked-worktree metadata targets
and retained native ref reads.

The same executable captured a repository containing a 128 MiB blob on the
host and in the rootless runtime image. The container mounted the source
read-only and used Git 2.53.0 with no network. An independent native mirror
and strict `fsck` verified both resulting bundles. Their six advertised refs,
immediate symbolic alias and complete reachable object sets agreed with the
source. The host receipt verified 134,259,660 bytes and the image receipt
verified 134,259,638 bytes. Each receipt carries the SHA-256 of its artifact.
The same runtime image passes the no-login HTTPS and SSH bridge and the LOCAL
browser recovery journeys.

### Capture the selected worktree

The Git Repository Service's native capture adapter uses the selected
worktree's `HEAD` and the shared named refs as the publication boundary.
`REQ-GIT-IMPORT-012` now exercises a source with a separate detached linked
worktree. The packaged RED uses the previous executable and refuses to
publish because native `--all` includes the other worktree's `HEAD`. The
focused GREEN publishes the selected source's exact refs and digest, passes
independent bundle verification, and preserves both worktrees' HEADs and the
private scratch cleanup. `--single-worktree` selects the same HEAD scope as
the adapter's before-and-after ref snapshots.

The source capture probe for archive 053 also reproduced a separate mapping
failure under the existing two-GiB native address-space limit. The source
used a pack that the default Git read configuration could not map. Capture
now reuses the payload verifier's 16 MiB packed read window and 256 MiB
packed read limit within the existing process and command budgets. The
same native source produced the exact 137 named refs and symbolic HEAD with
those bounds. Git Repository Service still owns the source ref selection,
verification and atomic publication through its capture port.

The linked-worktree RED was 10 passed and one failed. The linked-worktree
GREEN passed all 11 scenarios, and the import reactor with that change
passed all 49 scenarios. After applying the reusable packed read bounds,
the affected final reactor passed all 39 inventory, verification, planning
and capture scenarios. The official Gherkin parser reports 49 cases in the
import feature and 700 concrete cases in the complete inventory.

The final packaged operator command captured archive 053 directly from the
current `synapse-lie` worktree. Native source observations before and after
capture matched byte for byte. The independently read bundle header matches
all 137 named refs and symbolic `HEAD`, and the reported SHA-256 matches the
published bundle bytes. Verification scratch was empty on return.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqGitImport012And013PackagedIT -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqGitImport*PackagedIT' -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT,ReqGitImport007PackagedIT,ReqGitImport012And013PackagedIT \
  -Dsurefire.failIfNoSpecifiedTests=false verify
probe=$(cat target/homelab-retry-packed-stage-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Final JVM executable | `e657764a7172080993ad0698b4de4612fcdec4ad67f99916ed05f6ef15e398d2` |
| Final affected reactor | `6bd0d50675a08bc031b591dad841e5e6f74da12fe1a2532956b9d6ef0f729091` |
| Actual source capture receipt | `87246c8bb1499bfd93c066d4b3a4dbbd0842436fdc123b1ce86b34ff39cd8a16` |

```sh
run=$(cat target/bundle-source-capture-location)
bash "$run/verify.sh" red ReqGitImport012And013PackagedIT
bash "$run/verify.sh" focused ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT,ReqGitImport012And013PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
bash "$run/verify.sh" protected-final "$(cat "$run/final-runners")"
bash "$run/source-capture-image.sh"
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
git diff --check
```

The Maven wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and isolated loopback fixtures. The container probe builds the production Dockerfile's runtime stage with the exact protected executable.

The broader regression before the metadata guard passed 156 scenarios and
939 steps across 18 runners and 27 projects. It included native single and
manifest transfers, the no-login browser, LOCAL recovery, catalog contention
and the historical cutover rehearsal.

The final protected reactor passed 136 scenarios and 737 steps across eight
runners and 27 projects. The ten capture scenarios include a same-tip alias
chain, a commit reachable only through detached HEAD, an unborn symbolic
HEAD, a bare SHA-256 repository, both metadata targets, and a competing output
created during native pack generation. All 17 ARC42 documents rendered, the
C4 workspace exported to JSON and whitespace validation passed.

| Source capture evidence | SHA-256 |
| --- | --- |
| Command absent, `red.log` | `23f5ba3bf784a2bb6d7230b0943a6936ed5d7e29be5ce937e75948b8eb5699f8` |
| Initial focused verification, `focused.log` | `c1a0d5d4b27ca4dd1ac9661de2a18139436b634a32f20e731f7097681002f25d` |
| Broader regression before the metadata guard, `affected.log` | `e72771534cfe00bfcdbe0aa85cdab7051026c9931b7c692027e2193cbbc19dfe` |
| Final protected reactor, `protected-final.log` | `b200a189511616a5f6f2ff945b64de00d5bea56fd2be77f3bfe66a52c723cb6d` |
| Metadata selection probe, `metadata-packed-probe.log` | `572ac528d1ea56dda8b8c00b9582225af940685ee43e9d0944a7474be24451d1` |
| Native ref read after the old probe, `metadata-native-refusal.log` | `8c36ee557e5b2461b070c9186bd94616a5d91a5b47d4fa5be9e9f9cfe4e789ac` |
| Direct guard check, `guard-proof.log` | `6cbb4aef2e6edfe6f61ab23ae0335daadf1912d3dcc669cb029ca0b0bbc2fb9b` |
| Read-only host and image capture, `source-capture-image.log` | `425666bb937e98436ceb37a1d7d76d3f4289295e3999d2564a4dfc1a40725c6d` |
| Offline image build, `image-build.log` | `34dfa51be6f0869342aad1f218a2d6f0b31456242a0714105dd3733fd824fcbd` |
| No-login image bridge, `image-open.log` | `92f7cce6318ac9c161ab53c473c925dacfef0a4c48356eeda4b2a332067dee38` |
| LOCAL browser image, `image-local.log` | `6f17852f217b915814119e9ef9ec8d4e27712fdaf89006086522cf8292fcdd84` |
| Executable JAR | `b5746722d2d5b63d2d74dd615d03c9b13d4366ee2a0c3cecbe5ca52a964942d5` |
| OCI image ID | `e0fab180c58ddd75e0492086377b3f2ea39c464522115204709476e0cc7a6986` |

[Source capture stories](../../src/test/resources/features/git-import-inventory.feature) · [Capture port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GitBundleSourceCapture.java) · [Native capture adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeGitBundleSourceCapture.java).

## Verify a standalone payload

Run the packaged verification command against the staged standalone file and
an existing scratch directory on a filesystem with at least twice the input
size available. Keep the bundle unchanged for the duration of verification.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  git-import verify-bundle --bundle /absolute/path/to/staging/repository.bundle \
  --scratch-dir /absolute/path/to/verification-scratch
```

Git prepares an empty repository of the advertised object format in a private
child directory. `git bundle unbundle` indexes the payload. Native `cat-file`
checks each distinct advertised OID and requires commit type for branch and
`HEAD` entries. Outside the single possible `HEAD` advertisement, each name
must be a fully qualified `refs/...` name. All advertised names must be unique.
Native Git prepares an `update-ref --stdin -z` transaction over the direct refs
and aborts it in scratch. This checks their syntax and whether they can be
created together in a fresh Git ref namespace. Native
`git fsck --full --strict --no-dangling` verifies the complete stored object
graph. The successful UTF-8 response contains the original
`inventory`, `bundleSha256` and `advertisedObjectsChecked`. The latter counts
distinct advertised OIDs with native existence and type evidence. The SHA-256
identifies the exact verified transfer file.

The command removes disposable pack and index files before emitting an outcome.
The selected scratch filesystem bounds the maximum size of each native pack
or index file to half of its usable space before indexing. The operation has a
five-minute deadline. Filtered, incremental, corrupt, changed or unavailable
input, unusable advertised refs, and exceeded work or space limits yield a
bounded diagnostic and exit status 4. Exit status 2 means invalid arguments.
Destination admission and any publication remain separate operations.

`REQ-GIT-IMPORT-004/005` exercise SHA-1 and SHA-256 verification, a truncated
pack with a native-readable header, a valid pack whose header advertises an
absent OID, and incomplete bundles with filters or prerequisites. Each case
checks the scratch directory and the original bundle and source refs.

A separate native check demonstrated why both Git operations are required.
`git bundle unbundle` and strict `fsck` succeeded with a valid pack whose
header advertised an absent object. Native `cat-file` returned `missing` for
that exact OID, and the packaged command refused the receipt.

### Executable payload evidence

The initial packaged run failed all six payload cases because `verify-bundle`
was absent. The final focused run passed 11 inventory and payload scenarios
and 78 reported steps. A distinct native bundle containing a 128 MiB source
blob measured 134,259,558 bytes. The executable matched five advertised ref
entries and three distinct OIDs, preserved the exact file digest and retained
the unrelated file already present in the operator-selected scratch parent.

The same JAR ran in the production Dockerfile stage under rootless Podman
with Git 2.53.0 and networking disabled. Its large-bundle output matched the
host report byte for byte. The container refused a truncated pack, kept the
input filesystem read-only and cleaned the selected writable scratch directory.

The affected reactor passed 154 scenarios and 1,239 steps across 35 runners
and 27 Maven projects. It includes native Git patch equivalence and history
queries, the no-login browser and the historical graphical cutover. All 17
ARC42 documents rendered, the C4 view exported to JSON and `git diff --check`
passed.

```sh
run=$(cat target/git-import-payload-location)
bash "$run/verify.sh" red ReqGitImport004And005PackagedIT
bash "$run/verify.sh" focused ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
jdk="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin/java"
jar="$PWD/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar"
bash "$run/large-payload-probe.sh" "$run" "$jdk" "$jar"
bash "$run/container-payload-probe.sh" "$run"
git diff --check
```

| Payload evidence | SHA-256 |
| --- | --- |
| Absent command, `red.log` | `414f81718e019c60c98b7ba2ad70a5cf76460dcec1c823a4bf30291a5b8e09d2` |
| Focused verification, `focused.log` | `1da7a102a6cec9abe3befe75dfc84438fddc4611f172ef4304bcb6ce5b1c1a4f` |
| Affected reactor, `affected.log` | `842e9c63a257a273346c64d9d2c898849f8c91cce7a1c6df59fe59a94ee2c3fb` |
| Large-payload probe, `large-payload-probe.log` | `35f9059cae53228d27bba6c3356fdee1bb7d84e3a78f7d567045380242a9ec0b` |
| Container probe, `container-payload-probe.log` | `63a4ae135bb98a09ca0f44ffc38bba361d2046713909962e5bbdf6c592715132` |
| Executable JAR | `3f83962d2acfe6bf05dedbdf5a5201681cac612bd1c52ffd476e636d34555012` |
| OCI image ID | `541ead6eb9d41b9830cdce4a924b9a363c58e345001e5cd0eccad7eac3819325` |

[Packaged payload runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGitImport004And005PackagedIT.java) · [Payload CLI adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GitImportBundleVerificationCommand.java) · [Native process adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java).

### Validate advertised refs before import

Native `git bundle verify` and `list-heads` can accept a readable header that
names an unusable ref. In an independent probe, a native mirror skipped an
invalid ref while reporting success, and a duplicate branch made the mirror
clone fail. The original packaged payload verifier issued a receipt in both
cases. Its inventory and payload commands also reported `release/étape` as
`release/?tape` under `LC_ALL=C`.

The packaged RED reproduced five false receipts for an invalid full ref, a
duplicate branch, two `HEAD` entries, a conflicting ref prefix and an
unqualified `ORIG_HEAD` advertisement. The sixth failure showed the Unicode
name change. In each of the five invalid-ref cases the header-only inventory
still matched native `list-heads` exactly. The corrected run passed 18
scenarios and 127 reported steps. It includes valid reftable branches with
nested and Unicode names, SHA-256 payloads, and a native HEAD-only bundle.
The CLI emits UTF-8 JSON directly in both modes, including under the C locale.

An independent probe verified 10,000 exact advertised entries and refused
10,001 without a receipt. Another probe verified a 134,259,594-byte bundle
with native Unicode branch and annotated tag names. The rootless runtime
image with Git 2.53.0 issued the same receipt byte for byte with no network
and a read-only source mount. It refused four malformed headers, preserved
the source file digests and kept the unrelated file in the scratch parent.
The same image also passes the packaged LOCAL browser recovery and the
no-login HTTPS and SSH bridge journeys after container replacement.

```sh
run=$(cat target/bundle-ref-verification-location)
bash "$run/verify.sh" red-native-refs ReqGitImport004And005PackagedIT
bash "$run/verify.sh" focused ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
bash "$run/native-and-image.sh"
bash "$run/ref-ceiling.sh"
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
git diff --check
```

The Maven wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` on Java 21. The native probe builds the production Dockerfile's final stage with the exact affected executable.

The affected reactor passed 175 scenarios and 1,399 reported steps across
40 acceptance runners and 27 Maven projects. It includes the resumed native
SSH import, no-login browser, catalog migration and historical cutover
rehearsals. The 17 ARC42 documents rendered, the C4 workspace exported to
JSON and `git diff --check` passed.

| Payload ref evidence | SHA-256 |
| --- | --- |
| Packaged RED, `red-native-refs.log` | `ae3b85cb3026a342ed9e62a3af1bd1edac017fc334e36031197455be151941b4` |
| Focused verification, `focused.log` | `0f08c7a05d42ae98884575e42b259d9b59ce91e123b8d8f9489a3292e6220073` |
| Affected reactor, `affected.log` | `c9ed3ccbec311cc5de4e040777a4ad7be035510548552d994926cdf1ae275896` |
| Host and image native payload, `native-image.log` | `3007dfba5a7742f5511653a62476f0e8d62c5b7cb8b0e6de182aa5fd9393267f` |
| Ref count boundary, `ref-ceiling.log` | `1b0b3d7c8cdc426b5246c0e1e5495a9273c0e5a5fbc4dd4d86adb9242be7248e` |
| Offline image build, `image-build.log` | `c246edb929d2806052c18dc81b0692538fb0078e01c63151fb35c2cd3db945ae` |
| LOCAL browser image, `image-local.log` | `2e1f793dc6178d4ab3e76c1263e054d14ad7f6778bdd07a9fee679d07c7ab781` |
| No-login image bridge, `image-open.log` | `7e71b80b214cd4468f23c31d8212dd22900a52dfb9e493faec3720bd7557481a` |
| Executable JAR | `6e7410a13bf9508d7abbd58d666c50fe9716d1b8b6e00c99b504d8d4599fc80a` |
| OCI image ID | `7bc2f4372a04fb9a3d69686c55d769ce74993fc8c59aee66497927cf36000056` |

[Canonical stories](../../src/test/resources/features/git-import-inventory.feature) · [Native validation adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeGitBundleInspection.java) · [Packaged evidence](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedGitBundleInventorySteps.java).

## Transfer a verified bundle to a new VANILLA repository

`REQ-GIT-IMPORT-006` exercises an external source in the packaged no-login
development posture with a SHA-1 bundle and an original symbolic default.
Use `capture-source` to record the source's symbolic `HEAD` and build the
bundle. Keep the capture receipt and stage the bundle with a native bare mirror.
Create the empty VANILLA destination through the development catalog and use
its advertised SSH URL with the enrolled operator key.

Each SSH command creates one exact ref. For example, `REF` below is an
advertised source ref and `SSH_URL` is the destination's advertised address.

```sh
git clone --mirror -- /absolute/path/to/staging/repository.bundle /absolute/path/to/staging/source.git
git ls-remote --refs "$SSH_URL"
REF=refs/heads/release/stable
OID=$(git -C /absolute/path/to/staging/source.git show-ref --verify --hash "$REF")
git -C /absolute/path/to/staging/source.git push --force-with-lease="$REF:" "$SSH_URL" "$OID:$REF"
```

The empty expected value in the lease requires the destination ref to be
absent. The operator command below follows the same procedure for every
missing ref. Each ref commits independently. The packaged transport refuses a
multi-ref mirror push before publishing refs or promoting its objects.

The operator command can restore the captured default as part of the transfer.
For a manual transfer, use **Branches → Settings → Default branch** to select
the recorded source branch at its exact imported tip. Native `git ls-remote
--symref` and a fresh mirror clone can compare the symbolic default, direct
refs and reachable object IDs. The import assertion compares the annotation
object's own OID and the notes ref as well as the branches.

The packaged scenario starts with a separate native source, stops after the
first ref, and resumes in a new process with the same installation, UUID and
SSH identity. An expected-absent lease protects the existing tip. The final
browser opens the exact source README and default commit without a bearer,
and the catalog replays the original creation receipt. The source bundle and
private Governance Git ref set retain their original values.

The first executable run passed with an isolated 16 MiB source blob. The
focused run repeated the path with a 128 MiB blob and passed one scenario and
12 reported steps. That initial acceptance exercise validated the composition
of existing production paths and documented the manual operator procedure.

A separate native oracle reopened the affected fixture after the packaged
process stopped. It ran strict `fsck` on the original source, the actual hosted
repository addressed by the catalog UUID and the fresh SSH mirror. All three
had the same `refs/heads/release/stable` symbolic `HEAD`, four direct refs and
14 reachable objects. The staged bundle measured 134,260,131 bytes.

The affected reactor passed 157 scenarios and 1,273 steps across 38 runners
and 27 Maven projects. It includes native SSH and default-branch regressions,
the complete bundle checks and the historical graphical cutover. All 17 ARC42
documents rendered, the C4 runtime view exported to JSON and `git diff --check`
passed.

```sh
run=$(cat target/git-import-ssh-location)
bash "$run/verify.sh" preliminary ReqGitImport006PackagedIT
bash "$run/verify.sh" focused ReqGitImport006PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
bash "$run/native-transfer-oracle.sh" "$run"
git diff --check
```

The wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` using separate Java and browser scratch directories. The transfer uses Java 21, native Git 2.56.1 and Chromium 151 on loopback.

| Transfer evidence | SHA-256 |
| --- | --- |
| First packaged result, `preliminary.log` | `17eb7d0e36a8c4ca92b0fb0c2783c4c7cd85590bb1675b749303a8328448cae0` |
| 128 MiB focused run, `focused.log` | `77915747793b27ea873d95dd756800c1ce14bd077ab42a6d7dcdb25fa6d7e2e8` |
| Affected reactor, `affected.log` | `6c26964bfc41412af5efe22ee0fbf3e19b28be06e3bc0bae53c1668b35749ad1` |
| Independent oracle, `native-transfer-oracle.log` | `15c48314ea4f7f2177d4f8e3aa97d018ea27ec59f4bd10e840b8fb2eea5556c4` |
| Native source bundle from the affected fixture | `3246ad84b6e1693cc90ef5cda8ddd73e266b4b2a385386f122782eba29c1d542` |
| Executable JAR | `fb6b51ba07e4b28c6beb928e38e12a268505325ae3c1fea77137fd100d1143a4` |

The full external source inventory and transfer remain actionable. The
documented homelab address continues to return `No route to host`. The 128 MiB
packaged run qualifies the isolated transfer path and leaves actual data and
deployment qualification open under ADR-0017.

[Transfer story](../../src/test/resources/features/git-import-inventory.feature) · [Packaged transfer runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGitImport006PackagedIT.java) · [Native and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedGitBundleTransferSteps.java) · [Default branch Settings](repository-default-branch-setting.md#adopt-the-branch-from-the-first-push).

### Plan the remaining native refs

`REQ-GIT-IMPORT-007` compares a verified SHA-1 source bundle to an observed
VANILLA destination. Use the destination repository's advertised SSH address
and the exact digest from `verify-bundle`. Capture the destination refs after
Git exits successfully. A successful capture for an empty repository is an
empty file.

```sh
SNAPSHOT=/absolute/path/to/staging/destination.refs
git ls-remote --refs "$SSH_URL" > "$SNAPSHOT" &&
  java -jar "$JAR" git-import plan-transfer --bundle "$BUNDLE" \
    --scratch-dir "$SCRATCH" --bundle-sha256 "$BUNDLE_SHA256" --destination-refs "$SNAPSHOT"
```

The command re-verifies the staged payload and compares exact ref names and
their direct OIDs. Annotated tags keep the tag object OID. A `READY` plan lists
only missing refs in `pending`, while `matching` lists those already present
at the same OIDs. `COMPLETE` means all direct source refs match the capture.
Both statuses exit `0`. A differing or unexpected destination ref yields
`BLOCKED`, includes the exact conflicts, provides an empty `pending` list and
exits `5`. Invalid arguments exit `2`. Unavailable or malformed inputs exit
`4` with a bounded diagnostic and empty stdout. The destination capture is
limited to 2 MiB and 10,000 unique SHA-1 ref rows.

The plan describes the capture. Each subsequent push still uses the native
expected-absent lease. If a push fails, capture again and replan. The verified
digest identifies the exact selected bundle, and retaining the original
symbolic default remains a separate Git and repository settings operation.

The first packaged run failed all ten planning cases because the command was
absent. The initial integration attempt then exposed a JVM startup banner in
the acceptance output capture. After correcting the test observers, all 29
focused scenarios and 209 reported steps passed. `REQ-GIT-IMPORT-006` captures
refs from the real SSH listener after restarting the same installation. It
skips the already published branch, pushes only the planned refs and verifies
the exact native ref set and reachable Git objects in a fresh mirror.

The separate packaged cases cover an empty destination, partial transfer,
full transfer, a tag with the wrong direct object, an extra destination
branch, duplicate and peeled advertisements, a changed digest, a SHA-256
source and a HEAD-only source. Every case retains the source and observed
destination, and checks the scratch parent. The native probe over a
134,259,594-byte bundle produced byte-identical ready and blocked plans on the
host and on the read-only rootless image using Git 2.53.0. It retained the exact
Unicode branch and tag names and unchanged destination refs. The limit probe
compared 10,000 native destination refs and refused both 10,001 refs and an
input larger than 2 MiB without a plan. The same image passes the no-login
HTTPS and SSH bridge and the LOCAL browser recovery journeys.

```sh
run=$(cat target/bundle-transfer-plan-location)
bash "$run/verify.sh" red ReqGitImport007PackagedIT
bash "$run/verify.sh" focused-final ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT,ReqGitImport006PackagedIT,ReqGitImport007PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
bash "$run/native-plan-probe.sh"
bash "$run/plan-limits.sh"
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
git diff --check
```

The Maven wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` on Java 21. The native probe uses the production Dockerfile's runtime stage with the exact reactor executable.

The affected Maven reactor passed 164 scenarios and 1,131 reported steps
across 24 runners and 27 projects. This includes the packaged no-login native
transfer, real-browser sign-in and recovery, catalog contention and
historical cutover rehearsal. All 17 ARC42 documents rendered, the C4
workspace exported to JSON and `git diff --check` passed.

| Planning evidence | SHA-256 |
| --- | --- |
| Command absent, `red.log` | `fcc485bbdd0cb4b141f418d6c82994d75dddb5a1acaefdb1befd1aa949367c6e` |
| Initial observers, `focused.log` | `6535eaf77ca79a2dfefd9257d9d81c90cda5c81a0c0068a1b42dce04f35d23b7` |
| Focused verification, `focused-final.log` | `3d0c859d57f2b764e18b75eec3c29105f50cd2765aea117d472d851324639448` |
| Affected reactor, `affected.log` | `ba101f470d8229916a466a830a2cfd553ba5389032c0786b5bda686173ea34ba` |
| Host and rootless verification, `native-plan-probe.log` | `86ce36410b451f84bdc6ccff4c610f0b240291193d142b1104fa56f91ac2ccef` |
| Observation boundary, `plan-limits.log` | `84fed5d5576cb465310ece43060f538c6b254d4eec3f32fef1776e354c313ffe` |
| Offline image build, `image-build.log` | `0794ec576a58a3eef3b003d3fb8467513803ffb81894c0251be58aaf9977f69f` |
| No-login image bridge, `image-open.log` | `fe9ae353c2c4eb97c532d04e1fc7f5cc817d3d6b6eb36a7343e4443bd54ab0bd` |
| LOCAL browser image, `image-local.log` | `4ca180bdfcc13b4d80c836ba2589fafa93742ca3ddc88a08ae6e6728d594ef0e` |
| Executable JAR | `2abcde8f9a0e462e9b4fb85092e2b9a1efcbeb057fe78a88ce5138e9fbd012e8` |
| OCI image ID | `5bbfa7338c24555d13874bccd3682841e06caead72311ece6ed684c07abe8c99` |

[Canonical planning story](../../src/test/resources/features/git-import-inventory.feature) · [Application planner](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GitBundleTransferPlanning.java) · [Packaged command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GitImportTransferPlanCommand.java).

### Run the native transfer

Run the operator script on a workstation with Python 3, Git, OpenSSH,
`prlimit` and Java 21. Use the verified bundle digest and the SSH URL
advertised for the chosen VANILLA destination. Allow scratch space for the
private bundle copy, the staged mirror and the planner's temporary pack and
index. The script uses the workstation's SSH identity and host trust, with
strict checking by default. It honors the operator's `GIT_SSH` and
`GIT_SSH_COMMAND` settings.

```sh
python3 scripts/transfer-git-bundle.py --jar "$JAR" --bundle "$BUNDLE" \
  --bundle-sha256 "$BUNDLE_SHA256" --scratch-dir "$SCRATCH" --destination "$SSH_URL"
```

The script reads the live destination with `git ls-remote --refs` and asks the
packaged application to plan from that successful capture. It checks the
native staged mirror against the plan before publishing. Every pending entry
is one Git push guarded by an expected-absent lease. A fresh SSH read after
the last push supplies the final `COMPLETE` result. The UTF-8 receipt records
the bundle digest, all matching refs and the refs Git reported as created in
that invocation.

Exit `0` means the final observed direct ref set matches the source. A
completed repeat has an empty `published` list. Exit `5` reports exact
conflicts with a `BLOCKED` receipt. An initial blocked plan leaves the
destination untouched. Exit `4` withholds the completion receipt when evidence
is unavailable or a native command fails. Earlier accepted pushes are durable.
Rerun the same arguments to resume from a fresh native capture. The command
without a capture receipt publishes and verifies the direct refs. The original
symbolic default can then be selected via **Branches → Settings → Default branch**.

The packaged RED exercised all three live SSH transfer cases and failed at the
absent operator script. The focused verification passed 31 scenarios and 228
steps. In the interruption case, two SSH write attempts left exactly one
accepted ref. After the packaged destination restarted, three pushes completed
the ref set and a completed rerun sent zero pushes. The separate divergent
fixture invoked no receive-pack and preserved the exact prior refs and objects.

A read-only native inspection verified the source, the UUID-addressed hosted
repository and the fresh SSH mirror with strict `git fsck`. Their symbolic
`HEAD`, four direct refs and complete reachable object set agreed in the
graphical transfer. The inspection also checked the interrupted run's two
attempts, three resumed publications and zero replay pushes. It checked that
the divergent destination retained only its original reachable objects. The
three scenarios use a source with a 128 MiB blob.

The same executable also passes the no-login HTTPS and SSH bridge and the
LOCAL browser recovery on the rootless runtime image. The transfer command
runs on the operator workstation using the native Git and SSH client.

```sh
run=$(cat target/bundle-transfer-execute-location)
bash "$run/verify.sh" red ReqGitImport006PackagedIT
bash "$run/verify.sh" focused ReqGitImport001To003PackagedIT,ReqGitImport004And005PackagedIT,ReqGitImport006PackagedIT,ReqGitImport007PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/native-operator-oracle.py" "$run/reactor-tmp"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
git diff --check
```

The wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with Java 21 and isolated loopback fixtures.

The affected reactor passed 162 scenarios and 1,059 steps across 20 acceptance
runners and 27 projects. It includes both packaged access modes, the native
transfer, catalog contention and historical cutover rehearsal. All 17 ARC42
documents rendered, the C4 workspace exported to JSON and the whitespace
checks passed.

| Operator transfer evidence | SHA-256 |
| --- | --- |
| Operator command absent, `red.log` | `1fefba74d1ee46254128e0e00bed3228b4f8b17b95984f24625a6b98af59cb01` |
| Focused verification, `focused.log` | `3d8ff8cd90eb7b52e5a344e6a10d8ef86cd3899a37f94f0de64a1f0e7cbc0ebc` |
| Affected reactor, `affected.log` | `5e703bdcdf5520785a4d19e7b5fe0223e4669f7f003c171f28d7515264d95a75` |
| Independent native inspection, `native-oracle-focused.log` and `native-oracle-affected.log` | `7af56701bece513eb277d001817ccea974fe0bd7701f6e83cdf2c966f57c5fcb` |
| Offline image build, `image-build.log` | `fa2b1383ef8b25af2975d04b09acf381bc203d830f0e067e6d6dce59f12213a4` |
| No-login image bridge, `image-open.log` | `b6073e1cea247c51eba06c8137b269217560ef0c0300780a100d02e24500bd10` |
| LOCAL browser image, `image-local.log` | `086f7524d1e8953eb7d1e79b29986356e68734878f6303db6b74406b20850b53` |
| Executable JAR | `b955f4a8b1dadc4e0038eca812ce79e3bfc6eaa186a7d295ab4f20898d6892f6` |
| OCI image ID | `a5a3db87cafc1bd0c96ac7adbf36e1857d8d5984348159ea1bcd42792291635e` |
| Operator script at the single-bundle verification | `951befa01cd01670185bfde47b37d4bfa36c545f297cae205e47d5d67dcc052f` |

[Operator script](../../scripts/transfer-git-bundle.py) · [Canonical transfer stories](../../src/test/resources/features/git-import-inventory.feature) · [Packaged acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGitImport006PackagedIT.java).

### Restore the captured default

Use the JSON receipt written to stdout by `capture-source`. Supply the stable
repository detail link returned by the catalog for the same destination as
the advertised SSH URL. The workstation accepts HTTPS with the system trust
store or loopback HTTP for the acknowledged no-login development posture.

```sh
python3 scripts/transfer-git-bundle.py --jar "$JAR" --bundle "$BUNDLE" \
  --bundle-sha256 "$BUNDLE_SHA256" --scratch-dir "$SCRATCH" --destination "$SSH_URL" \
  --capture-receipt "$CAPTURE_RECEIPT" --repository-api "$REPOSITORY_API"
```

Before publishing a ref, the command checks that the receipt names the
verified bundle digest and a born symbolic branch whose exact object appears
in the bundle. It also checks the stable repository identity, its advertised
SSH address, and the availability of VANILLA default branch settings. After
all direct refs match, it follows the settings link to submit the current and
desired branch names and object IDs. Git Repository checks those conditions
when it redirects `HEAD`. The workstation then confirms the symbolic target
and its resolved object using `git ls-remote --symref`, and compares a fresh
native direct ref set with the transfer plan's final observation. Git's `HEAD`
pattern also matches ref names ending in `/HEAD`. The runner identifies the
exact `HEAD` advertisement and checks the other refs in the separate
direct-ref comparison.

The successful receipt adds `defaultBranch` with `ref`, `objectId` and
`changed`. Replaying a completed restoration verifies the native result again
and reports `changed: false`. Exit `4` withholds the completion receipt if the
source or destination evidence disagrees or the settings selection fails.
Any accepted refs remain available for a repeat. A detached or unborn source
can still be captured. Use the direct-ref transfer for its existing refs.

#### Restore the captured default in LOCAL

For a LOCAL installation, use the exact configured HTTPS origin with
`--local-bearer-origin`. Supply one current bearer from that installation's
credential exchange on stdin. This works with either single-bundle arguments
or an ordered manifest. Loopback HTTP at `127.0.0.1` is supported for a LOCAL
workstation runtime.

```sh
python3 -c 'from getpass import getpass; print(getpass("LOCAL bearer: "))' |
  python3 scripts/transfer-git-bundle.py --jar "$JAR" --scratch-dir "$SCRATCH" \
    --manifest "$MANIFEST" --local-bearer-origin "$LOCAL_ORIGIN" --preflight-only
```

The workstation validates the origin of every selected settings restoration
before reading the bearer or contacting a destination. The bearer is kept
in memory and sent only in the Authorization header to that API origin.
Native Git uses the enrolled SSH key and remains the authority for direct
refs and symbolic `HEAD`. After reviewing the preflight receipt, run the
same command without `--preflight-only` to apply the manifest. If the bearer
expires or the grant changes, obtain fresh authorization and rerun the same
manifest. Git refs that were already accepted remain available for resume.

Git Repository Service checks the exact current and target Git conditions
in the existing reftable transaction. Namespace Catalog reserves current
READ and direct PUSH for the stable repository UUID through the admitted
effect. The Web Experience adapter projects the affordance and delegates the
confirmed command. Identity and Access remains authoritative for the bearer.

The first `REQ-GIT-IMPORT-016` run failed because the operator command lacked
the origin option. After the runner accepted the bearer, the same scenario
still failed because the packaged LOCAL branch inventory offered no admitted
default setting. The focused packaged scenario now passes. It verifies
that a withdrawn direct PUSH grant removes the link and rejects a retained
command, and that read-only inspection and a completed replay send no push.

The updated rootless image passed the LOCAL scenario over trusted HTTPS
alongside both existing native import scenarios. The three scenarios passed
39 reported steps. A separate native check resolved the LOCAL destination by
stable UUID, ran strict `git fsck` on source and destination, compared symbolic
`HEAD`, direct refs, reachable object IDs and the bundle digest, and counted
one push across apply and replay.

The affected Maven reactor passed 123 scenarios and 711 reported steps in
17 suites, including 87 DDD boundary cases and the existing development
default-branch scenarios. `target/local-bearer-git-import-location` identifies
the test logs and the exact runner selection.

```sh
run=$(cat target/local-bearer-git-import-location)
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
python3 "$run/audit-local-import.py" "$run/image-import-tmp"
```

| LOCAL verification | SHA-256 |
|---|---|
| Runner RED | `69587c6650a2730e9b17ab01a337a95fe06ab4be10dc1626a15d2779fae4c49e` |
| LOCAL API RED | `9e3b2e48b6ac431f95f4c50fa66aa0020ee3efed3c97b37eeb0b7d42bac3df29` |
| Affected reactor | `228ec3874077b28828230794e45d078b8ab6a97f8af3ebd1d20129e3046fc7f1` |
| Image import scenarios | `4b6bff39cdbd6192d41dab11225c1ad7aa21106316998c9998f8618190ca922a` |
| Independent LOCAL Git audit | `f6aac35ec663ac1ffcae1bd3905db2c97ffb5666c562485a28e2da6da2006cd8` |

[Canonical LOCAL scenario](../../src/test/resources/features/git-import-inventory.feature) · [Refreshed release candidate](historical-graphical-cutover.md#package-the-local-import-candidate).

#### Packaged restoration evidence

The first RED reached the existing operator command in all five selected
cases. The restoration and both refusal cases failed because the command
lacked the paired restoration options. The first implementation run exposed
an incorrect assumption about the catalog detail fields. The runner now uses
the stable identity and advertised VANILLA settings relation. A native Git
probe then reproduced the `HEAD` suffix match. The post-restart acceptance
assertion verifies the exact `HEAD` rows and the direct annotated tag separately.

The focused Maven reactor passed five scenarios and 47 reported steps using
Java 21, the packaged JAR and Git 2.56.1. The no-login browser opened the
original source README and exact commit after restart. Both mismatches caused
zero receive-pack commands and preserved the original symbolic `HEAD`.

A separate, read-only native Git check reopened the original source, the
UUID-addressed hosted repository and a fresh SSH clone. Strict `fsck` passed
on all three, and they shared the exact symbolic `HEAD`, four direct refs,
14 reachable objects and the verified bundle digest. The `/HEAD` tag retained
its annotation object. The sixteen-repository rehearsal independently matched
all hosted UUIDs and object graphs, restored the first entry's `HEAD`, resumed
fifteen repositories, and replayed with zero pushes and no default change.

The affected Maven reactor passed 144 scenarios and 850 reported steps across
13 suites and 27 projects. It includes 87 DDD architecture cases, native
SSH and branch settings, no-login and LOCAL recovery, and the packaged
historical cutover. ARC42 rendered, the C4 model exported, and the Gherkin
parser reports 471 requirements and 692 expanded cases.

| Restoration evidence | SHA-256 |
| --- | --- |
| Initial acceptance RED, `red.log` | `fbddd26329c619bd15f88e3a0981cb803ee3f43db95f771adaaa0f876b658f25` |
| Focused Java 21 Maven run, `single.log` | `76807eeb0a6d1328331387aa2320de47ff53a748facb7060381f351d25d189a9` |
| Affected reactor, `affected.log` | `450425b7df1334ce9354cfbd102ea17ac38ffb28d4b69fd442220d203ec605fe` |
| Independent native comparison, `native-oracle-affected.log` | `bc6f63d5de921a0527b176a6f2fcb10eef7af0b01011f2e1bc9d477fc9c7ad43` |
| Read-only target check, `homelab-recheck.log` | `f75fc2e0af503ec77c7cd54fed491d9eadd6015ce48c06ac4015c91e4f414fab` |
| Tested `bootstrap-application-0.1.0-SNAPSHOT-executable.jar` | `49a82d80d015f537bc09b73def54130acc4c12dce7212ce06cf0067144df45ca` |

```sh
run=$(cat target/bundle-default-restore-location)
bash "$run/verify.sh" single ReqGitImport006PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/native-restoration-oracle.py" "$run/reactor-tmp"
git diff --check
```

The wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate Java and browser scratch paths. The external source set remains unverified. A read-only SSH check first returned `No route to host` and then timed out. The laptop had a local Wi-Fi route while the target neighbor remained unresolved.

### Inspect a manifest without publishing

Use the same manifest as a transfer and add `--preflight-only` to check the
selected source bundles and live destinations without publishing any refs or
changing symbolic `HEAD`.

```sh
python3 scripts/transfer-git-bundle.py --jar "$JAR" --scratch-dir "$SCRATCH" \
  --manifest "$MANIFEST" --preflight-only
```

Exit `0` emits a `CHECKED` receipt in phase `PREFLIGHT`. In manifest order,
each entry records its position, advertised SSH address, verified bundle
digest, `refStatus`, `matchingRefs` and `pendingRefs`. `READY` means there are
refs to publish. `COMPLETE` means the direct ref set already matches. For a
requested default restoration, `defaultSelection` records the current and
target exact refs and object IDs. An unborn current default has a null
`currentObjectId`.

On conflict, exit `5` records a `BLOCKED` receipt with the first conflicting
entry and its conflicting refs with exact Git object IDs. For a failed
observation, exit `4` records `INCOMPLETE`. Both retain the observations
completed before that entry. An invalid manifest exits `4` with a diagnostic.
The report describes the live observations from this invocation. A subsequent
transfer preflights the manifest again and rechecks each repository before
applying its commands.

`REQ-GIT-IMPORT-015` reproduced the missing option in the packaged scenario.
The focused GREEN passed one scenario and ten reported steps against Java 21,
the packaged JAR and Git 2.56.1. An independent native Git check resolved the
three stable destination UUIDs from the catalog and ran strict `git fsck` on
all source and hosted repositories. It compared the exact refs, object graphs,
bundle digests and unchanged symbolic defaults to the two inspection receipts.
Both the successful inspection and the late conflict recorded zero push attempts.

The affected Maven reactor passed 145 scenarios and 860 reported steps in
14 suites across 27 projects. This includes the native sixteen-repository resume,
87 DDD architecture cases and the packaged historical cutover rehearsal.
All 17 ARC42 documents rendered, C4 exported, and the Gherkin parser reports
472 requirements and 693 expanded cases.

| Inspection evidence | SHA-256 |
| --- | --- |
| Packaged RED, `red.log` | `72cd7ca37846384ab4c3fb6fc34cbb966f0afce327d75840c6904552b1ae4b56` |
| Focused GREEN, `green.log` | `b1a5ee13e9661aac6da966e673279a30354618305ada21aaeee0a6bd6ae9c627` |
| Affected reactor, `affected.log` | `11139b2dc875ecebc241a9758c365e83a0aa657247f374ec10d1a9756f164150` |
| Independent Git comparison, `native-affected.log` | `0000851fe848ba39b0f90188f3d105cb10d74540c3fa25756432b017bbd30c62` |
| Tested packaged JAR | `dddf529f50cb2a1e5752ce544e5c64ac3ecd3b29822465767c4c70e5f0bf0891` |

```sh
run=$(cat target/bundle-read-only-preflight-location)
bash "$run/verify.sh" green ReqGitImport015PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/inspect-native.py" "$run/reactor-tmp"
git diff --check
```

The Maven wrapper uses `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate JVM and browser scratch paths. The historical source set remains blocked. The read-only SSH check to the documented homelab address returned `No route to host`.

### Run a transfer manifest

Use one ordered JSON array for a set of separately verified bundles and
existing VANILLA destinations. Each entry binds the bundle to the exact
SHA-256 from `verify-bundle` and the SSH address advertised by that
repository. Relative bundle paths resolve from the manifest directory. The
command admits up to 64 entries and 256 KiB of manifest data. A repeated
destination makes the manifest invalid.

```json
[
  {
    "bundle": "engineering.bundle",
    "bundleSha256": "<verified lowercase SHA-256>",
    "destination": "ssh://git@git.example.test:2222/~/development/engineering.git",
    "captureReceipt": "engineering.capture.json",
    "repositoryApi": "https://git.example.test/api/repositories/5695adc9-397b-470c-8169-7d321cfce9d3"
  }
]
```

Add both `captureReceipt` and `repositoryApi` to any entry that should restore
its captured default. A relative capture receipt path resolves from the
manifest directory. Preflight checks the restoration evidence for every
selected entry, and the entry's completion receipt includes `defaultBranch`.

```sh
python3 scripts/transfer-git-bundle.py --jar "$JAR" --scratch-dir "$SCRATCH" \
  --manifest "$MANIFEST"
```

The `PREFLIGHT` phase verifies each bundle digest and compares its exact refs
with a successful native SSH capture of the destination. A conflict or
unavailable entry stops preflight before the first push. During `APPLY`, each
entry obtains a new observation and uses the existing one-ref Git lease for
each missing ref. Entries are processed in manifest order. Each repository
supplies its own fresh native completion observation. The operator command
keeps each bundle's private working files only while checking or applying that
entry.

Exit `0` emits a `COMPLETE` receipt with each entry's 1-based position,
destination, verified digest and count of newly published refs. Exit `5`
reports `BLOCKED`, and exit `4` reports `INCOMPLETE` when a selected entry fails.
These receipts identify the phase and failing entry and list entries already
completed in the current invocation. A structurally invalid manifest exits
`4` with a diagnostic and empty stdout. Native pushes already accepted during
`APPLY` persist. Rerun the same manifest to resume from the observed destination
refs and verify any selected default branches.

The packaged RED reproduced the absent manifest mode in both scenarios. The
focused run passed 15 scenarios and 119 reported steps. In the sixteen-source
rehearsal, a controlled second-push failure left only the first repository
published. The packaged no-login installation restarted with the same
destination identities and refs. The same manifest produced fifteen native
pushes, and replay produced zero. The separate three-source rehearsal
refused duplicate destinations and stopped on a conflict in the last entry
before any write attempt.

An independent read-only inspection resolved all sixteen stable hosted UUIDs
from the catalog and checked every source and hosted repository with strict
`git fsck`. Native symbolic `HEAD`, exact refs and the reachable object set
agreed for each destination. All staged bundle digests matched. The inspection
also checked that the blocked fixture's first two repositories stayed empty
and that the divergent destination retained its original objects. The
separate manifest input probe refused six malformed or oversized documents.
The sixteen sources are isolated fixtures. The actual historical source set
remains blocked from this workstation because the documented homelab address
returned `No route to host`.

The same executable passes the no-login HTTPS and SSH bridge and the LOCAL
browser recovery on the rootless runtime image.

```sh
run=$(cat target/bundle-transfer-batch-location)
bash "$run/verify.sh" red ReqGitImport010And011PackagedIT
bash "$run/verify.sh" focused ReqGitImport006PackagedIT,ReqGitImport007PackagedIT,ReqGitImport010And011PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/native-batch-oracle.py" "$run/reactor-tmp"
python3 "$run/manifest-input-probe.py" "$run"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-image.sh" image-open open-image 1 works.magrathea.git.acceptance.ReqSshSvc012ContainerIT
bash "$run/run-image.sh" image-local local-image 1 works.magrathea.git.acceptance.ReqWeb284PackagedIT
git diff --check
```

The wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with Java 21 and isolated loopback fixtures.

The affected reactor passed 150 scenarios and 914 steps across 18 acceptance
runners and 27 projects. It includes the native single and manifest transfers,
no-login browser, LOCAL recovery, catalog contention and historical cutover
rehearsal. All 17 ARC42 documents rendered, the C4 workspace exported to JSON
and the whitespace checks passed.

| Manifest evidence | SHA-256 |
| --- | --- |
| Manifest mode absent, `red.log` | `da42e93b3700402e59e68ff1775bb633acb6832ba7ae06bc1bf4f2581ca9f6d9` |
| Focused verification, `focused.log` | `a518ee032b05d54c41b49f29d4c45f0665371dde3555224ab8ab4d998b458dd0` |
| Affected reactor, `affected.log` | `861878970a77e11908970cf9669dd43a6dd41e48e1020f10fc21500de99f4a45` |
| Native graph checks, `native-oracle-focused.log` and `native-oracle-affected.log` | `40609d3e6ae9a0955013cbd0b59dcecb6643152303115b6fec11e808a01b5443` |
| Manifest input boundaries, `manifest-input-probe.log` | `6d318a92a7704aae956ed548b2656bfb7c867435380227bb02d17d1fba5268d6` |
| Offline image build, `image-build.log` | `84030b5c1ae14a6a4dcfa6f33247ba3770e1501c17f2aadb8231c47e57f34626` |
| No-login image bridge, `image-open.log` | `26b82d974078205cf3a16cdf8931b2aefb1aff3ed9f135b5ecb294690080593d` |
| LOCAL browser image, `image-local.log` | `31d90561e1014865cbb00337ea127d34210e0a4e0e07a4585a0f8e1e7f398493` |
| Executable JAR | `e886ea9d51f7b3ce0864cacd016462ac1fdbb33c19f5fa4c9c095cb3eda53463` |
| OCI image ID | `1d04ab3abae0f7521b56318d07829c8560644756894dee5915162c283ea3f26c` |
| Operator script | `e0db9252208639b8bf9dcab218651ac1a76faffe82e8c5e482ca1d3e3b9b8c63` |

[Canonical batch stories](../../src/test/resources/features/git-import-inventory.feature) · [Operator script](../../scripts/transfer-git-bundle.py) · [Packaged batch runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGitImport010And011PackagedIT.java).

## Run the native imports against the rootless image

`MAGRATHEA_GIT_IMPORT_TEST_IMAGE` selects a rootless image destination for
`REQ-GIT-IMPORT-006/010`. The fixture verifies that the image contains the
exact packaged JAR used for workstation capture and planning. The workstation
owns the source, bundle, manifest and scratch storage. The destination
publishes trusted HTTPS and strict native SSH through a private rootless
bridge with host loopback ports. Its owner-only mount retains the stable
repository UUIDs across container replacement.

The fixture adds its certificate to Chromium's isolated trust store and
supplies the same certificate to the operator process with `SSL_CERT_FILE`.
The operator follows the advertised settings link over HTTPS and verifies
the symbolic default and direct ref set via native SSH. The standalone story
uses a 128 MiB source blob, a divergent branch, an annotated tag ending in
`/HEAD` and a notes ref. The manifest story exercises sixteen independent
repositories, an interrupted second push, resume and a zero-push replay.

The first CLI attempt selected the Spring object factory and failed before
running either story. Repeating with the same default factory used by the
repository runners reproduced the meaningful RED. Both scenarios started a
direct destination despite the image selection. The same Gherkin scenarios
now select and verify the rootless runtime. Source capture and bundle staging
still run on the workstation.

```sh
run=$(cat target/oci-git-import-location)
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
cp bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar "$run/image-build/"
TMPDIR="$run/reactor-tmp" podman build --pull=never --network=none --layers \
  --tag "$(cat "$run/image-tag")" -f "$run/image-build/Containerfile" "$run/image-build"
bash "$run/run-import.sh" image-final
python3 "$run/audit-native-import.py" "$run/image-final-tmp"
git diff --check
```

The Maven wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The image launcher uses the Cucumber CLI with `io.cucumber.core.backend.DefaultObjectFactory`, the original `reqweb003` glue and the two existing requirement tags. The offline image build uses the production Dockerfile runtime stage and the exact Maven executable. The SSH check during this validation returned `No route to host`.

The affected reactor passed 125 scenarios and 685 reported steps in ten
suites across 27 Maven projects. Both image runs passed two scenarios and 25
reported steps. The independent native check reopened the owner-only hosted
repositories through their stable UUIDs and ran strict `git fsck` on the
source and hosted repos and the fresh standalone clone. The standalone
source, destination and clone shared the exact symbolic `HEAD`, four direct
refs, 14 reachable objects and the verified bundle digest. The manifest
retained the exact native ref sets and graphs of all sixteen fixture sources.
It resumed fifteen pushes and sent zero on replay. All 17 ARC42 documents
rendered, C4 exported to JSON and `git diff --check` passed.

| Rootless import evidence | SHA-256 |
| --- | --- |
| Artifact selection RED, `red-mode.log` | `94d6a983824163bcf76c059baf6479c1c52c864f5803e9c62743198070fd0bfe` |
| Focused image GREEN, `green.log` | `5a8f5e44e299053fa9e4856155067523797286a9311e23913616aef1ead4e106` |
| Affected Maven reactor | `91a9b56269443e358148dba677c3d12d731b66a696bd8f381330091e0c7f607d` |
| Tested executable JAR | `0bdc10177c26e227d69543c3356d4bfb1002e0837323818929d7fba37ba2ac51` |
| Local OCI image ID | `b6d8d9cbb3323a5549ea313c028a369e5c4d39ae9170681bfc91d952d9c7aacd` |
| Final image run | `25968fc2e7edfcc6b71668036b5cfde461afadbad1377e8918675af86759bf08` |
| Independent native audit | `2d9e40fec3fa8eabb8cba773ab6beda314dfe50f2c8221bee838616ec619c20e` |
| Read-only homelab check | `3da82ad9af936e56bc94e3a63dacc33d81bf2d86af0007d1f5d8f70f71446529` |

### Recheck native import on the v0.1 candidate

`REQ-GIT-IMPORT-006` and `REQ-GIT-IMPORT-010` passed two scenarios and 25
reported steps against the v0.1 candidate image on a rootless Podman bridge.
The running image used the same configuration digest as the checksummed
offline package. The standalone import retained the annotated `release/HEAD`
tag and four exact direct refs. The sixteen-repository manifest resumed
fifteen pushes after the second push was interrupted. Replaying the complete
manifest sent zero pushes.

The independent audit resolved each hosted repository by its stable VANILLA
UUID and ran `git fsck --full --strict`. Native Git agreed on the symbolic
`HEAD`, the full direct ref set and the reachable object IDs across all
sixteen source and destination pairs. It also compared the standalone source,
hosted repository and fresh clone. All three had the same 14 reachable objects
and the standalone bundle matched its receipt digest.

The isolated VFS store restored the candidate and verified the exact embedded
executable. Its bridge test timed out before HTTPS and SSH became reachable.
The successful run used the standard rootless bridge and the verified image
configuration digest. Both containers and networks from the VFS attempt were
removed. The actual sixteen external sources and their destination mappings
are still required for the live import.

```sh
run=$(cat target/keyboard-release-native-import-location)
bash "$run/verify-standard-import.sh"
(cd "$run" && sha256sum --check QUALIFICATION.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Candidate image configuration | `59f19cf556f8129bfb23d4deadb67ea14012316304809bb2af3cd641f832ca6e` |
| Cucumber run on the standard bridge | `eb76e3669c09d34ddf470545e55e2cfb46688eeff88439c1c1e8c236855b79c4` |
| Independent native audit | `2d9e40fec3fa8eabb8cba773ab6beda314dfe50f2c8221bee838616ec619c20e` |

[Offline package evidence](historical-graphical-cutover.md#package-the-keyboard-verified-candidate).

## Verification

The first packaged run failed all five cases because the operator command was
absent. The focused pass completed five scenarios and 36 reported steps.
Fixtures compare ordered refs and object IDs with `git bundle list-heads`
and prove unchanged source bytes and refs. They exercise same-tip branches,
annotated tags, a notes ref, a filtered bundle, an incremental bundle, SHA-256
and refusal of a directory, symlink or non-Git file.

An independent probe created a native bundle of 33,565,538 bytes, in a directory
and file with spaces. The packaged inventory matched all five native entries.
A subsequent native mirror and strict `fsck` verified its objects and exact
refs, and the bundle's SHA-256 remained the same.

A boundary probe accepted 10,000 advertised entries and refused 10,001
without emitting a partial report. The affected Maven reactor passed 146
scenarios and 1,176 steps across 32 runners and 27 projects. It also reran the
no-login browser and historical graphical cutover regressions. All 17 ARC42
documents rendered, the C4 view exported to JSON and `git diff --check` passed.

The production Dockerfile runtime stage was built offline with the affected
reactor's exact JAR. Rootless Podman verified its digest and exercised all
four native header classes with Git 2.53.0 using a read-only mount, UID and GID
10001, and disabled networking.

| Evidence | SHA-256 |
| --- | --- |
| Absent command, `red.log` | `7476e57527c8f7a97668ae3c4c5487e1e3fe5c09afac549472d57a0d34f9a576` |
| Focused verification, `green.log` | `7d4b661f2b8aa346a0c83b805492d41215276352a441ff4e8c6357f179aa23b0` |
| Affected reactor, `affected.log` | `5c65b3a820ec558d65e07f1fe4955bee444f391a585a0e8eed4e911a04416a20` |
| Large native probe, `large-native-probe.log` | `db4bfa0e841c3b89d1e86aa6f5fa1a8bd5c479e216e8c24a358690f561863ed8` |
| Entry limit probe, `ref-limit-probe.log` | `f6b6f237a811eee17bffa6e1df179a23119327c6308b81f15d4bedb8e0827172` |
| Executable JAR | `62699b2a3aab626fd9645ddbf568f45e5c699eadd22776a11563adf6b64bcbf8` |
| OCI image ID | `7374f7c0cf75aeaeda536420966ed1d785d6516bc21b28580854033709c564cc` |
| Read-only container probe, `container-probe.log` | `fa40fdb68a66b6c612a6d7fe0ffbe2dc2f46ba06761be2c28c406fb5504760c5` |

```sh
run=$(cat target/git-import-inventory-location)
bash "$run/verify.sh" red ReqGitImport001To003PackagedIT
bash "$run/verify.sh" green ReqGitImport001To003PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
jdk="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin/java"
jar="$PWD/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar"
bash "$run/large-native-probe.sh" "$run" "$jdk" "$jar"
bash "$run/ref-limit-probe.sh" "$run" "$jdk" "$jar"
git diff --check
```

The wrapper uses `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate Java and browser scratch directories. The packaged checks run with Java 21 and native Git 2.56.1.

The image probe mounts the directory that contains the native fixtures as
`/staged`. The same invocation can read an individual staged fixture.

```sh
run=$(cat target/git-import-inventory-location)
image=$(cat "$run/image-tag")
fixture=$(realpath "$(ls -dt target/source-bundle-native.* | head -1)")
podman run --rm --network=none --read-only --userns=keep-id:uid=10001,gid=10001 \
  --user 10001:10001 --volume "$fixture:/staged:ro" "$image" \
  git-import inspect-bundle --bundle /staged/sha1-notes.bundle
```

## Archive the populated historical Git stores on the homelab

On 2026-11-27 the three previously inventoried installation roots had seven
hosted repositories, including one with reachable history. A separate stopped
predecessor installation had one additional bare Git store. The retained
SQLite catalog matched its exact UUID to `engineering/platform/magrathea-git`
and passed `quick_check`. Its SHA-1 reftable store lacked both discovery
markers. Native Git recognized it and passed strict `fsck` after applying
the established marker procedure to a separate trial. The predecessor
original and its pristine backup matched their full-tree SHA-256 hashes.
[Stopped-copy marker recovery](historical-repository-admission.md#restore-reftable-discovery-on-a-stopped-trial-copy).

The packaged capture and payload verification commands ran in a networkless
Docker container on the homelab with the selected trial repositories mounted
read-only. Each standalone bundle restored into a separate native Git mirror.
The mirror matched the source's complete direct ref map, every reachable
object ID, immediate symbolic HEAD, and resolved tip commit. Native
`git fsck --full --strict --no-dangling` passed on each mirror. The source
tree digests matched before and after capture. Bundle and receipt files
are owned by UID/GID `10001:10001` with mode `0600` in an archive directory
with mode `0700`.

| Historical route | Bundle filename | Bytes | Direct refs | Reachable objects | Source symbolic HEAD |
| --- | --- | ---: | ---: | ---: | --- |
| `magrathea/homelab/import-bootstrap` | `import-bootstrap.bundle` | 356 | 1 | 3 | `refs/heads/main` |
| `engineering/platform/magrathea-git` | `predecessor.bundle` | 20,131,158 | 1 | 9,444 | `refs/heads/main` |

The `Archive root` line of `archive-history.log` identifies the private
homelab directory. Its `staged/` subdirectory keeps both bundles and their
matching `*.capture.json` receipts. The workstation evidence directory is
recorded in `target/external-source-discovery-location`.

```sh
git-import capture-source --source /source \
  --bundle /staged/predecessor.bundle --scratch-dir /verify
git-import verify-bundle --bundle /staged/predecessor.bundle --scratch-dir /verify
git clone --mirror /staged/predecessor.bundle /verify/mirror.git
git --git-dir=/verify/mirror.git fsck --full --strict --no-dangling

run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" historical-native-archive \
  ReqGitImport004And005PackagedIT,ReqGitImport012And013PackagedIT
```

The affected Maven reactor passed 23 Cucumber scenarios and 161 reported
steps across 27 projects.

| Archive evidence | SHA-256 |
| --- | --- |
| Archived historical bootstrap Git bundle | `02ad1643573a04d5743de70a8244bf0ed8874de9c17e074e0d8151cf45cc998c` |
| Archived predecessor Git bundle | `9c7bc6e629b6a220246dadd1c49e08c49af3d07a2cd0981a2f8cc13a61d99141` |
| Bootstrap capture and native mirror, `archive-history.log` | `3b27097b87aae87ce78b17fbb9a97e7cbd9109ea61db261585d99660a86fda69` |
| Predecessor native readiness and original comparison, `predecessor.log` | `f56767eacb1194179cb0869e74b0d833225d011caadf659af469a49b6ccf9f5b` |
| Predecessor catalog identity, `predecessor-catalog.json` | `546cfdb55ce1d2e7d89e167b2ee68dc229be8508fce59c0fa3ad4fdeea5fd716` |
| Predecessor capture and native mirror, `captured-predecessor.log` | `98b457865e9c83e66f336d2888218177a100d19d5cc5b53e3d0e9f34306e99a9` |
| Homelab staging search, `homelab-search-final.log` | `9d8d9c6186e60dbb3d3f3be7116f4ab439f96bf8b8a5a0882c6df86479120092` |
| Affected reactor, `historical-native-archive.log` | `fb44610a4b99f3bde0beb83d0edeed1028ad0b04ce0b5fbc931ffb96aa593230` |

The historical bundles verify two hosted histories. The separate
16-repository external source inventory and destination mapping remain
unknown. The bounded search of known homelab staging roots found no matching
manifest. Some workspace descendants were unreadable. Live deployment and
execution of the external imports remain actionable.
[Historical cutover scope](historical-graphical-cutover.md#release-limits).

## Rehearse importing the two historical archives on Docker Engine

On 2026-11-27 the workstation verified the hashes of both real historical
bundles and their capture receipts. The workstation used the same executable
SHA-256 as the temporary homelab image,
`0bdc10177c26e227d69543c3356d4bfb1002e0837323818929d7fba37ba2ac51`.
The destination used a new owner-only installation on Docker Engine 29.1.3.
Trusted HTTPS and pinned native SSH crossed an SSH tunnel to the Docker
bridge's loopback ports. The no-login catalog created two fresh VANILLA
destinations in a rehearsal Group. Each manifest entry bound a source digest
and capture receipt to its exact stable Repository API and advertised SSH
address.

| Transfer checkpoint | Verified result |
| --- | --- |
| Read-only preflight | `CHECKED` in `PREFLIGHT`, one pending branch per repository, no refs published and zero receive-pack calls |
| Controlled failure before the second receive-pack | `INCOMPLETE` in `APPLY` at entry 2. The first repository had the exact archived tip and the second still had no refs |
| Resume after container replacement | `COMPLETE` with published counts `0, 1`. Both destinations retained their stable UUIDs |
| Replay after a second replacement | `COMPLETE` with published counts `0, 0`. There were zero new receive-pack calls and both symbolic defaults matched the captured `refs/heads/main` and exact tip |

The operator fixture interrupted only the second native SSH receive-pack
call before it reached the service. All successful uploads and reads used
native Git and OpenSSH. Independent fresh native mirrors compared the full
direct ref maps and reachable object sets to the staged sources and passed
strict `fsck`. The two histories had 3 and 9,444 reachable objects. A final
read-only audit matched the stable catalog UUIDs to the owner-only bare
directories and verified both repositories at their exact `READY` state and
tip again. The temporary container and network were removed. The staged
bundles and receipts still matched their archive hashes.

Chromium opened both exact commits without login. The smaller README matched
in Code. The 7,350-byte README in the predecessor archive exceeded the
overview preview limit. After Code showed the limit notice, opening README
from the captured tree and using **Raw** preserved its commit and returned
every byte. The first browser probe had expected the full overview preview
for both sources. The follow-up exercised the actual Raw navigation on the
same imported destination.

```sh
python3 scripts/transfer-git-bundle.py --jar "$JAR" --scratch-dir "$SCRATCH" \
  --manifest "$MANIFEST" --preflight-only
python3 scripts/transfer-git-bundle.py --jar "$JAR" --scratch-dir "$SCRATCH" \
  --manifest "$MANIFEST"

run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" real-archive-import-regression \
  ReqGitImport006PackagedIT,ReqGitImport010And011PackagedIT,ReqGitImport015PackagedIT
```

The Maven reactor passed eight scenarios and 79 reported steps across 27
projects, including the existing sixteen-source fixture. The workstation
evidence directory is recorded in `target/real-historical-import-location`.

| Homelab import evidence | SHA-256 |
| --- | --- |
| No-write preflight, `preflight.json` | `5b3505e822084971f60f7b3e04be5e86fafb24fbf6d3f4f2ee6ecfce7e32b61b` |
| Partial manifest, `interrupted.json` | `98acce1dd033b84b80b3c83102b21f36bcbebf7cf1753ff3a46c0852707e6159` |
| Resumed manifest, `resumed.json` | `443e45016c315ffae65c7b8c6b4e1aa3a298b100a0a4dc24b75cf87297641339` |
| Zero-push replay, `replayed.json` | `263792e35adf26b7e87161fea70750fd56819d31c2a4692d18102df787bd7449` |
| Native Git observations, `native-oracle.json` | `04c345177297d7639ee8a67e0a1fc0c09739b6c47023316035aa8a60b7c20aeb` |
| Code overview, `browser.log` | `108c4bb25734aa8fd908f43b3610be20dc2b4a5fe34d45bde6a43bdce3bf8811` |
| Pinned predecessor Raw view, `browser-raw.log` | `23a2cb5ffd9e5b8fd8679a1f74b53556562659c7d0ed5d522da172498bc4713e` |
| Read-only destination and cleanup audit, `destination-audit.log` | `d58c98e0e02043e0e392c85c3d0b0a20f2ee824aae36c0c7d3775ddc1dbcc8d9` |
| Affected reactor, `real-archive-import-regression.log` | `73ec5485615cc119fde3dcab6203f2b6d5985f5482d9cfb975d65c29d79d2f8c` |

The homelab import rehearsal verifies the two selected historical sources.
Live deployment and the external 16-source inventory, mapping, and import
remain release gates.

[Canonical stories](../../src/test/resources/features/git-import-inventory.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGitImport001To003PackagedIT.java) · [CLI adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GitImportInventoryCommand.java) · [Git Repository application query](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GitBundleInspection.java) · [Native Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeGitBundleInspection.java).

## Rehearse the historical archives in LOCAL on the release candidate

The current v0.1 candidate imported the same two real historical archives
into a fresh owner-only installation on a workstation rootless Podman bridge.
The image configuration digest was
`9bd1b61e6dd663194e5ad2c349bf5377c299b525bde9a447e85c23a7e2216925`.
The executable matched the archive manifest. The workstation used the
matching operator script, trusted HTTPS and an enrolled SSH key for the
same immutable LOCAL administrator across three container generations.

Both destinations started with the unborn default `refs/heads/staging-default`
through the admitted settings command. This exercised an actual symbolic
change to the archived `refs/heads/main` in each repository.

| Checkpoint | Observed result |
|---|---|
| Preflight | Authenticated `CHECKED` receipt with one exact pending ref and default selection per repository. Zero push attempts. |
| Interrupted apply | `INCOMPLETE` at entry 2. The first archive had its exact ref and restored default. The second retained its original unborn default and empty ref set. |
| First container replacement | Only the second archive published a ref and restored its symbolic default. |
| Second container replacement | Both stable destinations retained their exact refs and symbolic defaults. The replay sent zero pushes. |

Fresh native mirrors from the bundles and from strict SSH had the same
direct refs, symbolic `HEAD`, tip commits and 3 and 9,444 reachable objects.
All mirrors passed `git fsck --full --strict --no-dangling`. A separate
read-only audit of the stopped installation kept both UUIDs `READY`, the
creator's READ and PUSH grants, and both completed creation records. Source
bundle and capture-receipt hashes passed the before and after comparison.
Cleanup removed the rehearsal container and verified that the fixture volume
had no remaining container mount.

After replacement, Chromium required LOCAL sign-in and opened both pinned
commits. It reached the About shortcut after four Tab presses on the
45-entry tree and opened the 7,350-byte Raw README entirely by keyboard.
Reloading concealed the document until the operator signed in again and
reopened the same pinned Raw URL.

```sh
run=$(cat target/local-historical-archive-cutover-location)
python3 "$run/audit-stopped-installation.py" "$run"
(cd "$run" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| Combined rehearsal, `rehearsal.log` | `247e01715ca39b4bb6a7975a0deebf26d32984cda222b6e54d7bbe08cd7c2534` |
| Stopped catalog, `stopped-audit.log` | `39d632d8e8025bb7e2dd6a44386358b4503129c8efd30d26c53bc336d71cf2a4` |
| Source hash check, `source-after.log` | `3dd8ef8c0bee283494470cda7e29c9e1a3ac6e225d2b589a13210d6485a8b0d3` |

This workstation rehearsal qualifies the two real historical sources on the
candidate. The separate 16-source external inventory, destination mapping and
live deployment remain release gates.

## Resume after a native push timeout

**REQ-GIT-IMPORT-017 is implemented and validated.** The workstation Git
Bundle Transfer Runner owns the sequence of transient transfer attempts and
its bounded operator diagnostics. Git Repository supplies the verified ref
plan, and native Git on the destination is authoritative for accepted refs.
The runner assigns a local deadline to each expected-absent push.

The packaged Cucumber fixture lets the second real receive-pack finish and
then delays delivery of the local process result beyond the push deadline.
Both accepted ref names and direct object IDs are checked before the
operator diagnostic. The focused RED receives the generic transfer error
at that point. The GREEN receives `Native Git push timed out. Rerun the
transfer to observe what remains.` on stderr, exit 4, and empty stdout.
The same packaged installation restarts and publishes just the remaining
refs. A fresh native observation matches every expected object ID and the
next invocation sends zero pushes.

The verified scope is the workstation runner against a Java 21 loopback
installation. The homelab transfer job started with an earlier checksummed
runner. Its historical generic errors still require source or native
observation evidence to identify their causes.

The affected reactor passed ten suites, 135 scenarios, and 752 reported
steps, including the sixteen-destination manifest replay and the LOCAL
symbolic default restoration. It used Java 21, the verified executable JAR,
and the installed Playwright Chromium through `CHROME_BIN`.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqGitImport017PackagedIT -Dspring-boot.repackage.skip=true \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqGitImport*PackagedIT,ReqArch001AcceptanceTest' \
  -Dspring-boot.repackage.skip=true -Dsurefire.failIfNoSpecifiedTests=false verify
git diff --check
```

The affected log SHA-256 is
`58bf2a31f215053840eb39c82671ff4356dd4d4a028a25489b214afe806950c7`.

[Canonical story](../../src/test/resources/features/git-import-inventory.feature) ·
[Runtime and native probes](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedGitBundleTransferSteps.java) ·
[Operator runner](../../scripts/transfer-git-bundle.py).

### Verify the single-ref limit with native Git

An isolated Java 21 installation used the executable from the mobile Code
release candidate. A no-login Chromium session created the destination and
native Git published its initial commit over SSH with strict host checking.
One expected-absent push proposed a branch and a tag with `--atomic`.
Native Git reported that the receiving end lacks the atomic capability.
An ordinary push with the same two expected-absent refspecs received an
explicit rejection for both refs. `git ls-remote --refs` matched the original
complete ref map after each attempt.

Separate expected-absent pushes published the exact branch and tag. The
complete advertised ref map matched the original branch and the two new
refs, and a fresh clone passed `git fsck --full --strict --no-dangling`.
The receive-pack pre-receive hook enforces the single-update boundary before
policy evaluation and object promotion. That boundary governs each native
transfer attempt. [SSH adapter](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) · [Candidate](historical-graphical-cutover.md#qualify-the-candidate-with-the-mobile-code-correction).

The active LLVM worker reported 25 of 1,984 source refs processed at
2026-11-30 07:48 UTC. The earlier independent SSH ref read timed out while
the worker was active. The worker's final destination map comparison remains
the completion gate.

```sh
run=$(cat target/mobile-release-candidate-location)
(cd "$run" && sha256sum --check NATIVE-SINGLE-REF.SHA256SUMS)
```

The recorded verification ran `bash "$run/native-single-ref-boundary/run.sh"`
on a new data directory. Its probe log has SHA-256
`62c62ede2194c0ca8fa62724505ac1a57da02d099f83caf35f1d5ce634c0d6ae`.

### Complete the empty archive whose name ends in `.git`

Inventory entry 096 has no objects or refs and its native `HEAD` points to
the unborn `refs/heads/master`. The commissioned LOCAL catalog identified
the exact destination as repository `28b753ab-9a64-4920-a6c1-a3d3a1be117d`.
Its advertised URL ends with the repository name. The explicit Git SSH
address appends the transport suffix to that name, leaving the final
`.git.git` sequence. With that address, a native Git clone confirmed that
the destination was empty and its initial `HEAD` pointed to `main`.

The import used the authorized default-branch endpoint for that stable
repository ID, supplying the observed unborn `main` as the expected prior
value. A second native `ls-remote` and a fresh strict-host-key clone of the
same destination confirmed zero refs, zero objects and the exact unborn
`refs/heads/master`. The import register advanced from `BLOCKED` to `EMPTY`.
It recorded 141 of 153 archives with verified outcomes, including three
empty archives. The candidate's corrected advertised address was validated
on an isolated volume. [Homelab rehearsal](historical-graphical-cutover.md#rehearse-the-mobile-candidate-on-homelab-docker-engine).

```sh
run=$(cat target/homelab-import-all-location)
(cd "$run" && sha256sum --check EMPTY-096.SHA256SUMS)
```

The final native verification receipt has SHA-256
`46be7d7e031eb63e38f1d64c09aced9a9682f02fa7a461c1e6c986d6caaf58dd`.

### Complete archive 077 between native pushes

The LOCAL catalog resolved inventory entry 077 to its original stable
repository ID `a846cdd1-6ce2-4e22-a388-b670b671b80c`. A native SSH read
confirmed that both refs in the verified bundle were absent from that
destination. The operator runner let the in-flight LLVM push finish and
paused new dispatch for the large transfer and queued retries. It ran one
staged retry for 077 and resumed both dispatchers. The active homelab
container kept the same ID and start time.

Two expected-absent pushes published `refs/heads/main` and
`refs/remotes/origin/main`. Both refs and symbolic `HEAD` matched commit
`b0982a1b4ee9d0f157e600bfd102fbeac951a829`. An independent
`git clone --mirror` with pinned SSH host verification recovered the exact
ref and `HEAD` map and passed `git fsck --full --strict --no-dangling`.
The inventory advanced to 142 of 153 archives with verified outcomes and
3,895 verified refs.

```sh
run=$(cat target/homelab-import-all-location)
evidence=$(cat "$run/focused-077-location")
(cd "$evidence" && sha256sum --check SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| Focused transfer | `bec443c9473fa4a7976e5a8c76d08b6778e42cf67a3a1aea217362cc33b7d9b8` |
| Independent mirror and fsck | `53e84fcb4524ead170239579a56e437a070e179fccad92c05659be5053a15a9b` |

### Check historical backups for archive 004

The source names commit `c05cd8e2bd35047196d95709f89d0ea2aff96df2`
as its captured `HEAD`. The local reflogs record a clone and checkouts of
that identity. They contain no originating commit event. The recorded
local origin is unavailable.

The backup audit loaded 16 historical Git bundles into independent bare
repositories with `git bundle verify` and `git bundle unbundle`. Native
`git cat-file` found zero exact copies of the commit. A file with a bundle
suffix was empty. A wider packed-object inventory probed 105 readable Git
object directories under `projects`, outside build target trees, and also
found zero copies. Five traversal warnings in build image trees remain in
the inventory receipt. The audit preceded recovery from the upstream Git
repository. [Exact recovery](#recover-the-exact-git-source-for-archive-004).

```sh
run=$(cat target/homelab-import-all-location)
(cd "$run" && sha256sum --check SOURCE-004-AUDIT.SHA256SUMS)
python3 "$run/scan-004-native-bundles.py" "$run"
python3 "$run/scan-004-packed-stores.py" "$run"
```

| Evidence | SHA-256 |
|---|---|
| Historical Git bundles | `86c5b5246b793deb365509efdf3cb70b859f1ec4eaa0d1b6b69eebbca886c290` |
| Packed object directories | `8b4179745ac1321e1556cc136178a34c5e3f42a044a0f66f9fa150b3f4a7bc24` |

### Recover the exact Git source for archive 004

The local source metadata records six named refs and a symbolic `HEAD`.
Its former object alternate and local origin were unavailable. The retained
tree receipt identified the public DS4 source. Native Git fetched the exact
captured commit from `antirez/ds4` into a new bare repository. The fetch also
contained the other referenced commit, `1da9292d317a0fc71cc989701747333d846d982e`,
an ancestor of the captured tip. [Upstream pull request](https://github.com/antirez/ds4/pull/1070).

With the recovered object directory supplied only to the read process,
native Git interpreted the original metadata. The independent reconstruction
matched every name, object ID and symbolic target in the source observation.
`HEAD` points to `refs/heads/migration/gufo-full-backend-v2`;
`refs/remotes/origin/HEAD` points to
`refs/remotes/origin/perf/qwen-gfx1151-prefill-20260927`.
Native strict `fsck` passed for all 7,442 reachable objects. The packaged
`capture-source` and a separate `verify-bundle` run produced identical
payload evidence for the standalone bundle.

The laboratory restored the checksummed bundle and exact symbolic refs
in the owner-only volume `magrathea-v01-recovery004-7fbb988a3928`.
An independent container mounted the recovered volume read-only, compared
all six named refs and the 7,442-object reachability set, and repeated
native strict `fsck`. The active container identity and start time matched
before and after. Archive 004 is staged for publication on its original
catalog route `cachyos/ai--ds4-gufo--source-branch`.

| Evidence | SHA-256 |
| --- | --- |
| Verified standalone bundle | `6d977680bdf5742002c51f81628b67209c455a71d4a6c4937fd39a9a8609031c` |
| Original native refs and symbolic targets | `a025bea3417a1986894fbee1d10dddbe1237b7d777adc23c9ea659c8d30ebed1` |
| Reachable object set | `e311d9c43aca1513692d770be8cf9679b1068eb2a0d7be8650255118eb02be64` |
| Homelab staging receipt | `3dc349fcc2a3899fd20373bb46037a1b92cde27b44c4e0ee283e49baf24168c4` |

The candidate then served **150 of the 153 inventory entries** on a fresh
isolated volume. It resolved every catalog entry and verified 14,189 named
refs over native Git SSH v2 and 3,261 root entries over HTTP without login.
Archive 004 accounted for six named refs, 85 root entries and a 32-commit
history window. A fresh native SSH mirror of 004 matched all 7,442 reachable
object IDs and passed strict `fsck`. Archive 004 was one of eight samples
verified again after a LOCAL restart. The rehearsal removed its temporary
volume and verified the original active container identity.

On the workstation, the same packaged application opened the restored
archive in a clean Chromium profile without login. Code showed the exact
captured commit. The 14,205-byte README exceeded the project document
preview limit. The advertised **Open Raw** link kept the captured commit
and rendered all the original README bytes. The browser sent ten API
requests without an authorization or cookie header.

The execution used the packaged `git-import capture-source` and
`git-import verify-bundle` commands followed by
`python3 "$probe/stage-004.py" "$probe"` and
`bash "$probe/run-150-archives.sh" "$probe"`. The browser probe ran
`python3 "$probe/rehearse-browser-004.py" "$probe" "$PWD" "$CHROME_BIN"`
with the installed Playwright Chromium.
Verify the saved evidence from the repository root.

```sh
probe=$(cat target/archive-004-recovery-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The 150-archive trial log SHA-256 is
`a91b5c6f7086eb8f1e28e8f15f157ce50d1d0b9ad3ec9e23d6d820ff3abf66a3`.
The refreshed 153-entry register is `import-report.csv` in the same
evidence directory. It records 004 as `STAGED_EXACT_SOURCE_RECOVERED`.
The other three sources remain in the separately verified recovery store
pending the publication decision. [Held recovery bundles](#store-and-restore-the-three-held-bundles-on-the-homelab).

### Verify the five queued retry destinations

The read-only audit resolved each staged destination by its existing stable
repository ID in LOCAL and observed its actual refs and `HEAD` using
`git ls-remote --symref` with strict SSH host verification. At the recorded
observations, all five advertised zero refs. The staged bundles account for
5,047 expected direct refs across those destinations.

| Inventory entry | Expected refs | Advertised refs |
|---|---:|---:|
| 053 | 135 | 0 |
| 098 | 301 | 0 |
| 099 | 301 | 0 |
| 125 | 404 | 0 |
| 132 | 3,906 | 0 |

The queued runner will re-observe the destinations before its
expected-absent pushes. The live import worker and destinations were read
through their existing process and Git interfaces.

```sh
run=$(cat target/homelab-import-all-location)
evidence=$(cat "$run/retry-destination-audit-location")
(cd "$evidence" && sha256sum --check SHA256SUMS)
```

The five-destination summary has SHA-256
`6810e1af1a178de77a6deb7012dff91dca02fae145cbb126d9b8586ade0b31df`.

### Observe the live LLVM ref map

At 2026-11-30 08:25 UTC, `git ls-remote --refs` over pinned SSH advertised
45 direct refs for LLVM. Each name and object ID matched the independently
verified bundle. The bundle contains 1,984 refs and the observation had no
unexpected or mismatched ref. This is a partial import checkpoint. The
worker's complete map comparison is the completion gate.

```sh
run=$(cat target/homelab-import-all-location)
(cd "$run" && sha256sum --check LLVM-CHECKPOINT.SHA256SUMS)
```

The native observation receipt has SHA-256
`b007100d360a415a18ffd028d07105bd7a6d7f047b10582d0018b9abc8a44981`.

#### Measure the active large-repository worker

At 2026-11-30 09:19 UTC, a new native SSH advertisement contained 77 of
LLVM's 1,984 direct refs. Every observed name and object ID matched the
verified source bundle. The remaining 1,907 refs were absent at that
checkpoint. The verified local worker mirror contained 7,999,679 objects
in one pack. A native `git rev-list --objects --no-object-names` on the
tip selected by the in-flight push enumerated 1,572,633 reachable objects
in 7.082 seconds on the workstation.

During the same push, three read-only samples of the homelab JVM's thread
counters over ten seconds attributed 976 CPU ticks to `ssh-git-receive`.
The server sample identifies its busy scheduler at thread granularity.
The local traversal count describes the graph selected by that push.

```sh
probe=$(cat target/homelab-large-import-observation-location)
(cd "$probe" && sha256sum --check LIVE.SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| Native ref map checkpoint | `3c9e383532c85397074fb4e5bb210dbb054e18652b9501b39176f7826044c3a8` |
| Native graph traversal | `5a5f8b8e9a0238b04bcfc36fd6673c3b6a0ceafaa6442d2183d7db8985ed2b1f` |
| Homelab thread counter summary | `9952babc215efe569e7e1c6e07a525ba42f335a5d0e8415e555a1c12917cf926` |

#### Verify both large source bundles as packed reftable stores

On the workstation, native Git 2.56.1 verified the recorded SHA-256 for each
standalone bundle and indexed it into a separate bare SHA-1 reftable store.
`git update-ref --stdin` created the exact direct ref map. `git update-ref
--no-deref HEAD` restored the captured detached commit. Both stores passed
`git fsck --full --strict --no-dangling`, loaded the same exact ref and HEAD
map through the packaged JGit version, and passed owner-only mode checks.

| Archive | Direct refs | Packed objects | `git bundle unbundle` | Strict `git fsck` |
| --- | ---: | ---: | ---: | ---: |
| 128, LLVM | 1,984 | 7,999,679 | 196.109 s | 381.610 s |
| 131, ROCm Libraries | 3,255 | 1,201,506 | 183.009 s | 316.826 s |

The workstation ran the two preparations concurrently. These times describe
local bundle indexing and integrity verification. A separate no-login
installation created two `READY` VANILLA catalog identities. After stopping
that instance, the diagnostic loaded reflink copies of the two stores under
their fixture UUIDs and restarted the exact-mode packaged JAR
(`92fee078ed75e4939b0d996298f46043548ce4fb0a956de3481c26154a4d361c`).
Native `git ls-remote --symref` over pinned loopback SSH reproduced all 5,239
direct refs and both detached HEADs. The exact-commit HTTP root trees matched
native `git ls-tree` by path and object ID, with 44 entries for LLVM and 21
for ROCm Libraries. The fixture passed as a packaged read probe on isolated
owner-only data. The homelab still runs the online one-ref worker, and active
publication of both archives remains pending.

The diagnostic tools are `stage-reftable.py`, `ReadReftable.java`,
`verify-packaged-runtime.py` and `run-packaged-runtime.sh` in the evidence
directory. The staged-store manifest covers the physical Git files.

```sh
probe=$(cat target/homelab-large-import-observation-location)
(cd "$probe" && sha256sum --check REFTABLE.SHA256SUMS)
(cd "$probe" && sha256sum --check STAGED-STORES.SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| LLVM qualification | `17abf31034af4fc61ad6f8475dc0298131222f6c53e96c277e4a082246e92037` |
| ROCm Libraries qualification | `f98df2abe228a8d258645b4f543423df94adda6e846cda2fbc63ea786110ada0` |
| Packaged SSH and HTTP compatibility | `2f4ef666b7b43969a0dc83ba7b16697e7cd4b838231da1db629ef4d1a8748873` |
| Staged Git file manifest | `32ac0460a898a4ff14433f01ceb3fa5c7ad7f8cc86503d9a289c4547d595e36f` |

#### Rehearse additive publication for the two live catalog identities

The existing LOCAL operator API created the queued ROCm Libraries destination
as `READY` VANILLA. Replaying the native importer's idempotency key returned
the same UUID `f5378ee5-4e48-4498-85d3-4c248f91bf10`. The default-branch API
reported unborn `refs/heads/main`, and native SSH observed zero direct refs
at 2026-11-30 09:37 UTC. The same native observation proved 84 exact published
refs on LLVM UUID `9870aa31-9a1a-4cc0-9c03-6ca0fde871f7` at 09:35 UTC. The
import register records both IDs and their timestamped observations.

A stopped workstation rehearsal created disposable bare stores at those
recorded UUIDs. The LLVM fixture packed the full closure of the 84 observed
refs. Both fixtures retained an additional unreferenced object. A conflicting
ref in the second fixture refused both during preflight, with exact file
digests preserved. After restoring that fixture, the rehearsal added the
checksummed pack files and used one native `update-ref --stdin` transaction
per repository to verify prior refs, create missing refs and publish the
detached HEAD. Both full ref maps and connectivity checks passed. The prior
object files and configs remained byte-exact. Restoring the retained backups
returned both stores to their original file digests and symbolic HEADs.

The target image's Git 2.53.0 also exercised the native transaction on
temporary data. An expected-old mismatch left the prior ref and symbolic HEAD
intact and the proposed ref absent. The exact expected-old value allowed the
existing ref, new ref and detached HEAD to reach their verified states.
The rehearsal used isolated fixtures and is scoped to Git publication and
rollback. The live application continues its serial SSH import.

| Evidence | SHA-256 |
|---|---|
| LLVM live ref observation | `612f457b9ce4f8dd11d5c32122d3399779ae597e7315ae7b02058bb70ed0127a` |
| ROCm Libraries live ref observation | `cea5285485868ec4d8d9cef322fa7a8adfc871ef9d29e61d87d2e6e269b17994` |
| Additive publication and rollback | `c147ef681faae07ff1b1c1eeb9491dc0aeb0b9145b0b763eab091c1aaba26ee6` |
| Target image's Git transaction | `d3bdbee9365fc90ab53274494357652e248fbc9b27834eb5d09eb36c2e5170dd` |

#### Stage the checksummed stores on the homelab

The packed source pair and its exact catalog identity manifest are on the
separate volume `magrathea-v01-packed-stage-5c8c7fdb525b`, owned by UID/GID
10001 with directories `0700` and files `0600`. Transfer used a separate
host-key-verified SSH connection with a rate limit. The writer validated
the complete pack checksums before publishing the directory. The local tar
command reported a directory change during the concurrent fixture rehearsal.
The receiver had already committed the checksummed payload, so the next run
verified it in place. The transfer tool now selects the exact manifest files.

A separate read-only Docker mount verified each checksum and ownership, the
exact template file count, and both native ref maps with Git 2.53.0 from the
target image. All 1,984 LLVM refs, 3,255 ROCm Libraries refs, and both detached
HEADs matched the verified sources. The active container ID, image and start
time matched the pre-transfer observation. The import register distinguishes
this staged copy from live publication, which follows the pending serial SSH
import or a separately authorized stopped cutover.

```sh
probe=$(cat target/homelab-large-packed-stage-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
run=$(cat target/homelab-import-all-location)
python3 "$run/write-import-report.py" "$run"
```

| Evidence | SHA-256 |
|---|---|
| Covered file manifest | `5c8c7fdb525b9e10cb8169747ca563c568de7fe4825477ed43d9401bcb8861fe` |
| Homelab volume qualification | `33a4b6c0056a05341821c97bf476b494db42d80e41f455492b4e1f724af5f4cb` |
| Independent read-only Git verification | `6892c724699bc0b4b718a73ec0f955e4cdc997ca7c6045cefcbf0d241a93b753` |

#### Stage the five queued retries and preserve symbolic refs

Native Git observed zero named refs on the five corresponding stable UUIDs
over live SSH on 2026-11-30 between 09:50 and 09:59 UTC. The workstation prepared
owner-only reftable stores and independently checked each source's ref name,
object ID and exact symbolic target. All five stores passed `git fsck --full
--strict --no-dangling`. The target image's Git 2.53.0 verified the packaged
checksums and exact ref maps in a read-only mount of the separate homelab
volume `magrathea-v01-retry-stage-d76cf58a6104`.

| Archive | Verified named refs | Captured HEAD | Other symbolic refs |
| --- | ---: | --- | ---: |
| 053, synapse-lie | 137 | `refs/heads/feature/initial-runtime` | 0 |
| 098, Glaze build dependency | 301 | Detached | 1 |
| 099, second Glaze build dependency | 301 | Detached | 1 |
| 125, ROCgdb | 404 | `refs/heads/therock-10.0` | 1 |
| 132, ROCm Systems | 3,906 | Detached | 1 |

The current 053 source had two additional refs and three changed object IDs
compared with the retained 135-ref capture. The fresh native bundle used
the explicit top-level ref selection and `HEAD`, which avoided importing
linked-worktree pseudo-refs into the hosted namespace. Native ref and HEAD
observations matched before and after capture and strict verification. The
serial SSH retry still references the retained capture. The register records
both snapshots and leaves the destination pending.

The earlier LLVM and ROCm Libraries pack volume verified ref names and OIDs.
Their original `refs/remotes/origin/HEAD` aliases also point to
`refs/remotes/origin/amd-staging` and `refs/remotes/origin/develop`,
respectively. Native Git made each alias symbolic in a separate reftable
copy and refused a stale expected-OID update without changing the ref map.
The new volume holds that verified ref metadata. The target image matched
the complete native typed ref maps while reusing the older object packs in
another read-only mount. Packaged JGit 7.3 independently opened all seven
local typed maps and resolved their exact HEAD commits. The active service
retained its container identity, image and start time.

```sh
probe=$(cat target/homelab-retry-packed-stage-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
|---|---|
| Homelab volume qualification | `eaa1daf592201ed8f9b1206625cdf65e20ab9ed6f509f477b57fd92c96b33e00` |
| Pack and ref-file manifest | `d76cf58a6104f4c4b0d1f663a1950fe255dd59bd9bda69b567b185bc1dd27d58` |
| Read-only native Git verification | `eee8b19b79b316edfb5a6fc17cf0339d93f834c5abde6e6887c417c37d350303` |
| Fresh 053 source capture | `6e02dbba137fe30b4194d286907c2398c1efb06db96b62fc22ac8d1310726793` |

#### Rehearse guarded publication for all seven packed archives

On 2026-11-30 at 10:38 UTC, native SSH advertised 114 of LLVM's 1,984
direct refs. Their names and object IDs all matched the verified source
for the stable destination UUID. The import register retained this as a
partial observation. A separate rehearsal used the reachable pack closure
of those 114 refs to reconstruct a genuinely partial LLVM store alongside
six other fixture repositories.

The publication rehearsal checks both staged package manifests and compares
every destination's prior refs before adding packs. An extra test ref in the
last archive stopped the entire preflight. The existing object files, ref
state and repository configuration remained intact. The copy operation then
added validated pack files under their native names while retaining prior
files and checking equality when a pack was already present.

The rehearsal exercised two continuation boundaries on the stopped test
installation. Glaze had acquired its complete named ref map and its temporary
symbolic `HEAD` still pointed to the just-published `main`. Native Git requires
the branch publication and the detached `HEAD` update in separate transactions
for this shape. After replacing the offline container, an exact expected-old
object ID guarded the final detached update. A second replacement resumed with
the ROCgdb pack already present and that repository's original refs intact.

Publication finished with all 10,288 named refs. All 17 prior object and
configuration files retained their SHA-256 digests, including the original
LLVM seed pack files, and the seven unrelated fixture objects stayed
readable. Native connectivity verification passed for each archive. The
next preflight selected no writes. Native Git writes used a private umask
and the fixture verified the owner, group and exact restrictive modes before
reopening storage.

The candidate, the previous image and the candidate again reopened all
seven fixture UUIDs. The post-publication rehearsal matched the exact named
refs, stored symbolic targets, creation receipts and all 221 root-tree
entries. A fresh native Glaze clone passed strict Git verification. The
24 pack and index checksums matched after the final stop. Cleanup removed
the test installation. The active service retained its original container
identity, image and start time. Live publication requires a new exact
destination observation at the authorized maintenance window.

```sh
probe=$(cat target/homelab-guarded-publication-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
bash "$probe/run-homelab-rehearsal.sh" "$probe"
```

| Evidence | SHA-256 |
| --- | --- |
| Live LLVM map | `d1de3a08774e5acd9ec4df424d4e63aa963db0884b49c69b2379213c0cb152ba` |
| Guarded publication and three-phase verification | `774dde70aea0e113acdaa0825129126efa7f16efd817b38571e43fba0d6d8298` |
| Qualification receipt | `3edd6d3b733e63fda68e8470b42b09b29d1bb2d9ebd2052d3bdfd6dd1452d351` |

#### Audit non-HEAD symbolic aliases in the SSH import

Native source inspection resolved 149 of the 153 inventory entries. It found
60 non-HEAD aliases across 56 sources, including 50 whose destination status
already records completion under the direct-OID checks. The source audit
establishes the alias targets to verify for a future live migration check.

The isolated packaged environment read the exact 053 symbolic HEAD and root
tree over SSH and HTTP. The same environment served the 098 alias's exact
object ID. In a packet trace the client negotiated `version 2` and requested
`symrefs`; the response omitted `symref-target` for the non-HEAD alias. The
same client requested the same ref through native upload-pack over `file://`
and received the exact alias target. The packaged JGit 7.3 `findSymrefs`
implementation registers only `HEAD`. The checked packs retain exact original
symbolic metadata. The packet trace predates the SSH advertisement correction.
Live SSH v2 requests for the aliases on two completed destinations, 133 and
151, returned their exact object IDs and omitted the symbolic targets. The
isolated reproduction shows that this wire response alone cannot establish
whether the live ref database retains the link.

| Evidence | SHA-256 |
|---|---|
| Native source alias audit | `d7af6d653b226368e47e30e11262e54c09054445513902cdcaafa36208491a45` |
| Packaged SSH v2 packet trace | `19818ab60445f7f341955663b531da16340920c6bb138be8851fec0261dc9f7d` |
| Equivalent native Git output | `b7a3c80b33ada567150f0a8ee6cbeca06017e83d978c3200807dbb75be2a19d0` |
| Two live SSH v2 alias samples | `4ac9b19afeea1b4093bcb4d8cd62b3abd95a36dae4021d53c25bff9efb832089` |

#### Verify the live ref metadata and rehearse restoration

Native Git 2.53.0 read the 142 completed destination repositories twice in a
network-isolated container with the active Docker volume mounted read-only.
Both reads matched all 3,895 named refs and object IDs in the frozen import
captures. Native ref inspection showed 54 source aliases stored as direct
refs at their expected object IDs. It also confirmed 108 exact HEADs and the
presence of all 34 original detached HEAD commit objects. Source symbolic
metadata for inventory entries 073, 075 and 076 could not be examined. The
named ref and object ID comparison included those entries.

The isolated rehearsal restored the 54 aliases and 34 detached HEADs across
61 temporary bare repositories. Each fixture reconstructed the observed ref
database and read objects through the read-only active volume as a Git
alternate. Zero Git objects were copied. Every alias update checked its
previous object ID. All 11 initially born HEADs used a previous object ID
guard. For the 23 initially unborn HEADs, each fixture checked the expected
symbolic target under exclusive fixture ownership before detaching it. The
rehearsal rejected stale alias and born HEAD object IDs and verified the
complete resulting ref and HEAD maps. It removed the fixtures and confirmed
that the active container retained its identity and start time.

#### Open the archive with a detached HEAD

The baseline Chromium probe opened the archived Glaze repository's Code
page in the packaged loopback Development mode without login. With native Git
HEAD detached at `b518eec7a22e56ffa238b072c07f47efa7cea97f`, the browser's
root tree request returned HTTP 404. The page showed "Repository state
unavailable" and "Directory unavailable" and rendered zero root entries.
An exact-commit tree request to the same runtime returned HTTP 200 and matched
all 22 native Git root entries by path, object ID, mode and type. This probe
used a temporary copy and the corrected SSH candidate JAR.

The subsequent packaged correction is `implemented-and-validated` for
detached HEAD browsing. Chromium displayed all 22 root entries and opened
`.editorconfig` at the native detached commit. The restoration of live HEAD
metadata remains pending. [Detached HEAD qualification](repository-symbolic-default-history.md#open-code-at-a-detached-head)

Verify the captured evidence from the repository root:

```sh
probe=$(cat target/homelab-native-fidelity-audit-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Native read-only inspection | `567476a011108c31cfb91c2d96e92629c5d259e7c8dc37acaa3d89aad65057ae` |
| Guarded metadata restoration rehearsal | `efc3a26cf3a9c5e791487c4a9ab29d0d3d601d0c1e0327f4027c8573506de1d9` |
| Chromium Code view and tree response | `edee7691599b23ee703bf318cb3810835fa7b852abc72b1f1549626177ec3bdf` |
| Qualification receipt | `f4a1553f73d994c50b7970ff4a123dc53ebe05a150409a25b1b41154e19c4981` |

#### Qualify the detached HEAD candidate on homelab Docker

The packaged correction is loaded as
`localhost/magrathea-git:v01-detached-head-f9dc411fa95b` on homelab Docker
29.1.3. Its Docker image ID is
`sha256:3535442d34974a0b113a8c54addb719754b4acaae7fe7a44f8f3ecf1eb821bc5`.
The executable JAR digest was verified locally and inside the remote image
as `f9dc411fa95b71f98ff656c02e71ea001181f72d1bf4f65e71268dfe97c8022f`.
The runtime uses UID and GID 10001. Five rootless Podman scenarios passed
44 steps, including native SSH recovery and packaged LOCAL browser recovery.

On a fresh owner-only volume, the Docker rehearsal repeated the guarded
publication of all seven staged archives. It compared 10,288 named refs,
preserved exact Git HEAD metadata through candidate, rollback and candidate
replay, and cloned archive 098 over pinned native SSH. The partial LLVM
fixture used the previously verified 114-ref observation. The final start
used loopback HTTP in single-operator no-login mode. For all seven archives,
unqualified tree and history returned the same Git commit and first
window as the explicit commit reads. Five HEADs were detached. The ref
inventory was checked individually for the four archives within its 1,024
total-ref limit. The three larger archives were covered by the native ref
comparison and unqualified tree and history checks. The rehearsal removed
its own volume and rechecked the active service identity and start time.

A second fresh volume held test destinations for all 34 completed archives
with detached HEAD metadata pending restoration. Each test destination
reproduced the current named refs and then restored the archived HEAD and
23 symbolic aliases. Its object database used only the read-only original
objects as a Git alternate. Native Git verified 1,853 named refs and the
exact detached commits. The runtime opened all 34 through loopback HTTP
without login and returned 662 root entries matching native path, object ID
and mode. The first history windows matched their exact-commit reads. The
ref inventories showed each exact detached commit and kept branches and
tags available without appointing a default branch. No objects were copied.
The first dry run stopped at the owner-only startup guard because native
Git had used the default umask when creating fixture ref files. The passing
dry run used umask 077 on a new volume. Both dry runs verified cleanup and
the unchanged active container identity.

A separate read of the active LLVM repository over Git SSH at
2026-11-30 11:24 UTC matched 134 of 1,984 expected named refs by object ID.
Both import workers were still running when checked. The staged count and
the native active count refer to distinct stores.

The container suite ran `bash "$probe/verify-container.sh"`. The Docker
trials ran `bash "$probe/run-homelab-rehearsal.sh" "$probe"` and the
commands in `run-homelab-34.sh` using strict SSH host verification. Verify
the captured output from the repository root:

```sh
probe=$(cat target/detached-head-image-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Transferable Docker image archive | `84e3bc7cadf39786b2fdc583d27400c20a9f3a7d47fdaaf31279796999cdfe74` |
| Rootless container regression | `ac788a8f3e6056ebf81737733d1f3a49c26b7e1e314b665c17c37412fc1b0760` |
| Seven-archive homelab rehearsal | `d685c948bd634624364199d8169d02a5c2f08316cb6374285002ea06fd06774a` |
| No-login browsing for 34 restored HEADs | `20e50822552c9c5e80afd98a4aafff43df099da677f9fa8e66a0b6cb3d6ec829` |
| Active LLVM native observation | `61773a93e370ad0a17d3a94fe8f15e6d436e56e50751bbe6ad81f2e90e31707a` |
| Qualification receipt | `942b2ad4651ab2b3ef0cc023a13873ebb65e5a9525e03df1527aedd8a3aed75f` |

#### Qualify web ref inventory for large archives

The updated candidate is loaded as
`localhost/magrathea-git:v01-ref-inventory-e6455a5500a3`. Docker reports
image ID
`sha256:0fd32a4bd26089a0ab4776a8a91d6eb988c6475f4605fb20daf8845fac01f8dd`.
The browser now lists the local branch and tag namespaces within its
1,024-ref limit, even when the Git repository contains thousands of
remote-tracking refs. The separate Docker trial verified all three
large archives through loopback HTTP without login and compared every
one of their 9,145 named refs with native SSH v2. It removed its test
volume and verified the active container identity and start time.
[Chromium, Git and reactor evidence](repository-ref-name-search.md#browse-local-branches-and-tags-in-large-archives).

At 11:45 UTC on 2026-11-30, a native SSH read of the active LLVM repository
verified 143 of 1,984 expected refs by name and object ID. Both background
import workers were present at that checkpoint. The live cutover is pending.

The Docker trial ran `bash "$probe/run-homelab-3.sh" "$probe"`. Verify its
output and image archive from the repository root:

```sh
probe=$(cat target/large-archive-ref-browser-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Three-archive homelab trial | `53cd7220b7274b902ec6cef93850072e2242292fe9bb29a56026f6529e0d77ee` |
| Active LLVM observation | `efd3401f673efd3baff5e33abea5d0a65f4d03e0d120ff9ef804550d4dd8b563` |
| Qualification receipt | `f6ab9c605636325f2809e61e9f969adae44fc0ffd7e22167c5b2921b767e2631` |

#### Assemble every available archive on the latest image

The updated image `sha256:0fd32a4bd26089a0ab4776a8a91d6eb988c6475f4605fb20daf8845fac01f8dd`
passed guarded publication, rollback and candidate replay for the seven
packed archives on a fresh test volume. The partial LLVM fixture contained
the exact 143-ref SSH checkpoint. The rehearsal retained every prior object
and ref, rejected a conflicting candidate and resumed from both tested
interruption states. The final no-login HTTP phase verified the local ref
inventories, exact HEADs, root windows and history in all seven archives.

A separate fresh volume assembled all 149 available archives using the
actual catalog paths and distinct fixture repository IDs. It read the 142
completed stores and the two staging volumes through read-only mounts.
Native Git validated the resulting 14,183 named refs, including the 54
restored symbolic aliases and 34 restored detached HEADs. The entire
named-ref set matched over pinned native Git SSH v2. Loopback HTTP without
login verified each repository detail and its branch and tag inventory.
It compared 3,176 root entries by path, object ID and mode and checked
bounded histories at the captured HEADs. Three empty repositories retained
their unborn HEADs. The same volume restarted in LOCAL mode and passed
current authentication and exact read checks on seven representative
repositories. Both trials removed their test volumes and verified the
active container identity and start time.

The source metadata for 073, 075 and 076 was unavailable during the earlier
source audit. Their fixture refs reflect the exact stored Git observations.
Inventory entries 004, 097, 147 and 150 were outside that 149-archive trial.
The later exact recovery staged 004. The other three remain verified
recovery copies pending a publication-ref decision.
[Exact recovery of archive 004](#recover-the-exact-git-source-for-archive-004).

The Namespace Catalog repository listing exposed a release gap in this trial.
Its bound was 50 repositories per group. Both fresh setup and no-login
restart returned the first 50 of 96 `synapse-linux` repositories with a
truncated page and no continuation relation. Direct stable-ID reads passed
for all 96. The subsequent `REQ-WEB-303` correction adds a bounded continuation
under the group's current listing authorization.
[Catalog pagination evidence](open-development-web-access.md#page-through-a-large-group).

The live preflight checked all seven pending destinations with the active
and staging volumes mounted read-only and networking disabled. LLVM had
147 exact named refs out of 1,984 and the other six had zero. No ref had a
conflicting object ID or symbolic target. The separate SSH capture returned
146 exact refs while import continued. The preflight recorded current
evidence only. The stopped maintenance boundary still requires a fresh
comparison before any publication.

The trials ran `run-homelab-rehearsal.sh`, `run-release-matrix.sh` and
`run-preflight-seven.sh` with the evidence directory as the only argument.
Verify their saved output from the repository root:

```sh
probe=$(cat target/latest-release-rehearsal-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Guarded publication and rollback | `3ce5f1543db76828a90791d4d3f2861a03001820682aadc7e3d661363308d325` |
| Combined archive and LOCAL trial | `988a91a19f612d60e514def4cb9a4730666a941d6f0df92f3979d9c1428fd20f` |
| Active seven-destination preflight | `fdbc2704815acb094e09536316d74567a183dc669de94f9b61d77ac74e915121` |
| Active LLVM SSH capture | `7aa2dcd475247f06e58fc9698dc49a313a0fe74fcc0793a63f70c9fedf6bd714` |
| Qualification receipt | `57d82a35723b78b1a4ac5c3ce0c19ee9bda80f09f4b67d60ebfc0a1a3a759afa` |

#### Browse the complete catalog on the pagination candidate

The laboratory loaded candidate `localhost/magrathea-git:v01-catalog-pages-76b3b8f49ebe`
with image ID `sha256:d2ca2d0cc7d8b00ed34fd7f5fe88d8ca4c00383f9b18147f3744fd4b90287329`.
The JAR in the image matched SHA-256
`76b3b8f49ebe0340a894df9beba2e75d1422457b68d775ce13a5441c1f0325c5`.

A new disposable volume contained the same 149 available archives on
their recorded catalog paths. The trial followed the advertised links
for each group and matched its entire ordered repository list.
`synapse-linux` exposed all 96 repositories in 50- and 46-row pages
during setup and after restarting the packaged service without login.
Native Git SSH v2 matched all 14,183 named refs, including 54 restored
symbolic aliases. The trial also checked 34 restored detached HEADs,
three unborn HEADs, 3,176 root entries and bounded history. Seven
representative repositories passed authenticated HTTP and native Git SSH
after the LOCAL restart. Entries 073, 075 and 076 retain the stored
metadata evidence limit. The trial removed its disposable volume and
verified the original service identity and start time.

The candidate is validated on the laboratory host and awaits active
deployment. The four sources outside this trial are identified above.
The separate publication step still requires its stopped
maintenance boundary and fresh comparison.

The trial ran `bash "$probe/run-paged-archives.sh" "$probe"` with the
evidence directory selected below. Verify the saved results from the
repository root.

```sh
probe=$(cat target/group-repository-pagination-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The trial log SHA-256 is
`5f11faf10ce9a0279f8c2664a5770529dd3410a89e705513288eeaed1a332b94`.
[Catalog pagination evidence](open-development-web-access.md#page-through-a-large-group).

The active LLVM SSH capture at 12:19 UTC on 2026-11-30 returned
155 exact named refs out of 1,984. A subsequent comparison with the
read-only live volume found 156 exact LLVM refs and zero refs on
each of the other six pending destinations. All seven comparisons
found zero unexpected refs, conflicting IDs or conflicting symbolic
targets. The live import worker continued during these observations.
The native SSH capture SHA-256 is
`f7272e2b5819069ffb0271bc3b94fe4c23968e59f4f5099f0bb89b751961185d`.
The read-only comparison SHA-256 is
`589f4089c1756625b93bcc7f8b846a41c971e1e8dcc1dbd39593a00d775c7d6a`.

At 12:27 UTC on 2026-11-30, the same read-only check verified 158
exact LLVM refs and zero refs on the other six pending destinations.
The current image and empty substitute volume passed the stopped
replacement settings check. The transfer and retry workers were live
at the observation. The comparison SHA-256 is
`2e0f6acd42d941525c1bb0206f613ed45239660e9933552a948aaa0c844a6607`.
[Current v0.1 candidate qualification](historical-graphical-cutover.md#qualify-the-catalog-pagination-candidate-against-the-release-checks).

#### Advertise archived symbolic refs over SSH v2

`REQ-SSH-SVC-018` validates the packaged read path with both born and unborn
default branches. The original executable failed both cases at the native
Git comparison. The new SSH infrastructure decorator uses the visible ref
snapshot JGit already selected to complete `symref-target` on a matching
object ID. It reports the resolved leaf like native Git, including chains,
and retains tag peeling and the configured `uploadpack.hideRefs` filter.
The Git Repository Service remains the authority for refs. The accepted SSH
key and stable repository identity still gate the read through the existing
application boundary.

The correction processes one bounded packet at a time in `ls-refs` when the
client requests `symrefs`. A packaged SSH session interleaves three listings
with the option enabled, disabled and enabled. The acceptance cases also
compare prefix-filtered and legacy listings, run a native v2 clone, and
verify the same hosted refs and objects afterward. The affected reactor
passed 111 scenarios and 693 steps, including the architecture stories.
Structurizr exported the updated workspace model.

The corrected executable served the real Glaze archive (098) through a
separate local installation. Native `ls-remote --symref` over SSH matched
native upload-pack over `file://` byte for byte for all 301 refs. The packet
trace includes `refs/remotes/origin/HEAD` with its resolved target
`refs/remotes/origin/main`. The homelab continues to serve its current
installation. The adjustment is read-side transport evidence. Publication
and verification of stored symbolic metadata remain separate import gates.
[Seven-archive image and rollback rehearsal](historical-graphical-cutover.md#qualify-the-ssh-symbolic-ref-image-and-rollback).

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc018PackagedIT -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  '-Dtest=ReqSshSvc*AcceptanceTest,ReqSshSvc015PackagedIT,ReqSshSvc016PackagedIT,ReqSshSvc018PackagedIT,ReqArch001AcceptanceTest' \
  -Dsurefire.failIfNoSpecifiedTests=false verify
probe=$(cat target/ssh-symbolic-refs-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Packaged RED | `a039abe2ef805536c83ded47a4d0f1497a15f37ed2bcc60d00b72e5c754ab5c8` |
| Affected reactor | `26f53b9ffa3be7da0c5b4034967230d41476efaf40b729c9e2d5ca7830e11c65` |
| Qualified executable | `0f4f59b6e4206751e0fad69937099a1b032c9d5de01a0ffb0023231aee439ca8` |
| Glaze native ref listing | `d283e897424884ab5091166dc5833730173a4dc56d1fcb87df75540cc0faa1fb` |

### Prepare the captured symbolic HEAD on two empty retry destinations

Two verified retry bundles carry symbolic source `HEAD` values. The
destination catalog still reported unborn `main` for both stable repository
IDs. A conditional update selected the branch recorded in each capture,
with unborn `main` as the expected prior value. Each change used the
admitted LOCAL default-branch resource for its exact repository ID.

Independent `git clone --mirror` operations over pinned SSH verified the
unborn `refs/heads/feature/initial-runtime` for 053 and
`refs/heads/therock-10.0` for 125. Both clones had zero refs and zero
objects. The source captures still require publication of their 135 and
404 refs. The import register records the timestamped native observations
while those destinations remain pending.

```sh
run=$(cat target/homelab-import-all-location)
(cd "$run" && sha256sum --check STAGED-HEAD.SHA256SUMS)
python3 "$run/write-import-report.py" "$run"
```

| Evidence | SHA-256 |
|---|---|
| Native clone of 053 | `2a2834d44a8547dce659b61b5bfd4e095b1feebb94cd7bcecb022941c34c97f5` |
| Native clone of 125 | `a1ba4adad3dcf37c2915fd098697c624cd6ad503548d5ffacaed424655ca9cb7` |

### Store and restore the three held bundles on the homelab

The bundle recovery copies for 097, 147 and 150 were checked against their
recorded SHA-256 digests and loaded into separate bare repositories with
native Git. The recovered payloads contained all original objects visible
in the three local sources. Their original Git stores each had zero direct
refs. Entry 150 had a detached `HEAD`. Entries 097 and 147 lacked a resolved
`HEAD` and the recovery manifests preserve the independently found commits.

The package was stored under the separate Docker recovery volume
`magrathea-v01-recovery-53f0de1bb602`. Docker mounted it for UID and GID
10001, with directory mode 0700 and file mode 0600. After the writer
container exited, an independent container mounted the volume read-only
and verified the package checksums, reconstructed each exact detached
commit and ran `git fsck --full --strict --no-dangling`.

| Inventory entry | Recovered commit | Verified objects |
|---|---|---:|
| 097 | `cf5ac2eb7b9660794f26f274975066f33359c63e` | 2,573 |
| 147 | `9b43d671640f227277dad68002679f9857aba336` | 2,327 |
| 150 | `f783fedb9bea2ec7de941f6da4e02f4a4596b29e` | 11,145 |

The live instance retained its container identity, image and start time.
This rehearsal recorded all three entries as `ARCHIVE_REF_PENDING`.
Entries 097 and 147 still await the named-ref decision. The later 150
rehearsal validates its original detached form for a future publication.
The inventory records the verified storage location for each recovery copy.

```sh
run=$(cat target/homelab-import-all-location)
package=$(cat "$run/homelab-recovery-pack-location")
(cd "$package" && sha256sum --check EVIDENCE.SHA256SUMS)
```

The recorded commands were `python3 "$package/prepare.py" "$run" "$package"`
and `python3 "$package/store-and-restore.py" "$PWD" "$package"`.

| Evidence | SHA-256 |
|---|---|
| Payload checksum manifest | `53f0de1bb602a57e3ba95c5d37b51c29a6da2483eac9fa66ce20735dc44b64cc` |
| Native homelab restoration | `bdd3bb42422f4104659a9b5b127896c515253cfd24087b61d54a459193a6e943` |
| Recovery receipt | `342cbbd4058a54cc696cf548f12bc62ad8ae4f217ddb60bf909def72d4bf3975` |

### Rehearse archive 150 with its original detached HEAD

The source for 150 has zero named refs and a detached `HEAD` at
`f783fedb9bea2ec7de941f6da4e02f4a4596b29e`. Its shallow boundary is
that same commit. Native Git cloned an exact reconstruction of the
source's 1,156 objects with a one-commit history. The held standalone
bundle preserves every source object and supplies verified ancestors.
A second native reconstruction kept the same detached `HEAD` and
zero named refs while exposing 442 commits and 11,145 reachable objects.
Both native reconstructions passed strict `fsck`.

The candidate mounted the held package read-only and unpacked 150 into
a new UUID-addressed reftable store on the disposable installation.
The trial set the unpacked pack files to the exact 0600 mode required by
the SSH runtime before starting the service. Protocol v2 advertised
only the exact `HEAD`. A native clone retained that detached commit,
zero named refs, all 442 commits and all 11,145 reachable objects.
The clone passed strict `fsck`. HTTP without login verified the
same detached commit, 29 root entries and a 32-commit history window.
On a separate workstation copy, Chromium opened that commit without
credentials and used **Open Raw** for the 13,369-byte README. The
rendered bytes matched the native blob.

The original shallow storage control had working ref, tree and
one-commit history reads. It advertised the exact detached `HEAD`
over SSH. Its SSH clone exited 128 because the required shallow
boundary was missing from the pack exchange. The native control sent
`shallow-info` with the exact boundary. The packaged exchange omitted
that packet and the client reported the missing parent object.
This was a compatibility gap on the earlier image.
The shallow archive now passes after the SSH Transport correction.
[Corrected candidate](#preserve-the-original-shallow-boundary-for-archive-150).
The complete recovered bundle passed the clone check with the same
ref posture.

The combined trial covered **151 of 153** catalog entries, 14,189
named refs, 3,290 root entries and nine LOCAL restart samples. It
followed the two `synapse-linux` catalog pages of 50 and 47
repositories. Cleanup removed the disposable volume and verified the
active container identity. A separate read-only inspection found
that the live destination for 150 still has unborn `refs/heads/main`
and zero refs and objects. The rehearsed detached form requires no
publication branch. Active publication remains pending. The refreshed
`import-report.csv` records it as `STAGED_DETACHED_HEAD_VALIDATED`.

The recorded homelab command is `bash "$probe/run-151-archives.sh" "$probe"`.
The workstation check ran
`python3 "$probe/check-packaged-150.py" "$probe" "$PWD" "$CHROME_BIN"`,
using the installed Playwright Chromium. Verify the saved evidence
from the repository root.

```sh
probe=$(cat target/archive-150-detached-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Original shallow boundary | `4a0264b0932932e31b25b40a4ba54af8525e70f235045dd6c1b8149e400692de` |
| Packaged source and complete-history comparison | `5843e443e0876911fb4e1533d5d6f584c81d5ac179501554d2a2751dfe0e5c0e` |
| Chromium Raw verification | `0e4bbbc557e4cc5b56fcd8e63189cc2c606cf10c9920f00ff6c5ea1b96cd0366` |
| Native shallow protocol trace | `7553a3ebc6fddd9b1ea39da72826ce29a0ca4e294a7547ad6a5887f0d90b62f6` |
| Packaged hosted shallow SSH trace | `8881a2e93bfec1e53cd85c7d33aee4bc1b2f5ecd051e73f6fcfc081d68c7e015` |
| Combined trial log | `8127d3a9df90f79acae39eeca127dfcd6a7cb5338d1d804fc37a7c22b45c3363` |
| Read-only live destination inspection | `5a572f0d9b163071ee9ebda10b59bb8f6b95f93a95224cc2601b9b8a5dc17c62` |

### Preserve the original shallow boundary for archive 150

The `REQ-SSH-SVC-019` candidate restores native SSH fetch for a hosted
shallow store. It recreated archive 150 in the owner-only staging volume
`magrathea-v01-source150-dc1ca5b3b36c` from the original pack and native
metadata. An independent read-only mount matched the 1,156 original
objects, exact detached HEAD, zero named refs and one-commit boundary and
passed strict fsck.

The candidate served all 151 available archive entries on a separate
volume. It matched 14,189 named refs and 3,290 root entries. Protocol v0
and v2 cloned archive 150 with exactly those 1,156 original objects and
preserved its detached HEAD and one-commit boundary. Both native clones
passed strict fsck. The catalog exposed 97 `synapse-linux` repositories in
pages of 50 and 47. All nine LOCAL restart samples passed. Cleanup removed
the test installation and verified the active service identity.

The separate complete-history recovery bundle remains available. Both
representations opened the same exact 13,369-byte README using Chromium's
no-login **Open Raw** path. The refreshed inventory records the original
shallow source as staged and verified. Activation still requires the
maintenance boundary. Entries 097 and 147 still await their publication-ref
decision.

The laboratory commands were `python3 "$probe/stage-150-source.py" "$probe"`
and `bash "$probe/run-151-shallow.sh" "$probe"`.
Verify the saved checksums from the repository root.

```sh
probe=$(cat target/hosted-shallow-ssh-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

[SSH Transport requirement evidence](repository-first-push.md#clone-an-archive-that-is-already-shallow).

### Rehearse all 153 archives with the original unborn references

Archive 097 and archive 147 both record symbolic `HEAD` at
`refs/heads/master` and have zero named refs. Their shallow metadata
identifies one archived commit each. The isolated reconstruction packed
the exact set of locally present Git objects from each source, then
restored the symbolic HEAD and shallow boundary into a UUID-addressable
reftable store. It retained 154 objects for 097 and 74 for 147.
The separate owner-only volume `magrathea-v01-source-unborn-eadcbf1554ac`
passed a read-only comparison of those objects and reference states.

The candidate tested all **153 archives** on one disposable volume.
It matched 14,189 named refs and 3,290 root entries reached through
recorded HEADs. The `synapse-linux` catalog returned 99 repositories in
two ordered pages of 50 and 49 both during setup and after the no-login
restart. Eleven samples passed the subsequent LOCAL restart. The trial
retains the existing original-symbolic metadata limits for 073, 075 and
076. Cleanup removed the test volume and verified the active container.

An ordinary clone of 097 or 147 transferred zero objects, matching
native Git for both protocol versions. Protocol v2 advertised the
unborn `master` from the source. Protocol v0 left the client's chosen
initial branch `main`. The no-login browser showed the unborn default
in each catalog entry, then opened the exact archived commit by ID.
Chromium displayed each project's Raw `LICENSE` with byte equality.
The explicit HTTP trees matched 22 and 30 native root entries for
097 and 147 respectively.

| Evidence | SHA-256 |
| --- | --- |
| Original source staging receipt | `76f26dc5bc31ebf45857d51ec367c87382a5f42446c557da5e6071cc0f924145` |
| Combined 153-archive trial | `969d401f2c8ce06b9c05faa872c246bf4222e147b4337f294ac2082b18ccb6f6` |
| Chromium exact-commit and Raw verification | `14ed7a541c5706ee9ebf642c7cb17f3880258931e55886228ae03b3daf983b7a` |

The focused commands were `bash "$probe/reconstruct.sh"`,
`python3 "$probe/stage-unborn-sources.py" "$probe"`,
`bash "$probe/run-153-native-sources.sh" "$probe"` and
`python3 "$probe/verify-browser.py" "$probe" "$candidate" "$import_run" "$PWD" "$CHROME_BIN"`.
The current candidate and prior import run are selected by the workspace
location files.

### Complete the archived snapshots without adding named references

An explicit native Git v2 fetch of the archived commit succeeded for
097. For 147, validation starting at the exact archived commit exposed
1,124 missing objects in the original partial clone. The independently
verified recovery bundle contained all of them. Selective reconstruction
restored the complete shallow snapshot of 1,198 objects, including all
74 original objects. The reconstructed archive retains the original
one-commit shallow boundary, unborn `master` and zero named refs.
An explicit native Git v2 fetch matched all 1,198 objects and passed
strict fsck started from the exact commit.

The separate owner-only volume `magrathea-v01-snapshot-unborn-3f996c84eb98`
contains the complete one-commit snapshots for both archives. Its
read-only verification ran anchored strict fsck for each exact commit.
The original source snapshots and verified full-history recovery bundles
remain in their respective staging volumes.

The packaged SSH rehearsal reproduced the original 147 failure at
the missing pack object. Protocol-v2 fetch by exact commit ID retrieved
154 objects from the original 097 and 1,198 objects from the reconstructed
147. Both clients retained the source shallow boundary, had zero named
refs and passed strict fsck starting from the fetched commit. Protocol v0
transferred zero objects for the same unadvertised requests, matching the
native control. The verified SSH command shape is
`git -c protocol.version=2 fetch --depth=1 --no-tags --no-write-fetch-head <ssh-url> <commit-id>`.

The second 153-archive rehearsal used the complete shallow snapshot
for 147. Both previously unnamed archives passed strict fsck anchored
at the captured commit. The formerly missing blob at
`.github/ISSUE_TEMPLATE/benchmark_report.yml` for 147 matched the
Git object ID and all 1,160 bytes through the no-login Raw API and
after the LOCAL restart. The catalog and native clone checks verified
the original reference states again.

| Evidence | SHA-256 |
| --- | --- |
| Complete shallow snapshot staging receipt | `7daf26a1c6acc5e8dc0d9bd890da3e62f3c9b51406637a5c11cd27188c8ed0bf` |
| Native SSH explicit fetch | `119bd6d0f567e38a565df4269188216df7769697d8291d29896ab88e68ce3943` |
| Second 153-archive trial | `4a68249fd6758b54e79df4bc645f90a39a61122f8b8274c4dc533bc65bf26d3f` |

The original-source and complete-snapshot shapes are verified in
isolation. Active publishing requires the maintenance window. The
decision to add a named reference for an ordinary clone remains open.

The focused SSH probe ran with
`bash "$probe/snapshot-recovery/run-explicit-fetch.sh" "$probe"`.
The full comparison used
`bash "$probe/snapshot-recovery/run-153-complete-snapshots.sh" "$probe"`.
Verify the archived evidence and both staged-package manifests from the
repository root.

```sh
probe=$(cat target/archived-unborn-stores-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
(cd "$probe/payload" && sha256sum --check SHA256SUMS)
(cd "$probe/snapshot-recovery/payload" && sha256sum --check SHA256SUMS)
```

### Qualify guarded publication of the eleven staged archives

The current hosted-shallow candidate completed two independent
publication rehearsals. The seven-pack trial reused the earlier
143-ref LLVM witness. It verified 10,288 named refs, retained the
17 prior object and configuration files, resumed after interruption
at the pack and detached-HEAD boundaries, and replayed with zero
publication writes. The candidate, previous image and candidate again
opened the same fixture repository IDs.

The second trial created four VANILLA destinations through the previous
image's catalog and retained their exact creation receipts. It imported
004, 097, 150 and 147 into their own fixture Git stores using the checked
source packs. The stopped-installation preflight refused an unexpected
ref and an unexpected shallow marker in 147 before writing any of the
four destinations. Publication resumed after an interruption with
097's pack already present and after another with 150's pack and
shallow marker already present. The prior refs still matched at both
recovery points. The completed replay selected zero writes.

The candidate cloned 004 and 150 and fetched the exact commits of
097 and 147 via native Git SSH. Client copies and the four hosted
stores passed strict fsck at the verified roots. The fixture application
then reopened on the previous image. It could read the four exact
trees and clone 004. The shallow operations for 097, 147 and 150
exited 128 on that image. All stored refs, pack digests, shallow
markers, previously retained objects and Git configuration matched
again after the candidate reopened them. Native Git and HTTP without
login passed on the candidate replay. The destination stores ran
without staging volumes mounted.

The live read-only observation at 13:27 UTC on 2026-11-30 found 179 of
LLVM's expected 1,984 refs and zero refs on each of the other six
destinations. All observed refs matched and both local import workers
were live. The rehearsals cleaned up their separate test resources
and checked the original service identity. The active publication step
still requires the maintenance window and a fresh ref comparison.
Decisions on named refs for 097 and 147 remain pending.

The exact test commands were
`bash "$probe/seven/run-homelab-rehearsal.sh" "$probe/seven"`,
`bash "$probe/run-recovered-four.sh" "$probe"` and
`bash "$probe/preflight/run-preflight-seven.sh" "$probe/preflight"`.
Verify the saved results from the repository root.

```sh
probe=$(cat target/extended-publication-rehearsal-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Seven-pack guarded publication and rollback | `020d7256fa6586c77eb7d6cd2fd775dc2513f2a8414483ac02a1248f8eb9dd90` |
| Four-source guarded publication and rollback | `49dede3b84b80e9c34ca0cdf7377271694b0e992bf337343862ded884cdd962e` |
| Live read-only seven-destination observation | `a62f2b12d5dbe24593d178416f50ce70a552321279d8d19b66bca3ad8fa01233` |

### Verify catalog destinations before live publication

On 2026-11-30 at 13:42 UTC, one read-only SQLite transaction compared
all 153 inventory routes against the active catalog. The inspection
helper mounted the installation volume read-only with networking
disabled. It checked stable Group IDs, repository UUIDs, kind and
state, sibling reservations and exact creation results. The active
container identity and start time matched before and after.

All 150 previously allocated UUIDs matched the register and had a
`READY` VANILLA catalog row, their own stable reservation, and a
completed creation record. The other three entries, 004, 097 and 147,
have existing stable parent groups and no repository or sibling
reservation at their exact names. Use the Namespace Catalog creation
application boundary to admit those three. Retain the existing UUIDs
of the eight other pending destinations.

A separate read-only Git probe observed 183 of LLVM's expected 1,984
named refs. Every observed ref matched. The other six packed
destinations still had zero named refs. Both transfer workers were
live at the observation. Archive 150's existing UUID
`b8c0af6d-4910-4b51-aa98-8a428f1dc432` resolved to a bare reftable
store with unborn `refs/heads/main`, zero refs and objects, no shallow
marker, and no alternates. Its strict fsck passed.

The register retains 142 independently verified prior transfers.
The 11 outstanding entries have qualified staging sources. Live
publication requires comparison against a fresh stopped baseline
before applying the packs. Decisions on published refs for 097 and
147 remain open. [Cold rollback rehearsal](stopped-installation-restore.md#restore-the-pre-publication-volume-on-the-previous-image).

```sh
probe=$(cat target/live-import-cutover-audit-location)
bash "$probe/preflight/run-preflight-seven.sh" "$probe/preflight"
bash "$probe/run-catalog-audit.sh" "$probe"
python3 "$probe/verify-catalog-audit.py" "$probe"
bash "$probe/run-150-preflight.sh" "$probe"
```

Verify the archived observations without rerunning the live probes.

```sh
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Live catalog snapshot | `8d30d30e53c7141d1fb40dc7a9ac0e85ffe5120de31a7511551f83abba49c2c6` |
| Seven live packed destinations | `2224301e1831afc97a752832b5ba80963f90c6bc19e5b725b71a1e23b812a17d` |
| Archive 150 live store | `79ce7e07441ac7826b9ebe2cfad5a646dda0ac6dbd06da4245766ec668210a4f` |

### Run the complete archive collection on a standalone development volume

On 2026-11-30 the laptop opened a separate rootless Podman installation
with the verified hosted-shallow candidate. Its browser address is
`http://127.0.0.1:8086` in the no-login development posture. Native
Git SSH binds to `127.0.0.1:2227` and uses the installation's pinned
host key. The owner-only named volume is
`magrathea-dev-imports-d276412d-data`.

Namespace Catalog admitted all 153 recorded names through its
VANILLA creation boundary and allocated stable IDs for this
installation. The source probe mounted the six homelab volumes
read-only. The import streamed 27,859,958,217 apparent object-store
bytes over pinned SSH, then installed the object stores on the
local volume. Native Git compared the exact ref and HEAD maps,
checked connectivity, and ran strict fsck for the three shallow
archives. It verified 14,189 named refs and the absence of Git
object alternates.

The first service start rejected imported file modes outside the
installation's owner-only requirement. Normalization set regular
files to `0600` and directories to `0700` on the local volume.
The restarted service opened both loopback listeners with only
its own volume mounted.

The initial standalone run retained the stored metadata for 073,
075 and 076. Their original aliases were recovered later.
[Package source recovery](#recover-the-three-package-source-aliases).
Archives 097 and 147 retain unborn `master` and zero named
refs. A native protocol-v2 fetch by captured commit retrieves the
shallow snapshots, while ordinary clone starts empty. Archive 150
retains its detached HEAD and one-commit shallow boundary.

The running installation matched the SSH advertisements for all 153
repositories against native Git. The no-login API matched 3,290
root entries, 52 additional entries at the two captured commit
IDs, and the ordered `synapse-linux` pages of 50 and 49 repositories.
Explicit Git fetch verified 154 objects for 097 and 1,198 for 147.
Native clone verified 1,156 objects at 150's detached HEAD.
Chromium opened both archived commits and their exact Raw LICENSE
bytes without credentials before and after the Podman restart.
The group UUIDs and both archived repository UUIDs matched after
restart. The homelab container identity, image and start time
matched the earlier observation.

One loopback `git ls-remote --refs` took 8.694 seconds after restart
and returned all 31 refs for archive 001. The SSH runtime applies
the installation-wide owner-only storage checks on completion of
each protocol command. This single timing is a workstation
observation. Capacity and latency qualification remain actionable.
[Owner-only inspection improvement](repository-first-push.md#reduce-metadata-reads-during-the-owner-only-tree-check).

The development installation is implemented-and-validated for
this archive set. Its repository IDs are specific to the local
catalog. The active homelab publication remains a separate release
gate.

```sh
probe=$(cat target/dev-open-persistent-location)
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

The installed volume was checked with
`bash "$probe/run-dev-proofs.sh" "$probe"`, which includes the
local container restart.

| Evidence | SHA-256 |
| --- | --- |
| Imported native refs and object connectivity | `0d983f4403de1456d2e4f693a032b09e2747316a9ff05d366c998beddf5adf2d` |
| All live HTTP and SSH comparisons | `9340d13015a3f1443da9e399ac991a824cecc25c49c1394c43a0d9bf80645ce8` |
| Chromium after restart | `d922e5b031b90ffb9acdacafa7804c4c5ad2a74fd887e9aef24fe688601baa1c` |

### Replace the development runtime on the retained volume

On 2026-11-30 the laptop switched to
`localhost/magrathea-git:v01-ssh-storage-walk-a7f08411d63f` on the
same standalone volume. The replacement retained the installation ID,
loopback HTTP and SSH settings, original host key and enrolled client
access. The candidate validated the existing volume read-only before
the switch. The previous container was stopped and retained locally as
`magrathea-dev-imports-d276412d-before-storage-walk`.

The preparation rejected a generic container clone that substituted
the default network mode. The operator created the replacement with
explicit host networking and compared its security settings, mount
and effective arguments to the original. The script waited for both
local listeners and could restore the previous container after a failed
admission check. The observed stop-to-readiness transition took
15.4 seconds.

All nine Group IDs, 153 repository IDs, the `synapse-linux` pagination
and two captured tree responses matched exactly before and after the
replacement. The three native Git SSH listings on each image returned
the same 31 refs for archive 001. The median decreased from
11.040 seconds to 6.561 seconds on the populated laptop volume.

Chromium navigated `synapse-linux` through the two rendered pages of
50 and 49 ordered repository identities. It activated the continuation
by keyboard and verified reload, Back and Forward before opening the
last repository at its exact captured commit. The browser requests
used the loopback no-login posture.

The replacement served all 153 archives through native Git SSH and
the no-login API. The full comparison matched 14,189 named refs,
3,290 default-tree entries and 52 entries at the two retained commit
IDs. Native shallow transfer verified the same object counts for 097,
147 and 150. Chromium matched the captured commits and Raw LICENSE
bytes for 097 and 147. The homelab container ID, image and start time
matched the prior observation.

| Evidence | SHA-256 |
| --- | --- |
| Replacement receipt | `6e65cb8f02f155f1d9bb5c10a9486bffbf9bf375ef5c699f5ac14d5cf2d2495f` |
| Native Git samples and replacement | `b6625a8adec0fc56c1f9a3ccfb40bf43a3d23d0eef788c3dbe78b6368e00a049` |
| Matching catalog and tree snapshots | `18139e548b358fa71fda95c16b59653bc2831667a7e57aa8146d47985e61f637` |
| Full post-replacement API and Git SSH verification | `8bbb57de1c302083d9059f6ade011b18512f2504f051b3888a602df9f0adebf8` |
| Chromium catalog navigation | `536ff515e3c0cc548cfde5e69130e6e06a388216403b491b5a36aa269fb2aaf1` |
| Chromium exact archived commits and Raw reads | `d922e5b031b90ffb9acdacafa7804c4c5ad2a74fd887e9aef24fe688601baa1c` |

```sh
probe=$(cat target/dev-ssh-storage-upgrade-location)
bash "$probe/verify-replacement.sh" "$probe"
python3 "$probe/run-browser-pagination.py" "$probe" "$CHROME_BIN"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

### Reconcile Git metadata for the previously transferred archives

The 2026-11-30 catalog snapshot resolved the active stable repository
UUIDs for the 142 previously transferred archives. A networkless
container mounted the homelab installation read-only. Native Git
compared the complete named ref, symbolic target and `HEAD` maps
with the verified source inventory. All 3,895 named refs resolved
to the recorded object IDs.

The original metadata matched for 78 archives. For 61 archives, the
copy retained the expected pre-reconciliation metadata. Those 61
require 54 symbolic aliases and 34 detached `HEAD` restorations,
with overlap. All 34 exact target commits were already present.
Eleven current default branches resolved to commits. The other
23 current default branches were unborn. At this audit, the stored
state of 073, 075 and 076 matched the fallback inventory. Their
original symbolic metadata was recovered in a follow-up.
[Package source recovery](#recover-the-three-package-source-aliases).

Each symbolic alias conversion retains its current direct object ID
as the Git transaction's expected value. A detached `HEAD` replaces
a born default using its expected resolved OID. Native Git reports
`dangling symref already exists` when a zero OID is supplied for the
unborn case. The stopped-volume procedure verifies the exact old
symbolic target before that mutation and holds the working volume
exclusively throughout. The named alias and `HEAD` changes for each
repository commit together through native Git.

The isolated fixture recreated all 142 ref stores on a temporary
volume and read their Git objects through the actual source volume
mounted read-only. An unexpected extra ref in the final affected
repository stopped the whole preflight before any repair. After
the first successful transaction, the restarted helper admitted
the 60 remaining transactions. Native Git then matched all 142
final ref maps. Two shallow clones verified detached source commits
from the born and unborn cases. The final replay changed zero
fixture files. The active service kept its original identity.

The cutover now includes the metadata reconciliation on the stopped
working copy, alongside publication of the eleven staged archives.
Compare the current maps before applying any changes. The retained
source continues to provide the pre-publication rollback point.
[Working-volume rehearsal](stopped-installation-restore.md#retain-the-stopped-source-during-a-new-volume-cutover).

```sh
probe=$(cat target/reconcile-archive-metadata-location)
bash "$probe/run-catalog-audit.sh" "$probe"
python3 "$probe/build-inventory.py" "$probe" "$(cat target/dev-open-persistent-location)"
bash "$probe/run-metadata-audit.sh" "$probe"
python3 "$probe/derive-repair-plan.py" "$probe"
bash "$probe/run-metadata-repair.sh" "$probe"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Active native Git metadata observation | `2a20e5ae894ac0fcc3795cc7a069155723d280160fee05716a82472405498f5a` |
| Stable-ID metadata reconciliation plan | `62766deda25f873635f875c25dfdcaf7a83ecbe82514535a30c7b101111251eb` |
| Isolated metadata transactions and replay | `bce64268e55bec8b650cd03c6a642b4b08ac7e9f66eea5aadb9f7c8d602ffc78` |
| Native refusal and atomicity checks | `d618741d588315ccb7c36a92dd39466b326aee2e7f2f83d1034bcbe0834b254e` |

### Recover the three package source aliases

The local package source check reopened the original Git directories
for Calamares, Wav2Lip and WhisperX. Native Git matched the complete
267 named refs, object IDs and `makepkg` HEADs against the frozen
captures. Each raw `refs/remotes/origin/HEAD` file contained the
observed target. All six inspected raw files for the aliases and HEADs
had modification times preceding the captures.

| Archive | Original target of `refs/remotes/origin/HEAD` |
| --- | --- |
| 073 | `refs/remotes/origin/cachyos-dev` |
| 075 | `refs/remotes/origin/master` |
| 076 | `refs/remotes/origin/main` |

The refreshed homelab audit matched all 3,895 named ref object IDs.
It identified 64 affected repositories and 57 symbolic aliases,
including the three recovered aliases. The 34 detached HEAD
restorations retained the same source commits. The isolated native
rehearsal covered all 142 repositories and passed complete validation,
interruption recovery and replay. The active homelab service kept
its existing container identity and data.

The development installation now serves all three recovered aliases
over pinned native Git SSH. The update kept the same repository UUIDs,
267 named ref object IDs, captured commit trees and named volume.
Native Git also verified the inverse alias operation on a disposable
repository before the update.

After the development runtime restarted, the read-only native check
matched all 153 repository ref and HEAD maps, 14,189 named refs, 64
non-HEAD aliases and the three shallow boundaries. The SSH regression
compared the three recovered repositories against their complete
ref maps. The updated inventory and stable-ID reconciliation plan
are the reference inputs for the future homelab working copy.

```sh
probe=$(cat target/recovered-package-source-aliases-location)
python3 "$probe/observe-originals.py" "$probe" "$(cat target/homelab-import-all-location)"
bash "$probe/run-metadata-audit.sh" "$probe"
bash "$probe/run-metadata-repair.sh" "$probe"
python3 "$probe/verify-development-metadata.py" "$probe" \
  "$(cat target/dev-ssh-storage-upgrade-location)" "$(cat target/ssh-storage-walk-location)"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Original directories, captures and raw ref files | `e00b52493c99309f669e8974ab2fdb188c39bd73c8cb501beb09702b7ffc77d6` |
| Updated stable-ID reconciliation plan | `2359ec62095b79cb985e50c2671484c222a7801e9b539ed2f889ccf2b769c146` |
| Ref repair rehearsal and replay | `e1c3ddb8fdaa10fc86d532fc5605f9bfa6c16d1b9875a0b6048e31161750e0aa` |
| Development update and native SSH reads | `60a917b2e9ef81c39072c8449e4f42ee10de418aa0ee6a3ae41d89eb37e4f806` |
| Complete development metadata observation | `9f348e0d515037799e1b30b23e8c5144d40e19e5a0c82d6a193ad803d5979597` |

### Verify publication of the complete archive collection

The publication check uses the frozen source inventory and an
installation-specific profile of Group and Repository UUIDs. It checks
the catalog, canonical route reservation and completed creation receipt
before and after reading the UUID-addressed Git stores. Native Git
compares named refs, immediate symbolic targets, HEAD and shallow
boundaries. It also checks that each observed ref and boundary object
exists locally. Temporary containers use a read-only mount of the live
volume. The check verifies the service container identity after cleanup.

The verifier returns `0` for the candidate image with all 153 archives
exact, including 14,189 named refs, 64 non-HEAD symbolic aliases and the
three preserved shallow boundaries. It returns `3` for known remaining
work or the previous image and `4` for detected identity or storage
drift. A deliberate mismatch in the expected UUID for archive 001 was
refused before the native Git inspection container started.

The no-login development installation returned `0` with all 153 archives
exact on the candidate image. Its 14,189 named refs, 64 aliases and three
shallow boundaries matched the frozen inventory.

The homelab read-only run returned `3`. Of the 153 entries, 78 matched
the source, 64 required metadata reconciliation, eight awaited staged
publication and three awaited catalog admission. The old image was
active and 4,117 named refs were present. LLVM held 222 of its 1,984
source refs and all observed LLVM ref IDs matched. The lab retained its
running container identity.

For the cutover, capture the three new UUIDs from the completed catalog
creation receipts on the working volume (004, 097 and 147). Add them to a
copy of the homelab profile and select the running candidate container.
Run the check with writes drained and external admission still closed.
Confirm the browser and native SSH paths separately before reopening
writes. The read-only check covers catalog identity and native storage.

```sh
probe=$(cat target/archive-publication-gate-location)
bash "$probe/run-publication-gate.sh" "$probe" development "$probe/development.json"
bash "$probe/run-publication-gate.sh" "$probe" homelab "$probe/homelab.json"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Development publication result | `d503deb06c8a2288a369e192dd4db05745de94f21f8e1b8fa010cc2cfb209d92` |
| Active homelab observation | `f054c31baea1d025801bcdf8bdb19a035556b019d69c198d068f363751770ce9` |
| Deliberate UUID mismatch | `e2164c49a25ffec6e10b8585ceae443cfbb3b273d9234130d77b058a9faadf38` |
| Qualification summary | `75e108a5e2378c2f71d0e40284a5f7e781297d7455215c7037d6625a7a5c5cc1` |

On 2026-12-02 the active homelab gate returned `0`. It verified all 153
archives on the new named volume, including the three newly admitted
RepositoryIds. The active runtime also passed the LOCAL Chromium journey,
pinned SSH ref read and exact shallow fetch. [Working volume activation](stopped-installation-restore.md#activate-the-verified-working-volume).
