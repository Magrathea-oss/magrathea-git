package works.magrathea.git.acceptance.reqweb027;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.WebHandler;
import io.cucumber.datatable.DataTable;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.namespace.catalog.application.CurrentRepositoryReadAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjection;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjectionPort;
import works.magrathea.git.namespace.catalog.application.RepositoryIdentityResolutionPort;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;

/** Real SQLite and RouterFunction acceptance harness for refreshed REQ-WEB-027. */
final class ReqWeb027AcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Pattern QUOTED = Pattern.compile("\\\"([^\\\"]+)\\\"");
    private static final String READ_REPOSITORY = "READ_REPOSITORY";
    private static final String REPOSITORY_READ = "REPOSITORY_READ";
    private static final String LIST_REPOSITORIES = "LIST_REPOSITORIES";
    private static final String PARENT_ROUTE = "engineering/platform/security";
    private static final String MISMATCH_ID = "66666666-7777-4888-8999-aaaaaaaaaaaa";
    private static final String MISMATCH_NAME = "mismatch-service";
    private static final UUID FIXED_INSTANCE_ID =
            UUID.fromString("00000000-0000-4000-8000-000000000027");
    private static final String FIXED_INSTANCE = "urn:uuid:" + FIXED_INSTANCE_ID;

    private final AtomicReference<String> currentPrincipal = new AtomicReference<>();
    private final List<UUID> identityInputs = new CopyOnWriteArrayList<>();
    private final List<RepositoryId> identityOutputs = new CopyOnWriteArrayList<>();
    private final List<AclInput> aclInputs = new CopyOnWriteArrayList<>();
    private final List<AclObservation> aclObservations = new CopyOnWriteArrayList<>();
    private final List<RepositoryId> projectionInputs = new CopyOnWriteArrayList<>();
    private final List<ProjectionObservation> projectionOutputs =
            new CopyOnWriteArrayList<>();
    private final List<ProjectionFailure> projectionFailures =
            new CopyOnWriteArrayList<>();
    private final List<GroupAuthorizationCall> parentCapabilityCalls =
            new CopyOnWriteArrayList<>();
    private final Map<RequestKey, Exchange> exchanges = new LinkedHashMap<>();
    private final List<Candidate> candidates = new ArrayList<>();
    private final List<MatrixRow> matrix = new ArrayList<>();

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private WebTestClient client;
    private String parentGroupId;
    private String nearerAncestorGroupId;
    private String rootAncestorGroupId;
    private boolean identityContractDeclared;
    private boolean retainedLinkDeclared;
    private boolean mismatchGrantDeclared;

    void start() throws IOException {
        database = Files.createTempFile("req-web-027-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 64);
        adapter.initialize().block();

        GroupCatalogAuthorizationPort parentCapabilities = (principalId, groupId) -> {
            parentCapabilityCalls.add(new GroupAuthorizationCall(principalId, groupId));
            Set<String> capabilities = new LinkedHashSet<>();
            capabilities.add(LIST_REPOSITORIES);
            // This deliberately retained legacy capability would allow the revoked LOCAL admin
            // if the application ever used it as a fallback authorization grant.
            if ("local-admin-revoked".equals(principalId)) {
                capabilities.add(READ_REPOSITORY);
            }
            return Mono.just(Set.copyOf(capabilities));
        };
        RepositoryIdentityResolutionPort identityResolution = repositoryId -> {
            identityInputs.add(repositoryId);
            return adapter.resolveRepositoryId(repositoryId)
                    .doOnNext(identityOutputs::add);
        };
        CurrentRepositoryReadAuthorizationPort repositoryAcl =
                (principalId, repositoryId) -> {
                    aclInputs.add(new AclInput(principalId, repositoryId));
                    return adapter.authorizeRepositoryRead(principalId, repositoryId)
                            .doOnNext(decision -> aclObservations.add(
                                    new AclObservation(
                                            principalId, repositoryId, decision)));
                };
        RepositoryDetailProjectionPort detailProjection = repositoryId -> {
            projectionInputs.add(repositoryId);
            return adapter.projectRepositoryDetail(repositoryId)
                    .doOnNext(projection -> projectionOutputs.add(
                            new ProjectionObservation(repositoryId, projection)))
                    .doOnError(failure -> projectionFailures.add(
                            new ProjectionFailure(repositoryId, failure)));
        };
        GroupCatalogService service = new GroupCatalogService(
                adapter,
                adapter,
                parentCapabilities,
                adapter,
                adapter,
                identityResolution,
                repositoryAcl,
                detailProjection);
        NamespaceCatalogRestHandler handler = new NamespaceCatalogRestHandler(
                URI.create("https://git.example.test"),
                service,
                GroupCatalogService.DEFAULT_PAGE_LIMIT,
                () -> FIXED_INSTANCE_ID);
        WebHandler routes = RouterFunctions.toWebHandler(handler.routes());
        WebHandler authenticatedRoutes = exchange -> routes.handle(exchange.mutate()
                .principal(Mono.just((Principal) currentPrincipal::get))
                .build());
        client = WebTestClient.bindToWebHandler(authenticatedRoutes)
                .configureClient()
                .build();
    }

    void declareIdentityContract() {
        identityContractDeclared = true;
    }

    void seedHierarchy(
            String route,
            String parentId,
            String nearerAncestorId,
            String rootAncestorId) throws SQLException {
        require(PARENT_ROUTE.equals(route), "Unexpected parent route: " + route);
        parentGroupId = parentId;
        nearerAncestorGroupId = nearerAncestorId;
        rootAncestorGroupId = rootAncestorId;
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            insertLegacyGroup(connection, "engineering", null);
            insertLegacyGroup(connection, "engineering/platform", "engineering");
            insertLegacyGroup(connection, PARENT_ROUTE, "engineering/platform");
            insertCatalogGroup(connection, rootAncestorId, "engineering",
                    "INSTALLATION_ROOT", null, "engineering");
            insertCatalogGroup(connection, nearerAncestorId, "platform",
                    rootAncestorId, rootAncestorId, "engineering/platform");
            insertCatalogGroup(connection, parentId, "security",
                    nearerAncestorId, nearerAncestorId, PARENT_ROUTE);
            connection.commit();
        }
    }

    void seedCandidates(DataTable table) throws SQLException {
        for (Map<String, String> row : table.asMaps()) {
            String shape = row.get("catalog shape");
            String repositoryId = row.get("RepositoryId");
            String allowedRoute = row.get("allowed canonical route");
            String name = allowedRoute.substring(allowedRoute.lastIndexOf('/') + 1);
            Candidate candidate = new Candidate(shape, repositoryId, name, allowedRoute);
            candidates.add(candidate);
            try (Connection connection = connection()) {
                connection.setAutoCommit(false);
                if (!"legacy-only".equals(shape)) {
                    List<String> facts = quoted(row.get("authoritative facts"));
                    require(facts.size() == 4,
                            "Expected parent/name/kind/state authoritative facts for " + shape);
                    insertAuthoritativeRepository(
                            connection, repositoryId, facts.get(0), facts.get(1),
                            facts.get(2), facts.get(3));
                }
                if (!"authoritative-only".equals(shape)) {
                    List<String> facts = quoted(row.get("legacy projection"));
                    String legacyParent = "exact overlap".equals(shape)
                            ? PARENT_ROUTE
                            : facts.get(0);
                    String legacyName = "exact overlap".equals(shape)
                            ? name
                            : facts.get(1);
                    String legacyRoute = "exact overlap".equals(shape)
                            ? allowedRoute
                            : facts.get(2);
                    insertLegacyRepository(
                            connection, repositoryId, legacyParent, legacyName,
                            legacyRoute);
                }
                connection.commit();
            }
        }
        require(candidates.size() == 3, "Expected exactly three fixed candidates");
    }

    void seedMismatchFixture(int requirementNumber) throws SQLException {
        require(requirementNumber == 8, "Expected REQ-SQLITE-008");
        try (Connection connection = connection()) {
            connection.setAutoCommit(false);
            insertAuthoritativeRepository(
                    connection, MISMATCH_ID, parentGroupId, MISMATCH_NAME,
                    "VANILLA", "READY");
            insertLegacyRepository(
                    connection, MISMATCH_ID, PARENT_ROUTE, "mismatch-legacy",
                    PARENT_ROUTE + "/mismatch-legacy");
            connection.commit();
        }
    }

    void seedAuthorizationMatrix(DataTable table) throws SQLException {
        for (Map<String, String> row : table.asMaps()) {
            MatrixRow matrixRow = new MatrixRow(
                    row.get("principal"),
                    row.get("expected decision"),
                    row.get("internal allowed provenance"));
            matrix.add(matrixRow);
            try (Connection connection = connection()) {
                connection.setAutoCommit(false);
                if (row.get("current direct \"REPOSITORY_READ\"").startsWith("present")) {
                    for (Candidate candidate : candidates) {
                        insertDirectGrant(connection, matrixRow.principal(), candidate.repositoryId());
                    }
                }
                String inherited = row.get("current inherited group \"REPOSITORY_READ\"");
                if (inherited.contains(parentGroupId)) {
                    insertGroupGrant(connection, matrixRow.principal(), parentGroupId);
                }
                if (inherited.contains(nearerAncestorGroupId)) {
                    insertGroupGrant(
                            connection, matrixRow.principal(), nearerAncestorGroupId);
                }
                if (inherited.contains(rootAncestorGroupId)) {
                    insertGroupGrant(
                            connection, matrixRow.principal(), rootAncestorGroupId);
                }
                connection.commit();
            }
        }
        require(matrix.size() == 5, "Expected exactly five principal rows");
    }

    void retainRevokedLegacyEvidence(String principal, String capability) {
        require("local-admin-revoked".equals(principal), "Unexpected revoked principal");
        require(READ_REPOSITORY.equals(capability), "Unexpected retained capability");
        retainedLinkDeclared = true;
    }

    void grantMismatch(String principal) throws SQLException {
        require("direct-reader".equals(principal), "Unexpected mismatch reader");
        try (Connection connection = connection()) {
            insertDirectGrant(connection, principal, MISMATCH_ID);
        }
        mismatchGrantDeclared = true;
    }

    void fetchMatrix(String linkFollower) {
        require("local-admin-revoked".equals(linkFollower), "Unexpected link follower");
        for (MatrixRow row : matrix) {
            for (Candidate candidate : candidates) {
                exchanges.put(
                        new RequestKey(row.principal(), candidate.repositoryId()),
                        fetch(row.principal(), candidate.repositoryId()));
            }
        }
    }

    void fetchAbsent(String principal, String repositoryId) {
        exchanges.put(new RequestKey(principal, repositoryId), fetch(principal, repositoryId));
    }

    void fetchMismatch(String principal) {
        exchanges.put(new RequestKey(principal, MISMATCH_ID), fetch(principal, MISMATCH_ID));
    }

    void requireStableIdentityResolution() {
        require(identityContractDeclared, "The stable-identity contract was not established");
        require(identityInputs.size() == candidates.size() * matrix.size() + 2,
                "Every fresh GET must invoke stable-identity resolution exactly once");
        for (Candidate candidate : candidates) {
            for (MatrixRow row : matrix) {
                int expectedStatus = "Allowed".equals(row.expectedDecision()) ? 200 : 404;
                exchange(row.principal(), candidate.repositoryId())
                        .requireStatus(expectedStatus);
            }
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            require(frequency(identityInputs, repositoryId.value()) == matrix.size(),
                    "Existing RepositoryId input was not resolved once per GET: " + repositoryId);
            require(frequency(identityOutputs, repositoryId) == matrix.size(),
                    "Dual-read identity did not emit exactly once per existing GET: " + repositoryId);
        }
        RepositoryId mismatchId = repositoryId(MISMATCH_ID);
        require(frequency(identityInputs, mismatchId.value()) == 1,
                "Mismatch identity was not looked up exactly once");
        require(frequency(identityOutputs, mismatchId) == 1,
                "Mismatch identity was not emitted before authorization");
        RepositoryId absentId = repositoryId(absentId());
        exchange("no-grant-reader", absentId()).requireStatus(404);
        require(frequency(identityInputs, absentId.value()) == 1,
                "Absent identity lookup count differs");
        require(frequency(identityOutputs, absentId) == 0,
                "Absent lookup unexpectedly emitted a RepositoryId");
    }

    void requireRepositoryAclInvocationShape() {
        require(aclInputs.size() == candidates.size() * matrix.size() + 1,
                "Existing candidates must invoke the Repository ACL exactly once");
        for (Candidate candidate : candidates) {
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            for (MatrixRow row : matrix) {
                require(frequency(
                                aclInputs,
                                new AclInput(row.principal(), repositoryId)) == 1,
                        "ACL invocation was not exactly principal + RepositoryId for "
                                + row.principal() + "/" + repositoryId);
            }
        }
        require(frequency(
                        aclInputs,
                        new AclInput("direct-reader", repositoryId(MISMATCH_ID))) == 1,
                "Mismatch RepositoryId ACL invocation differs");
        require(aclInputs.stream().noneMatch(input ->
                        input.repositoryId().equals(repositoryId(absentId()))),
                "Absent identity must not invoke the Repository ACL");
    }

    void requireDirectFirstSnapshot(String directPermission, String inheritedPermission) {
        require(REPOSITORY_READ.equals(directPermission),
                "Unexpected direct permission: " + directPermission);
        require(REPOSITORY_READ.equals(inheritedPermission),
                "Unexpected inherited permission: " + inheritedPermission);
        for (Candidate candidate : candidates) {
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            requireDirectBasis(observation("direct-reader", repositoryId));
            requireInheritedBasis(
                    observation("inherited-reader", repositoryId),
                    nearerAncestorGroupId);
            requireDirectBasis(observation("both-reader", repositoryId));
            require(observation("local-admin-revoked", repositoryId).decision()
                            instanceof RepositoryReadDecision.Denied,
                    "Revoked LOCAL admin was not denied");
            require(observation("no-grant-reader", repositoryId).decision()
                            instanceof RepositoryReadDecision.Denied,
                    "No-grant principal was not denied");
        }
    }

    void requireDecisionsAndProvenance() {
        for (Candidate candidate : candidates) {
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            for (MatrixRow row : matrix) {
                AclObservation observation = observation(row.principal(), repositoryId);
                int expectedStatus = "Allowed".equals(row.expectedDecision()) ? 200 : 404;
                exchange(row.principal(), candidate.repositoryId())
                        .requireStatus(expectedStatus);
                requireDecisionMatches(row, observation.decision());
            }
        }
    }

    void requireProvenanceInternal() {
        requireNoInternalAuthorizationFields();
    }

    void requireNoFallbackAuthorization() {
        for (Candidate candidate : candidates) {
            exchange("local-admin-revoked", candidate.repositoryId()).requireStatus(404);
            exchange("no-grant-reader", candidate.repositoryId()).requireStatus(404);
        }
        require(parentCapabilityCalls.stream().noneMatch(call ->
                        Set.of("local-admin-revoked", "no-grant-reader")
                                .contains(call.principalId())),
                "Denied decision reached the legacy group-capability fallback");
        require(retainedLinkDeclared, "Retained-link fixture was not declared");
    }

    void requireAllowedOnlyProjection() {
        requireNoFallbackAuthorization();
        for (Candidate candidate : candidates) {
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            require(frequency(projectionInputs, repositoryId) == 3,
                    "Detail projection must run once for each allowed GET only");
            require(projectionCount(repositoryId) == 3,
                    "Allowed fixed candidate did not emit one detail per allowed GET");
        }
        require(frequency(projectionInputs, repositoryId(MISMATCH_ID)) == 1,
                "Allowed mismatch must reach detail integrity projection once");
        require(frequency(projectionInputs, repositoryId(absentId())) == 0,
                "Absent identity reached detail projection");
        require(parentCapabilityCalls.size() == candidates.size() * 3,
                "Only successfully allowed details may project parent navigation capabilities");
    }

    void requireAuthoritativeProjection() {
        Candidate candidate = byShape("authoritative-only");
        requireRepositoryFields(
                exchange("direct-reader", candidate.repositoryId()), candidate);
        List<RepositoryDetailProjection> projections = projections(candidate.repositoryId());
        require(projections.size() == 3, "Authoritative-only projection count differs");
        for (RepositoryDetailProjection projection : projections) {
            require(projection.parentGroupId().value().toString().equals(parentGroupId),
                    "Authoritative parent GroupId changed");
            require(projection.repositoryName().value().equals(candidate.name()),
                    "Authoritative exact name changed");
            require(projection.repositoryKind().orElseThrow() == RepositoryKind.VANILLA,
                    "Authoritative RepositoryKind changed");
            require(projection.repositoryState().orElseThrow() == RepositoryState.READY,
                    "Authoritative RepositoryState changed");
            require(projection.canonicalPath().equals(candidate.canonicalRoute()),
                    "Authoritative route was not derived from current parent route and name");
        }
    }

    void requireLegacyAndOverlapProjection(int sqlite005, int sqlite007) {
        require(sqlite005 == 5 && sqlite007 == 7, "Unexpected SQLite cross-references");
        Candidate legacy = byShape("legacy-only");
        requireRepositoryFields(
                exchange("direct-reader", legacy.repositoryId()), legacy);
        for (RepositoryDetailProjection projection : projections(legacy.repositoryId())) {
            require(projection.repositoryKind().isEmpty()
                            && projection.repositoryState().isEmpty(),
                    "Legacy-only detail fabricated authoritative kind or state");
        }
        Candidate overlap = byShape("exact overlap");
        requireRepositoryFields(
                exchange("direct-reader", overlap.repositoryId()), overlap);
        List<RepositoryDetailProjection> overlapProjections =
                projections(overlap.repositoryId());
        require(overlapProjections.size() == 3,
                "Exact authoritative/legacy overlap duplicated a detail");
        require(overlapProjections.stream().allMatch(projection ->
                        projection.repositoryKind().isPresent()
                                && projection.repositoryState().isPresent()),
                "Exact overlap did not preserve authoritative facts");
        requireNonCanonicalLegacyIdentityFailsClosed(MISMATCH_ID);
    }

    void requireAllowedDetailFields(
            String repositoryIdField,
            String nameField,
            String parentGroupIdField,
            String canonicalPathField) {
        require(Set.of("repositoryId", "name", "parentGroupId", "canonicalPath")
                        .equals(Set.of(repositoryIdField, nameField,
                                parentGroupIdField, canonicalPathField)),
                "Unexpected detail-field contract");
        for (Candidate candidate : candidates) {
            requireRepositoryFields(exchange("direct-reader", candidate.repositoryId()), candidate);
        }
    }

    void requireReadAffordances(String codeTree, String commits, String pullRequests) {
        for (Candidate candidate : candidates) {
            Map<String, Object> links = links(exchange("direct-reader", candidate.repositoryId()));
            require(links.containsKey(codeTree), "Missing code-tree affordance");
            require(links.containsKey(commits), "Missing commits affordance");
            require(links.containsKey(pullRequests), "Missing pull-requests affordance");
        }
    }

    void requireNoInternalAuthorizationFields() {
        for (Exchange response : exchanges.values()) {
            String lower = response.body().toLowerCase(java.util.Locale.ROOT);
            for (String forbidden : List.of(
                    "provenance", "authorizationbasis", "decisionreason",
                    nearerAncestorGroupId.toLowerCase(java.util.Locale.ROOT))) {
                require(!lower.contains(forbidden),
                        "Authorization provenance leaked in response: " + response.body());
            }
        }
    }

    void requireIdenticalConcealedProblems(int status, int governingRequirement) {
        require(status == 404 && governingRequirement == 26,
                "Unexpected concealed-problem contract");
        List<Exchange> concealed = new ArrayList<>();
        for (Candidate candidate : candidates) {
            concealed.add(exchange("local-admin-revoked", candidate.repositoryId()));
            concealed.add(exchange("no-grant-reader", candidate.repositoryId()));
        }
        concealed.add(exchange("no-grant-reader", absentId()));
        for (Exchange response : concealed) {
            response.requireStatus(404);
            response.requireMediaType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            require(response.body().contains(FIXED_INSTANCE),
                    "Problem instance was not fixed by the acceptance seam: " + response.body());
            require(response.body().equals(concealed.get(0).body()),
                    "Denied and absent problem bytes differ");
        }
    }

    void requireZeroPostDecisionWork() {
        requireNoFallbackAuthorization();
        for (Candidate candidate : candidates) {
            RepositoryId repositoryId = repositoryId(candidate.repositoryId());
            require(frequency(projectionInputs, repositoryId) == 3,
                    "Denied fixed-candidate GET performed post-decision projection work");
        }
        require(parentCapabilityCalls.stream().allMatch(call ->
                        Set.of("direct-reader", "inherited-reader", "both-reader")
                                .contains(call.principalId())),
                "Denied, absent, or mismatch request performed navigation projection work");
        // The tested RouterFunction is the namespace-catalog detail route and no Git adapter or
        // Git application port is constructed by this harness, so any Git work is structurally
        // absent from every observed request.
    }

    void requireMismatchFailsClosed(int sqliteRequirement) {
        require(sqliteRequirement == 8, "Unexpected mismatch requirement");
        Exchange mismatch = exchange("direct-reader", MISMATCH_ID);
        require(mismatch.status() == 500,
                "Mismatch must fail closed through a safe internal problem, actual="
                        + mismatch.status() + " body=" + mismatch.body());
        require(!mismatch.body().contains(MISMATCH_NAME),
                "Mismatch emitted repository detail");
        require(mismatchGrantDeclared, "Mismatch direct grant was not installed");
        requireDirectBasis(observation("direct-reader", repositoryId(MISMATCH_ID)));
        require(projectionCount(repositoryId(MISMATCH_ID)) == 0,
                "Mismatch emitted a detail before failing");
        require(projectionFailures.size() == 1,
                "Mismatch did not terminate through exactly one projection error");
        Throwable failure = projectionFailures.get(0).failure();
        require(failure instanceof RepositoryCatalogIntegrityException integrity
                        && integrity.reason()
                                == RepositoryCatalogIntegrityException.Reason
                                        .LEGACY_OVERLAP_MISMATCH,
                "Mismatch did not preserve the typed REQ-SQLITE-008 integrity failure");
    }

    void requireFreshAuthorization() {
        require(exchanges.size() == candidates.size() * matrix.size() + 2,
                "Every GET was not executed independently");
        require(identityInputs.size() == exchanges.size(),
                "Every detail GET must repeat identity resolution");
        require(aclInputs.size() == exchanges.size() - 1,
                "Every existing detail GET must repeat current Repository authorization");
    }

    void requireFutureRefsExcluded(String relation, int requirementNumber) {
        require(requirementNumber == 30, "Unexpected future requirement");
        require("urn:magrathea-git:rel:repository-refs".equals(relation),
                "REQ-WEB-030 relation identity changed");
        for (Candidate candidate : candidates) {
            Object value = links(exchange("direct-reader", candidate.repositoryId()))
                    .get(relation);
            require(value instanceof Map<?, ?>,
                    "Implemented REQ-WEB-030 relation is absent from an allowed detail");
            Map<?, ?> link = (Map<?, ?>) value;
            require(Boolean.TRUE.equals(link.get("templated")),
                    "REQ-WEB-030 relation is not independently templated");
            require(("https://git.example.test/api/repositories/"
                            + candidate.repositoryId()
                            + "/refs{?branchLimit,tagLimit}")
                            .equals(link.get("href")),
                    "REQ-WEB-030 relation is not the separate stable-ID affordance");
        }
    }

    void requireNoRecursiveTree() {
        for (Candidate candidate : candidates) {
            Map<String, Object> body = exchange("direct-reader", candidate.repositoryId()).json();
            require(!body.containsKey("children") && !body.containsKey("repositories"),
                    "Repository detail contains a recursive descendant shape");
        }
    }

    private Exchange fetch(String principal, String repositoryId) {
        currentPrincipal.set(principal);
        EntityExchangeResult<byte[]> result = client.get()
                .uri("/api/repositories/{repositoryId}", repositoryId)
                .exchange()
                .expectBody()
                .returnResult();
        String body = new String(
                java.util.Optional.ofNullable(result.getResponseBody())
                        .orElseGet(() -> new byte[0]),
                StandardCharsets.UTF_8);
        String mediaType = result.getResponseHeaders().getContentType() == null
                ? null
                : result.getResponseHeaders().getContentType().toString();
        Map<String, Object> json = Map.of();
        if (!body.isEmpty() && mediaType != null && mediaType.contains("json")) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = JSON.readValue(body, Map.class);
                json = parsed;
            } catch (Exception failure) {
                throw new AssertionError("Response was not JSON: " + body, failure);
            }
        }
        return new Exchange(result.getStatus().value(), mediaType, body, json);
    }

    private Exchange exchange(String principal, String repositoryId) {
        Exchange result = exchanges.get(new RequestKey(principal, repositoryId));
        if (result == null) {
            throw new AssertionError(
                    "No exchange captured for principal=" + principal
                            + " repositoryId=" + repositoryId);
        }
        return result;
    }

    private Candidate byShape(String shape) {
        return candidates.stream()
                .filter(candidate -> shape.equals(candidate.shape()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing candidate shape " + shape));
    }

    private static RepositoryId repositoryId(String value) {
        return new RepositoryId(UUID.fromString(value));
    }

    private static <T> long frequency(List<T> values, T expected) {
        return values.stream().filter(expected::equals).count();
    }

    private AclObservation observation(String principal, RepositoryId repositoryId) {
        List<AclObservation> matches = aclObservations.stream()
                .filter(observation -> observation.principal().equals(principal)
                        && observation.repositoryId().equals(repositoryId))
                .toList();
        require(matches.size() == 1,
                "Expected one ACL observation for " + principal + "/" + repositoryId
                        + " but found " + matches.size());
        return matches.get(0);
    }

    private static void requireDirectBasis(AclObservation observation) {
        require(observation.decision() instanceof RepositoryReadDecision.Allowed allowed
                        && allowed.basis()
                                instanceof RepositoryReadDecision.DirectRepositoryGrant,
                "Expected direct Repository grant provenance for " + observation);
    }

    private static void requireInheritedBasis(
            AclObservation observation, String expectedGroupId) {
        require(observation.decision() instanceof RepositoryReadDecision.Allowed allowed
                        && allowed.basis()
                                instanceof RepositoryReadDecision.InheritedGroupGrant inherited
                        && inherited.groupId().value().toString().equals(expectedGroupId),
                "Expected nearest inherited GroupId " + expectedGroupId
                        + " for " + observation);
    }

    private static void requireDecisionMatches(
            MatrixRow expected, RepositoryReadDecision actual) {
        if ("Denied".equals(expected.expectedDecision())) {
            require(actual instanceof RepositoryReadDecision.Denied,
                    "Expected Denied for " + expected.principal());
            return;
        }
        require(actual instanceof RepositoryReadDecision.Allowed,
                "Expected Allowed for " + expected.principal());
        AclObservation synthetic = new AclObservation(
                expected.principal(),
                new RepositoryId(UUID.fromString(
                        "00000000-0000-4000-8000-000000000000")),
                actual);
        if (expected.expectedProvenance().startsWith("direct")) {
            requireDirectBasis(synthetic);
            return;
        }
        List<String> groupIds = quoted(expected.expectedProvenance());
        require(groupIds.size() == 1,
                "Inherited provenance table row has no exact GroupId");
        requireInheritedBasis(synthetic, groupIds.get(0));
    }

    private List<RepositoryDetailProjection> projections(String repositoryId) {
        RepositoryId expectedId = repositoryId(repositoryId);
        return projectionOutputs.stream()
                .filter(output -> output.repositoryId().equals(expectedId))
                .map(ProjectionObservation::projection)
                .toList();
    }

    private long projectionCount(RepositoryId repositoryId) {
        return projectionOutputs.stream()
                .filter(output -> output.repositoryId().equals(repositoryId))
                .count();
    }

    private void requireRepositoryFields(Exchange response, Candidate candidate) {
        response.requireStatus(200);
        Map<String, Object> body = response.json();
        require(candidate.repositoryId().equals(body.get("repositoryId")),
                "RepositoryId was not preserved");
        require(candidate.name().equals(body.get("name")), "Repository name was not preserved");
        require(parentGroupId.equals(body.get("parentGroupId")), "Parent GroupId was not preserved");
        require(candidate.canonicalRoute().equals(body.get("canonicalPath")),
                "Canonical path was not preserved");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> links(Exchange response) {
        response.requireStatus(200);
        Object links = response.json().get("_links");
        require(links instanceof Map<?, ?>, "Response has no HAL _links object");
        return (Map<String, Object>) links;
    }

    private String absentId() {
        return "55555555-6666-4777-8888-999999999999";
    }

    private void requireNonCanonicalLegacyIdentityFailsClosed(String canonicalId) {
        String nonCanonicalId = canonicalId.toUpperCase(java.util.Locale.ROOT);
        require(!canonicalId.equals(nonCanonicalId),
                "Noncanonical legacy fixture must contain lowercase hexadecimal letters");
        replaceLegacyRepositoryId(canonicalId, nonCanonicalId);
        try {
            requireLegacyProjectionInvalid(
                    adapter.resolveRepositoryId(UUID.fromString(canonicalId)),
                    "stable identity resolution");
            requireLegacyProjectionInvalid(
                    adapter.projectRepositoryDetail(repositoryId(canonicalId)),
                    "legacy detail projection");
            requireLegacyProjectionInvalid(
                    adapter.findByParent(
                                    GroupId.of(UUID.fromString(parentGroupId)), 10)
                            .collectList(),
                    "bounded dual-read route projection");
        } finally {
            replaceLegacyRepositoryId(nonCanonicalId, canonicalId);
        }
    }

    private static void requireLegacyProjectionInvalid(
            Mono<?> operation, String boundary) {
        try {
            Object unexpected = operation.block();
            throw new AssertionError(
                    "Noncanonical legacy RepositoryId was silently accepted by "
                            + boundary + ": " + unexpected);
        } catch (RepositoryCatalogIntegrityException failure) {
            require(failure.reason()
                            == RepositoryCatalogIntegrityException.Reason
                                    .LEGACY_PROJECTION_INVALID,
                    "Noncanonical legacy RepositoryId did not fail " + boundary
                            + " with LEGACY_PROJECTION_INVALID: " + failure.reason());
        }
    }

    private void replaceLegacyRepositoryId(String currentId, String replacementId) {
        try (Connection connection = connection();
                PreparedStatement statement = connection.prepareStatement("""
                        UPDATE catalog_repository
                        SET repository_id = ?
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, replacementId);
            statement.setString(2, currentId);
            require(statement.executeUpdate() == 1,
                    "Expected one exact legacy RepositoryId fixture update");
        } catch (SQLException failure) {
            throw new AssertionError(
                    "Could not update the exact legacy RepositoryId fixture", failure);
        }
    }

    private Connection connection() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
        try (PreparedStatement pragma = connection.prepareStatement("PRAGMA foreign_keys = ON")) {
            pragma.execute();
        }
        return connection;
    }

    private static void insertLegacyGroup(
            Connection connection, String path, String parentPath) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)")) {
            statement.setString(1, path);
            if (parentPath == null) {
                statement.setNull(2, java.sql.Types.VARCHAR);
            } else {
                statement.setString(2, parentPath);
            }
            statement.executeUpdate();
        }
    }

    private static void insertCatalogGroup(
            Connection connection,
            String groupId,
            String slug,
            String scope,
            String parentGroupId,
            String route) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_group_catalog(
                    group_id, slug, scope, parent_group_id, canonical_route)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, groupId);
            statement.setString(2, slug);
            statement.setString(3, scope);
            if (parentGroupId == null) {
                statement.setNull(4, java.sql.Types.VARCHAR);
            } else {
                statement.setString(4, parentGroupId);
            }
            statement.setString(5, route);
            statement.executeUpdate();
        }
    }

    private static void insertAuthoritativeRepository(
            Connection connection,
            String repositoryId,
            String parentGroupId,
            String name,
            String kind,
            String state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_repository_catalog(
                    repository_id, parent_group_id, repository_name,
                    repository_kind, repository_state)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, parentGroupId);
            statement.setString(3, name);
            statement.setString(4, kind);
            statement.setString(5, state);
            statement.executeUpdate();
        }
    }

    private static void insertLegacyRepository(
            Connection connection,
            String repositoryId,
            String groupPath,
            String name,
            String canonicalPath) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO catalog_repository(
                    repository_id, group_path, name, canonical_path)
                VALUES (?, ?, ?, ?)
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, groupPath);
            statement.setString(3, name);
            statement.setString(4, canonicalPath);
            statement.executeUpdate();
        }
    }

    private static void insertDirectGrant(
            Connection connection, String principal, String repositoryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT OR IGNORE INTO current_repository_permission_grant(
                    principal_id, repository_id, permission)
                VALUES (?, ?, 'REPOSITORY_READ')
                """)) {
            statement.setString(1, principal);
            statement.setString(2, repositoryId);
            statement.executeUpdate();
        }
    }

    private static void insertGroupGrant(
            Connection connection, String principal, String groupId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO current_group_permission_grant(
                    principal_id, group_id, permission)
                VALUES (?, ?, 'REPOSITORY_READ')
                ON CONFLICT(principal_id, group_id, permission) DO NOTHING
                """)) {
            statement.setString(1, principal);
            statement.setString(2, groupId);
            statement.executeUpdate();
        }
    }

    private static List<String> quoted(String value) {
        List<String> values = new ArrayList<>();
        Matcher matcher = QUOTED.matcher(value);
        while (matcher.find()) {
            values.add(matcher.group(1));
        }
        return List.copyOf(values);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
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

    private record Candidate(
            String shape,
            String repositoryId,
            String name,
            String canonicalRoute) {
    }

    private record MatrixRow(
            String principal,
            String expectedDecision,
            String expectedProvenance) {
    }

    private record RequestKey(String principal, String repositoryId) {
    }

    private record AclInput(String principal, RepositoryId repositoryId) {
    }

    private record AclObservation(
            String principal,
            RepositoryId repositoryId,
            RepositoryReadDecision decision) {
    }

    private record ProjectionObservation(
            RepositoryId repositoryId,
            RepositoryDetailProjection projection) {
    }

    private record ProjectionFailure(RepositoryId repositoryId, Throwable failure) {
    }

    private record GroupAuthorizationCall(String principalId, GroupId groupId) {
    }

    private record Exchange(
            int status,
            String mediaType,
            String body,
            Map<String, Object> json) {

        void requireStatus(int expected) {
            require(status == expected,
                    "Expected HTTP " + expected + " but got " + status + " body=" + body);
        }

        void requireMediaType(String expected) {
            require(expected.equals(mediaType),
                    "Expected media type " + expected + " but got " + mediaType);
        }
    }
}
