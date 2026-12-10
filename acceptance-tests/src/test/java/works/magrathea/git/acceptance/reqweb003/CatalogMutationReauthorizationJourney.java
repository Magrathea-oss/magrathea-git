package works.magrathea.git.acceptance.reqweb003;

import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;

final class CatalogMutationReauthorizationJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CREATION = "/_links/urn:magrathea-git:rel:create-repository";
    private static final String NEW_REPOSITORY = "road-runner";
    private final OpenDevelopmentAccessSteps steps;
    private final URI origin;
    private final Path data;
    private final UUID principal;
    private final LocalBareHostedRepositoryProvisioningAdapter storage;
    private final HttpClient client = HttpClient.newHttpClient();
    private final UUID commandKey = UUID.randomUUID();
    private String bearer;
    private UUID group;
    private UUID existingRepository;
    private URI retained;
    private JsonNode retainedDenial;
    private List<String> originalStorage;

    CatalogMutationReauthorizationJourney(OpenDevelopmentAccessSteps steps, URI origin, Path data, UUID principal,
            LocalBareHostedRepositoryProvisioningAdapter storage) {
        this.steps = steps;
        this.origin = origin;
        this.data = data;
        this.principal = principal;
        this.storage = storage;
    }

    void prepare(String exchange, String username, String secret) throws Exception {
        var credentials = post(client, origin.resolve(exchange), Map.of("username", username, "secret", secret), null, null);
        JsonNode token = body(credentials, 200, "LOCAL credential exchange");
        require(token.path("token_type").asText().equals("Bearer"), "Expected an issued LOCAL bearer");
        bearer = token.path("access_token").asText();
        require(principal.toString().equals(SignedJWT.parse(bearer).getJWTClaimsSet().getSubject()),
                "The issued token did not bind the installed immutable principal ID");

        group = UUID.fromString(body(post(client, origin.resolve("/api/groups"), Map.of("slug", "engineering"), bearer, null),
                201, "Create the grant's owning group").path("groupId").asText());
        JsonNode existing = body(post(client, collection(), Map.of("name", "existing"), bearer, UUID.randomUUID()),
                201, "Create an existing readable repository");
        existingRepository = UUID.fromString(existing.path("repositoryId").asText());
        originalStorage = storageEntries();
        require(git(existingRepository, "rev-parse", "--is-bare-repository").equals("true")
                        && git(existingRepository, "symbolic-ref", "HEAD").equals("refs/heads/main"),
                "The fixture does not have a bare Git repository with its expected symbolic HEAD");
    }

    void retainLink() throws Exception {
        JsonNode page = get(collection());
        retained = URI.create(page.at(CREATION + "/href").asText());
        require(collection().equals(retained) && page.at(CREATION + "/templated").isBoolean()
                        && !page.at(CREATION + "/templated").asBoolean(),
                "The collection did not advertise a concrete creation link for its stable group");
        require(retained.toString().equals(get(repository()).at(CREATION + "/href").asText()),
                "The readable repository did not advertise the same creation link");
    }

    void requireAuthentication() throws Exception {
        var response = post(client, retained, Map.of("name", NEW_REPOSITORY), null, commandKey);
        require(response.statusCode() == 401 && response.headers().firstValue("WWW-Authenticate").orElse("").equals("Bearer"),
                "A request using the previously followed link still needs its own bearer");
    }

    void changeGrant(boolean restore) throws Exception {
        String sql = restore
                ? "INSERT INTO current_group_permission_grant(principal_id,group_id,permission) VALUES(?,?,'REPOSITORY_CREATE')"
                : "DELETE FROM current_group_permission_grant WHERE principal_id=? AND group_id=? AND permission='REPOSITORY_CREATE'";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement(sql)) {
            statement.setString(1, principal.toString());
            statement.setString(2, group.toString());
            require(statement.executeUpdate() == 1, "Expected exactly one explicit current group grant change");
        }
    }

    void denyRetainedLink() throws Exception { retainedDenial = denial(post(client, retained, Map.of("name", NEW_REPOSITORY), bearer, commandKey)); }

    void denyDirectRequest() throws Exception {
        JsonNode directDenial = denial(post(HttpClient.newHttpClient(), collection(), Map.of("name", NEW_REPOSITORY), bearer, commandKey));
        require(retainedDenial.equals(directDenial), "Following discovery and posting directly returned different authorization problems");
    }

    void checkFreshRepresentations() throws Exception {
        JsonNode page = get(collection());
        JsonNode repository = get(repository());
        require(page.path("repositories").size() == 1
                        && existingRepository.toString().equals(page.at("/repositories/0/repositoryId").asText()),
                "The existing repository was no longer in the readable collection");
        require(page.at(CREATION).isMissingNode() && repository.at(CREATION).isMissingNode(),
                "Fresh HAL still advertises repository creation after its exact group grant was revoked");
    }

    void checkNativeGitState() throws Exception {
        require(originalStorage.equals(storageEntries())
                        && git(existingRepository, "for-each-ref", "--format=%(refname) %(objectname)").isEmpty()
                        && git(existingRepository, "symbolic-ref", "HEAD").equals("refs/heads/main"),
                "The rejected command changed hosted storage, Git refs, or HEAD");
    }

    void verifyRestoredCommand() throws Exception {
        JsonNode created = body(post(client, retained, Map.of("name", NEW_REPOSITORY), bearer, commandKey), 201, "Create after restoring the grant");
        UUID id = UUID.fromString(created.path("repositoryId").asText());
        var entries = new ArrayList<>(originalStorage);
        entries.add(storage.repositoryDirectory(id).getFileName().toString());
        require(created.path("repositoryState").asText().equals("READY")
                        && created.path("parentGroupId").asText().equals(group.toString())
                        && created.path("canonicalPath").asText().equals("engineering/" + NEW_REPOSITORY)
                        && entries.stream().sorted().toList().equals(storageEntries())
                        && git(id, "rev-parse", "--is-bare-repository").equals("true")
                        && git(id, "symbolic-ref", "HEAD").equals("refs/heads/main")
                        && git(id, "for-each-ref", "--format=%(refname)").isEmpty(),
                "Restoring the grant did not create exactly one READY bare repository with an unborn main");
    }

    private URI collection() { return origin.resolve("/api/groups/" + group + "/repositories"); }

    private URI repository() { return origin.resolve("/api/repositories/" + existingRepository); }

    private JsonNode get(URI resource) throws Exception {
        return body(client.send(HttpRequest.newBuilder(resource).timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + bearer).GET().build(), HttpResponse.BodyHandlers.ofString()), 200, "Read the resource");
    }

    private HttpResponse<String> post(HttpClient transport, URI resource, Map<String, String> payload, String credential,
            UUID idempotencyKey) throws Exception {
        var request = HttpRequest.newBuilder(resource).timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json").header("Origin", origin.toString())
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(payload)));
        if (credential != null) request.header("Authorization", "Bearer " + credential);
        if (idempotencyKey != null) request.header("Idempotency-Key", idempotencyKey.toString());
        return transport.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode denial(HttpResponse<String> response) throws Exception {
        var problem = (ObjectNode) body(response, 403, "Reauthorize repository creation");
        require(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                        && problem.size() == 5 && problem.path("status").asInt() == 403
                        && problem.path("type").asText().equals("urn:magrathea-git:problem:forbidden")
                        && problem.path("title").asText().equals("Forbidden")
                        && problem.path("detail").asText().equals("The principal may not perform that namespace-catalog action.")
                        && problem.path("instance").asText().matches("urn:uuid:[a-f0-9-]{36}"),
                "The denied creation did not return the expected safe authorization problem");
        problem.remove("instance");
        return problem;
    }

    private static JsonNode body(HttpResponse<String> response, int status, String action) throws Exception {
        require(response.statusCode() == status, action + " returned HTTP " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private List<String> storageEntries() throws Exception {
        try (var entries = Files.list(storage.repositoryDirectory(existingRepository).getParent())) {
            return entries.map(entry -> entry.getFileName().toString()).sorted().toList();
        }
    }

    private String git(UUID repository, String... arguments) throws Exception {
        Path directory = storage.repositoryDirectory(repository);
        var command = new ArrayList<>(List.of("git", "--git-dir", directory.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), directory).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
