package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

final class RepositoryCreationDateJourney {
    private static final String BUTTON = "document.querySelector('[data-repository-statistics]')";
    private static final String DATE = "document.querySelector('time[data-repository-created]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path database;
    private final UUID principal;
    private final String parent, id;
    private String originalDate, newId, newDate;
    private final String legacyId = UUID.randomUUID().toString();

    RepositoryCreationDateJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path database, UUID principal, String parent, String id) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.database = database;
        this.principal = principal;
        this.parent = parent;
        this.id = id;
    }

    void checkNew(Instant since) throws Exception {
        originalDate = recorded(id, since);
        var response = steps.get("/api/repositories/" + id + "/statistics");
        var history = JsonMapper.builder().build().readTree(response.body()).path("defaultHistory");
        require("unborn".equals(history.path("status").asText()), "The creation date fixture already has Git history");
        requireImmutable(id);
        browser.setViewport(1440, 900, false);
        showDate(originalDate);
    }

    void checkGitOutage(Path hosted) throws Exception {
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, offline);
        try {
            var git = steps.get("/api/repositories/" + id + "/statistics");
            require(git.statusCode() != 200, "Hosted statistics were still available");
            require(originalDate.equals(detail(id).path("createdAt").asText()), "Catalog detail depended on Git storage");
            reloadPage();
            showDate(originalDate);
            browser.waitForText("Statistics unavailable");
        } finally {
            Files.move(offline, hosted);
        }
    }

    void replay() throws Exception {
        String key;
        try (var connection = connect(); var q = connection.prepareStatement(
                "SELECT idempotency_key FROM vanilla_repository_creation_wal WHERE repository_id=?")) {
            q.setString(1, id);
            try (var rows = q.executeQuery()) {
                require(rows.next(), "Missing retained online creation");
                key = rows.getString(1);
            }
        }
        require(id.equals(create("sandbox", key)), "Creation replay selected a different repository");
        require(originalDate.equals(detail(id).path("createdAt").asText()), "Replay replaced the creation instant");
    }

    void checkRestart() throws Exception {
        require(originalDate.equals(recorded(id, Instant.EPOCH)), "Restart changed the creation instant");
        String repositoryUrl = (String) browser.evaluate("location.href");
        browser.navigate("about:blank");
        browser.waitForExpression("location.href === 'about:blank'", "fresh mobile navigation");
        browser.setViewport(390, 844, true);
        browser.navigate(repositoryUrl);
        waitForEmptyOverview();
        showDate(originalDate);
    }

    void checkDenied() throws Exception {
        var response = steps.get("/api/repositories/" + id);
        require((response.statusCode() == 403 || response.statusCode() == 404)
                && !response.body().contains(originalDate) && !response.body().contains("createdAt"), "Denied date was disclosed");
        reloadPage();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + DATE + " && !" + BUTTON)), "Browser retained the denied date");
    }

    void preparePreviousSchema() throws Exception {
        // This is the scenario's stopped, disposable installation. Preserve its READY row, WAL and grants.
        try (var connection = connect(); var sql = connection.createStatement()) {
            sql.execute("PRAGMA foreign_keys=ON");
            if (columns(connection).contains("created_at_epoch_ms")) {
                sql.executeUpdate("DROP TRIGGER immutable_namespace_repository_creation_date");
                sql.executeUpdate("ALTER TABLE namespace_repository_catalog DROP COLUMN created_at_epoch_ms");
            }
            require(columns(connection).equals(List.of("repository_id", "parent_group_id", "repository_name",
                    "repository_kind", "repository_state")), "Fixture does not use the previous repository schema");
            sql.executeUpdate("INSERT OR IGNORE INTO namespace_group(path,parent_path) VALUES('development',NULL),('development/testing','development')");
            try (var legacy = connection.prepareStatement("INSERT INTO catalog_repository(repository_id,group_path,name,canonical_path) VALUES(?,'development/testing','legacy','development/testing/legacy')");
                    var grant = connection.prepareStatement("INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_READ')")) {
                legacy.setString(1, legacyId);
                legacy.executeUpdate();
                grant.setString(1, principal.toString());
                grant.setString(2, legacyId);
                grant.executeUpdate();
            }
        }
    }

    void checkEarlierRows() throws Exception {
        for (String older : List.of(id, legacyId)) {
            var read = detail(older);
            require(older.equals(read.path("repositoryId").asText()) && !read.has("createdAt"), "Upgrade fabricated a creation instant");
        }
        try (var connection = connect(); var q = connection.prepareStatement(
                "SELECT repository_id, repository_state, created_at_epoch_ms FROM namespace_repository_catalog WHERE repository_id IN (?,?)")) {
            q.setString(1, id);
            q.setString(2, legacyId);
            try (var rows = q.executeQuery()) {
                require(rows.next() && id.equals(rows.getString(1)) && "READY".equals(rows.getString(2))
                        && rows.getObject(3) == null && !rows.next(), "Upgrade replaced historical state or admitted a legacy row");
            }
        }
        requireImmutable(id);
    }

    void checkMigrationRollback() throws Exception {
        try (var connection = connect(); var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    CREATE TRIGGER immutable_namespace_repository_creation_date BEFORE UPDATE ON namespace_group
                    BEGIN SELECT 1; END
                    """);
            try (var adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 8)) {
                RuntimeException failure = null;
                try { adapter.initialize().block(Duration.ofSeconds(10)); }
                catch (RuntimeException rejected) { failure = rejected; }
                require(failure != null, "The catalog accepted an unrelated trigger as creation-date protection");
                Throwable cause = failure;
                while (cause.getCause() != null && !(cause instanceof SQLException)) cause = cause.getCause();
                require(cause instanceof SQLException && cause.getMessage().contains("trigger")
                        && cause.getMessage().contains("already exists"), "Unexpected migration failure: " + failure);
            }
            require(!columns(connection).contains("created_at_epoch_ms"), "The failed upgrade committed its new column");
            try (var rows = sql.executeQuery("""
                    SELECT tbl_name FROM sqlite_schema WHERE type='trigger' AND name='immutable_namespace_repository_creation_date'
                    """)) {
                require(rows.next() && "namespace_group".equals(rows.getString(1)), "Migration replaced a pre-existing trigger");
            }
            sql.executeUpdate("DROP TRIGGER immutable_namespace_repository_creation_date");
        }
    }

    void openConcurrentAdapters() {
        String url = "jdbc:sqlite:" + database;
        try (var first = new SqliteNamespaceCatalogAdapter(url, 1, 8, 5_000);
                var second = new SqliteNamespaceCatalogAdapter(url, 1, 8, 5_000)) {
            Mono.when(first.initialize(), second.initialize()).block(Duration.ofSeconds(20));
        }
    }

    void checkUnknownBrowser() {
        waitForEmptyOverview();
        expand();
        browser.waitForExpression("document.querySelector('[aria-label=\"Repository statistics\"]')?.innerText.includes('Creation date unavailable')"
                + " && !" + DATE, "unknown historical creation date");
    }

    private void waitForEmptyOverview() {
        browser.waitForExpression("document.querySelector('[data-onboarding-state=empty]') != null"
                + " && document.querySelector('[aria-label=\"Repository languages\"] summary')"
                + "?.textContent.includes('No commits on') === true", "settled empty repository overview");
    }

    void createAfterUpgrade() throws Exception {
        var before = Instant.now();
        newId = create("after-upgrade", UUID.randomUUID().toString());
        newDate = recorded(newId, before);
    }

    void checkUpgradedRestart() throws Exception {
        checkEarlierRows();
        require(newDate.equals(recorded(newId, Instant.EPOCH)), "Reopening the upgraded catalog changed the new date");
    }

    private String create(String name, String key) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve("/api/groups/" + parent + "/repositories"))
                .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/json")
                .header("Idempotency-Key", key).header("Origin", origin.toString())
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"" + name + "\"}")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        require(response.statusCode() == 201, "Repository creation returned " + response.statusCode() + ": " + response.body());
        return JsonMapper.builder().build().readTree(response.body()).path("repositoryId").asText();
    }

    private List<String> columns(Connection connection) throws SQLException {
        var result = new ArrayList<String>();
        try (var sql = connection.createStatement(); var rows = sql.executeQuery("PRAGMA table_info(namespace_repository_catalog)")) {
            while (rows.next()) result.add(rows.getString("name"));
        }
        return result;
    }

    private String recorded(String repositoryId, Instant since) throws Exception {
        var raw = detail(repositoryId).path("createdAt").asText("");
        require(!raw.isBlank(), "Authorized detail omitted the catalog creation instant");
        var at = Instant.parse(raw);
        require(at.toEpochMilli() >= since.toEpochMilli() && !at.isAfter(Instant.now()), "Date falls outside the online creation window");
        try (var connection = connect(); var q = connection.prepareStatement(
                "SELECT created_at_epoch_ms FROM namespace_repository_catalog WHERE repository_id=?")) {
            q.setString(1, repositoryId);
            try (var rows = q.executeQuery()) {
                require(rows.next() && rows.getObject(1) != null && rows.getLong(1) == at.toEpochMilli(),
                        "Browser/API date differs from the catalog creation record");
            }
        }
        return raw;
    }

    private void requireImmutable(String repositoryId) throws Exception {
        try (var connection = connect(); var q = connection.prepareStatement(
                "UPDATE namespace_repository_catalog SET created_at_epoch_ms=1 WHERE repository_id=?")) {
            q.setString(1, repositoryId);
            try {
                q.executeUpdate();
                throw new AssertionError("The recorded creation date was mutable");
            } catch (SQLException expected) {
                require(expected.getMessage().contains("creation date is immutable"), "Date update failed for an unrelated reason");
            }
        }
    }

    private JsonNode detail(String repositoryId) throws Exception {
        var response = steps.get("/api/repositories/" + repositoryId);
        require(response.statusCode() == 200, "Repository detail failed with HTTP " + response.statusCode());
        return JsonMapper.builder().build().readTree(response.body());
    }

    void reloadPage() {
        var previous = (Number) browser.evaluate("performance.timeOrigin");
        browser.reload();
        browser.waitForExpression("performance.timeOrigin !== " + previous + " && document.readyState === 'complete'",
                "new repository document");
    }

    private void expand() {
        browser.waitForExpression(BUTTON + " != null && document.fonts.status === 'loaded'", "About statistics");
        browser.physicalClick(BUTTON, "Open About statistics");
    }

    private void showDate(String expected) {
        expand();
        browser.waitForExpression(DATE + "?.getAttribute('datetime') === '" + expected + "' && "
                + DATE + ".innerText.trim().length > 0 && " + DATE + ".getBoundingClientRect().height > 0"
                + " && document.documentElement.scrollWidth <= document.documentElement.clientWidth", "visible catalog creation date");
    }

    private Connection connect() throws SQLException { return DriverManager.getConnection("jdbc:sqlite:" + database); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
