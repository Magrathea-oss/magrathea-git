package works.magrathea.git.acceptance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.WebHandler;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;

/**
 * Real RouterFunction acceptance harness for the namespace-catalog group REST
 * slice (REQ-WEB-010..017,019).
 *
 * <p>Drives the actual {@link NamespaceCatalogRestHandler} RouterFunction through
 * {@link WebTestClient#bindToWebHandler} so every step performs a real HTTP-style
 * exchange: a {@code GET}/{@code POST} request is routed by the real path templates,
 * bodies are decoded through the configured Jackson reactive codecs, and the real
 * {@code ServerResponse} media types/status/body are captured and asserted. It never
 * calls the {@code build*} methods directly and never synthesizes a response body.</p>
 *
 * <p>The RouterFunction WebHandler is wrapped once to inject the authenticated
 * {@link Principal} (the handler delegates authorization to the typed ACL); the
 * security filter chain itself is validated by the LOCAL bearer admission suites.
 * Blocking JDBC runs behind the adapter's dedicated bounded scheduler; this harness
 * is test code and may {@code block()} on the reactive publishers.</p>
 */
final class NamespaceCatalogRestAcceptanceHarness implements AutoCloseable {

    static final String CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    static final String CREATE_SUBGROUP = "CREATE_SUBGROUP";
    static final String LIST_GROUPS = "LIST_GROUPS";
    static final String READ_GROUP = "READ_GROUP";
    static final String READ_REPOSITORY = "READ_REPOSITORY";

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private GroupCatalogService catalog;
    private NamespaceCatalogRestHandler handler;
    private WebTestClient client;
    private String principalId;
    private volatile Set<String> capabilities = Set.of();

    /** The stable GroupId the ACL was actually resolved against on the last call. */
    private volatile GroupId lastAuthorizationGroupId;

    /** The owning GroupId the ACL was called with when READ_REPOSITORY was denied. */
    private volatile GroupId deniedRepositoryReadGroupId;

    /** The owning GroupId resolved for the repository most recently seeded. */
    private volatile GroupId lastSeededRepositoryGroupId;

