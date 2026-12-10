package works.magrathea.git.acceptance.reservations;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;

public final class SiblingReservationReleaseSteps {
    private static final String NAME = "namespace-catalog.sqlite";
    private static final String TARGET = "team/reclaim";
    private static final String PARENT = "10000000-0000-0000-0000-000000000001";
    private static final String PENDING = "20000000-0000-0000-0000-000000000001";
    private static final List<String> CLAIMED = List.of(
            "INSTALLATION_ROOT/team", "team/child", "INSTALLATION_ROOT/legacy",
            "legacy/repository", "team/held", "team/pending", "team/frozen", "team/intent-only", "INSTALLATION_ROOT/archive");

    private Path installation;
    private Path catalog;
    private Map<String, List<List<String>>> initial;

    @Given("an owner-only stopped catalog with historical reservations and retained ownership evidence")
    public void seed() throws Exception {
        installation = ownerDirectory();
        catalog = installation.resolve(NAME);
        try (var setup = SqliteNamespaceCatalogAdapter.forFile(catalog, 1, 4);
                var begin = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(jdbc(catalog), 1, 4)) {
            setup.initialize().block();
            begin.initialize().block();
        }
        try (var database = connect(catalog); var sql = database.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO namespace_group_catalog VALUES
                      ('%s', 'team','INSTALLATION_ROOT', NULL, 'team'),
                      ('10000000-0000-0000-0000-000000000002','child','%s','%s','team/child')
                    """.formatted(PARENT, PARENT, PARENT));
            sql.executeUpdate("INSERT INTO namespace_group VALUES ('legacy', NULL), ('archive/deep', NULL)");
            sql.executeUpdate("""
                    INSERT INTO catalog_repository VALUES
                      ('30000000-0000-0000-0000-000000000001','legacy','repository','legacy/repository')
                    """);
            sql.executeUpdate("""
                    INSERT INTO vanilla_repository_provisioning VALUES
                      ('30000000-0000-0000-0000-000000000001','team/intent-only','operator','retained')
                    """);
            sql.executeUpdate("""
                    INSERT INTO namespace_repository_catalog
                      (repository_id,parent_group_id,repository_name,repository_kind,repository_state)
                    VALUES ('%s','%s','pending','VANILLA','RECOVERY_REQUIRED')
                    """.formatted(PENDING, PARENT));
            sql.executeUpdate("""
                    INSERT INTO namespace_stable_sibling_reservation VALUES
                      ('%s','held','REPOSITORY','20000000-0000-0000-0000-000000000002')
                    """.formatted(PARENT));
            sql.executeUpdate("""
                    INSERT INTO vanilla_repository_creation_wal VALUES
                      ('50000000-0000-0000-0000-000000000001',1,'%s',
                       '60000000-0000-0000-0000-000000000001','%s','pending','VANILLA','%s',
                       'team/frozen','INTENT','RECOVERY_REQUIRED',1,NULL)
                    """.formatted("sha256:" + "a".repeat(64), PARENT, PENDING));
            try (var insert = database.prepareStatement("INSERT INTO namespace_sibling_reservation VALUES (?, ?)")) {
                var reserved = new ArrayList<>(CLAIMED);
                reserved.addAll(List.of(TARGET, "team/Reclaim", "team/leftover"));
                for (String key : reserved) {
                    String[] pair = key.split("/");
                    insert.setString(1, pair[0]);
                    insert.setString(2, pair[1]);
                    require(insert.executeUpdate() == 1, "The reservation fixture did not persist one exact key");
                }
            }
        }
        secure(catalog);
        initial = snapshot(catalog);
    }

    @When("the installation owner releases the exact unclaimed compatibility key")
    public void release() {
        assertResult(invoke(installation, TARGET), 0, "RELEASED");
    }

    @Then("only that compatibility reservation is removed")
    public void verifyExactEffect() throws Exception {
        var expected = new TreeMap<>(initial);
        expected.put("namespace_sibling_reservation", initial.get("namespace_sibling_reservation").stream()
                .filter(row -> !row.equals(List.of("team", "reclaim"))).toList());
        require(snapshot(catalog).equals(expected), "More than the selected compatibility reservation changed");
    }

    @Then("repeating the release reports the key already absent without changing catalog rows")
    public void verifyRetry() throws Exception {
        byte[] before = Files.readAllBytes(catalog);
        assertResult(invoke(installation, TARGET), 0, "ABSENT");
        require(java.util.Arrays.equals(before, Files.readAllBytes(catalog)), "The absent retry wrote the catalog");
    }

    @Then("current, legacy, reserved and recorded recovery claims prevent release")
    public void verifyClaims() throws Exception {
        var before = snapshot(catalog);
        for (String key : CLAIMED) assertResult(invoke(installation, key), 3, "CLAIMED");
        require(snapshot(catalog).equals(before), "A claimed reservation or its owner evidence changed");
    }

    @Then("an active installation or incomplete catalog refuses release")
    public void verifyUnavailable() throws Exception {
        var before = snapshot(catalog);
        try (var held = OwnerOnlyInstallationLock.acquire(installation)) {
            assertUnavailable(invoke(held.dataDirectory(), "team/leftover"));
        }
        require(snapshot(catalog).equals(before), "A release changed an active installation");
        Path incomplete = ownerDirectory();
        Path database = incomplete.resolve(NAME);
        try (var connection = connect(database); var sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE namespace_sibling_reservation(parent_scope TEXT, sibling_slug TEXT)");
            sql.executeUpdate("INSERT INTO namespace_sibling_reservation VALUES ('team','leftover')");
        }
        secure(database);
        byte[] previous = Files.readAllBytes(database);
        assertUnavailable(invoke(incomplete, "team/leftover"));
        assertUnavailable(invoke(incomplete, "team/missing"));
        require(java.util.Arrays.equals(previous, Files.readAllBytes(database)), "An incomplete catalog changed");
    }

    @Then("a concurrent catalog writer prevents release until the claim can be checked")
    public void verifyWriterRace() throws Exception {
        try (var writer = connect(catalog); var transaction = writer.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            transaction.executeUpdate("""
                    INSERT INTO namespace_stable_sibling_reservation VALUES
                      ('%s','Reclaim','REPOSITORY','20000000-0000-0000-0000-000000000004')
                    """.formatted(PARENT));
            assertUnavailable(invoke(installation, "team/Reclaim"));
            transaction.execute("COMMIT");
        }
        var afterClaim = snapshot(catalog);
        assertResult(invoke(installation, "team/Reclaim"), 3, "CLAIMED");
        require(snapshot(catalog).equals(afterClaim), "Release lost the newly committed compatibility claim");
    }

    @Then("an unexpected side effect rolls the release back")
    public void verifyRollback() throws Exception {
        try (var database = connect(catalog); var sql = database.createStatement()) {
            sql.executeUpdate("""
                    CREATE TRIGGER unexpected_reservation_effect AFTER DELETE ON namespace_sibling_reservation
                    BEGIN
                        DELETE FROM namespace_sibling_reservation WHERE parent_scope='team' AND sibling_slug='Reclaim';
                    END
                    """);
        }
        var before = snapshot(catalog);
        assertUnavailable(invoke(installation, "team/leftover"));
        require(snapshot(catalog).equals(before), "A failing release committed a reservation side effect");
    }

    private static CommandResult invoke(Path root, String key) {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        var startedWeb = new AtomicBoolean();
        var parts = key.split("/");
        var result = MagratheaGitApplication.launch(
                new String[] {"catalog", "release-sibling-reservation", "--data-dir", root.toString(),
                        "--parent-scope", parts[0], "--sibling-slug", parts[1]},
                InputStream.nullInputStream(), () -> null, new PrintStream(output, true, StandardCharsets.UTF_8),
                new PrintStream(errors, true, StandardCharsets.UTF_8), () -> startedWeb.set(true));
        require(result.osLocalCommand() && !startedWeb.get(), "Catalog release started the web runtime");
        return new CommandResult(result.exitCode(), output.toString(StandardCharsets.UTF_8),
                errors.toString(StandardCharsets.UTF_8));
    }

    private static void assertResult(CommandResult result, int code, String outcome) {
        require(result.code() == code && result.output().strip().equals("{\"status\":\"" + outcome + "\"}")
                        && result.error().isEmpty(),
                "Expected " + outcome + " from the release command, received exit " + result.code() + " and " + result.error());
    }

    private static void assertUnavailable(CommandResult result) {
        require(result.code() == 4 && result.output().isEmpty() && !result.error().contains(NAME)
                        && !result.error().contains("leftover"), "An unavailable release disclosed installation data");
    }

    private static Map<String, List<List<String>>> snapshot(Path database) throws Exception {
        var tables = new TreeMap<String, List<List<String>>>();
        try (var connection = connect(database); var sql = connection.createStatement();
                var names = sql.executeQuery("SELECT name FROM sqlite_schema WHERE type='table' ORDER BY name")) {
            while (names.next()) {
                String table = names.getString(1);
                var contents = new ArrayList<List<String>>();
                try (var select = connection.createStatement();
                        var rows = select.executeQuery("SELECT * FROM \"" + table + "\" ORDER BY 1, 2")) {
                    while (rows.next()) {
                        var fields = new ArrayList<String>();
                        for (int index = 1; index <= rows.getMetaData().getColumnCount(); index++) fields.add(rows.getString(index));
                        contents.add(fields);
                    }
                }
                tables.put(table, contents);
            }
        }
        return tables;
    }

    private static Path ownerDirectory() throws Exception {
        return Files.createTempDirectory("reservation-release-",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
    }

    private static void secure(Path file) throws Exception {
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
    }

    private static Connection connect(Path database) throws Exception { return DriverManager.getConnection(jdbc(database)); }

    private static String jdbc(Path database) { return "jdbc:sqlite:" + database.toUri().toASCIIString(); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record CommandResult(int code, String output, String error) {}
}
