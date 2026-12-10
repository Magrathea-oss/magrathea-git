# Rehearse a stopped installation backup and restore

`REQ-SQLITE-019` covers one owner-only single-node installation with the LOCAL
application and native Git over its restricted SSH listener. The test installs
a published governance policy, creates a separate VANILLA repository through
the catalog, and publishes a commit using the advertised SSH URL. The SQLite
catalog retains the exact creation receipt.

## Copy the stopped installation

Stop the application and its SSH listener and wait for both to exit before
copying. Keep the same installation ID and LOCAL configuration with the backup.
The rehearsal puts the host key and all persistent stores in one owner-only
data directory. It copies the complete directory, including SQLite sidecars,
the private Governance Git store and both kinds of hosted repository.

On Linux, with both destinations set to new paths under private parent
directories, the tested copy commands are the following.

```sh
umask 077
mkdir -m 700 -- "$backup" &&
  cp -a -- "$data_dir/." "$backup/"
```

When restoring, use a second fresh directory.

```sh
umask 077
mkdir -m 700 -- "$restored" &&
  cp -a -- "$backup/." "$restored/"
```

Keep the backup stopped. Before opening the restored copy, verify that the
copied files and their owner-only modes match the retained copy. The rehearsal
compares SHA-256 per file and runs `git fsck --strict --full` on the VANILLA,
governed and Governance Git stores. It starts the same executable with the
restored data path, original installation ID and restored SSH host key.

## Migrate existing Group grants