    void start(String principal, Set<String> caps) throws IOException {
        database = Files.createTempFile("req-web-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        adapter.initialize().block();
        principalId = principal;
        capabilities = caps;
        lastAuthorizationGroupId = null;
        deniedRepositoryReadGroupId = null;
        lastSeededRepositoryGroupId = null;
        GroupCatalogAuthorizationPort port =
                (principalIdValue, groupId) -> {
                    lastAuthorizationGroupId = groupId;
                    if (!capabilities.contains(READ_REPOSITORY)) {
                        deniedRepositoryReadGroupId = groupId;
                    }
                    return Mono.just(capabilities);
                };
        catalog = new GroupCatalogService(
                adapter, adapter, port, adapter, adapter);
        handler = new NamespaceCatalogRestHandler(
                java.net.URI.create("https://git.example.test"), catalog);
        WebHandler routes = RouterFunctions.toWebHandler(handler.routes());
        WebHandler auth = exchange -> routes.handle(exchange.mutate()
                .principal(Mono.just((Principal) () -> principalId))
                .build());
        client = WebTestClient.bindToWebHandler(auth).configureClient().build();
    }

    void setPrincipal(String principal) {
        principalId = principal;
    }

    /**
     * The stable {@link GroupId} the authorization ACL was actually resolved
     * against on the last {@code resolveCurrentPrincipalCapabilities} call.
     * {@code null} records a call that was scoped to the installation-root
     * context (the {@code null} argument), never a repository's owning group.
     */
    GroupId lastAuthorizationGroupId() {
        return lastAuthorizationGroupId;
    }

    /**
     * The owning {@link GroupId} the ACL was called with when its returned
     * capabilities lacked READ_REPOSITORY. Non-null proves findRepositoryDetail
     * reached the ACL against a resolved owning group and the denial path (not an
     * unresolved-owner 404) produced the concealed resource-not-found response
     * (REQ-WEB-026).
     */
    GroupId deniedRepositoryReadGroupId() {
        return deniedRepositoryReadGroupId;
    }

    /** The owning {@link GroupId} resolved for the repository most recently seeded. */
    GroupId lastSeededRepositoryGroupId() {
        return lastSeededRepositoryGroupId;
    }

    void setCapabilities(Set<String> caps) {
        capabilities = caps;
    }

    String principal() {
        return principalId;
    }

    SqliteNamespaceCatalogAdapter adapter() {
        return adapter;
    }

    GroupCatalogService catalog() {
        return catalog;
    }

    /** Seeds a root group through the real adapter and returns its stable id. */
    GroupId seedRootGroup(String slug, String groupId) {
        Group admitted = Group.admitRoot(
                GroupId.of(UUID.fromString(groupId)), GroupSlug.of(slug));
        adapter.createRootGroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block();
        return admitted.id();
    }

    /** Seeds a subgroup (and its ancestor chain) through the real adapter. */
    GroupId seedSubgroup(String canonicalPath, String groupIdOrNull) {
        String[] segments = canonicalPath.split("/");
        String slug = segments[segments.length - 1];
        java.util.List<String> ancestorSlugs =
                java.util.Arrays.asList(segments).subList(0, segments.length - 1);
        String parentPath = String.join("/", ancestorSlugs);
        // Root group for the top segment (stable id from caller if supplied).
        GroupId parentId;
        if (segments.length == 1) {
            parentId = GroupId.of(UUID.randomUUID());
            Group root = Group.admitRoot(parentId, GroupSlug.of(slug));
            adapter.createRootGroup(new NamespaceGroupRow(
                    root.id(), root.slug(), root.scope(), root.route()))
                    .block();
        } else {
            // Seed ancestor chain through the real adapter (deterministic paths).
            parentId = seedSubgroup(parentPath, null);
        }
        GroupId id = groupIdOrNull == null
                ? GroupId.of(UUID.randomUUID())
                : GroupId.of(UUID.fromString(groupIdOrNull));
        Group admitted = Group.admitSubgroup(
                id, GroupSlug.of(slug), SubgroupScope.of(parentId), ancestorSlugs);
        adapter.createSubgroup(new NamespaceGroupRow(
                admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block();
        return id;
    }

    // ---------------------------------------------------------------------
    // Real RouterFunction exchanges (never build*() calls)
    // ---------------------------------------------------------------------

    ExchangeResult listRootGroups() {
        return exchange(client.get().uri("/api/groups"));
    }

    ExchangeResult fetchGroup(String groupId) {
        return exchange(client.get().uri("/api/groups/{groupId}", groupId));
    }

    ExchangeResult fetchAbsentGroup(String groupId) {
        return exchange(client.get().uri("/api/groups/{groupId}", groupId));
    }

    ExchangeResult listSubgroups(String parentId) {
        return exchange(client.get().uri("/api/groups/{groupId}/groups", parentId));
    }

    ExchangeResult createRootGroup(String slug) {
        return exchange(client.post().uri("/api/groups")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("slug", slug)));
    }

    ExchangeResult createSubgroup(String parentId, String slug) {
        return exchange(client.post().uri("/api/groups/{groupId}/groups", parentId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("slug", slug)));
    }

    // ---------------------------------------------------------------------
    // Repository REST exchanges (real RouterFunction routes)
    // ---------------------------------------------------------------------

    ExchangeResult listRepositories(String groupId) {
        return exchange(client.get().uri("/api/groups/{groupId}/repositories", groupId));
    }

    ExchangeResult createRepository(String groupId, String name) {
        return exchange(client.post().uri("/api/groups/{groupId}/repositories", groupId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", name)));
    }

    ExchangeResult fetchRepository(String repositoryId) {
        return exchange(client.get().uri("/api/repositories/{repositoryId}", repositoryId));
    }

    ExchangeResult fetchAbsentRepository(String repositoryId) {
        return exchange(client.get().uri("/api/repositories/{repositoryId}", repositoryId));
    }

    /**
     * Seeds a repository located directly in the given group's canonical path
     * (immediate, non-recursive) through the real adapter, creating the
     * {@code namespace_group(path)} rows the {@code catalog_repository.group_path}
     * foreign key requires and reserving the name in the shared sibling namespace.
     * Returns the created {@link RepositoryRow} so glue can resolve its stable id.
     */
    RepositoryRow seedRepository(String canonicalGroupPath, String repoName) {
        return seedRepository(canonicalGroupPath, repoName, UUID.randomUUID().toString());
    }

    /**
     * Seeds a repository located directly in the given group's canonical path with
     * an explicit stable repository identity (immediate, non-recursive) through the
     * real adapter. The repository name is reserved in the shared sibling namespace
     * under that parent scope. Returns the created {@link RepositoryRow}.
     */
    RepositoryRow seedRepository(String canonicalGroupPath, String repoName,
            String repositoryId) {
        NamespacePath groupPath =
                new NamespacePath(List.of(canonicalGroupPath.split("/")));
        List<String> segments = groupPath.segments();
        List<String> prefix = new ArrayList<>();
        GroupId parentGroupId = null;
        for (int i = 0; i < segments.size(); i++) {
            prefix.add(segments.get(i));
            NamespacePath path = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = i == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, i)));
            // Legacy namespace_group(path) row required by the catalog_repository
            // foreign key (idempotent INSERT OR IGNORE).
            adapter.createGroup(new GroupRow(path, parent)).block();
            // Canonical namespace_group_catalog row so findRepositoryDetail
            // resolves the repository's owning group to a stable GroupId
            // (REQ-WEB-026/027). Idempotent: reuse an already-cataloged group
            // rather than re-creating it, since a subgroup may already have been
            // seeded with a caller-supplied stable GroupId by another Given step.
            NamespaceGroupRow existing = adapter.findGroupByCanonicalPath(path).block();
            if (existing == null) {
                GroupId id = GroupId.of(UUID.randomUUID());
                if (i == 0) {
                    Group root = Group.admitRoot(id, GroupSlug.of(segments.get(0)));
                    adapter.createRootGroup(new NamespaceGroupRow(
                            root.id(), root.slug(), root.scope(), root.route()))
                            .block();
                } else {
                    Group admitted = Group.admitSubgroup(
                            id, GroupSlug.of(segments.get(i)),
                            SubgroupScope.of(parentGroupId),
                            segments.subList(0, i));
                    adapter.createSubgroup(new NamespaceGroupRow(
                            admitted.id(), admitted.slug(), admitted.scope(),
                            admitted.route()))
                            .block();
                }
                parentGroupId = id;
            } else {
                parentGroupId = existing.id();
            }
        }
        lastSeededRepositoryGroupId = parentGroupId;
        List<String> repoSegments = new ArrayList<>(groupPath.segments());
        repoSegments.add(repoName);
        NamespacePath canonicalPath = new NamespacePath(List.copyOf(repoSegments));
        RepositoryRow created = adapter.createRepository(new RepositoryRow(
                UUID.fromString(repositoryId), groupPath, repoName, canonicalPath))
                .block();
        return created;
    }

    private ExchangeResult exchange(WebTestClient.RequestHeadersSpec<?> request) {
        EntityExchangeResult<byte[]> result = request
                .exchange()
                .expectBody()
                .returnResult();
        String body = new String(
                java.util.Optional.ofNullable(result.getResponseBody())
                        .orElseGet(() -> new byte[0]),
                StandardCharsets.UTF_8);
        HttpHeaders headers = result.getResponseHeaders();
        MediaType contentType = headers.getContentType();
        String mediaType = contentType == null ? null : contentType.toString();
        Map<String, Object> json = null;
        if (mediaType != null && mediaType.contains("json") && !body.isEmpty()) {
            try {
                json = JSON.readValue(body, Map.class);
            } catch (Exception failure) {
                throw new AssertionError(
                        "Real response body is not JSON for status "
                                + result.getStatus().value() + ": " + body,
                        failure);
            }
        }
        return new ExchangeResult(
                result.getStatus().value(), mediaType, body, json);
    }

    @Override
    public void close() throws IOException {
        if (adapter != null) {
            adapter.close();
        }
        if (database != null) {
            Files.deleteIfExists(database);
        }
    }

    /** Captured observable outcome of one real RouterFunction exchange. */
    record ExchangeResult(int status, String mediaType, String body,
            Map<String, Object> json) {

        Map<String, Object> checkedJson() {
            if (json == null) {
                throw new AssertionError(
                        "No JSON body produced for status " + status + ": " + body);
            }
            return json;
        }

        void requireStatus(int expected) {
            if (status != expected) {
                throw new AssertionError(
                        "Expected status " + expected + " but real exchange returned "
                                + status + " body=" + body);
            }
        }

        void requireMediaType(String expected) {
            if (!expected.equals(mediaType)) {
                throw new AssertionError(
                        "Expected media type '" + expected + "' but real exchange "
                                + "returned '" + mediaType + "'");
            }
        }
    }
}
