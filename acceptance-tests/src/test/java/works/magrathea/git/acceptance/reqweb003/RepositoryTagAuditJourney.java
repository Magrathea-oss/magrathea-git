package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryTagAuditJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ZERO = "0".repeat(40);
    private static final String ANNOTATED = "refs/tags/audit/annotated";
    private static final String LIGHTWEIGHT = "refs/tags/audit/lightweight";
    private static final String LOST = "refs/tags/audit/confirmation-lost";
    private final OpenDevelopmentAccessSteps steps;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final String resource;
    private final Path database;
    private final Path hosted;
    private final String principal;
    private final String repository;
    private final String selected;
    private final String defaultCommit;
    private String lostObject;

    RepositoryTagAuditJourney(OpenDevelopmentAccessSteps steps, URI origin, Path data,
            Path hosted, String principal, String repository, String selected, String defaultCommit) {
        this.steps = steps;
        this.origin = origin;
        this.database = data.resolve("repository-tag-audit.sqlite");
        this.hosted = hosted;
        this.principal = principal;
        this.repository = repository;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
        this.resource = "/api/repositories/" + repository + "/tags";
    }

    void observeChanges() throws Exception {
        var lightweight = post(Map.of("name", "audit/lightweight", "commitId", selected), origin.toString());
        require(lightweight.statusCode() == 201 && git("rev-parse", LIGHTWEIGHT).strip().equals(selected),
                "Expected the native lightweight ref");
        require(Files.isRegularFile(database), "A confirmed Git tag needs durable audit evidence");
        require(Files.getPosixFilePermissions(database).equals(PosixFilePermissions.fromString("rw-------")),
                "Only the installation owner may read the audit");
        expect(LIGHTWEIGHT, new Evidence("CREATE_LIGHTWEIGHT", ZERO, selected, "APPLIED", null));

        var annotated = post(Map.of("name", "audit/annotated", "commitId", selected,
                "message", "Release notes kept in Git"), origin.toString());
        require(annotated.statusCode() == 201, "Expected the annotated tag receipt");
        String direct = JSON.readTree(annotated.body()).path("tagObjectId").asText();
        require(!direct.equals(selected) && git("rev-parse", ANNOTATED).strip().equals(direct)
                && git("rev-parse", ANNOTATED + "^{}").strip().equals(selected), "Missing native annotated ref or target");
        expect(ANNOTATED, new Evidence("CREATE_ANNOTATED", ZERO, direct, "APPLIED", null));

        var request = request(resource + "?ref=refs%2Ftags%2Faudit%2Fannotated&expectedObjectId=" + direct,
                origin.toString()).DELETE().build();
        require(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200,
                "Expected the exact tag to be deleted");
        require(git("for-each-ref", "--format=%(refname)", ANNOTATED).isEmpty()
                && git("cat-file", "-t", direct).strip().equals("tag"), "Deletion changed more than the ref");
        expect(ANNOTATED, new Evidence("CREATE_ANNOTATED", ZERO, direct, "APPLIED", null),
                new Evidence("DELETE", direct, ZERO, "APPLIED", null));
    }

    void observeRejection() throws Exception {
        require(post(Map.of("name", "audit/lightweight", "commitId", defaultCommit), origin.toString()).statusCode() == 409,
                "An existing native tag must conflict");
        require(git("rev-parse", LIGHTWEIGHT).strip().equals(selected), "The conflict overwrote the current tag");
        expect(LIGHTWEIGHT, new Evidence("CREATE_LIGHTWEIGHT", ZERO, selected, "APPLIED", null),
                new Evidence("CREATE_LIGHTWEIGHT", ZERO, defaultCommit, "REJECTED", "CONFLICT"));
        String missingCommit = "f".repeat(40);
        require(post(Map.of("name", "audit/missing", "commitId", missingCommit), origin.toString()).statusCode() == 422,
                "An unavailable Git object must be rejected");
        expect("refs/tags/audit/missing",
                new Evidence("CREATE_LIGHTWEIGHT", ZERO, missingCommit, "REJECTED", "TARGET_UNAVAILABLE"));
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/audit/missing").isEmpty(),
                "An unavailable object published a tag ref");
        require(post(Map.of("name", "audit/foreign", "commitId", selected), "https://elsewhere.example.test")
                .statusCode() == 403, "A foreign origin was admitted");
        expect("refs/tags/audit/foreign");
    }

    void failReservation() throws Exception {
        execute("""
                CREATE TRIGGER deny_audit_intent BEFORE INSERT ON tag_mutation_audit
                WHEN NEW.full_ref = 'refs/tags/audit/store-disabled'
                BEGIN SELECT RAISE(ABORT, 'fixture rejects attempt'); END
                """);
        require(post(Map.of("name", "audit/store-disabled", "commitId", selected), origin.toString()).statusCode() == 503,
                "The command needs a successful audit reservation");
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/audit/store-disabled").isEmpty(),
                "Git published the ref before the audit reservation");
        expect("refs/tags/audit/store-disabled");
    }

    void loseConfirmation() throws Exception {
        execute("""
                CREATE TRIGGER deny_audit_confirmation BEFORE UPDATE OF status ON tag_mutation_audit
                WHEN NEW.full_ref = 'refs/tags/audit/confirmation-lost'
                BEGIN SELECT RAISE(ABORT, 'fixture rejects confirmation'); END
                """);
        require(post(Map.of("name", "audit/confirmation-lost", "commitId", selected,
                "message", "Notes for an uncertain publication"), origin.toString()).statusCode() == 503,
                "A failed audit confirmation cannot yield a success receipt");
        lostObject = git("rev-parse", LOST).strip();
        require(git("cat-file", "-t", lostObject).strip().equals("tag")
                && git("rev-parse", LOST + "^{}").strip().equals(selected),
                "The uncertain command must have reached Git before the failed confirmation");
        expect(LOST, new Evidence("CREATE_ANNOTATED", ZERO, lostObject, "PENDING", null));
        execute("DROP TRIGGER deny_audit_confirmation");
    }

    void verifyRestart() throws Exception {
        expect(LOST, new Evidence("CREATE_ANNOTATED", ZERO, lostObject, "PENDING", null));
        expect(LIGHTWEIGHT, new Evidence("CREATE_LIGHTWEIGHT", ZERO, selected, "APPLIED", null),
                new Evidence("CREATE_LIGHTWEIGHT", ZERO, defaultCommit, "REJECTED", "CONFLICT"));
        require(git("rev-parse", LOST).strip().equals(lostObject)
                && git("rev-parse", "HEAD").strip().equals(defaultCommit), "The native refs must survive restart");
    }

    private void expect(String ref, Evidence... expected) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.prepareStatement("""
                        SELECT attempt_id, principal_id, repository_id, operation, expected_oid, replacement_oid,
                               status, rejection, requested_at, finished_at
                        FROM tag_mutation_audit WHERE full_ref=? ORDER BY sequence
                        """)) {
            statement.setString(1, ref);
            try (var rows = statement.executeQuery()) {
                var seen = new ArrayList<Evidence>();
                var ids = new java.util.HashSet<java.util.UUID>();
                while (rows.next()) {
                    require(ids.add(java.util.UUID.fromString(rows.getString("attempt_id"))), "Every attempt has its own identity");
                    require(principal.equals(rows.getString("principal_id")) && repository.equals(rows.getString("repository_id")),
                            "Audit evidence must belong to the admitted principal and stable repository UUID");
                    String status = rows.getString("status");
                    long requested = rows.getLong("requested_at");
                    long finished = rows.getLong("finished_at");
                    require(requested > 0 && (status.equals("PENDING") ? rows.wasNull() : finished >= requested),
                            "Only a terminal result has a completion time");
                    seen.add(new Evidence(rows.getString("operation"), rows.getString("expected_oid"),
                            rows.getString("replacement_oid"), status, rows.getString("rejection")));
                }
                require(seen.equals(List.of(expected)), "Unexpected audit evidence for " + ref + ": " + seen);
            }
        }
    }

    private void execute(String sql) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private HttpResponse<String> post(Map<String, String> command, String requestOrigin) throws Exception {
        return client.send(request(resource, requestOrigin).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(command))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path, String requestOrigin) {
        return HttpRequest.newBuilder(origin.resolve(path)).header("Origin", requestOrigin).timeout(Duration.ofSeconds(10));
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted);
    }

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private record Evidence(String operation, String expected, String replacement, String status, String rejection) {}
}
