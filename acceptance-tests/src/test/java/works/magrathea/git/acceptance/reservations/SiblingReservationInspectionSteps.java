package works.magrathea.git.acceptance.reservations;

import io.cucumber.java.After;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

public final class SiblingReservationInspectionSteps {
    private static final String DATABASE = "namespace-catalog.sqlite";
    private static final String ROOT_SCOPE = "INSTALLATION_ROOT";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private Path installation;
    private Path catalog;
    private Connection writer;
    private byte[] databaseBefore;
    private byte[] walBefore;
    private CommandResult report;

    @Given("an owner-only installation copy with historical sibling reservations and mixed catalog records")
    public void seedMixedCatalog() throws Exception {
        installation = ownerDirectory();
        catalog = installation.resolve(DATABASE);
        try (var adapter = SqliteNamespaceCatalogAdapter.forFile(catalog, 1, 4)) {
            adapter.initialize().block();
        }
        writer = connect(catalog);
        try (var statement = writer.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA wal_autocheckpoint=0");
            statement.executeUpdate("""
                    INSERT INTO namespace_group_catalog VALUES
                      ('10000000-0000-0000-0000-000000000001', 'team', 'INSTALLATION_ROOT', NULL, 'team'),
                      ('10000000-0000-0000-0000-000000000002', 'tools', '10000000-0000-0000-0000-000000000001',
                       '10000000-0000-0000-0000-000000000001', 'team/tools')
                    """);
            statement.executeUpdate("INSERT INTO namespace_group VALUES ('offline', NULL)");
            statement.executeUpdate("""
                    INSERT INTO catalog_repository VALUES
                      ('20000000-0000-0000-0000-000000000001', 'offline', 'legacy', 'offline/legacy')
                    """);
            statement.executeUpdate("""
                    INSERT INTO namespace_repository_catalog(repository_id, parent_group_id, repository_name, repository_kind, repository_state) VALUES
                      ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001',
                       'online', 'VANILLA', 'READY')
                    """);
            statement.executeUpdate("""
                    INSERT INTO namespace_stable_sibling_reservation(parent_group_id, admitted_name, owner_type, owner_id) VALUES
                      ('10000000-0000-0000-0000-000000000001', 'pending', 'REPOSITORY', '20000000-0000-0000-0000-000000000003')
                    """);
            statement.executeUpdate("""
                    INSERT INTO namespace_sibling_reservation VALUES
                      ('INSTALLATION_ROOT','team'), ('team','tools'), ('offline','legacy'), ('team','online'), ('team','pending'),
                      ('INSTALLATION_ROOT','stale-root'), ('team','stale-child')
                    """);
            statement.execute("PRAGMA wal_checkpoint(TRUNCATE)");
            statement.executeUpdate("INSERT INTO namespace_sibling_reservation VALUES ('team', 'from-wal')");
        }
        Path wal = catalog.resolveSibling(DATABASE + "-wal");
        for (var path : List.of(catalog, wal, catalog.resolveSibling(DATABASE + "-shm"))) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
        }
        databaseBefore = Files.readAllBytes(catalog);
        walBefore = Files.readAllBytes(wal);
        require(walBefore.length > 0, "The fixture must retain an uncheckpointed committed key");
    }

    @When("the installation owner inspects the sibling reservations before starting the service")
    public void inspect() {
        report = invoke(installation);
        require(report.command() && !report.startedWeb(), "The catalog inspection started the web runtime");
    }

    @Then("the report lists only unmatched compatibility keys in stable order")
    public void verifyReport() throws Exception {
        var json = resultBody(report);
        require(!json.path("truncated").asBoolean(true)
                        && keys(json).equals(List.of(ROOT_SCOPE + "/stale-root", "team/from-wal", "team/stale-child")),
                "Inspection did not preserve the exact reservation matches and order");
    }

    @Then("the catalog and its committed write-ahead log remain unchanged")
    public void verifyReadOnly() throws Exception {
        require(java.util.Arrays.equals(databaseBefore, Files.readAllBytes(catalog))
                        && java.util.Arrays.equals(walBefore, Files.readAllBytes(catalog.resolveSibling(DATABASE + "-wal"))),
                "Inspection wrote to the catalog or committed WAL");
        require(resultBody(invoke(installation)).equals(resultBody(report)), "Repeating inspection changed its evidence");
    }

    @Then("the inspection supports the legacy catalog schema and discloses its report limit")
    public void verifyLegacyAndBounds() throws Exception {
        Path legacyRoot = ownerDirectory();
        Path legacy = legacyRoot.resolve(DATABASE);
        try (var connection = connect(legacy); var statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE namespace_sibling_reservation (parent_scope TEXT, sibling_slug TEXT, UNIQUE(parent_scope, sibling_slug))");
            statement.executeUpdate("CREATE TABLE namespace_group_catalog (group_id TEXT, slug TEXT, scope TEXT, parent_group_id TEXT, canonical_route TEXT)");
            statement.executeUpdate("CREATE TABLE catalog_repository (repository_id TEXT, group_path TEXT, name TEXT, canonical_path TEXT)");
            try (var reservation = connection.prepareStatement("INSERT INTO namespace_sibling_reservation VALUES ('former', ?)")) {
                for (int ordinal = 102; ordinal >= 0; ordinal--) {
                    reservation.setString(1, "leftover-%03d".formatted(ordinal));
                    reservation.addBatch();
                }
                reservation.executeBatch();
            }
        }
        Files.setPosixFilePermissions(legacy, PosixFilePermissions.fromString("rw-------"));
        byte[] before = Files.readAllBytes(legacy);
        var result = resultBody(invoke(legacyRoot));
        var found = keys(result);
        require(result.path("truncated").asBoolean() && found.size() == 100
                        && found.getFirst().equals("former/leftover-000") && found.getLast().equals("former/leftover-099"),
                "Legacy inspection did not respect the deterministic result bound");
        require(java.util.Arrays.equals(before, Files.readAllBytes(legacy)), "Inspection migrated the legacy schema");
    }

    @Then("an active installation or missing catalog refuses inspection without exposing keys")
    public void verifyRefusal() throws Exception {
        try (var held = OwnerOnlyInstallationLock.acquire(installation)) {
            assertRefused(invoke(held.dataDirectory()));
        }
        Path missing = ownerDirectory();
        assertRefused(invoke(missing));
        require(Files.notExists(missing.resolve(DATABASE)), "Inspecting a missing catalog created a database");
    }

    @After
    public void closeWriter() throws Exception {
        if (writer != null) writer.close();
    }

    private static Path ownerDirectory() throws Exception {
        return Files.createTempDirectory("historical-catalog-", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
    }

    private static Connection connect(Path database) throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString());
    }

    private static CommandResult invoke(Path root) {
        var standardOutput = new ByteArrayOutputStream();
        var standardError = new ByteArrayOutputStream();
        var startedWeb = new AtomicBoolean();
        var launched = MagratheaGitApplication.launch(
                new String[] {"catalog", "inspect-sibling-reservations", "--data-dir", root.toString()},
                InputStream.nullInputStream(), () -> null, new PrintStream(standardOutput, true, StandardCharsets.UTF_8),
                new PrintStream(standardError, true, StandardCharsets.UTF_8), () -> startedWeb.set(true));
        return new CommandResult(launched.osLocalCommand(), startedWeb.get(), launched.exitCode(),
                standardOutput.toString(StandardCharsets.UTF_8), standardError.toString(StandardCharsets.UTF_8));
    }

    private static JsonNode resultBody(CommandResult result) throws Exception {
        require(result.command() && !result.startedWeb() && result.status() == 0 && result.error().isEmpty(),
                "Stopped-service inspection failed: " + result.error());
        return JSON.readTree(result.output());
    }

    private static List<String> keys(JsonNode report) {
        require(report.path("unmatched").isArray() && report.path("truncated").isBoolean(), "Invalid inspection report shape");
        return report.path("unmatched").valueStream()
                .map(row -> row.path("parentScope").asText() + "/" + row.path("siblingSlug").asText()).toList();
    }

    private static void assertRefused(CommandResult result) {
        require(result.command() && !result.startedWeb() && result.status() == 4 && result.output().isEmpty()
                        && !result.error().contains("stale-root") && !result.error().contains(DATABASE),
                "An unavailable inspection did not fail closed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record CommandResult(boolean command, boolean startedWeb, int status, String output, String error) {}
}
