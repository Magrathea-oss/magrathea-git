package works.magrathea.git.repository.browsing.rest.acceptance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.WebHandler;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.repository.application.ListOpenPullRequestsPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Denied;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationOutcome;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryAvailable;
import works.magrathea.git.namespace.catalog.application.RequestRepositorySummaryUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupScope;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;

/**
 * Real RouterFunction acceptance harness for the REQ-WEB-001 repository code-view
 * REST slice.
 *
 * <p>Drives the actual {@link RepositoryBrowsingRestHandler} RouterFunction through
 * {@link WebTestClient#bindToWebHandler} so every step performs a real HTTP-style
 * exchange against the real repository-browsing routes and the real namespace-catalog
 * {@code RepositoryBrowsingRestHandler} routes. The repository page (detail) surface is
 * driven through the real {@code NamespaceCatalogRestHandler}. Real JGit commits are
 * seeded into a provisioned bare hosted repository, and the current
 * {@code REPOSITORY_READ} permission is granted through the real catalog adapter.</p>
 *
 * <p>The RouterFunction WebHandler is wrapped once to inject the authenticated
 * {@link Principal}; the security filter chain itself is validated by the LOCAL
 * bearer admission suites. Blocking JGit/JDBC work runs behind dedicated bounded
 * schedulers; this harness is test code and may {@code block()} on publishers.</p>
 */
final class RepositoryBrowsingRestAcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String READ_REPOSITORY = "READ_REPOSITORY";
    private static final String LIST_REPOSITORIES = "LIST_REPOSITORIES";
    private static final String READ_GROUP = "READ_GROUP";
    private static final String LIST_GROUPS = "LIST_GROUPS";

    private static final int TREE_LIMIT = 16;
    private static final int HISTORY_LIMIT = 8;
    private static final int BLOB_LIMIT = 4096;

    private Path scenarioRoot;
    private Path hostedRoot;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private GroupCatalogService catalog;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private RepositoryBrowsingUseCases browsing;
    private RepositoryBrowsingRestHandler handler;
    private SqlitePullRequestRepositoryAdapter prStore;
    private WebTestClient client;

    private static final String PR_42 = "42";
    private static final String PR_SOURCE_REF = "refs/heads/feature/navigation";
    private static final String PR_TARGET_REF = "refs/heads/main";

    private String principalId = "alice";
    private NamespacePath groupPath;
    private GroupId platformGroupId;
    private UUID roadRunnerId;
    private NamespacePath roadRunnerPath;
    private String roadRunnerCommitId;

    private final Map<String, Object> repositoryPage = new LinkedHashMap<>();
    private ExchangeResult treeResult;
    private ExchangeResult commitsResult;
    private ExchangeResult fileResult;

    void start() throws IOException {
        scenarioRoot = Path.of("target", "req-web-001", UUID.randomUUID().toString());
        Files.createDirectories(scenarioRoot);
        hostedRoot = scenarioRoot.resolve("hosted");
        catalogStore = new SqliteNamespaceCatalogAdapter(
                "jdbc:sqlite:" + scenarioRoot.resolve("catalog.sqlite"), 1, 32);
        catalogStore.initialize().block();

        GroupCatalogAuthorizationPort authorizationPort =
                (principalIdValue, groupId) -> Mono.just(Set.of(
                        READ_REPOSITORY, LIST_REPOSITORIES, READ_GROUP, LIST_GROUPS));
        catalog = new GroupCatalogService(
                catalogStore, catalogStore, authorizationPort, catalogStore, catalogStore);

        provisioning = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, 1, 32);
        hostedReads = new LocalBareHostedRepositoryReadAdapter(hostedRoot, 2, 32);

        RequestRepositorySummaryUseCase summaries =
                new RequestRepositorySummaryUseCase(catalogStore, catalogStore);
        RepositoryReadAuthorizationPort readAuthorization =
                (principalIdValue, canonicalRoute) -> summaries.request(
                        principalIdValue, path(canonicalRoute))
                        .map(result -> {
                            if (result instanceof RepositorySummaryAvailable available
                                    && available.authorizationDecision().outcome()
                                    == RepositoryAuthorizationOutcome.ALLOWED) {
                                return (Decision) new Allowed(
                                        available.summary().repositoryId());
                            }
                            return (Decision) new Denied();
                        })
                        .switchIfEmpty(Mono.fromSupplier(Denied::new));

        browsing = new RepositoryBrowsingUseCases(
                readAuthorization, hostedReads,
                new RepositoryBrowsingUseCases.Limits(
                        TREE_LIMIT, HISTORY_LIMIT, BLOB_LIMIT));

        handler = new RepositoryBrowsingRestHandler(
                java.net.URI.create("https://git.example.test"),
                catalog, browsing);

        // Pull-request surface (REQ-WEB-002): a real SQLite store is seeded with
        // open PR 42 and the current principal's read/view permissions so the
        // pull-requests listing/detail routes can be exercised end to end.
        prStore = new SqlitePullRequestRepositoryAdapter(
                "jdbc:sqlite:" + scenarioRoot.resolve("pull-requests.sqlite"), 1, 32);
        prStore.initialize().block();

        PullRequestRestHandler prHandler = new PullRequestRestHandler(
                java.net.URI.create("https://git.example.test"), catalog,
                (ListOpenPullRequestsPort) prStore,
                (LoadPullRequestPort) prStore,
                (ResolvePrincipalReadPermissionPort) prStore,
                (ResolvePrincipalViewPullRequestPort) prStore);

        // The repository page and group page surfaces come from the real
        // namespace-catalog REST handler; the code-view routes come from the
        // repository-browsing handler. Both are driven through one WebTestClient.
        NamespaceCatalogRestHandler catalogHandler = new NamespaceCatalogRestHandler(
                java.net.URI.create("https://git.example.test"), catalog);
        WebHandler routes = RouterFunctions.toWebHandler(
                handler.routes().and(catalogHandler.routes()).and(prHandler.routes()));
        WebHandler auth = exchange -> routes.handle(exchange.mutate()
                .principal(Mono.just((Principal) () -> principalId))
                .build());
        client = WebTestClient.bindToWebHandler(auth).configureClient().build();
    }

    /** Seeds the nested group {@code engineering/platform} through the real adapter. */
    void seedGroup(String canonicalGroupPath) {
        groupPath = path(canonicalGroupPath);
        List<String> segments = groupPath.segments();
        List<String> prefix = new java.util.ArrayList<>();
        GroupId parentGroupId = null;
        for (int i = 0; i < segments.size(); i++) {
            prefix.add(segments.get(i));
            NamespacePath current = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = i == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, i)));
            catalogStore.createGroup(new GroupRow(current, parent)).block();
            NamespaceGroupRow existing = catalogStore.findGroupByCanonicalPath(current).block();
            if (existing == null) {
                GroupId id = GroupId.of(UUID.randomUUID());
                if (i == 0) {
                    Group root = Group.admitRoot(id, GroupSlug.of(segments.get(0)));
                    catalogStore.createRootGroup(new NamespaceGroupRow(
                            root.id(), root.slug(), root.scope(), root.route()))
                            .block();
                } else {
                    Group admitted = Group.admitSubgroup(
                            id, GroupSlug.of(segments.get(i)),
                            SubgroupScope.of(parentGroupId),
                            segments.subList(0, i));
                    catalogStore.createSubgroup(new NamespaceGroupRow(
                            admitted.id(), admitted.slug(), admitted.scope(),
                            admitted.route()))
                            .block();
                }
                parentGroupId = id;
            } else {
                parentGroupId = existing.id();
            }
        }
        platformGroupId = parentGroupId;
    }

    /**
     * Seeds the repository {@code road-runner} in the given group, provisions a
     * bare hosted repository, seeds JGit commits and {@code refs/heads/main}, and
     * grants the current {@code REPOSITORY_READ} permission to the principal.
     */
    void seedRepository(String groupPathValue, String repositoryName) {
        List<String> repoSegments = new java.util.ArrayList<>(path(groupPathValue).segments());
        repoSegments.add(repositoryName);
        roadRunnerPath = new NamespacePath(List.copyOf(repoSegments));
        roadRunnerId = UUID.randomUUID();
        catalogStore.createRepository(new RepositoryRow(
                roadRunnerId, path(groupPathValue), repositoryName, roadRunnerPath))
                .block();
        catalogStore.saveCurrentGroupPermissionGrant(
                        new CurrentGroupPermissionGrantRow(
                                principalId,
                                platformGroupId,
                                RepositoryPermission.REPOSITORY_READ))
                .block();
        provisioning.provision(roadRunnerId).block();
        seedRoadRunnerCommits();
        // Every repository page opens a pull-requests section that must actually
        // open a real open PR (anti-fake acceptance), so seed PR data and the
        // principal's read/view permissions for the repository.
        seedPullRequest();
    }

    private void seedRoadRunnerCommits() {
        Path gitDirectory = provisioning.repositoryDirectory(roadRunnerId);
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile()).setBare().build();
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId readmeBlob = inserter.insert(
                    Constants.OBJ_BLOB, "road-runner README\n".getBytes(StandardCharsets.UTF_8));
            ObjectId codeBlob = inserter.insert(
                    Constants.OBJ_BLOB, "package road.runner;\n".getBytes(StandardCharsets.UTF_8));
            TreeFormatter tree = new TreeFormatter();
            tree.append("README.md", FileMode.REGULAR_FILE, readmeBlob);
            tree.append("src", FileMode.TREE, insertTree(inserter, codeBlob));
            ObjectId treeId = inserter.insert(tree);
            CommitBuilder commit = new CommitBuilder();
            commit.setTreeId(treeId);
            PersonIdent identity = new PersonIdent(
                    "Road Runner",
                    "road-runner@localhost",
                    Instant.ofEpochSecond(60),
                    ZoneOffset.UTC);
            commit.setAuthor(identity);
            commit.setCommitter(identity);
            commit.setMessage("road-runner initial commit");
            ObjectId commitId = inserter.insert(commit);
            inserter.flush();
            roadRunnerCommitId = commitId.name();
            RefUpdate update = repository.updateRef(Constants.R_HEADS + "main");
            update.disableRefLog();
            update.setNewObjectId(commitId);
            update.update();
        } catch (IOException failure) {
            throw new AssertionError("Cannot seed road-runner commits", failure);
        }
    }

    private static ObjectId insertTree(ObjectInserter inserter, ObjectId codeBlob)
            throws IOException {
        TreeFormatter source = new TreeFormatter();
        source.append("Main.java", FileMode.REGULAR_FILE, codeBlob);
        return inserter.insert(source);
    }

    // ---------------------------------------------------------------------
    // Real RouterFunction exchanges (never build*() calls)
    // ---------------------------------------------------------------------

    /** GET /api/groups/{groupId} — the group page listing road-runner. */
    ExchangeResult openGroupPage() {
        return exchange(client.get().uri("/api/groups/{groupId}",
                platformGroupId.value().toString()));
    }

    /** GET /api/repositories/{repositoryId} — the repository page. */
    ExchangeResult openRepository(String repositoryId) {
        return exchange(client.get().uri("/api/repositories/{repositoryId}", repositoryId));
    }

    /** GET /api/repositories/{repositoryId}/tree — the code file browser. */
    ExchangeResult browseTree(String repositoryId) {
        return exchange(client.get().uri("/api/repositories/{repositoryId}/tree", repositoryId));
    }

    /** GET /api/repositories/{repositoryId}/file — open a file at a captured commit. */
    ExchangeResult openFile(String repositoryId, String commitId, String filePath) {
        return exchange(client.get().uri("/api/repositories/{repositoryId}/file"
                        + "?commitId={commitId}&path={path}",
                repositoryId, commitId, filePath));
    }

    /** GET /api/repositories/{repositoryId}/commits — the commit history. */
    ExchangeResult browseCommits(String repositoryId) {
        return exchange(client.get().uri(
                "/api/repositories/{repositoryId}/commits", repositoryId));
    }

    /** GET /api/repositories/{repositoryId}/pull-requests — the open-PR listing. */
    ExchangeResult openPullRequests(String repositoryId) {
        return exchange(client.get().uri(
                "/api/repositories/{repositoryId}/pull-requests", repositoryId));
    }

    /** GET /api/repositories/{repositoryId}/pull-requests/{pullRequestId} — PR detail. */
    ExchangeResult openPullRequest(String repositoryId, String pullRequestId) {
        return exchange(client.get().uri(
                "/api/repositories/{repositoryId}/pull-requests/{pullRequestId}",
                repositoryId, pullRequestId));
    }

    /** Seeds an open pull request and the principal's read/view permissions. */
    void seedPullRequest() {
        prStore.open(roadRunnerId.toString(), PR_42, PR_SOURCE_REF, PR_TARGET_REF,
                "0000000000000000000000000000000000000000",
                "0000000000000000000000000000000000000000", "Improve navigation")
                .block();
        prStore.setReadPermission(roadRunnerId.toString(), principalId, true).block();
        prStore.setViewPermission(roadRunnerId.toString(), PR_42, principalId, true).block();
    }

    /**
     * Establishes the REQ-WEB-002 code-view context: nested group, repository,
     * open PR 42, and the repository page. The repository path is parsed from the
     * full canonical path {@code group/subgroup/repository}.
     */
    void prepareCodeView(String fullPath) {
        String[] segments = fullPath.split("/");
        require(segments.length == 3, "expected group/subgroup/repository path");
        seedGroup(segments[0] + "/" + segments[1]);
        seedRepository(segments[0] + "/" + segments[1], segments[2]);
        openRepositoryPage();
    }

    String roadRunnerFullPath() {
        return roadRunnerPath.canonicalPath();
    }

    private ExchangeResult exchange(WebTestClient.RequestHeadersSpec<?> request) {
        EntityExchangeResult<byte[]> result = request.exchange().expectBody().returnResult();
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
                                + result.getStatus().value() + ": " + body, failure);
            }
        }
        return new ExchangeResult(
                result.getStatus().value(), mediaType, body, json);
    }

    // ---------------------------------------------------------------------
    // Step-facing assertions
    // ---------------------------------------------------------------------

    void requireRepositoryListedOnGroupPage() {
        ExchangeResult groupPage = openGroupPage();
        groupPage.requireStatus(200);
        List<Map<String, Object>> repositories =
                (List<Map<String, Object>>) groupPage.checkedJson().get("repositories");
        boolean found = repositories != null && repositories.stream()
                .anyMatch(repo -> roadRunnerId.toString().equals(repo.get("repositoryId")));
        if (!found) {
            throw new AssertionError("Group page did not list road-runner: " + groupPage.body);
        }
    }

    void openRepositoryPage() {
        repositoryPage.putAll(openRepository(roadRunnerId.toString()).checkedJson());
    }

    void requireFullPath(String expectedPath) {
        requireEqual(expectedPath, repositoryPage.get("canonicalPath"),
                "repository page full path");
        requireEqual(roadRunnerId.toString(), repositoryPage.get("repositoryId"),
                "repository page stable identity");
    }

    void requireNavigationToCodeCommitsPullRequests() {
        Map<String, Object> links = (Map<String, Object>) repositoryPage.get("_links");
        require(links != null, "repository page has _links");
        require(links.containsKey("urn:magrathea-git:rel:code-tree"),
                "repository page advertises code-tree navigation");
        require(links.containsKey("urn:magrathea-git:rel:commits"),
                "repository page advertises commits navigation");
        require(links.containsKey("urn:magrathea-git:rel:pull-requests"),
                "repository page advertises pull-requests navigation");
    }

    void requireCodeFileBrowser(String expectedPath) {
        treeResult = browseTree(roadRunnerId.toString());
        treeResult.requireStatus(200);
        Map<String, Object> json = treeResult.checkedJson();
        requireEqual(expectedPath, json.get("canonicalPath"), "tree canonical path");
        requireEqual(roadRunnerCommitId, json.get("commitId"), "tree captured commit");
        List<Map<String, Object>> entries =
                (List<Map<String, Object>>) json.get("entries");
        require(entries != null && !entries.isEmpty(), "tree exposes a file browser");
        require(entries.stream().anyMatch(e -> "README.md".equals(e.get("path"))),
                "file browser lists README.md");
    }

    void requireCommitsAndPullRequestsSections(String expectedPath) {
        commitsResult = browseCommits(roadRunnerId.toString());
        commitsResult.requireStatus(200);
        Map<String, Object> commitsJson = commitsResult.checkedJson();
        requireEqual(expectedPath, commitsJson.get("canonicalPath"), "commits canonical path");
        List<Map<String, Object>> commits =
                (List<Map<String, Object>>) commitsJson.get("commits");
        require(commits != null && !commits.isEmpty(), "commits section lists history");
        requireEqual(roadRunnerCommitId, commits.get(0).get("objectId"),
                "commits section anchored to captured tip");
        // pull-requests is advertised on the repository page; the section actually
        // opens only when its listing/detail REST surface returns a real open PR.
        requirePullRequestsSection(expectedPath);
    }

    /**
     * Exercises the real pull-requests listing and detail routes and asserts a
     * real open PR opens (REQ-WEB-002). A link alone is not acceptance evidence.
     */
    void requirePullRequestsSection(String expectedPath) {
        ExchangeResult listing = openPullRequests(roadRunnerId.toString());
        listing.requireStatus(200);
        Map<String, Object> listingJson = listing.checkedJson();
        requireEqual(expectedPath, listingJson.get("canonicalPath"),
                "pull-requests canonical path");
        List<String> openIds = (List<String>) listingJson.get("pullRequests");
        require(openIds != null && openIds.contains(PR_42),
                "pull-requests section lists open PR " + PR_42
                        + " body=" + listing.body);

        ExchangeResult detail = openPullRequest(roadRunnerId.toString(), PR_42);
        detail.requireStatus(200);
        Map<String, Object> detailJson = detail.checkedJson();
        requireEqual(expectedPath, detailJson.get("canonicalPath"),
                "pull-request detail canonical path");
        requireEqual(PR_42, detailJson.get("pullRequestId"),
                "pull-request detail identity");
        requireEqual("OPEN", detailJson.get("status"),
                "pull-request detail status");
    }

    void requirePullRequestDetail(String expectedPath, String pullRequestId) {
        requireEqual(PR_42, pullRequestId, "scenario pull request identity");
        ExchangeResult detail = openPullRequest(roadRunnerId.toString(), pullRequestId);
        detail.requireStatus(200);
        Map<String, Object> json = detail.checkedJson();
        requireEqual(expectedPath, json.get("canonicalPath"),
                "pull-request detail canonical path");
        requireEqual(roadRunnerId.toString(), json.get("repositoryId"),
                "pull-request detail stable repository identity");
        requireEqual(pullRequestId, json.get("pullRequestId"),
                "pull-request detail identity");
        requireEqual("OPEN", json.get("status"), "pull-request detail status");
    }

    void requireRepositoryContextPreserved(String expectedPath, String pullRequestId) {
        requireEqual(PR_42, pullRequestId, "scenario pull request identity");
        Map<String, Object> json = openPullRequest(
                roadRunnerId.toString(), pullRequestId).checkedJson();
        requireEqual(expectedPath, json.get("canonicalPath"),
                "pull-request detail preserves repository path");
        requireEqual(roadRunnerId.toString(), json.get("repositoryId"),
                "pull-request detail preserves repository identity");
        Map<String, Object> links = (Map<String, Object>) json.get("_links");
        require(links != null && links.containsKey("urn:magrathea-git:rel:code-tree")
                        && links.containsKey("urn:magrathea-git:rel:pull-requests"),
                "pull-request detail preserves code/pull-requests breadcrumb context");
    }

    void requireReturnToCode(String expectedPath, String pullRequestId) {
        requireEqual(PR_42, pullRequestId, "scenario pull request identity");
        Map<String, Object> json = openPullRequest(
                roadRunnerId.toString(), pullRequestId).checkedJson();
        Map<String, Object> links = (Map<String, Object>) json.get("_links");
        require(links != null && links.containsKey("urn:magrathea-git:rel:code-tree"),
                "pull-request detail advertises return-to-code navigation");
        // Following the advertised code-tree link lands on the real code route.
        ExchangeResult code = browseTree(roadRunnerId.toString());
        code.requireStatus(200);
        Map<String, Object> codeJson = code.checkedJson();
        requireEqual(expectedPath, codeJson.get("canonicalPath"),
                "return-to-code canonical path");
        List<Map<String, Object>> entries =
                (List<Map<String, Object>>) codeJson.get("entries");
        require(entries != null && !entries.isEmpty(),
                "return-to-code reopens the file browser");
    }

    void requireFileOpenable() {
        fileResult = openFile(roadRunnerId.toString(), roadRunnerCommitId, "src/Main.java");
        fileResult.requireStatus(200);
        Map<String, Object> json = fileResult.checkedJson();
        requireEqual(roadRunnerCommitId, json.get("commitId"), "file captured commit");
        require("src/Main.java".equals(json.get("path")), "file path");
        Object content = json.get("content");
        require(content instanceof String && !((String) content).isEmpty(),
                "file content is base64-decoded");
    }

    @Override
    public void close() {
        RuntimeException failure = null;
        try {
            if (hostedReads != null) hostedReads.close();
        } catch (RuntimeException closeFailure) {
            failure = closeFailure;
        }
        try {
            if (provisioning != null) provisioning.close();
        } catch (RuntimeException closeFailure) {
            if (failure != null) failure.addSuppressed(closeFailure);
            else failure = closeFailure;
        }
        try {
            if (catalogStore != null) catalogStore.close();
        } catch (RuntimeException closeFailure) {
            if (failure != null) failure.addSuppressed(closeFailure);
            else failure = closeFailure;
        }
        try {
            if (prStore != null) prStore.close();
        } catch (RuntimeException closeFailure) {
            if (failure != null) failure.addSuppressed(closeFailure);
            else failure = closeFailure;
        }
        if (failure != null) {
            throw failure;
        }
    }

    String principal() {
        return principalId;
    }

    UUID roadRunnerId() {
        return roadRunnerId;
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(List.of(canonicalPath.split("/"))));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEqual(Object expected, Object actual, String label) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(label + " expected '" + expected
                    + "' but was '" + actual + "'");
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
    }
}
