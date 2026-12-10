# Admit existing repository storage on a stopped installation

## Inventory the stopped copy

After assigning stable Group identities, run the read-only inventory against
the same stopped backup copy that will be used to rehearse admission.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog inventory-legacy-repositories --data-dir /absolute/path/to/installation-copy \
  --limit 20
```

The command returns JSON with `entries` sorted by canonical Repository UUID.
Each entry carries a UUID, a `kind` when supported by the catalog and one of
the following statuses.

| Status | Evidence |
| --- | --- |
| `ADMISSIBLE` | The catalog, native hosted Git and applicable private policy support the selected historical admission. |
| `ALREADY_ADMITTED` | The same evidence holds and the exact `READY` state, stable sibling claim and historical readiness record exist. |
| `CATALOG_UNVERIFIED` | The catalog cannot establish the historical candidate or its admission state. `kind` is `null`. |
| `AUTHORITY_UNVERIFIED` | The catalog establishes the candidate, but existing hosted Git or private governance cannot prove readiness. |

Use `--after-repository-id UUID` with `nextAfterRepositoryId` to continue.
A `null` continuation identifies the last page. Inspect one to twenty rows per
invocation, using a smaller limit when verification takes longer. The owner-only
installation lock covers one page at a time. Keep the copy stopped and unchanged
between pages. The command reads legacy catalog UUIDs and opens each corresponding
bare repository by UUID. Repositories awaiting import and directories without a
legacy catalog row require separate inventory. Explicit admission always checks
the evidence again.

Exit status 0 means a page was produced. Inspect the per-row statuses before
selecting admission candidates. Status 2 means invalid arguments, and status 4
means the page could not be produced, including when the service is running or
an invalid persisted UUID prevents reliable enumeration.

`REQ-SQLITE-024/025` first failed at the previously missing operator
command. The first focused GREEN passed eight scenarios and 53 reported steps
across inventory and admission. It checked one UUID per page, both repository
kinds, an already-admitted UUID, missing native objects, conflicting catalog
claims, preservation of the catalog and refs, and refusal on a live installation.
An independent packaged probe against the former storage layout returned 25
UUIDs in pages of 20 and 5, then an empty terminal page. Native Git verified both
original fixture repositories. The other 23 rows carried incomplete catalog
evidence. SQLite and both Git stores retained their file hashes. The probe also
verified invalid page bounds and cursor rejection.

The final affected Maven reactor passed 139 scenarios and 1,115 reported
steps across 29 runners and 27 projects with zero failures or errors. This
includes the no-login development browser, authenticated LOCAL recovery,
current-grant checks, native clone and push, and verification of the original
governed commit. All 17 ARC42 documents rendered, the C4 workspace exported to
JSON, and `git diff --check` passed.

| Inventory evidence | SHA-256 |
| --- | --- |
| Missing command, `red.log` | `f2536aa3d37146214fc1c1315b464ed0b549f06c9864a36c7224db14ae061eaf` |
| Focused verification, `green.log` | `0ef3207c52198e8434287aa81b6d9f7e21d53b19a4db3f586cb77d77d2c64ead` |
| Former-layout probe, `inventory-probe.log` | `5d51e6aa1b269e88193a6b4923583cf3a4f9b7fdc40b930b862058f280d9fb24` |
| Final affected reactor, `affected.log` | `ef596c8dcce4c24fc62e70c6dd7374b18927f2311e7ddc10a1ca0ea1d1358138` |
| Executable JAR | `739753d9681e080f1d7788a6c6a6187012e2764d626e173bb7ed2ae1e638949c` |

```sh
run=$(cat target/historical-repository-inventory-location)
previous=$(cat target/historical-repository-admission-location)
bash "$run/verify.sh" red ReqSqlite024And025PackagedIT
bash "$run/verify.sh" green ReqSqlite024And025PackagedIT,ReqSqlite022And023PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
jdk="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin/java"
jar="$PWD/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  python3 "$run/inventory-probe.py" "$jdk" "$jar" "$run/reactor-tmp" "$previous/reactor-tmp"
git diff --check
```

The wrapper uses `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate scratch storage for Java and the browser. The packaged probe uses Java 21 and native Git 2.56.1.