The stopped-service CLI migrates existing Group grants from exact legacy scope
paths to stable Group IDs before the runtime opens any collection.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog migrate-group-grants --data-dir "$restored"
```

`MIGRATED` confirms that the rebuild committed. `ALREADY_CURRENT` confirms
that the current grant table passed admission. Both return exit 0. Exit 2
reports invalid command syntax. Exit 4 covers the installation lock, unsafe or
missing catalog files, and an invalid schema or scope mapping. The stopped
command uses the installation lock and the existing transactional grant
migration. It resolves exact Group routes to previously allocated Group IDs.
Identity and Access retains grant authority. Namespace Catalog supplies the
stable identity mapping.

## Packaged verification

The first experiment opened a collection directly after sign-in on the legacy
copy. Authorization encountered the old schema before the usual catalog
initialization. The executable RED then reached the new stopped command and
failed because the command was absent.

The fixture stops the original process before committing a representative
path-keyed grant table in a SQLite WAL. A separate fixture writer leaves the
committed WAL on disk and exits. The fixture places the two existing bare
repositories under the former hosted root and then takes the byte-verified
backup. It runs the offline migration twice on the disposable source. The
packaged runtime opens the collection directly, preserving catalog UUIDs,
grants, exact idempotency receipt, and the native refs of the governed and
private repositories. Startup converges the former hosted layout. A later
native push advances only this disposable source.

The fresh restore includes the committed WAL and the original hosted layout.
The same offline command migrates the restored grants and replays as current.
The same credentials and pinned SSH host key work against a new JVM. A native
clone retrieves the original commit and README. A native push confirms write
access. The retained backup's file bytes and modes still match the stopped
source inventory. The command also refuses a running installation and fails
closed on a legacy grant with no matching stable Group ID. That refusal
preserves the legacy table and grants.

The focused run passed one scenario and 12 reported steps. The affected Maven
reactor passed 27 projects and 113 scenarios across 18 runners, with 795
reported steps. All 17 ARC42 documents rendered. Structurizr exported the C4
workspace to JSON, and `git diff --check` passed.

```sh
run=$(cat target/local-backup-rehearsal-location)
bash "$run/verify.sh" red ReqSqlite019PackagedIT
bash "$run/verify.sh" green-final ReqSqlite019PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
git diff --check
```

The local wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with Java 21 and private workspace temporary files.

| Evidence | SHA-256 |
| --- | --- |
| Executable RED, `red.log` | `00898d9bea17732244b7cc9efbb9611561f42b79cf4a3a326ecca8db6e173f31` |
| Focused GREEN, `green-final.log` | `25e549eb8f608a75d7c0fc56706e406454af99c0902483ae5f82b02b69318cc3` |
| Affected reactor, `affected.log` | `72cbc93568115921fb6ae8ea2a4549d7ecbfb19508b69a015ce09cb5d0182731` |
| Executable JAR | `60373fa859219cba13ac0425929cb4cd970a66ce15d1e23085a2529bdd0177c0` |

The broader release remains planned. [Path-only Group identity assignment](legacy-group-migration.md) now has packaged verification. The [historical repository command](historical-repository-admission.md) covers exact selected UUIDs. Inventory and admission verification of the full historical repository set remain actionable.
The rehearsal covers one stopped installation and a committed WAL. Online
backup, off-host retention, crash-during-copy handling, RPO/RTO, and supported
deployment policies remain open.

[Executable requirement](../../src/test/resources/features/sqlite-operational-boundaries.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite019PackagedIT.java) · [Catalog command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogGroupGrantMigrationCommand.java).

## Restore the pre-publication volume on the previous image

The 2026-11-30 homelab Docker rehearsal verified cold rollback before
reopening writes. The isolated installation used the previous LOCAL image
and four preallocated VANILLA repositories with retained creation receipts.
A fifth repository received two native Git commits over pinned SSH. Its
stable RepositoryId, branch head, complete commit history and README were
verified through native clone and loopback HTTP.

1. Stop the fixture and copy its owner-only data to a dedicated backup
   volume with `cp -a --reflink=auto`. Compare the source and backup
   manifests, including file digests, modes and owners.
2. Publish archives 004, 097, 147 and 150 to the fixture using the guarded
   staging procedure. Verify loopback HTTP reads and native SSH clone or
   explicit fetch for all four on the candidate image. Stop the candidate.
3. Restore the retained snapshot to a fresh named volume. The restore
   rejected an incorrect expected digest before writing. The restored
   volume matched the retained snapshot before the listener started.
4. Start the previous image on the restored volume. Verify the four exact
   creation receipts, their original unborn state and the same two Git
   commits and RepositoryId in the fifth repository. Verify the retained
   backup digest again.
5. Reopen the separate published fixture volume with the candidate image.
   All four archives served the same Git and HTTP results. Guarded replay
   preserved their object and configuration state without source mounts.

The fixture used the candidate image
`sha256:1b86b5f628d4225ed29e9fc874537e24d4ba580e31bc066539e7a447f4850fad`
and the previous image
`sha256:ce9e1d4fe733764a5c8fc00603a2441d154dcfa6e3e08c23ee9d377179e6cf89`.
The observed active container ID, image and start time matched before and
after the rehearsal. The procedure restores pre-publication data. Recovery of
pushes accepted after reopening writes remains open.

A separate read-only measurement used `du --one-file-system -s -B1` and
`df -B1 --output=avail` on the homelab Docker filesystem.

| Capacity observed or estimated | Bytes |
| --- | ---: |
| Active volume allocated | 67,103,584,256 |
| Staged Git pack directories allocated | 17,445,470,208 |
| Available at measurement | 173,282,750,464 |
| Estimated two full volume copies plus staged packs | 151,652,638,720 |
| Estimated remaining capacity | 21,630,111,744 |

The active allocation and free space can change during import. Repeat the
capacity check at the maintenance window. Full live backup and restore
duration remain unmeasured.

```sh
probe=$(cat target/stopped-publication-rollback-location)
bash "$probe/run-stopped-restore.sh" "$probe"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Cold snapshot manifest | `847ae33c49602452b760b6c3190d2de24f8aa86d59b695b3772a89ca4717e294` |
| Restore and replay, `homelab-stopped-restore.jsonl` | `4e806ab2aa99df9c118958d3842390477cae864fe8f4600530a1005a3d586ffd` |
| Capacity calculation, `capacity-budget.json` | `fbb19a5c3b9c06649428fd0cdd6c42671a1a619c210ac0da899c42cdd0c90168` |

