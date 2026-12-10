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
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebFileAuditJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String LIVE = "refs/heads/feature/navigation";
    private static final String NEW = "feature/web-file";
    private static final String GUIDE = "docs/guide.txt";
    private static final String BINARY = "docs/audit.bin";
    private static final String PENDING = "README.md";
    private static final String UNPROVEN = "docs/unproven.txt";
    private static final String ZERO = "0".repeat(40);
    private final OpenDevelopmentAccessSteps steps;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final Path database;
    private final BranchProtectionJourney governed;
    private final String repository;
    private final String actor;
    private final String original;
    private String edited;
    private String source;
    private String uploaded;
    private String interrupted;
    private String advanced;

    RepositoryWebFileAuditJourney(OpenDevelopmentAccessSteps steps, URI origin, Path data, Path hosted,
            BranchProtectionJourney governed, String repository, String actor, String original) {
        this.steps = steps;
        this.origin = origin;
        this.hosted = hosted;
        this.database = data.resolve("repository-file-audit.sqlite");
        this.governed = governed;
        this.repository = repository;
        this.actor = actor;
        this.original = original;
    }

    void publish() throws Exception {
        require(edit(original, GUIDE, "Audited text") == 201, "Expected the real development web edit");
        edited = git(hosted, "rev-parse", MAIN);
        require(git(hosted, "rev-parse", edited + "^").equals(original)
                && git(hosted, "show", edited + ":" + GUIDE).equals("Audited text"), "Expected the native file effect");

        source = git(governed.hosted(), "rev-parse", LIVE);
        require(send(governed.repositoryId(), "POST", "/file-upload/governed",
                Map.of("branch", LIVE, "newBranch", NEW, "commitId", source, "path", BINARY,
                        "contentBase64", "AAEC/w==", "message", "Record binary file")) == 201,
                "Expected a governed upload to a new branch");
        uploaded = git(governed.hosted(), "rev-parse", "refs/heads/" + NEW);
        Path bytes = Files.write(Files.createTempFile("audit-blob-", ".bin"), new byte[] {0, 1, 2, (byte) 255});
        require(git(governed.hosted(), "rev-parse", uploaded + "^").equals(source)
                && git(governed.hosted(), "rev-parse", LIVE).equals(source)
                && git(governed.hosted(), "rev-parse", uploaded + ":" + BINARY)
                    .equals(git(governed.hosted(), "hash-object", bytes.toString())), "Expected an exact native binary publication");
    }

    void verify() throws Exception {
        require(Files.isRegularFile(database), "Confirmed Git file mutations need durable file audit evidence");
        require(Files.getPosixFilePermissions(database).equals(PosixFilePermissions.fromString("rw-------")),
                "The file audit must be readable only by the installation owner");
        var edit = expect(repository, GUIDE, "EDIT_TEXT", MAIN, MAIN, original, original, edited, "APPLIED");
        var upload = expect(governed.repositoryId(), BINARY, "UPLOAD_BINARY", LIVE, "refs/heads/" + NEW,
                source, ZERO, uploaded, "APPLIED");
        var binding = governed.binding();
        require(edit.family() == null && edit.version() == null && edit.revision() == 0 && edit.hash() == null
                && upload.family().equals(binding.family()) && upload.version().equals(binding.version())
                && upload.revision() == binding.revision() && upload.hash().equals(binding.semanticHash()),
                "Audit evidence must identify only the actual reserved profile");
        String targetLog = git(governed.hosted(), "reflog", "show", "--format=%H %gs", "refs/heads/" + NEW);
        require(targetLog.lines().anyMatch(line -> line.startsWith(uploaded + " ") && line.endsWith(upload.id().toString()))
                && !git(governed.hosted(), "reflog", "show", "--format=%gs", LIVE).contains(upload.id().toString()),
                "The exact ref transition must carry its own Git witness");
    }

    void failBegin() throws Exception {
        execute("""
                CREATE TRIGGER deny_file_attempt BEFORE INSERT ON file_mutation_audit
                BEGIN SELECT RAISE(ABORT, 'fixture refuses the attempt'); END
                """);
        require(edit(edited, PENDING, "Should remain unpublished") == 503
                && git(hosted, "rev-parse", MAIN).equals(edited), "Git changed before the audit attempt committed");
        execute("DROP TRIGGER deny_file_attempt");
    }

    void failFinish() throws Exception {
        execute("""
                CREATE TRIGGER deny_file_outcome BEFORE UPDATE OF status ON file_mutation_audit
                BEGIN SELECT RAISE(ABORT, 'fixture refuses the observation'); END
                """);
        require(edit(edited, PENDING, "Durable Git effect") == 503, "An unaudited terminal outcome returned success");
        interrupted = git(hosted, "rev-parse", MAIN);
        require(git(hosted, "rev-parse", interrupted + "^").equals(edited)
                && git(hosted, "show", interrupted + ":" + PENDING).equals("Durable Git effect"),
                "The interrupted response lost the native Git effect");
        expect(repository, PENDING, "EDIT_TEXT", MAIN, MAIN, edited, edited, interrupted, "PENDING");
    }

    void advance() throws Exception {
        advanced = git(hosted, "commit-tree", interrupted + "^{tree}", "-p", interrupted, "-m", "Advance through native Git");
        git(hosted, "update-ref", "-m", "Advance the branch independently", MAIN, advanced, interrupted);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void seedUnproven() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var insert = connection.prepareStatement("""
                        INSERT INTO file_mutation_audit (attempt_id, principal_id, repository_id, operation, path,
                            source_ref, full_ref, base_oid, expected_oid, replacement_oid, requested_at, status)
                        SELECT ?, principal_id, repository_id, operation, ?, source_ref, full_ref, base_oid, expected_oid,
                            replacement_oid, requested_at, status
                        FROM file_mutation_audit WHERE repository_id=? AND path=? AND status='PENDING'
                        """)) {
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, UNPROVEN);
            insert.setString(3, repository);
            insert.setString(4, PENDING);
            require(insert.executeUpdate() == 1, "Expected one pending attempt with a different witness identity");
        }
    }

    void release() throws Exception { execute("DROP TRIGGER deny_file_outcome"); }

    void verifyRecovered() throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!status(repository, PENDING).equals("APPLIED") && System.nanoTime() < deadline) Thread.sleep(100);
        expect(repository, PENDING, "EDIT_TEXT", MAIN, MAIN, edited, edited, interrupted, "APPLIED");
        require(git(hosted, "rev-parse", MAIN).equals(advanced)
                && git(hosted, "rev-parse", advanced + "^").equals(interrupted), "Recovery changed native Git state");
    }

    void verifyUnproven() throws Exception {
        expect(repository, UNPROVEN, "EDIT_TEXT", MAIN, MAIN, edited, edited, interrupted, "PENDING");
    }

    private String status(String target, String path) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var query = connection.prepareStatement("SELECT status FROM file_mutation_audit WHERE repository_id=? AND path=?")) {
            query.setString(1, target);
            query.setString(2, path);
            try (var rows = query.executeQuery()) {
                require(rows.next(), "Expected a reserved file audit attempt");
                return rows.getString(1);
            }
        }
    }

    private Evidence expect(String target, String path, String kind, String sourceRef, String destination,
            String parent, String oldId, String newId, String outcome) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var query = connection.prepareStatement("SELECT * FROM file_mutation_audit WHERE repository_id=? AND path=?")) {
            query.setString(1, target);
            query.setString(2, path);
            try (var rows = query.executeQuery()) {
                require(rows.next() && rows.getString("principal_id").equals(actor)
                        && rows.getString("operation").equals(kind) && rows.getString("source_ref").equals(sourceRef)
                        && rows.getString("full_ref").equals(destination) && rows.getString("base_oid").equals(parent)
                        && rows.getString("expected_oid").equals(oldId) && rows.getString("replacement_oid").equals(newId)
                        && rows.getString("status").equals(outcome), "File audit did not match the exact native change for " + path);
                long requested = rows.getLong("requested_at");
                long finished = rows.getLong("finished_at");
                require(requested > 0 && (outcome.equals("PENDING") ? rows.wasNull() : finished >= requested),
                        "An audit observation must mark only terminal evidence");
                var evidence = new Evidence(UUID.fromString(rows.getString("attempt_id")), rows.getString("profile_family"),
                        rows.getString("profile_version"), rows.getLong("binding_revision"), rows.getString("semantic_hash"));
                require(!rows.next(), "Expected one attempt for " + path);
                return evidence;
            }
        }
    }

    private void execute(String sql) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int edit(String commit, String path, String content) throws Exception {
        return send(repository, "PUT", "/file-edit", Map.of("branch", MAIN, "commitId", commit, "path", path,
                "content", content + "\n", "message", "Publish audited text"));
    }

    private int send(String id, String method, String endpoint, Map<String, String> body) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve("/api/repositories/" + id + endpoint))
                .timeout(Duration.ofSeconds(12)).header("Origin", origin.toString()).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String git(Path path, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", path.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), path).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Evidence(UUID id, String family, String version, long revision, String hash) {}
}
