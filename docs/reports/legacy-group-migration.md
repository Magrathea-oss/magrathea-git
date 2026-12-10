# Admit legacy Group identities on a stopped installation

The packaged command assigns stable UUIDs to Groups that exist only in the
legacy path catalog. It retains every already assigned Group UUID and
reconstructs parent links from exact admitted paths.

Start from an owner-only copy of a stopped installation. Keep the original
stopped backup for recovery.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog migrate-legacy-groups --data-dir /absolute/path/to/installation-copy
```

The JSON result reports `groupsAssigned` and `grantsMigrated`. After a completed
run, a repeat reports zero assignments and unchanged grant authority. Exit 2
indicates invalid syntax. Exit 4 indicates that the installation lock, file
layout, Group hierarchy, sibling claims, or grant mapping failed admission.
The diagnostic omits tenant paths and SQL details.

Namespace Catalog owns Group identity and parent relationships. The command
uses the existing `Group` factories and allocates random UUIDs for new Groups.
The legacy path supplies the exact mapping used for parent resolution and the
one-time translation of Identity and Access grants. The existing Group-grant
schema checks and exact tuple comparison apply to the conversion. One SQLite
writer transaction records stable Group rows, Group sibling reservations and
current grants. A rejection rolls back these records together. The command
also retains compatibility reservations for legacy repositories, including
repositories that still await authoritative kind and readiness admission.

## Verify the migration on the executable

The packaged test prepares an existing stable Group and a real private
governance commit. A separate legacy hierarchy starts with only path identities
and owns a UUID-addressed bare repository. Native Git publishes a commit
through the packaged listener before the catalog is put in legacy grant form.

Two stopped command invocations verify identity assignment, exact stable
parent links, preservation of grant tuples, and an unchanged logical catalog
on replay. The restarted production application opens the legacy repository
from the collection addressed by its migrated Group UUID. Authorized attempts
to claim the same subgroup or repository name return sibling conflicts.
Native Git clones the exact original commit, then pushes to the same bare
repository UUID. The native policy commit remains unchanged.

Three negative rows reject an inconsistent parent path, a legacy Repository
claiming the same sibling as a Group, and an unsupported grant schema.
The result preserves the pre-attempt logical SQL schema and tuples. The
unsupported grant schema exercises rollback after the Group mapping and
reservation work has begun.

An independent CLI probe starts with only the original path table and legacy
grant schema. The executable creates the stable schema, assigns three Group
IDs, checks SQLite integrity, and replays without changing any assignment.

The missing command produced RED in all four packaged scenarios. The final
focused run passed four scenarios and 26 reported steps. The affected Maven
reactor passed 119 scenarios and 860 reported steps across 21 runners and 27
projects. This includes the stopped backup rehearsal, separate Group-grant
migration, exact legacy VANILLA admission and packaged browser recovery. All
17 ARC42 documents rendered, the C4 workspace exported to JSON, and `git diff --check` passed.

```sh
run=$(cat target/legacy-group-migration-location)
bash "$run/verify.sh" red-v2 ReqSqlite020And021PackagedIT
bash "$run/verify.sh" green-final ReqSqlite020And021PackagedIT
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
jdk="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin/java"
jar="$PWD/bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar"
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  python3 "$run/path-only-probe.py" "$jdk" "$jar" "$run/reactor-tmp"
git diff --check
```

The local wrapper invokes `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with Java 21 and a workspace temporary directory. The packaged fixture uses Linux and native Git 2.56.1.

| Evidence | SHA-256 |
| --- | --- |
| Executable RED, `red-v2.log` | `0a4c5865074bbbfb8c2dfb9c9ff0199b06ca9990f38f57f7cadd0fc586477ed0` |
| Focused GREEN, `green-final.log` | `041da39f8a63860fc87746018fa74d3b1570d2be60fce4506225f00f601a63a7` |
| Affected reactor, `affected.log` | `80ad1ef9f4085d7197da9505ba6692a355ffc649d1fb7dce2aea595187f711d6` |
| Executable JAR | `928d0dc7e6b47125fab34959f7be71469e222adfdd5ad11e1c2303b68da6e3e6` |

After Group migration, the [stopped historical repository command](historical-repository-admission.md) verifies kind and readiness and promotes stable Repository reservations. Inventory and verification of the full historical repository set remain release gates.

[Executable requirements](../../src/test/resources/features/sqlite-operational-boundaries.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite020And021PackagedIT.java) · [Migration adapter](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteLegacyGroupMigration.java) · [Stopped backup rehearsal](stopped-installation-restore.md).
