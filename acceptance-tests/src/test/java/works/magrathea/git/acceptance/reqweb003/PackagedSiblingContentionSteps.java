package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedSiblingContentionSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SUBGROUP = "{\"slug\":\"contested\"}";
    private static final String REPOSITORY = "{\"name\":\"contested\"}";
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private boolean open;
    private Path data;
    private String bearer;
    private String principal;
    private String parent;
    private String groupCommand;
    private String repositoryCommand;
    private String repositoryKey;
    private HttpResponse<String> groupResponse;
    private HttpResponse<String> repositoryResponse;
    private boolean groupWon;
    private boolean completedWhileReserved;
    private String winnerId;
    private CatalogState beforeRace;
    private List<String> hostedBeforeRace;
    private CatalogState firstState;
    private List<String> firstHosted;

    @Given("^the packaged (LOCAL|no-login) installation has an empty stable parent in SQLite (DELETE|WAL) mode$")
    public void prepare(String posture, String journal) throws Exception {
        open = posture.equals("no-login");
        runtime.prepareInstallation(false);
        data = runtime.dataDirectory();
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("identity-access.sqlite").toUri() + "?mode=ro");
                var sql = db.createStatement(); var identities = sql.executeQuery("SELECT principal_id FROM local_principal")) {
            require(identities.next(), "Expected the prepared LOCAL administrator");
            principal = UUID.fromString(identities.getString(1)).toString();
            require(!identities.next(), "Expected one immutable installation administrator");
        }
        Path catalog = data.resolve("namespace-catalog.sqlite");
        if (Files.notExists(catalog)) Files.createFile(catalog,
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try (var db = DriverManager.getConnection(catalogUrl("rw")); var sql = db.createStatement();
                var mode = sql.executeQuery("PRAGMA journal_mode=" + journal)) {
            require(mode.next() && journal.equalsIgnoreCase(mode.getString(1)), "SQLite did not use the selected persisted journal mode");
        }
        start("sibling-contention-first");
        String command = href(read("/api/groups"), "create-root-group");
        var existingParent = runtime.request(command, bearer, null, "{\"slug\":\"warmup\"}");
        require(existingParent.statusCode() == 201, "Expected the separate fixture parent");
        String existingId = JSON.readTree(existingParent.body()).required("groupId").asText();
        String warmRepositoryCommand = href(read("/api/groups/" + existingId + "/repositories"), "create-repository");
        var warm = runtime.request(warmRepositoryCommand, bearer, UUID.randomUUID().toString(), "{\"name\":\"warmup\"}");
        require(warm.statusCode() == 201, "Expected the ordinary repository writer to initialize before the race");
        var root = runtime.request(command, bearer, null, "{\"slug\":\"competition\"}");
        require(root.statusCode() == 201, "Expected a live root creation receipt");
        parent = UUID.fromString(JSON.readTree(root.body()).required("groupId").asText()).toString();
        groupCommand = href(read("/api/groups/" + parent), "create-subgroup");
        repositoryCommand = href(read("/api/groups/" + parent + "/repositories"), "create-repository");
        repositoryKey = UUID.randomUUID().toString();
        beforeRace = catalogState();
        hostedBeforeRace = hostedStores();
    }

    @When("a subgroup and a VANILLA repository request the same sibling name while SQLite has a held writer")
    public void contend() throws Exception {
        var startedBodies = new CountDownLatch(2);
        CompletableFuture<HttpResponse<String>> group;
        CompletableFuture<HttpResponse<String>> repository;
        try (var db = DriverManager.getConnection(catalogUrl("rw")); var lock = db.createStatement()) {
            lock.execute("PRAGMA busy_timeout=5000");
            lock.execute("BEGIN IMMEDIATE");
            try {
                group = startPost(groupCommand, SUBGROUP, null, startedBodies);
                repository = startPost(repositoryCommand, REPOSITORY, repositoryKey, startedBodies);
                require(startedBodies.await(2, TimeUnit.SECONDS), "Both real HTTP request bodies must start while the writer is held");
                try {
                    CompletableFuture.anyOf(group, repository).get(900, TimeUnit.MILLISECONDS);
                    completedWhileReserved = true;
                } catch (TimeoutException whileReserved) {
                    // The held writer keeps both attempts in flight before the contender transactions run.
                }
            } finally {
                lock.execute("ROLLBACK");
            }
        }
        groupResponse = group.get(15, TimeUnit.SECONDS);
        repositoryResponse = repository.get(15, TimeUnit.SECONDS);
    }

    @Then("exactly one command returns a creation receipt and the other returns a sibling conflict")
    public void verifyResponses() throws Exception {
        groupWon = groupResponse.statusCode() == 201;
        var winner = groupWon ? groupResponse : repositoryResponse;
        var loser = groupWon ? repositoryResponse : groupResponse;
        require(winner.statusCode() == 201 && loser.statusCode() == 409,
                "Expected one 201 and one 409, got subgroup " + groupResponse.statusCode()
                        + " and repository " + repositoryResponse.statusCode());
        require(!completedWhileReserved, "The free sibling must await the held SQLite writer");
        verifyConflict(loser);
        var receipt = JSON.readTree(winner.body());
        winnerId = UUID.fromString(receipt.required(groupWon ? "groupId" : "repositoryId").asText()).toString();
        String location = groupWon ? URI.create(receipt.required("_links").required("self").required("href").asText()).getPath()
                : winner.headers().firstValue("Location").orElseThrow();
        require(location.equals(winnerPath()),
                "The creation receipt must point to the winning stable UUID");
    }

    @Then("the stable reservation and durable effects belong only to the winning UUID")
    public void verifyDurableWinner() throws Exception {
        firstState = catalogState();
        exactEffects(beforeRace.reservations(), firstState.reservations(),
                List.of(parent + ":contested:" + (groupWon ? "GROUP:" : "REPOSITORY:") + winnerId), "stable sibling reservation");
        exactEffects(beforeRace.groups(), firstState.groups(), groupWon ? List.of(winnerId + ":" + parent + ":contested") : List.of(), "subgroup");
        exactEffects(beforeRace.repositories(), firstState.repositories(),
                groupWon ? List.of() : List.of(winnerId + ":" + parent + ":contested:VANILLA:READY"), "repository aggregate");
        exactEffects(beforeRace.wal(), firstState.wal(),
                groupWon ? List.of() : List.of(repositoryKey + ":" + winnerId + ":COMPLETED:2"), "repository creation WAL");
        exactEffects(beforeRace.groupGrants(), firstState.groupGrants(),
                groupWon ? List.of(principal + ":" + winnerId + ":REPOSITORY_CREATE") : List.of(), "group creator grants");
        exactEffects(beforeRace.repositoryGrants(), firstState.repositoryGrants(), groupWon ? List.of()
                : List.of(principal + ":" + winnerId + ":REPOSITORY_PUSH", principal + ":" + winnerId + ":REPOSITORY_READ"), "repository creator grants");
        exactEffects(beforeRace.compatibilityReservations(), firstState.compatibilityReservations(),
                groupWon ? List.of("competition:contested") : List.of(), "compatibility reservation");
        String hostedName = Base64.getUrlEncoder().withoutPadding().encodeToString(winnerId.getBytes(StandardCharsets.US_ASCII)) + ".git";
        firstHosted = hostedStores();
        require(firstHosted.equals(addRows(hostedBeforeRace, groupWon ? List.of() : List.of(hostedName))),
                "The losing command created hosted storage");
    }

    private static void exactEffects(List<String> before, List<String> after, List<String> expected, String authority) {
        require(after.equals(addRows(before, expected)), "Unexpected " + authority + " effects after the race");
    }

    private static List<String> addRows(List<String> retained, List<String> added) {
        var rows = new ArrayList<>(retained);
        rows.addAll(added);
        rows.sort(String::compareTo);
        return rows;
    }

    private List<String> hostedStores() throws Exception {
        try (var dirs = Files.list(data.resolve("hosted-repositories"))) {
            return dirs.map(Path::getFileName).map(Path::toString).filter(name -> name.endsWith(".git")).sorted().toList();
        }
    }

    @When("a new packaged process restarts over the same installation")
    public void restart() throws Exception {
        runtime.stopRuntime();
        start("sibling-contention-restart");
    }

    @Then("the winner retains its UUID and the competing command remains rejected without additional effects")
    public void verifyRestart() throws Exception {
        var detail = read(winnerPath());
        require(winnerId.equals(detail.required(groupWon ? "groupId" : "repositoryId").asText()), "Restart changed the winning identity");
        if (groupWon) {
            verifyConflict(runtime.request(repositoryCommand, bearer, repositoryKey, REPOSITORY));
        } else {
            var replay = runtime.request(repositoryCommand, bearer, repositoryKey, REPOSITORY);
            require(replay.statusCode() == 201 && replay.body().equals(repositoryResponse.body())
                            && replay.headers().firstValue("Location").equals(repositoryResponse.headers().firstValue("Location")),
                    "Repository replay changed the exact receipt");
            verifyConflict(runtime.request(groupCommand, bearer, null, SUBGROUP));
            Path clone = data.getParent().resolve("sibling-race-clone");
            runtime.git(data.getParent(), "-c", "protocol.version=2", "clone", href(detail, "clone-ssh"), clone.toString());
            require("refs/heads/main".equals(runtime.git(clone, "symbolic-ref", "HEAD")), "The winning repository cannot be cloned");
        }
        require(firstState.equals(catalogState()) && firstHosted.equals(hostedStores()), "Restart or retry added durable effects");
    }

    private void start(String generation) throws Exception {
        if (open) runtime.launchOpen(generation, data);
        else runtime.launch(generation, data);
        bearer = open ? null : runtime.authenticate();
    }

    private CompletableFuture<HttpResponse<String>> startPost(String path, String body, String key, CountDownLatch started) {
        var request = HttpRequest.newBuilder(runtime.origin().resolve(path)).timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json").header("Origin", runtime.origin().toString());
        if (bearer != null) request.header("Authorization", "Bearer " + bearer);
        if (key != null) request.header("Idempotency-Key", key);
        var publisher = HttpRequest.BodyPublishers.ofInputStream(() -> {
            started.countDown();
            return new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
        });
        return client.sendAsync(request.POST(publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private CatalogState catalogState() throws Exception {
        try (var db = DriverManager.getConnection(catalogUrl("ro")); var sql = db.createStatement()) {
            return new CatalogState(
                    rows(sql, "SELECT parent_group_id||':'||admitted_name||':'||owner_type||':'||owner_id FROM namespace_stable_sibling_reservation ORDER BY 1"),
                    rows(sql, "SELECT group_id||':'||coalesce(parent_group_id, '')||':'||slug FROM namespace_group_catalog ORDER BY 1"),
                    rows(sql, "SELECT repository_id||':'||parent_group_id||':'||repository_name||':'||repository_kind||':'||repository_state FROM namespace_repository_catalog ORDER BY 1"),
                    rows(sql, "SELECT idempotency_key||':'||repository_id||':'||status||':'||revision FROM vanilla_repository_creation_wal ORDER BY 1"),
                    rows(sql, "SELECT principal_id||':'||group_id||':'||permission FROM current_group_permission_grant ORDER BY 1"),
                    rows(sql, "SELECT principal_id||':'||repository_id||':'||permission FROM current_repository_permission_grant ORDER BY 1"),
                    rows(sql, "SELECT parent_scope||':'||sibling_slug FROM namespace_sibling_reservation ORDER BY 1"));
        }
    }

    private static List<String> rows(Statement sql, String statement) throws SQLException {
        var rows = new ArrayList<String>();
        try (var result = sql.executeQuery(statement)) {
            while (result.next()) rows.add(result.getString(1));
        }
        return List.copyOf(rows);
    }

    private record CatalogState(List<String> reservations, List<String> groups, List<String> repositories, List<String> wal,
            List<String> groupGrants, List<String> repositoryGrants, List<String> compatibilityReservations) {}

    private String catalogUrl(String mode) { return "jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite").toUri() + "?mode=" + mode; }

    private JsonNode read(String path) throws Exception {
        var response = runtime.request(path, bearer, null, null);
        require(response.statusCode() == 200, "Expected authorized catalog read at " + path);
        return JSON.readTree(response.body());
    }

    private static String href(JsonNode response, String relation) {
        return response.required("_links").required("urn:magrathea-git:rel:" + relation).required("href").asText();
    }

    private static void verifyConflict(HttpResponse<String> response) throws Exception {
        require(response.statusCode() == 409 && response.headers().firstValue("Content-Type").orElseThrow().startsWith("application/problem+json")
                        && "urn:magrathea-git:problem:sibling-conflict".equals(JSON.readTree(response.body()).required("type").asText()),
                "The conflicting command did not return the stable safe sibling problem");
    }

    private String winnerPath() { return (groupWon ? "/api/groups/" : "/api/repositories/") + winnerId; }

    @After("@REQ-WEB-301")
    public void close() throws Exception { runtime.cleanUp(); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
