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
import java.util.Objects;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryBranchAuditJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ZERO = "0".repeat(40);
    private static final String MAIN = "refs/heads/main";
    private static final String SOURCE = "refs/tags/selected-annotated";
    private static final String VANILLA = "audit/vanilla";
    private static final String GOVERNED = "feature/web-created";
    private static final String DIVERGENT = "audit/divergent";
    private static final String DISABLED = "audit/store-disabled";
    private static final String PENDING = "audit/pending";
    private final OpenDevelopmentAccessSteps steps;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path database;
    private final Path hosted;
    private final BranchProtectionJourney governed;
    private final String principal;
    private final String repository;
    private final String selected;
    private final String defaultCommit;
    private String divergent;
    private String vanillaRefs;
    private String governedRefs;
    private static final String REMOVED = "audit/recovery-deleted";
    private static final String UNPROVEN = "audit/no-witness";
    private static final int OLDER = 36;

    RepositoryBranchAuditJourney(OpenDevelopmentAccessSteps steps, URI origin, Path data, Path hosted,
            BranchProtectionJourney governed, String principal, String repository, String selected, String defaultCommit) {
        this.steps = steps;
        this.origin = origin;
        this.database = data.resolve("repository-branch-audit.sqlite");
        this.hosted = hosted;
        this.governed = governed;
        this.principal = principal;
        this.repository = repository;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
    }

    void observeChanges() throws Exception {
        require(create(vanilla(), VANILLA, SOURCE, origin.toString()) == 201
                && git(hosted, "rev-parse", ref(VANILLA)).equals(selected), "Expected the native branch creation");
        require(Files.isRegularFile(database), "A confirmed Git branch needs durable audit evidence");
        require(Files.getPosixFilePermissions(database).equals(PosixFilePermissions.fromString("rw-------")),
                "Only the installation owner may read branch audit evidence");
        require(create(vanilla(), VANILLA, "HEAD", origin.toString()) == 409
                && git(hosted, "rev-parse", ref(VANILLA)).equals(selected), "A conflicting creation replaced the branch");
        require(delete(vanilla(), VANILLA, selected) == 200, "Expected the native branch deletion");
        expect(repository, VANILLA, created(SOURCE, selected, "APPLIED", null),
                created("HEAD", defaultCommit, "REJECTED", "CONFLICT"),
                deleted(selected, "APPLIED", null));
        require(git(hosted, "for-each-ref", "--format=%(refname)", ref(VANILLA)).isEmpty()
                && git(hosted, "cat-file", "-t", selected).equals("commit"), "Deletion did not preserve the commit");

        require(create(governedRoute(), GOVERNED, SOURCE, origin.toString()) == 201
                && git(governed.hosted(), "rev-parse", ref(GOVERNED)).equals(selected)
                && delete(governedRoute(), GOVERNED, selected) == 200
                && git(governed.hosted(), "for-each-ref", "--format=%(refname)", ref(GOVERNED)).isEmpty(),
                "Expected the exact governed Git changes");
        expect(governed.repositoryId(), GOVERNED, created(SOURCE, selected, "APPLIED", null),
                deleted(selected, "APPLIED", null));
        expect(repository, GOVERNED);
    }

    void observeRejections() throws Exception {
        require(delete(vanilla(), VANILLA, selected) == 409, "Deleting the absent ref should conflict");
        expect(repository, VANILLA, created(SOURCE, selected, "APPLIED", null),
                created("HEAD", defaultCommit, "REJECTED", "CONFLICT"),
                deleted(selected, "APPLIED", null), deleted(selected, "REJECTED", "CONFLICT"));

        divergent = git(hosted, "commit-tree", git(hosted, "rev-parse", "HEAD^{tree}"),
                "-p", selected, "-m", "Divergent branch before audit");
        git(hosted, "update-ref", ref(DIVERGENT), divergent);
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(delete(vanilla(), DIVERGENT, divergent) == 422
                && git(hosted, "rev-parse", ref(DIVERGENT)).equals(divergent), "An unmerged branch was mutated");
        expect(repository, DIVERGENT, deleted(divergent, "REJECTED", "NOT_INTEGRATED"));

        require(create(vanilla(), "audit/foreign", SOURCE, "https://other.invalid") == 403
                && create(governedRoute(), "topic/blocked", SOURCE, origin.toString()) == 403
                && create(vanilla(), "audit/unresolved", "refs/heads/absent", origin.toString()) == 422,
                "A foreign origin, policy denial or unresolved Git source published a ref");
        expect(repository, "audit/foreign");
        expect(repository, "audit/unresolved");
        expect(governed.repositoryId(), "topic/blocked");
    }

    void failReservation() throws Exception {
        require(create(vanilla(), DISABLED, SOURCE, origin.toString()) == 201, "Expected the protected fixture ref");
        execute("""
                CREATE TRIGGER deny_branch_attempt BEFORE INSERT ON branch_mutation_audit
                WHEN NEW.full_ref = 'refs/heads/audit/store-disabled'
                BEGIN SELECT RAISE(ABORT, 'fixture refuses the attempt'); END
                """);
        require(delete(vanilla(), DISABLED, selected) == 503
                && git(hosted, "rev-parse", ref(DISABLED)).equals(selected), "Git deleted before the audit committed");
        expect(repository, DISABLED, created(SOURCE, selected, "APPLIED", null));
    }

    void loseConfirmation() throws Exception {
        execute("""
                CREATE TRIGGER deny_branch_confirmation BEFORE UPDATE OF status ON branch_mutation_audit
                WHEN NEW.full_ref = 'refs/heads/audit/pending'
                BEGIN SELECT RAISE(ABORT, 'fixture refuses the observation'); END
                """);
        require(create(vanilla(), PENDING, SOURCE, origin.toString()) == 503
                && git(hosted, "rev-parse", ref(PENDING)).equals(selected),
                "A Git change with an uncommitted audit outcome yielded success or was lost");
        expect(repository, PENDING, created(SOURCE, selected, "PENDING", null));
    }

    void verifyRestart() throws Exception {
        expect(repository, PENDING, created(SOURCE, selected, "PENDING", null));
        expect(governed.repositoryId(), GOVERNED, created(SOURCE, selected, "APPLIED", null),
                deleted(selected, "APPLIED", null));
        require(git(hosted, "rev-parse", ref(PENDING)).equals(selected)
                && git(hosted, "symbolic-ref", "HEAD").equals(MAIN)
                && git(hosted, "rev-parse", MAIN).equals(defaultCommit)
                && git(hosted, "rev-parse", ref(DIVERGENT)).equals(divergent), "The hosted Git refs changed on restart");
    }

    void seedRecovery() throws Exception {
        require(create(vanilla(), REMOVED, SOURCE, origin.toString()) == 201, "Expected a branch to delete");

        git(hosted, "update-ref", ref(UNPROVEN), selected);
        OpeningReviewJourney.finishHostedFixture(hosted);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var seed = connection.prepareStatement("""
                        INSERT INTO branch_mutation_audit (attempt_id, principal_id, repository_id, operation, full_ref,
                            expected_oid, replacement_oid, start_point, requested_at, status)
                        VALUES (?, ?, ?, 'CREATE', ?, ?, ?, ?, 1, 'PENDING')
                        """)) {
            seed.setString(2, principal);
            seed.setString(3, repository);
            seed.setString(4, ref(UNPROVEN));
            seed.setString(5, ZERO);
            seed.setString(6, selected);
            seed.setString(7, SOURCE);
            for (int index = 0; index < OLDER; index++) {
                seed.setString(1, UUID.randomUUID().toString());
                require(seed.executeUpdate() == 1, "Expected one legacy or ambiguous pending attempt");
            }
        }
        execute("""
                CREATE TRIGGER interrupted_branch_audit BEFORE UPDATE OF status ON branch_mutation_audit
                WHEN (NEW.full_ref='refs/heads/audit/recovery-deleted' AND NEW.operation='DELETE_MERGED')
                  OR NEW.full_ref='refs/heads/feature/web-created'
                BEGIN SELECT RAISE(ABORT, 'fixture interrupts the observation'); END
                """);
        require(create(governedRoute(), GOVERNED, SOURCE, origin.toString()) == 503
                && git(governed.hosted(), "rev-parse", ref(GOVERNED)).equals(selected)
                && delete(vanilla(), REMOVED, selected) == 503
                && git(hosted, "for-each-ref", "--format=%(refname)", ref(REMOVED)).isEmpty(),
                "Both effects must reach native Git before the failed audit observation");
        expect(governed.repositoryId(), GOVERNED, created(SOURCE, selected, "PENDING", null));
        expect(repository, REMOVED, created(SOURCE, selected, "APPLIED", null),
                deleted(selected, "PENDING", null));

        git(governed.hosted(), "update-ref", ref(GOVERNED), defaultCommit, selected);
        OpeningReviewJourney.finishHostedFixture(governed.hosted());
        vanillaRefs = git(hosted, "for-each-ref", "--format=%(refname) %(objectname)");
        governedRefs = git(governed.hosted(), "for-each-ref", "--format=%(refname) %(objectname)");
    }

    void releaseRecovery() throws Exception { execute("DROP TRIGGER interrupted_branch_audit"); }

    void verifyRecovered() throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var query = connection.prepareStatement("""
                        SELECT COUNT(*) FROM branch_mutation_audit WHERE status='APPLIED'
                            AND ((full_ref=? AND operation='CREATE') OR (full_ref=? AND operation='DELETE_MERGED'))
                        """)) {
            query.setString(1, ref(GOVERNED));
            query.setString(2, ref(REMOVED));
            while (System.nanoTime() < deadline) {
                try (var rows = query.executeQuery()) {
                    if (rows.next() && rows.getInt(1) == 2) break;
                }
                Thread.sleep(100);
            }
        }
        expect(governed.repositoryId(), GOVERNED, created(SOURCE, selected, "APPLIED", null));
        expect(repository, REMOVED, created(SOURCE, selected, "APPLIED", null),
                deleted(selected, "APPLIED", null));
    }

    void verifyAmbiguity() throws Exception {
        var expected = java.util.Collections.nCopies(OLDER, created(SOURCE, selected, "PENDING", null));
        expect(repository, UNPROVEN, expected.toArray(Evidence[]::new));
        require(vanillaRefs.equals(git(hosted, "for-each-ref", "--format=%(refname) %(objectname)"))
                && governedRefs.equals(git(governed.hosted(), "for-each-ref", "--format=%(refname) %(objectname)"))
                && git(hosted, "symbolic-ref", "HEAD").equals(MAIN)
                && git(governed.hosted(), "rev-parse", ref(GOVERNED)).equals(defaultCommit),
                "Recovery wrote or reversed a native Git result");
    }

    private void expect(String repositoryId, String name, Evidence... expected) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var query = connection.prepareStatement("""
                        SELECT attempt_id, principal_id, operation, expected_oid, replacement_oid, start_point,
                               default_ref, default_oid, status, rejection, requested_at, finished_at,
                               profile_family, profile_version, binding_revision, semantic_hash
                        FROM branch_mutation_audit WHERE repository_id=? AND full_ref=? ORDER BY sequence
                        """)) {
            query.setString(1, repositoryId);
            query.setString(2, ref(name));
            try (var rows = query.executeQuery()) {
                var evidence = new ArrayList<Evidence>();
                var ids = new java.util.HashSet<UUID>();
                while (rows.next()) {
                    require(ids.add(UUID.fromString(rows.getString("attempt_id")))
                            && principal.equals(rows.getString("principal_id")), "The attempt identity or actor changed");
                    String status = rows.getString("status");
                    long requested = rows.getLong("requested_at");
                    long finished = rows.getLong("finished_at");
                    require(requested > 0 && (status.equals("PENDING") ? rows.wasNull() : finished >= requested),
                            "Only terminal evidence should carry an observation time");
                    var binding = governed.binding();
                    require(repository.equals(repositoryId)
                            ? rows.getString("profile_family") == null && rows.getString("profile_version") == null
                                && rows.getObject("binding_revision") == null && rows.getString("semantic_hash") == null
                            : Objects.equals(rows.getString("profile_family"), binding.family())
                                && Objects.equals(rows.getString("profile_version"), binding.version())
                                && rows.getLong("binding_revision") == binding.revision()
                                && Objects.equals(rows.getString("semantic_hash"), binding.semanticHash()),
                            "Audit evidence lost the provenance of the reserved profile");
                    evidence.add(new Evidence(rows.getString("operation"), rows.getString("expected_oid"),
                            rows.getString("replacement_oid"), rows.getString("start_point"),
                            rows.getString("default_ref"), rows.getString("default_oid"), status, rows.getString("rejection")));
                }
                require(evidence.equals(List.of(expected)), "Unexpected branch audit evidence for " + name + " " + evidence);
            }
        }
    }

    private static Evidence created(String start, String commit, String status, String rejection) {
        return new Evidence("CREATE", ZERO, commit, start, null, null, status, rejection);
    }

    private Evidence deleted(String commit, String status, String rejection) {
        return new Evidence("DELETE_MERGED", commit, ZERO, null, MAIN, defaultCommit, status, rejection);
    }

    private void execute(String sql) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int create(String resource, String name, String start, String requestOrigin) throws Exception {
        return send(request(resource, requestOrigin).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("name", name, "startPoint", start)))).build());
    }

    private int delete(String resource, String name, String expected) throws Exception {
        return send(request(resource + "?ref=" + ref(name).replace("/", "%2F") + "&expectedObjectId=" + expected
                + "&defaultRef=refs%2Fheads%2Fmain&expectedDefaultObjectId=" + defaultCommit, origin.toString()).DELETE().build());
    }

    private int send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpRequest.Builder request(String path, String requestOrigin) {
        return HttpRequest.newBuilder(origin.resolve(path)).header("Origin", requestOrigin).timeout(Duration.ofSeconds(10));
    }

    private String vanilla() { return "/api/repositories/" + repository + "/branches"; }
    private String governedRoute() { return "/api/repositories/" + governed.repositoryId() + "/branches/governed"; }
    private static String ref(String branch) { return "refs/heads/" + branch; }

    private String git(Path path, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", path.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), path).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Evidence(String operation, String expected, String replacement, String start,
            String defaultRef, String defaultCommit, String status, String rejection) {}
}
