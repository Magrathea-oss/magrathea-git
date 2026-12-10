package works.magrathea.git.acceptance.reqweb003;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.InputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedBackupRehearsalSteps {
    private static final String CATALOG = "namespace-catalog.sqlite";
    private static final String WAL = CATALOG + "-wal";
    private static final String CURRENT_HOSTED = "hosted-repositories";
    private static final String LEGACY_HOSTED = "repositories";
    private static final String CREATE = "{\"name\":\"backup-sample\"}";
    private static final String README = "# Catalog data and Git history at the backup point\n";
    private static final String MAIN = "refs/heads/main";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final PackagedLocalRecoverySteps packageRuntime = new PackagedLocalRecoverySteps();
    private final String idempotencyKey = UUID.randomUUID().toString();
    private Path source;
    private Path work;
    private Path backup;
    private Path restored;
    private Path writer;
    private String repositoryCollection;
    private String repositoryId;
    private String governedId;
    private String cloneUrl;
    private String originalCommit;
    private String originalPolicy;
    private String governedRefs;
    private String receipt;
    private String location;
    private List<List<String>> catalogFacts;
    private Map<Path, String> backupFiles;

    @Given("the packaged LOCAL installation has a published policy and a VANILLA repository created through the catalog and populated by native Git")
    public void preparePackagedBackupSource() throws Exception {
        packageRuntime.prepareInstallation(true);
        source = packageRuntime.dataDirectory();
        work = source.getParent();
        packageRuntime.launch("backup-source-initial", source);
        String operator = packageRuntime.authenticate();
        var groups = json(packageRuntime.request("/api/groups", operator, null, null)).path("groups");
        require(groups.size() == 1 && "development".equals(groups.get(0).path("slug").asText()),
                "The published sample must create one real development namespace");
        repositoryCollection = "/api/groups/" + groups.get(0).required("groupId").asText() + "/repositories";
        var samples = json(packageRuntime.request(repositoryCollection, operator, null, null)).path("repositories");
        require(samples.size() == 1 && "review-sample".equals(samples.get(0).path("name").asText()),
                "The catalog must expose the prepared governed sample");
        governedId = samples.get(0).required("repositoryId").asText();
        var created = create(operator);
        receipt = created.body();
        location = created.headers().firstValue("Location").orElseThrow();
        var detail = JSON.readTree(receipt);
        require("READY".equals(detail.path("repositoryState").asText())
                        && "VANILLA".equals(detail.path("repositoryKind").asText()),
                "The original creation must commit a ready VANILLA result");
        repositoryId = detail.required("repositoryId").asText();
        cloneUrl = json(packageRuntime.request(location, operator, null, null)).path("_links")
                .path("urn:magrathea-git:rel:clone-ssh").required("href").asText();
        writer = work.resolve("original-writer");
        packageRuntime.git(work, "clone", cloneUrl, writer.toString());
        originalCommit = publish(writer, README, "Publish the original backup state");
        require(remoteTip().equals(originalCommit), "Native Git did not publish the original ref");
        packageRuntime.stopRuntime();
        catalogFacts = catalogFacts(source);
        originalPolicy = policyTip(source);
        governedRefs = nativeRefs(hosted(source, governedId));
        require(!governedRefs.isBlank() && originalPolicy.matches("[0-9a-f]{40}"),
                "The backup needs real governed objects and a published private policy");
    }

    @Given("the stopped installation has path-keyed Group grants committed in its SQLite WAL and the former hosted storage layout")
    public void leaveCommittedLegacyWal() throws Exception {
        require(Files.notExists(source.resolve(".installation.lock.owner")), "The source installation must be stopped");
        String result = packageRuntime.run(List.of("python3", "-c", """
                import os
                import sqlite3
                import sys

                os.umask(0o077)
                con = sqlite3.connect(sys.argv[1])
                assert con.execute('PRAGMA journal_mode = WAL').fetchone() == ('wal',)
                con.execute('PRAGMA wal_autocheckpoint = 0')
                con.executescript('''
                    PRAGMA foreign_keys = ON;
                    BEGIN IMMEDIATE;
                    ALTER TABLE current_group_permission_grant RENAME TO rehearsal_stable_grants;
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN ('REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    );
                    INSERT INTO current_group_permission_grant
                        SELECT principal_id, canonical_route, permission
                        FROM rehearsal_stable_grants JOIN namespace_group_catalog USING (group_id);
                    DROP TABLE rehearsal_stable_grants;
                    CREATE INDEX current_group_permission_scope_lookup
                    ON current_group_permission_grant(permission_scope, permission, principal_id);
                    COMMIT;
                ''')
                assert con.execute('SELECT permission_scope FROM current_group_permission_grant').fetchall()
                assert not con.execute('PRAGMA foreign_key_check').fetchall()
                print('Legacy grants committed', flush=True)
                # The fixture leaves the committed WAL on disk before any last-connection checkpoint.
                os._exit(0)
                """, source.resolve(CATALOG).toString()), work, Map.of(), null);
        require("Legacy grants committed".equals(result) && Files.size(source.resolve(WAL)) > 32,
                "Expected a stopped database with committed legacy grants in its WAL");
        Files.move(source.resolve(CURRENT_HOSTED), source.resolve(LEGACY_HOSTED));
    }

    @When("the operator copies the stopped installation and runs the packaged Group-grant migration on the disposable source")
    public void backUpAndContinueSource() throws Exception {
        backupFiles = files(source);
        backup = copyIntoNewDirectory(source, "pre-migration-backup");
        require(backupFiles.equals(files(backup)), "Stopped copy did not retain the source bytes and modes");
        migrateGroupGrants(source);
        packageRuntime.launch("backup-source-migrating", source);
        verifyActiveCatalog();
    }

    @Then("the packaged migration preserves the exact Group and Repository identities and current grants")
    public void verifyMigrationOnSource() throws Exception {
        verifyAuthority(source);
        String later = publish(writer, "# Written after the backup\n", "Advance the disposable source");
        require(!later.equals(originalCommit) && remoteTip().equals(later),
                "The disposable source must be observably newer than the stopped backup");
        packageRuntime.stopRuntime();
    }

    @When("the operator restores the pre-migration copy into a fresh installation directory")
    public void copyBackupIntoFreshDirectory() throws Exception {
        restored = copyIntoNewDirectory(backup, "restored-installation");
    }

    @Then("the restored bytes include the committed WAL and the original native Git authority")
    public void verifyRestoredFilesBeforeStarting() throws Exception {
        require(backupFiles.equals(files(restored)) && Files.size(restored.resolve(WAL)) > 32,
                "The pre-start restored installation must match the stopped copy, including its SQLite WAL");
        require(nativeRefs(hosted(restored, LEGACY_HOSTED, repositoryId)).contains(originalCommit + " " + MAIN),
                "Native Git did not recover the original public ref from the restored files");
        for (Path authority : List.of(hosted(restored, LEGACY_HOSTED, repositoryId),
                hosted(restored, LEGACY_HOSTED, governedId), restored.resolve("governance.git"))) {
            packageRuntime.git(work, "--git-dir=" + authority, "fsck", "--strict", "--full");
        }
    }

    @Then("the packaged Group-grant migration runs before the restored installation opens the original collection and replays the exact creation receipt")
    public void verifyRestoredRuntime() throws Exception {
        migrateGroupGrants(restored);
        packageRuntime.launch("backup-restored-runtime", restored);
        verifyActiveCatalog();
        verifyAuthority(restored);
        require(remoteTip().equals(originalCommit), "The live restored SSH listener must advertise the pre-migration ref");
        packageRuntime.git(work, "clone", cloneUrl, "restored-writer");
        require(Files.readString(work.resolve("restored-writer/README.md")).equals(README),
                "A native clone must retrieve the stopped backup's actual objects");
    }

    @Then("the migration command refuses a live installation and preserves the legacy grants of a separate installation with an unmapped Group scope")
    public void refuseUnsafeMigration() throws Exception {
        verifyRefusal(restored);
        require(catalogFacts.equals(catalogFacts(restored)), "The live migration attempt changed the restored authorities");
        Path rejected = copyIntoNewDirectory(backup, "unmapped-group-scope");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + rejected.resolve(CATALOG).toUri() + "?mode=rw");
                var sql = connection.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            connection.setAutoCommit(false);
            sql.executeUpdate("INSERT INTO namespace_group(path, parent_path) VALUES ('unmapped', NULL)");
            require(sql.executeUpdate("UPDATE current_group_permission_grant SET permission_scope = 'unmapped'") > 0,
                    "The rejection fixture requires existing legacy grants");
            connection.commit();
        }
        var before = legacyGrants(rejected);
        verifyRefusal(rejected);
        require(before.equals(legacyGrants(rejected)), "A rejected Group mapping modified legacy schema or grants");
    }

    @Then("the retained backup stays byte-identical after the restored installation accepts Git writes")
    public void verifyIndependentBackup() throws Exception {
        String restoredWrite = publish(work.resolve("restored-writer"), "# A new restore-only write\n", "Write to the restored installation");
        require(remoteTip().equals(restoredWrite) && !restoredWrite.equals(originalCommit),
                "The restored SSH listener must authorize new writes using the same key and grants");
        packageRuntime.stopRuntime();
        require(backupFiles.equals(files(backup)), "The restored runtime must leave the pre-migration backup byte-identical");
    }

    private void verifyActiveCatalog() throws Exception {
        String operator = packageRuntime.authenticate();
        var repositories = json(packageRuntime.request(repositoryCollection, operator, null, null)).path("repositories");
        require(repositories.size() == 2 && java.util.Set.of(repositoryId, governedId).equals(
                        java.util.Set.of(repositories.get(0).required("repositoryId").asText(),
                                repositories.get(1).required("repositoryId").asText())),
                "The migrated group must list exactly the original repository identities");
        var replay = create(operator);
        require(receipt.equals(replay.body()) && location.equals(replay.headers().firstValue("Location").orElseThrow()),
                "The catalog must reauthorize and replay the original creation exactly");
    }

    private void verifyAuthority(Path installation) throws Exception {
        require(catalogFacts.equals(catalogFacts(installation)), "The packaged migration changed stable catalog or grant facts");
        require(Files.notExists(installation.resolve(LEGACY_HOSTED)), "The packaged runtime did not converge the old hosted root");
        require(originalPolicy.equals(policyTip(installation)) && governedRefs.equals(nativeRefs(hosted(installation, governedId))),
                "The packaged migration changed the frozen governance or hosted ref authority");
    }

    private void migrateGroupGrants(Path installation) throws Exception {
        var command = migrationCommand(installation);
        require(packageRuntime.cli(command, null).lines().anyMatch(line -> line.equals("{\"status\":\"MIGRATED\"}")),
                "The stopped command did not migrate existing legacy grants");
        require(packageRuntime.cli(command, null).lines().anyMatch(line -> line.equals("{\"status\":\"ALREADY_CURRENT\"}")),
                "Reopening the migrated grant authority must report that it is current");
    }

    private void verifyRefusal(Path installation) throws Exception {
        String result = packageRuntime.rejectedCli(migrationCommand(installation), 4);
        require(result.lines().anyMatch(line -> line.equals("Group grant migration unavailable. Stop the service and check the owner-only catalog and its exact Group mappings."))
                        && !result.contains("SQLITE_") && !result.contains("SQLException") && !result.contains("\"status\""),
                "The stopped command must refuse the request without disclosing the rejected database facts");
    }

    private static List<List<String>> legacyGrants(Path installation) throws Exception {
        return readRows(installation, List.of(
                "SELECT type, name, sql FROM sqlite_schema WHERE tbl_name = 'current_group_permission_grant' AND sql IS NOT NULL ORDER BY 1, 2",
                "SELECT principal_id, permission_scope, permission FROM current_group_permission_grant ORDER BY 1, 2, 3"));
    }

    private static List<String> migrationCommand(Path installation) {
        return List.of("catalog", "migrate-group-grants", "--data-dir", installation.toString());
    }

    private static List<List<String>> catalogFacts(Path installation) throws Exception {
        return readRows(installation, List.of(
                "SELECT group_id, slug, scope, canonical_route FROM namespace_group_catalog ORDER BY group_id",
                "SELECT repository_id, canonical_path FROM catalog_repository ORDER BY repository_id",
                "SELECT repository_id, parent_group_id, repository_name, repository_kind, repository_state FROM namespace_repository_catalog ORDER BY repository_id",
                "SELECT principal_id, group_id, permission FROM current_group_permission_grant ORDER BY 1, 2, 3",
                "SELECT repository_id, principal_id, permission FROM current_repository_permission_grant ORDER BY 1, 2, 3",
                "SELECT repository_id, lifetime_governance_family, write_state FROM repository_governance_metadata ORDER BY repository_id"));
    }

    private static List<List<String>> readRows(Path installation, List<String> queries) throws Exception {
        List<List<String>> results = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + installation.resolve(CATALOG).toUri() + "?mode=ro");
                var statement = connection.createStatement()) {
            try (var violations = statement.executeQuery("PRAGMA foreign_key_check")) {
                require(!violations.next(), "The catalog failed its foreign-key check");
            }
            for (String query : queries) {
                try (var rows = statement.executeQuery(query)) {
                    while (rows.next()) {
                        List<String> row = new ArrayList<>();
                        for (int column = 1; column <= rows.getMetaData().getColumnCount(); column++) row.add(rows.getString(column));
                        results.add(List.copyOf(row));
                    }
                }
            }
        }
        return List.copyOf(results);
    }

    private HttpResponse<String> create(String operator) throws Exception {
        var response = packageRuntime.request(repositoryCollection, operator, idempotencyKey, CREATE);
        require(response.statusCode() == 201, "The exact retained creation must return its original 201");
        return response;
    }

    private static JsonNode json(HttpResponse<String> response) throws Exception {
        require(response.statusCode() == 200, "The packaged catalog must be available to the original administrator");
        return JSON.readTree(response.body());
    }

    private String publish(Path checkout, String content, String message) throws Exception {
        Files.writeString(checkout.resolve("README.md"), content);
        packageRuntime.git(checkout, "add", "README.md");
        packageRuntime.git(checkout, "commit", "--quiet", "-m", message);
        packageRuntime.git(checkout, "push", "origin", "HEAD:" + MAIN);
        return packageRuntime.git(checkout, "rev-parse", "HEAD");
    }

    private String remoteTip() throws Exception {
        return packageRuntime.git(work, "ls-remote", cloneUrl, MAIN).split("\t", 2)[0];
    }

    private String policyTip(Path installation) throws Exception {
        return packageRuntime.git(work, "--git-dir=" + installation.resolve("governance.git"), "rev-parse", "refs/heads/governance");
    }

    private String nativeRefs(Path repository) throws Exception {
        return packageRuntime.git(work, "--git-dir=" + repository, "for-each-ref", "--format=%(objectname) %(refname)");
    }

    private static Path hosted(Path installation, String id) {
        return hosted(installation, CURRENT_HOSTED, id);
    }

    private static Path hosted(Path installation, String directory, String id) {
        String storageId = Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.US_ASCII));
        return installation.resolve(directory).resolve(storageId + ".git");
    }

    private Path copyIntoNewDirectory(Path origin, String name) throws Exception {
        Path directory = Files.createDirectory(work.resolve(name),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        packageRuntime.run(List.of("cp", "-a", "--", origin + "/.", directory.toString()), work, Map.of(), null);
        return directory;
    }

    static Map<Path, String> files(Path root) throws Exception {
        Map<Path, String> contents = new TreeMap<>();
        try (var tree = Files.walk(root)) {
            var paths = tree.iterator();
            while (paths.hasNext()) {
                Path path = paths.next();
                String mode = PosixFilePermissions.toString(Files.getPosixFilePermissions(path, NOFOLLOW_LINKS));
                if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
                    require(mode.equals("rwx------"), "Backup directories must be owner-only");
                    contents.put(root.relativize(path), mode);
                } else {
                    require(Files.isRegularFile(path, NOFOLLOW_LINKS) && mode.equals("rw-------"),
                            "Backup must contain only owner-only regular files: " + root.relativize(path));
                    var digest = MessageDigest.getInstance("SHA-256");
                    try (InputStream input = new DigestInputStream(Files.newInputStream(path), digest)) {
                        input.transferTo(java.io.OutputStream.nullOutputStream());
                    }
                    contents.put(root.relativize(path), mode + " " + HexFormat.of().formatHex(digest.digest()));
                }
            }
        }
        return Map.copyOf(contents);
    }

    @After("@REQ-SQLITE-019")
    public void closePackagedRuntime() throws Exception { packageRuntime.cleanUp(); }

    private static void require(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
}
