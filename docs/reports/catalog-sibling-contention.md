# Serialize concurrent subgroup and repository creation

Namespace Catalog admits a single sibling owner under the tuple of stable
parent Group UUID and exact name. `REQ-WEB-301` runs the packaged application
with the same operator in LOCAL and acknowledged no-login modes. Each posture
is tested with both SQLite rollback-journal and WAL files.

The fixture creates a repository under a separate parent before the race so
the creation writer has already admitted its schema. A test connection holds
an actual SQLite writer reservation while two live HTTP request bodies start.
Both requests use the advertised mutation relations for the vacant sibling.
The test releases the writer while both requests are in flight and expects
one `201 Created` and one RFC 9457 `409` sibling conflict.

## Transaction boundary

In the warmed baseline, the subgroup returned `201` and the repository returned
`500` in all four cases. The packaged application recorded `SQLITE_BUSY` while
the repository transaction tried to change from reading to writing. A cold
fixture had also exercised the lazy schema writer. The test now admits that
schema ahead of the race so the contention targets the ordinary creation path.

The repository begin adapter now executes `BEGIN IMMEDIATE` before reading
the retained creation receipt or the shared sibling reservation. Its existing
busy timeout applies to acquiring the writer. Once SQLite grants the writer,
the transaction reads current ownership and commits the same aggregate,
reservation, grants and versioned intent together. Rollback discards all
changes on failure. The shared reservation and existing caller authorization
still govern the result. Git readiness and exact receipt completion retain
their existing application boundaries.

The fixture compares every tracked owner row, grant, WAL receipt and hosted
directory with the state before the race. It also checks the path-keyed
compatibility reservation. After starting a new executable process over the
same installation, it resolves the same UUID and repeats the competing
command. A winning repository replays its exact body and `Location` and
supports a native empty clone. The retry leaves SQLite and the hosted UUID
inventory unchanged.

The JDBC fixture recorders now recognize SQL `BEGIN IMMEDIATE`, `COMMIT` and
`ROLLBACK` as transaction events. They retain the same assertions over exact
operation order, writes, rollbacks and commit counts.

## Verification

The first cold run reached the response assertion. The Group receipt exposes
its identity in HAL `self`, so the fixture was corrected to use that link for
groups and `Location` for repositories. The warmed RED then produced four
real `SQLITE_BUSY` failures. The first post-fix packaged run passed all four
cases. Existing JDBC recorders initially missed the explicit SQL boundary.
After extending their observation, the final focused run passed eight
scenarios and 139 reported steps, including exact committed begin, same-key
conflict rollback, READY creation and receipt replay.

A separate read-only check ran `PRAGMA integrity_check` and
`PRAGMA foreign_key_check` on the four restarted focused fixtures. Both passed
for two rollback-journal and two WAL databases. The repository won each of
those four races, with one exact durable owner and a distinct ready UUID in
each fixture.

The affected Maven reactor finished with `BUILD SUCCESS`. Its 52 acceptance
runners passed 174 scenarios and 1,635 steps, including the Namespace Catalog
architecture regressions, creation and authorization, exact replay, recovery,
migration, packaged browser and native Git import. The separate SQLite checks
also passed on all four restarted contention databases from this run.

The production Dockerfile's runtime stage packaged the same executable JAR in
the local rootless Podman image `localhost/magrathea-git:sibling-contention-1795701058`.
The `ReqSshSvc012ContainerIT` fixture checked the embedded JAR digest and passed
its eight steps on that image. It created a repository through the no-login
HTTPS catalog, cloned and pushed through the published SSH port with strict
host verification, then confirmed exact creation replay and another native
Git clone, push and fast-forward after replacing the container over the same
installation.

Three additional browser and access runners passed nine scenarios and 121
steps with the same build outputs. They cover the no-login development
command with native SSH, invalid access configurations, the unmodified
packaged browser without injected credentials and the repository Code
navigation and presentation contract.

| Evidence | SHA-256 |
| --- | --- |
| Warmed contention RED, `warmed-red.log` | `b0a03f22aed12f6c633f991cfc9004fcf1684e925657f5004a4d7c73bbbafaed` |
| First packaged GREEN, `green.log` | `04033b70bc9632646a39501ee2619ea93fb51e68eac5e72b80cbaac8b3ecd066` |
| Final focused verification, `focused.log` | `670c6c9e16c1cee76debfc2f782b74ced01c15f24df3e76e410f2c56fd824781` |
| Affected reactor, `affected.log` | `9c54679f901a6cc5293c9402be5ce80e5f34483f64860c1dacee58b76ade407b` |
| Independent SQLite checks, `inspect-writers-focused.log` and `inspect-writers-affected.log` | `d4d97960c3b426ad805fc68abaf061d49adc413cc7afe4c5f840623ab6781120` |
| Executable JAR used for the affected reactor | `8db2724d9ba7e02401218ff8183be31b22387ef4b29326db58b5df82f1fb5419` |
| Local image build, `image-build.log` | `213f7147697f77093c8301c0ec35c34fb0b594aa0730d2900f162587feb1cae8` |
| Rootless container verification, `rootless-bridge.log` | `c0941b0a2ff024d617c4ce9a25b4b89fc4883108dd6a8cd77532fa45730a730e` |
| Browser and access verification, `browser-release.log` | `a584ffbaaa054953c0cdb965d5b6081f95552987d6491650ac6a09dff0402c52` |

```sh
run=$(cat target/catalog-sibling-contention-location)
bash "$run/verify.sh" warmed-red ReqWeb301PackagedIT
bash "$run/verify.sh" focused ReqWeb301PackagedIT,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest,ReqWeb022AcceptanceTest,ReqRepo007AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/affected-runners")"
python3 "$run/inspect-writers.py" "$run/reactor-tmp"
(cd acceptance-tests && MAGRATHEA_BRIDGE_TEST_IMAGE="$(cat "$run/image-tag")" \
  MAGRATHEA_BRIDGE_TEST_JAR_SHA256="$(cut -d' ' -f1 "$run/bridge-jar.sha256")" \
  JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp" \
  java --class-path "$(cat "$run/bridge-classpath")" "$run/RunPackagedBridge.java")
(cd acceptance-tests && TMPDIR="$(cat "$run/chromium-disk-location")" \
  CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
  JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/browser-release-tmp" \
  java --class-path "$(cat "$run/bridge-classpath")" "$run/RunBrowserRelease.java")
git diff --check
```

The wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<runners> -Dsurefire.failIfNoSpecifiedTests=false verify` on Java 21. The packaged processes and external Git fixture use loopback and separate installation scratch directories.

The affected files are the SQLite writer, canonical feature and requirement
index, packaged story runner and steps, and the JDBC observers in
`RecordingSqliteDriver`, `SqliteOnlineVanillaCreationHarness`,
`SqliteOnlineVanillaCreationConflictHarness` and
`CompletedOnlineVanillaRepositoryCreationReplayHarness`. The README, ADR-0017,
C4 workspace and ARC42 building blocks, runtime, risks, glossary and evidence
appendices describe the same boundary.

This work validates the local contention requirement. The historical import and
cutover remain blocked pending access to the actual source set. The documented
homelab address returned `No route to host` on 2026-11-26. [External source evidence](external-git-import-inventory.md).

[Canonical story](../../src/test/resources/features/vanilla-graphical-web.feature) · [Packaged runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb301PackagedIT.java) · [HTTP and SQLite assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PackagedSiblingContentionSteps.java) · [SQLite writer](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteOnlineVanillaRepositoryCreationBeginTransaction.java) · [Release decision](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md#validation).
