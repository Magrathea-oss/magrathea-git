package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class GovernanceGitIsolationJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PRIVATE_REF = "refs/heads/governance";
    private static final String ABSENT_ID = "20000000-0000-0000-0000-000000000019";
    private static final String CONTROL_REF = "refs/heads/main";
    private static final String LINK_PREFIX = "urn:magrathea-git:rel:";
    private final OpenDevelopmentAccessSteps steps;
    private final Path directory;
    private final Path data;
    private final Path authority;
    private final Path checkout;
    private final URI origin;
    private final String unregisteredSshAddress;
    private final HttpClient client = HttpClient.newHttpClient();
    private final List<String> observed = new ArrayList<>();
    private String reviewRepository;
    private String controlRepository;
    private String collection;
    private String authorityCommit;
    private Map<String, String> authorityBefore;

    GovernanceGitIsolationJourney(OpenDevelopmentAccessSteps steps, Path directory, Path data, URI origin, int sshPort) {
        this.steps = steps;
        this.directory = directory;
        this.data = data;
        this.origin = origin;
        authority = data.resolve("governance.git");
        checkout = directory.resolve("public-control");
        unregisteredSshAddress = "ssh://git@127.0.0.1:" + sshPort + "/~/development/governance.git";
    }

    void prepare() throws Exception {
        authorityCommit = git(directory, "--git-dir", authority.toString(), "rev-parse", PRIVATE_REF).strip();
        require(authorityCommit.matches("[0-9a-f]{40}"), "The private store must contain a real native authority commit");
        var groups = page(get("/api/groups")).path("groups");
        require(groups.size() == 1 && groups.get(0).path("slug").asText().equals("development"),
                "The real sample group is unavailable");
        collection = "/api/groups/" + groups.get(0).path("groupId").asText() + "/repositories";
        var repositories = page(get(collection)).path("repositories");
        require(repositories.size() == 1 && repositories.get(0).path("name").asText().equals("review-sample"),
                "The real governed sample is unavailable");
        reviewRepository = repositories.get(0).path("repositoryId").asText();
        var created = post(collection, Map.of("name", "tenant-control"));
        require(created.statusCode() == 201, "Could not create the hosted positive control");
        controlRepository = JSON.readTree(created.body()).path("repositoryId").asText();
        var detail = page(get("/api/repositories/" + controlRepository));
        var address = detail.at("/_links/" + LINK_PREFIX + "clone-ssh/href").asText();
        require(address.endsWith("/~/development/tenant-control.git"), "The real listener did not offer the control clone");
        git(directory, "clone", address, checkout.toString());
        Files.writeString(checkout.resolve("README.md"), "# Hosted control\n");
        git(checkout, "add", "README.md");
        git(checkout, "commit", "-m", "Publish the hosted control");
        git(checkout, "push", "origin", "HEAD:" + CONTROL_REF);
        var commit = git(checkout, "rev-parse", "HEAD").strip();
        require(!commit.equals(authorityCommit) && git(directory, "ls-remote", address, CONTROL_REF)
                        .strip().equals(commit + "\t" + CONTROL_REF),
                "The ordinary accepted key did not exchange the hosted repository's native objects");
        verifyStorageAndCatalog();
        authorityBefore = snapshotAuthority();
    }

    void probe(String surface) throws Exception {
        switch (surface) {
            case "repository listing" -> inspectListing();
            case "SSH upload-pack" -> rejectGit(directory, "ls-remote", unregisteredSshAddress);
            case "SSH receive-pack" -> rejectGit(checkout, "push", unregisteredSshAddress, "HEAD:refs/heads/isolation-check");
            case "a web repository route" -> {
                var detail = get("/api/repositories/" + ABSENT_ID);
                expectConcealed(detail);
                var byName = get("/api/repositories/governance.git");
                require(byName.statusCode() == 404 || byName.statusCode() == 400, "A storage name resolved as a web repository");
            }
            case "pull requests" -> {
                String reviews = "/api/repositories/" + reviewRepository + "/pull-requests";
                page(get(reviews));
                var request = Map.of("sourceRef", "refs/heads/feature/navigation", "targetRef", CONTROL_REF,
                        "title", "Review a hosted contribution");
                require(post(reviews, request).statusCode() == 200, "The ordinary review route did not accept the control");
                String missing = "/api/repositories/" + ABSENT_ID + "/pull-requests";
                expectConcealed(get(missing));
                expectConcealed(post(missing, request));
            }
            case "native clone tooling" -> {
                Path destination = directory.resolve("unregistered-clone");
                rejectGit(directory, "clone", unregisteredSshAddress, destination.toString());
                require(Files.notExists(destination.resolve(".git")), "Native clone produced a repository for an unregistered route");
            }
            default -> throw new AssertionError("The selected integration surface has no live verification yet");
        }
    }

    private void inspectListing() throws Exception {
        var listed = page(get(collection)).path("repositories");
        var names = new HashSet<String>();
        listed.forEach(row -> names.add(row.path("name").asText()));
        require(listed.size() == 2 && names.equals(Set.of("review-sample", "tenant-control")),
                "The development collection must contain only the real hosted entries");
    }

    private void verifyStorageAndCatalog() throws Exception {
        Set<String> registered = Set.of(reviewRepository, controlRepository);
        var catalogIds = new HashSet<String>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var sql = connection.createStatement();
                var ids = sql.executeQuery("""
                        SELECT repository_id FROM namespace_repository_catalog
                        UNION SELECT repository_id FROM catalog_repository
                        """)) {
            while (ids.next()) catalogIds.add(ids.getString(1));
        }
        require(catalogIds.equals(registered), "The private authority must have no catalog identity");
        var expectedDirectories = registered.stream().map(id -> Base64.getUrlEncoder().withoutPadding()
                .encodeToString(id.getBytes(StandardCharsets.US_ASCII)) + ".git").sorted().toList();
        try (var directories = Files.list(data.resolve("hosted-repositories"))) {
            require(directories.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".git"))
                            .sorted().toList().equals(expectedDirectories),
                    "The hosted root must contain only the admitted repositories");
        }
    }

    void verifyConcealment() {
        require(!observed.isEmpty(), "The isolation example did not exercise a live surface");
        for (var output : observed) {
            require(!output.contains(authorityCommit) && !output.contains(authority.toString()) && !output.contains(PRIVATE_REF),
                    "A tenant-facing response contained a private authority ref, object ID or storage path");
        }
    }

    void verifyUnchanged() throws Exception {
        verifyStorageAndCatalog();
        require(authorityBefore.equals(snapshotAuthority()), "The repository request changed the private Git authority");
        require(git(directory, "--git-dir", authority.toString(), "rev-parse", PRIVATE_REF).strip().equals(authorityCommit),
                "The private authority no longer resolves its original Git commit");
    }

    private Map<String, String> snapshotAuthority() throws Exception {
        var hashes = new TreeMap<String, String>();
        try (var paths = Files.walk(authority)) {
            for (var file : paths.filter(Files::isRegularFile).toList()) {
                hashes.put(authority.relativize(file).toString(),
                        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            }
        }
        return hashes;
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(12)).GET().build());
    }

    private HttpResponse<String> post(String path, Map<String, String> payload) throws Exception {
        return send(HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json").header("Origin", origin.toString())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload))).build());
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        observed.add(response.body());
        observed.add(response.headers().map().toString());
        return response;
    }

    private static JsonNode page(HttpResponse<String> response) throws Exception {
        require(response.statusCode() == 200, "An ordinary Catalog or Code Review resource was unavailable");
        return JSON.readTree(response.body());
    }

    private static void expectConcealed(HttpResponse<String> response) throws Exception {
        require(response.statusCode() == 404
                        && JSON.readTree(response.body()).path("type").asText().equals("urn:magrathea-git:problem:resource-not-found"),
                "An unregistered repository must be concealed by the current application route");
    }

    private void rejectGit(Path workingDirectory, String... arguments) throws Exception {
        var output = Files.createTempFile(directory, "denied-native-git-", ".log");
        var command = new ProcessBuilder(gitCommand(arguments)).directory(workingDirectory.toFile())
                .redirectErrorStream(true).redirectOutput(output.toFile());
        command.environment().putAll(steps.gitEnvironment());
        var process = command.start();
        try {
            require(process.waitFor(20, TimeUnit.SECONDS) && process.exitValue() != 0,
                    "The unregistered repository was admitted by the live SSH listener");
            String text = Files.readString(output);
            require(text.contains("SSH request rejected"), "The Git request did not reach restricted SSH admission");
            observed.add(text);
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private String git(Path workingDirectory, String... arguments) throws Exception {
        return steps.runAt(gitCommand(arguments), steps.gitEnvironment(), workingDirectory);
    }

    private static List<String> gitCommand(String[] arguments) {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return command;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