[Guarded publication and previous-image behavior](external-git-import-inventory.md#qualify-guarded-publication-of-the-eleven-staged-archives).

## Verify permission repair on the restored copy

The updated candidate rehearsal recreated two representative mode
differences on a disposable restore after verifying the cold snapshot.
It set a witness Git loose object to `0444` and the corresponding
repository configuration to `0644`. A guarded repair refused an
additional unplanned mode difference before changing either expected
file. After the fixture removed that extra entry, the repair changed
only the two expected regular files to `0600`.

The entire restored volume again matched the original snapshot by
file bytes, ownership and mode before the prior image opened it.
The retained backup kept its exact digest. The prior image served
the same repository UUID and both previously published commits through
Git SSH, and replayed the four exact catalog creation results.

The live preflight found mode differences while LLVM writes were in
progress. Repeat the check after the writers drain and the installation
stops. Unknown ownership, node types or unexpected paths require explicit
operator inspection before repair. [Homelab observation](historical-graphical-cutover.md#qualify-the-owner-only-storage-candidate-on-the-homelab).

## Retain the stopped source during a new-volume cutover

The homelab rehearsal starts with an isolated LOCAL installation on
the prior image. Its catalog holds the eight existing archive
destinations and a separate repository with two native Git commits.
The source LLVM repository holds the 206 captured refs. There are
three additional archive names to admit during the cutover.

1. Stop the source installation and seal its file bytes, modes and
   owners in a sorted manifest. Copy the complete source into one
   fresh named working volume. Check the working copy against the
   source manifest before starting the candidate. A wrong expected
   digest is refused before the copy writes.
2. Create the three missing destinations through Namespace Catalog
   on the working volume. Retain the eight existing repository UUIDs
   and their exact creation receipts.
3. Publish the staged Git sources into the working volume. Keep
   the source volume stopped and check its manifest before rollback.
4. Verify the candidate using the working volume. Start the previous
   image directly on the stopped source. Check the eight original
   destination IDs and receipts, 206 LLVM refs, and both witness
   commits. Verify that the three additional destinations are absent
   from the original catalog.
5. Stop the previous image and reopen the working volume with the
   candidate. Repeat the Git and HTTP checks with the no-login
   development posture confined to the fixture loopback listeners.

The candidate served all 11 archives and 10,294 named refs from the
same working volume. The checks covered exact commit trees, native
SSH archive reads, guarded pack and ref publication, resumption after
interruption, and replay without publication writes. The reopened
candidate used the working volume independently of the staged sources.
The source manifest matched before rollback and again after stopping
the previous image. The production service's container ID, image and
start time matched before and after the trial.

Retaining the original provides a local rollback target before
reopening user writes. Independent backup and recovery from storage
failure remain separate deployment requirements.

After trial cleanup the live volume allocated 70,685,089,792 bytes
and its Docker filesystem had 169,457,991,680 available bytes.
Using the previously measured 17,445,470,208 bytes for the staged
packs, one complete working copy plus those packs was estimated at
88,130,560,000 bytes. The observed headroom was 81,327,431,680
bytes. Recheck capacity after draining writes in the maintenance
window. The fresh read-only Git check matched 215 of LLVM's 1,984
refs and recorded zero refs on the other six packed destinations.

```sh
probe=$(cat target/retained-source-cutover-location)
bash "$probe/run-cutover.sh" "$probe"
bash "$probe/preflight/run-preflight-seven.sh" "$probe/preflight"
bash "$probe/read-capacity.sh" "$probe"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

The sealed source manifest SHA-256 was
`542fbf0fbc588611746e2c0ba4452b9372127f29115586b62fc0ea4742aa0484`.
The rehearsal log SHA-256 is
`97ab34cc44ab30a1b91e2fb15aaef40f86f172ae791c7bfb6dd8166672da716c`.

### Recheck the staged inputs before maintenance

On 2026-11-30 a networkless, read-only helper matched the candidate
image ID, eleven-layer count and embedded JAR digest on the homelab.
It verified the five retained staging manifests and all 112 files they
list for the eleven pending archives. A deliberately wrong expected
manifest digest for archive 004 stopped the check before any payload
file was accepted. Both runs removed their helpers and preserved the
running service identity.

The live filesystem observation left about 79.5 GB of estimated
headroom after one full working copy and the allocated bytes of all
five staging volumes. This estimate counts the entire staged footprint
as additional publication space. Repeat the capacity and owner-only
checks after draining writes, then seal and copy the stopped source.

```sh
probe=$(cat target/archive-cutover-input-check-location)
bash "$probe/run-cutover-input-check.sh" "$probe"
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```

The staged input qualification SHA-256 is
`70deba5158d668ba20e906c7aadb37027853a3d095254f0188f917c3c8adbfdc`.

### Record the 2026-12-01 live publication attempt

Maintenance drained the archive transfer clients and verified owner-only
permissions on the original homelab volume. The first two copy attempts
failed while ordering the source manifest. The original installation
reopened after each attempt. The two empty working volumes were verified
and removed.

The next attempt wrote NUL-delimited metadata and content hashes from the
stopped source. The file copy into the new volume slowed substantially.
The operator verified a replacement GNU tar stream on an isolated partial
copy with 6,251 files, preserved ownership, modes and a hard link. The
replacement coordinator inherited the same stopped original and working
volume. Its read of the source manifest stalled before publication. The
working copy was partial at the end of that attempt. Catalog admission
and Git ref publication on that copy remained pending.

The recovery stopped the copy coordinator and started the same original
container and volume. Docker confirmed the original image, container ID
and volume. The host reported severe memory pressure. The original
container recorded zero memory-limit and OOM events.

HTTP returned at 05:57:33 UTC. Chromium signed in with the retained LOCAL
administrator, opened the exact captured commit in `synapse-linux/synapse-lie`
and required another sign-in after reload. The original SSH listener
confirmed the enrolled key against the pinned host key and refused a shell
request. A native `git ls-remote --refs` read timed out after 240 seconds.
The operator retained the separate partially copied volume for the next run.

### Prepare the working volume while the source serves requests

On 2026-12-02 the operator reused the partially copied volume. A transient
systemd unit limited memory, CPU and I/O scheduling weight. The copy mounted
the original read-only in a private mount namespace. Rsync completed with
6,126,257 regular files transferred and 29,782,658,898 bytes sent as file
contents. All 63 HTTP checks against the original succeeded during the copy.

The source inventory held 8,278,133 loose Git objects. Archives 125, 128 and
132 accounted for 6,440,452 of those objects and held zero pack files. A
separate fixture verified that native `git prune-packed` kept the full
object ID set, including unreachable objects, and retained the branch tip.
The operation on the working volume removed those 6,440,452 duplicates
after validating and copying the staged packs.

A read-only `rsync --dry-run --checksum` comparison found zero changes
between the original and the copy. Source fingerprints taken on either
side of the comparison matched. The fingerprint includes the hosted Git
tree's inode metadata and the hashes of durable root files. It excludes the
owner marker that the installation lock creates and removes. The isolated
fixture detected changed file bytes even with the same size and timestamp.

### Activate the verified working volume

The candidate ran on temporary loopback ports while the original served
requests. It admitted the three missing repositories through Namespace
Catalog with exact receipt replay. Native Git published eleven archives
and reconciled the other 64. Three refs in `synapse-linux/synapse-lie`
advanced as verified fast-forwards. The read-only gate then matched all
153 archive identities, 14,189 named refs, 64 symbolic aliases and the
three original shallow boundaries. Chromium and the pinned SSH client
passed before activation, including exact shallow fetches for 097, 147
and 150.

At the switch the stopped source matched the verified online fingerprint.
The candidate opened `magrathea-v01-local-data-4292dcdec38c` on the existing
loopback HTTP and SSH ports. The monitor observed 49 seconds between the
stop request and confirmation that both listeners were available. The
previous container and its original volume were retained offline.

On the active container, the full 153-archive gate passed again. Chromium
signed in and opened archive 004 at its captured commit. Native Git matched
all six refs of 004 and fetched the exact shallow boundary for 147. The
same pinned protocol-v2 `ls-remote --refs` for 001 that timed out after
240 seconds on the previous installation returned all 31 refs in 6.849
seconds on the activated volume.

```sh
probe=$(cat target/homelab-incremental-cutover-location)
(cd "$probe" && sha256sum --check --strict EVIDENCE.SHA256SUMS)
```