[Inventory CLI](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogLegacyRepositoryInventoryCommand.java) · [Catalog application query](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/InventoryLegacyRepositories.java) · [Canonical stories](../../src/test/resources/features/sqlite-operational-boundaries.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite024And025PackagedIT.java).

[Shared stopped-installation wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/StoppedLegacyRepositoryEvidence.java) · [Read-only SQLite window and shared admission checks](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteLegacyRepositoryMigration.java) · [Operator guide](../../README.md) · [Release migration status](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md#migration).

## Restore reftable discovery on a stopped trial copy

Three historical homelab installations used the same bare SHA-1 reftable
layout but lacked the two files Git uses to discover it. After stable Group
migration, affected legacy entries reported `AUTHORITY_UNVERIFIED`. This
status covers several failures. Confirm the selected UUID and format before
using this procedure. [Observed homelab evidence](historical-graphical-cutover.md#rehearse-three-historical-installations-on-homelab-docker-engine).

Make an independent, stopped trial copy and retain a pristine backup. Run
the following Bash block with the installation owner's UID. Set `installation`
to the absolute, canonical path of the trial copy and `repository_id` to the
exact catalog UUID. A container rehearsal can bind just the owner-only trial
at `/installation` and disable networking. The procedure uses native Git with
`git init --ref-format=reftable`, GNU tar, and coreutils. It accepts one physical
location, the original bare SHA-1 reftable format, owner-only storage, and
either missing markers or marker bytes matching the native Git template.

```bash
(
  set -euo pipefail
  umask 077
  fail() { printf '%s\n' "$*" >&2; exit 1; }
  export LC_ALL=C
  [[ ${installation:?} == /* && $(realpath -e -- "$installation") == "$installation" ]]
  [[ ${repository_id:?} =~ ^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$ ]]
  name=$(printf %s "$repository_id" | base64 | tr '+/' '_-' | tr -d '=\n').git
  bare=''
  for root in "$installation/hosted-repositories" "$installation/repositories"; do
    [[ ! -L $root ]] || fail "Symbolic hosted storage root"
    candidate=$root/$name
    if [[ -e $candidate || -L $candidate ]]; then
      [[ -z $bare && -d $candidate && ! -L $candidate ]] || fail "Ambiguous or unsafe hosted storage"
      bare=$candidate
    fi
  done
  [[ -n $bare && -d $bare/objects && -d $bare/reftable && -f $bare/config ]]
  [[ $(stat -c '%u:%a' -- "$installation" "${bare%/*}" | sort -u) == "$(id -u):700" ]]
  unsafe=$(find "$bare" \( ! -uid "$(id -u)" -o \
    ! \( -type d -perm 0700 -o -type f -perm 0600 \) \) -print -quit)
  [[ -z $unsafe ]] || fail "Hosted storage must be owner-only regular files and directories"
  for path in commondir objects/info/alternates objects/info/http-alternates; do
    [[ ! -e $bare/$path && ! -L $bare/$path ]] || fail "Hosted storage has an external location"
  done

  scratch=$(mktemp -d "$bare/.reftable-rehearsal.XXXXXXXX")
  trap 'rm -r -- "$scratch"' EXIT
  native_git() {
    env -i PATH="$PATH" LC_ALL=C HOME="$scratch" GIT_CONFIG_NOSYSTEM=1 \
      GIT_CONFIG_GLOBAL=/dev/null GIT_OPTIONAL_LOCKS=0 timeout 5m git "$@"
  }
  config() { native_git config --file "$bare/config" --no-includes "$@"; }
  [[ $(config --type=bool --get core.bare) == true ]]
  [[ $(config --type=int --get core.repositoryformatversion) == 1 ]]
  [[ $(config --get extensions.refstorage) == reftable ]]
  object_format=$(config --get extensions.objectformat || [[ $? == 1 ]])
  [[ -z $object_format || $object_format == sha1 ]]
  if config --name-only --get-regexp '^(include|includeif)\.'; then
    fail "Hosted storage has a Git configuration include"
  fi
  [[ ! -e $bare/refs || -d $bare/refs ]]

  authority() {
    tar --sort=name --numeric-owner -C "$bare" -cf - config objects reftable | sha256sum
  }
  before=$(authority)
  template=$scratch/template.git
  native_git init --quiet --bare --ref-format=reftable --initial-branch=main --template= "$template"
  for marker in refs/heads HEAD; do
    if [[ -e $bare/$marker ]]; then
      [[ -f $bare/$marker ]] && cmp -s -- "$template/$marker" "$bare/$marker" || fail "Unexpected $marker"
    fi
  done
  mkdir -p -m 0700 -- "$bare/refs"
  for marker in refs/heads HEAD; do
    if [[ ! -e $bare/$marker ]]; then
      chmod 0600 -- "$template/$marker"
      ln -T -- "$template/$marker" "$bare/$marker"
    fi
  done

  [[ $(native_git --git-dir="$bare" rev-parse \
    --is-bare-repository --show-object-format --show-ref-format) == $'true\nsha1\nreftable' ]]
  [[ $(native_git --git-dir="$bare" symbolic-ref HEAD) == refs/heads/main ]]
  native_git --git-dir="$bare" fsck --full --strict --no-dangling
  [[ $(authority) == "$before" ]] || fail "Hosted Git authority changed"
  printf 'Verified native discovery for %s (%s)\n' "$repository_id" "${before%% *}"
)
```

The exclusive link operation publishes each complete marker without replacing
an existing file. The `refs/heads` marker becomes visible first. On a failure,
retain the output and start again from the pristine backup after diagnosing
the cause. The strict native checks must pass before selecting the trial for
catalog inventory and admission. Rerun inventory and check the selected UUID
for `ADMISSIBLE` or `ALREADY_ADMITTED`. Governance and current grants retain
their existing catalog checks.

The exact block passed with Git 2.53.0 on Docker Engine 29.1.3. It recovered
all seven UUIDs on three new trial copies and verified them again on replay.
All seven retained their `config`, objects and reftable hashes. Three legacy
candidates moved from `AUTHORITY_UNVERIFIED` to `ADMISSIBLE`, and the three
pristine backups matched their pre-test hashes. Local Git 2.56.1 controls
verified recovery and replay with zero or one existing marker, and refusal
for an unexpected marker, two physical locations, external object storage
and a missing reachable commit.

The workstation evidence directory is recorded in
`target/reftable-operator-rehearsal-location`.

| Stopped-copy recovery evidence | SHA-256 |
| --- | --- |
| Exact extracted Bash block, `restore-markers.sh` | `d30472fc7edb6d0e9766dcf9a95ffbc1e32835ec434a6b82e753068b330d6a44` |
| Local native Git controls, `local-controls.log` | `fdb16cf89aa1ef08183bc790a9af6b646c24b078c91377aeec91097d9c88d12a` |
| Homelab trials and inventory, `homelab-rehearsal.log` | `ea233b5cd7a41041545edd2d9f9436816afdfb7b74ceb2062b77bbd3e1bcaae7` |

The affected reactor passed nine Cucumber scenarios and 66 reported steps
across 27 Maven projects. The first attempt stopped at loopback socket
creation inside the sandbox. The retry with loopback available passed the
same three runners. ARC42 rendered 17 documents and `git diff --check` passed.

```sh
run=$(cat target/historical-repository-inventory-location)
bash "$run/verify.sh" reftable-runbook-loopback \
  ReqSqlite022And023PackagedIT,ReqSqlite024And025PackagedIT,ReqWeb300PackagedIT
git diff --check
```

The wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with the fixture Java and browser directories. The passing `reftable-runbook-loopback.log` has SHA-256 `a98124b840558f6bd669bb239c6b832a28c9d6f01936c33bd3a705a9b39764cd`.

## Admit a selected repository

Use the packaged command for one exact historical Repository UUID. Prepare
the catalog's stable Group identities first and keep the stopped backup for
recovery. The command acquires the owner-only installation lock and examines
the retained catalog evidence and existing native Git storage.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog admit-legacy-repository --data-dir /absolute/path/to/installation-copy \
  --repository-id 01234567-89ab-4cde-8012-3456789abcde
```

A successful response contains the selected `repositoryId`, `kind`, and
`effect`. `ADMITTED` indicates that the ready state and sibling reservation
were recorded. `REPLAYED` indicates that the catalog already holds the exact
historical admission. Both exit with status 0. Invalid arguments exit with 2.
Unavailable or conflicting evidence exits with 4 and a bounded diagnostic.
The command uses exactly one UUID-addressed directory from the current or
former hosted root. It checks owner-only storage, bare SHA-1 format and
native `git fsck --full --strict` on the stored objects. Native verification
uses up to five minutes per selected repository and a bounded process. An
installation with both physical locations for the UUID must resolve that
ownership before admission.

## Authority and preserved state

Namespace Catalog resolves the exact legacy route, parent Group UUID,
repository name and sibling ownership. VANILLA requires the retained
positive provisioning record and verified absence of a private binding.
GOVERNED requires a writable historical catalog record, a strictly verified
pinned private binding and immutable policy, and agreement with the retained
lifetime family. Missing Git objects, missing or malformed policy authority,
and competing kind evidence refuse admission.

The external capability ports supply hosted-storage and governance facts
to the application use case. One SQLite writer transaction rechecks the
candidate and records the current Repository state, its stable reservation,
and an immutable historical readiness record. The migration preserves
existing grants, legacy records, native objects and refs, and the private
policy store. Existing online creation WAL entries belong to their original
commands. The historical readiness record is separate retained evidence.
The restricted SSH read path for historical VANILLA uses the exact
readiness record and the stable sibling owner after resolving the same
authoritative UUID. Current direct READ and PUSH grants still govern use.
The existing online path continues to require its matching completed WAL.

## Verify on the packaged runtime

The fixture starts with actual offline VANILLA provisioning and a published
governed sample restored to the historical catalog shape. It publishes a
native Git commit before migration and checks the original governed and
private Git commit IDs. The missing packaged command causes the initial RED.

The package then admits both UUIDs and exercises exact replay. The
catalog retains their parent and grants and records separate historical
readiness evidence with an unchanged online WAL. After restart, a live
authenticated API request opens the original governed commit by object ID.
A native clone through the advertised SSH URL retrieves the original VANILLA
commit and README. Native push then advances the same bare repository UUID.

Separate refusal examples preserve the logical catalog and native refs for
missing UUID-addressed storage, a ref with missing objects, competing
VANILLA and GOVERNED claims, unavailable pinned governance, and a private
binding that contradicts a VANILLA claim.

An independent CLI run admits and replays both kinds from a stopped copy
whose bare repositories are exclusively in the former hosted root. The
command leaves that layout in place and creates no online creation result.

The final focused run passed six scenarios and 38 reported steps. The affected
Maven reactor passed 137 scenarios and 1,100 reported steps across 28 runners
and 27 projects. It includes the online creation, SSH authorization, pinned
policy, stopped restoration and packaged browser regressions. All 17 ARC42
documents rendered, the C4 workspace exported to JSON and `git diff --check`
passed.

```sh
run=$(cat target/historical-repository-admission-location)
bash "$run/verify.sh" red ReqSqlite022And023PackagedIT
bash "$run/verify.sh" green-final ReqSqlite022And023PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
jdk="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin/java"
jar="$PWD/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  python3 "$run/former-root-probe.py" "$jdk" "$jar" "$run/reactor-tmp"
git diff --check
```

The local wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify`. The packaged fixture uses Java 21 and native Git 2.56.1.

| Evidence | SHA-256 |
| --- | --- |
| Missing command, `red.log` | `fa5471e071365ed911309c6cf446fc5c8a901b9c716e76e4cbbccbca958700e5` |
| Focused verification, `green-final.log` | `48cf476fe998d36571598c9b11c03573e74373e7521e9918d433792b7f892aca` |
| Affected reactor, `affected.log` | `f5582603a3d45a0211c0d3a817b4c91cde5539b8296cf5d385dd2c5900804a1f` |
| Executable JAR | `437aa9582981f58281f6572a54547863df5f694ee223dc6a501af67a56d292ca` |

The executable tests cover representative isolated data. Inventory execution
and admission verification across the full historical repository set and the
combined first-release evidence remain pending.

[Executable requirements](../../src/test/resources/features/sqlite-operational-boundaries.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite022And023PackagedIT.java) · [Operator command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CatalogLegacyRepositoryAdmissionCommand.java) · [Group migration](legacy-group-migration.md) · [Stopped backup rehearsal](stopped-installation-restore.md).

[Application use case](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/AdmitVerifiedLegacyRepository.java) · [Catalog transaction](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteLegacyRepositoryMigration.java) · [SSH route resolver](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/SqliteSshRepositoryRouteResolver.java).
