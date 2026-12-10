package works.magrathea.git.acceptance;

import static works.magrathea.git.acceptance.RecordingSqliteDriver.JdbcOperationKind.COMMIT;
import static works.magrathea.git.acceptance.RecordingSqliteDriver.JdbcOperationKind.DELETE;
import static works.magrathea.git.acceptance.RecordingSqliteDriver.JdbcOperationKind.INSERT;
import static works.magrathea.git.acceptance.RecordingSqliteDriver.JdbcOperationKind.UPDATE;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.WebHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.ReqWeb022LocalSecurityBridge;
import works.magrathea.git.bootstrap.ReqWeb022LocalSecurityBridge.RuntimeSurface;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Facts;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Fingerprint;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Operation;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationCoordinator;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationPort.Result;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;

/**
 * Focused in-process production-boundary harness for REQ-WEB-022, REQ-WEB-031,
 * and REQ-WEB-032.
 *
 * <p>The real RouterFunction is wrapped by the production LOCAL bearer chain,
 * while the Namespace Catalog, creation WAL, and current grants share one real
 * file SQLite database. The real UUID-only JGit adapter owns hosted storage.
 * Test-only decorators observe authentication, routing, body subscription, and
 * collaborator calls; a JDBC proxy records real catalog operations. Every
 * decorator delegates to the authoritative production collaborator.</p>
 */
final class ReqWeb022ReadyCreationAcceptanceHarness implements AutoCloseable {

    static final UUID ADMINISTRATOR_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    static final UUID INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    static final UUID EXPECTED_REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    static final URI PUBLIC_ORIGIN = URI.create("https://git.example.test");

    private static final String EXPECTED_ROOT_ID =
            "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6";
    private static final String EXPECTED_PARENT_ID =
            "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d";
    private static final String EXPECTED_KEY =
            "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4";
    private static final String EXPECTED_NAME = "road-runner";
    private static final String CHANGED_NAME = "coyote";
    private static final String EXPECTED_REQUEST_BODY = "{\"name\":\"road-runner\"}";
    private static final String CHANGED_REQUEST_BODY = "{\"name\":\"coyote\"}";
    private static final String EXPECTED_ROUTE = "engineering/platform/road-runner";
    private static final String EXPECTED_LOCATION =
            "/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9";
    private static final String CONFLICT_TYPE =
            "urn:magrathea-git:problem:idempotency-conflict";
    private static final String CONFLICT_TITLE = "Idempotency Conflict";
    private static final String CONFLICT_DETAIL =
            "The idempotency key was already used for a different request.";
    private static final String INVALID_REQUEST_TYPE =
            "urn:magrathea-git:problem:invalid-request-shape";
    private static final String INVALID_REQUEST_TITLE = "Invalid Request Shape";
    private static final String INVALID_REQUEST_DETAIL =
            "The request does not match the expected repository-creation schema.";
    private static final List<InvalidHeaderCase> EXPECTED_INVALID_HEADER_CASES = List.of(
            new InvalidHeaderCase("absent", List.of()),
            new InvalidHeaderCase(
                    "duplicate identical canonical values",
                    List.of(EXPECTED_KEY, EXPECTED_KEY)),
            new InvalidHeaderCase(
                    "one malformed non-UUID value",
                    List.of("not-a-uuid")),
            new InvalidHeaderCase(
                    "one syntactically valid noncanonical uppercase UUID",
                    List.of("2D6F1C8A-23E4-4A5B-8C6D-7E8F9012A3B4")));
    private static final Set<String> EXPECTED_INVALID_DOWNSTREAM_WORK = Set.of(
            "ready-creation coordinator delegation",
            "authorization-port call",
            "request-fingerprint computation",
            "RepositoryId allocation",
            "Namespace Catalog SQLite read, insert, update, delete, grant, WAL, or sibling-reservation operation",
            "JGit access, hosted-repository provisioning or mutation, or readiness verification",
            "Repository Governance or legacy call or write",
            "Idempotency-Key default, generation, substitution, or persistence",
            "onNext signal, Repository READY transition, 201 response, Location, or success-body emission");
    private static final Pattern UUID_TEXT = Pattern.compile(
            "(?i)(?<![0-9a-f])[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                    + "[0-9a-f]{4}-[0-9a-f]{12}(?![0-9a-f])");
    private static final Set<String> EXPECTED_PROHIBITED_EFFECTS = Set.of(
            "RepositoryId allocation",
            "SQLite insert, update, or delete, including any direct Repository grant write",
            "JGit or hosted-repository provisioning, mutation, or readiness verification",
            "Repository Governance call or write",
            "legacy catalog_repository, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning write",
            "fallback or generation, substitution, retry, or persistence of a replacement idempotency key",
            "duplicate aggregate, reservation, grant, WAL, hosted repository, governance, or legacy effect");
    private static final String EXPECTED_BODY =
            "{\"repositoryId\":\"c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9\","
                    + "\"parentGroupId\":\"a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d\","
                    + "\"name\":\"road-runner\",\"repositoryKind\":\"VANILLA\","
                    + "\"repositoryState\":\"READY\","
                    + "\"canonicalPath\":\"engineering/platform/road-runner\","
                    + "\"_links\":{\"self\":{\"href\":"
                    + "\"https://git.example.test/api/repositories/"
                    + "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9\","
                    + "\"templated\":false}}}";
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private Path workDirectory;
    private Path database;
    private Path hostedRoot;
    private String directJdbcUrl;
    private RuntimeSurface security;
    private RecordingSqliteDriver recordingDriver;
    private SqliteNamespaceCatalogAdapter catalogAdapter;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private WebTestClient client;

    private final AtomicInteger repositoryIdAllocations = new AtomicInteger();
    private final AtomicInteger fingerprintCalls = new AtomicInteger();
    private final AtomicInteger beginComparisonCalls = new AtomicInteger();
    private final AtomicInteger hostedReadinessCalls = new AtomicInteger();
    private final AtomicInteger readyCoordinatorDelegations = new AtomicInteger();
    private final AtomicInteger authenticatedRequests = new AtomicInteger();
    private final AtomicInteger handlerEntries = new AtomicInteger();
    private final AtomicInteger handlerPublisherSubscriptions = new AtomicInteger();
    private final AtomicInteger requestBodySubscriptions = new AtomicInteger();
    private final List<AuthorizationCall> authorizationCalls =
            new CopyOnWriteArrayList<>();
    private final List<Facts> fingerprintFacts = new CopyOnWriteArrayList<>();
    private final List<Fingerprint> fingerprints = new CopyOnWriteArrayList<>();
    private final List<OnlineVanillaRepositoryCreationBeginPort.Request> beginRequests =
            new CopyOnWriteArrayList<>();
    private final List<String> boundaryEvents = new CopyOnWriteArrayList<>();
    private final List<RepositoryId> hostedInputs = new CopyOnWriteArrayList<>();
    private final List<OnlineVanillaRepositoryCreationCommand> delegatedCommands =
            new CopyOnWriteArrayList<>();
    private final List<Result> readyResults = new CopyOnWriteArrayList<>();
    private final List<Throwable> coordinatorFailures = new CopyOnWriteArrayList<>();
    private final List<String> authenticatedPrincipalIds =
            new CopyOnWriteArrayList<>();
    private final List<String> parsedStableParentIds =
            new CopyOnWriteArrayList<>();
    private final List<String> transportBoundaryEvents =
            new CopyOnWriteArrayList<>();

    private String requestPath;
    private String idempotencyHeader;
    private String idempotencyKey;
    private String exactRequestBody;
    private String changedName;
    private boolean changedRequestStaged;
    private ExchangeResult firstResponse;
    private ExchangeResult changedResponse;
    private ExchangeResult repeatedResponse;
    private GroupId stableParentId;
    private String stableParentRoute;
    private ExcludedSnapshot excludedBeforeRequest;
    private ExcludedSnapshot excludedAfterChanged;
    private CreationSnapshot afterFirstCreation;
    private CreationSnapshot afterChangedRequest;
    private CreationSnapshot afterReplay;
    private RecordingSqliteDriver.JdbcRecording firstJdbcRecording;
    private RecordingSqliteDriver.JdbcRecording changedJdbcRecording;
    private RecordingSqliteDriver.JdbcRecording replayJdbcRecording;
    private int authorizationCallsAfterFirst;
    private int allocationsAfterFirst;
    private int fingerprintsAfterFirst;
    private int hostedCallsAfterFirst;
    private int delegationsAfterFirst;
    private int requestCountBeforeChanged;
    private int authorizationCallsBeforeChanged;
    private int allocationsBeforeChanged;
    private int fingerprintsBeforeChanged;
    private int beginComparisonsBeforeChanged;
    private int hostedCallsBeforeChanged;
    private int delegationsBeforeChanged;
    private int commandsBeforeChanged;
    private int readyResultsBeforeChanged;
    private int failuresBeforeChanged;
    private int changedEventStart;
    private int requestCountAfterChanged;
    private int authorizationCallsAfterChanged;
    private int allocationsAfterChanged;
    private int fingerprintsAfterChanged;
    private int beginComparisonsAfterChanged;
    private int hostedCallsAfterChanged;
    private int delegationsAfterChanged;
    private int commandsAfterChanged;
    private int readyResultsAfterChanged;
    private int failuresAfterChanged;
    private int replayEventStart;
    private String firstDatabaseHash;
    private String firstHostedHash;
    private String changedDatabaseHash;
    private String changedHostedHash;
    private String replayDatabaseHash;
    private String replayHostedHash;
    private int requestCount;
    private String invalidRequestBody;
    private List<InvalidHeaderExchange> invalidHeaderExchanges = List.of();
    private List<UUID> invalidProblemInstances = List.of();
    private RecordingSqliteDriver.JdbcRecording invalidHeaderJdbcRecording;
    private CreationSnapshot invalidCreationBefore;
    private CreationSnapshot invalidCreationAfter;
    private ExcludedSnapshot invalidExcludedBefore;
    private ExcludedSnapshot invalidExcludedAfter;
    private Map<String, Long> invalidLogicalCountsBefore;
    private Map<String, Long> invalidLogicalCountsAfter;
    private String invalidDatabaseHashBefore;
    private String invalidDatabaseHashAfter;
    private String invalidHostedHashBefore;
    private String invalidHostedHashAfter;
    private long invalidHostedCountBefore;
    private long invalidHostedCountAfter;
    private int invalidRequestCountBefore;
    private int invalidAuthenticationCountBefore;
    private int invalidRouteCountBefore;
    private int invalidHandlerEntriesBefore;
    private int invalidHandlerSubscriptionsBefore;
    private int invalidBodySubscriptionsBefore;
    private int invalidTransportEventStart;
    private int invalidAuthorizationCallsBefore;
    private int invalidFingerprintCallsBefore;
    private int invalidBeginComparisonsBefore;
    private int invalidAllocationsBefore;
    private int invalidHostedCallsBefore;
    private int invalidCoordinatorDelegationsBefore;
    private int invalidCommandsBefore;
    private int invalidReadyResultsBefore;
    private int invalidCoordinatorFailuresBefore;

    void start() throws IOException {
        try {
            workDirectory = Files.createTempDirectory("req-web-022-");
            security = ReqWeb022LocalSecurityBridge.create(
                    workDirectory.resolve("local-security"),
                    INSTALLATION_ID,
                    ADMINISTRATOR_ID);
            database = workDirectory.resolve("namespace-catalog.sqlite");
            hostedRoot = workDirectory.resolve("hosted-repositories");
            directJdbcUrl = "jdbc:sqlite:" + database;
            recordingDriver = RecordingSqliteDriver.register(directJdbcUrl);

            catalogAdapter = new SqliteNamespaceCatalogAdapter(
                    recordingDriver.recordingUrl(), 1, 32);
            catalogAdapter.initialize().block(Duration.ofSeconds(10));

            GroupCatalogAuthorizationPort observedAuthorization =
                    (principalId, parentGroupId) -> security.authorization()
                            .resolveCurrentPrincipalCapabilities(principalId, parentGroupId)
                            .doOnNext(capabilities -> {
                                boundaryEvents.add("AUTHORIZATION");
                                authorizationCalls.add(new AuthorizationCall(
                                        principalId,
                                        parentGroupId,
                                        capabilities));
                            });
            GroupCatalogService catalog = new GroupCatalogService(
                    catalogAdapter,
                    catalogAdapter,
                    observedAuthorization,
                    catalogAdapter,
                    catalogAdapter,
                    catalogAdapter,
                    catalogAdapter,
                    catalogAdapter);

            JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint realFingerprint =
                    new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
            OnlineVanillaRepositoryCreationFingerprintPort observedFingerprint = facts -> {
                boundaryEvents.add("FINGERPRINT");
                fingerprintCalls.incrementAndGet();
                fingerprintFacts.add(facts);
                return realFingerprint.fingerprint(facts)
                        .doOnNext(fingerprints::add);
            };
            beginTransaction =
                    new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                            recordingDriver.recordingUrl(),
                            1,
                            32,
                            () -> {
                                repositoryIdAllocations.incrementAndGet();
                                return EXPECTED_REPOSITORY_ID;
                            });
            completionTransaction =
                    new SqliteOnlineVanillaRepositoryCompletionTransaction(
                            recordingDriver.recordingUrl(), 1, 32);
            // Test setup admits both lazy schemas before the observed request so
            // the recorded writer matrix contains only begin and completion work.
            beginTransaction.initialize().block(Duration.ofSeconds(10));
            completionTransaction.initialize().block(Duration.ofSeconds(10));
            OnlineVanillaRepositoryCreationBeginPort observedBegin = request ->
                    Mono.defer(() -> {
                        boundaryEvents.add("BEGIN_COMPARISON");
                        beginComparisonCalls.incrementAndGet();
                        beginRequests.add(request);
                        return beginTransaction.begin(request);
                    });
            hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                    hostedRoot, 1, 16);
            LocalHostedRepositoryReadinessAcl realReadiness =
                    new LocalHostedRepositoryReadinessAcl(hostedRepositories);
            OnlineVanillaHostedRepositoryReadinessPort observedReadiness = repositoryId -> {
                hostedReadinessCalls.incrementAndGet();
                hostedInputs.add(repositoryId);
                return realReadiness.provisionAndVerifyEmpty(repositoryId);
            };

            OnlineVanillaRepositoryCreationUseCase creation =
                    new OnlineVanillaRepositoryCreationUseCase(
                            observedAuthorization,
                            observedFingerprint,
                            observedBegin);
            OnlineVanillaRepositoryCompletionUseCase completion =
                    new OnlineVanillaRepositoryCompletionUseCase(
                            observedAuthorization,
                            completionTransaction,
                            observedReadiness,
                            completionTransaction);
            OnlineVanillaRepositoryReadyCreationCoordinator realCoordinator =
                    new OnlineVanillaRepositoryReadyCreationCoordinator(
                            creation, completion);
            OnlineVanillaRepositoryReadyCreationPort observedCoordinator = command -> {
                readyCoordinatorDelegations.incrementAndGet();
                delegatedCommands.add(command);
                return realCoordinator.createReady(command)
                        .doOnNext(readyResults::add)
                        .doOnError(coordinatorFailures::add);
            };

            NamespaceCatalogRestHandler handler = new NamespaceCatalogRestHandler(
                    PUBLIC_ORIGIN, catalog, observedCoordinator);
            RouterFunction<ServerResponse> observedRoutes = handler.routes()
                    .filter((request, next) -> {
                        String parsedParent = String.valueOf(
                                request.pathVariables().get("groupId"));
                        parsedStableParentIds.add(parsedParent);
                        transportBoundaryEvents.add("ROUTE_PARSED");
                        handlerEntries.incrementAndGet();
                        transportBoundaryEvents.add("HANDLER_ENTERED");
                        return next.handle(request)
                                .doOnSubscribe(ignored -> {
                                    handlerPublisherSubscriptions.incrementAndGet();
                                    transportBoundaryEvents.add(
                                            "HANDLER_PUBLISHER_SUBSCRIBED");
                                });
                    });
            WebHandler routed = RouterFunctions.toWebHandler(observedRoutes);
            WebFilterChainProxy securityFilter =
                    new WebFilterChainProxy(security.security());
            WebHandler authenticatedRoutes = exchange -> exchange.getPrincipal()
                    .switchIfEmpty(Mono.error(new AssertionError(
                            "Production LOCAL security supplied no principal")))
                    .flatMap(principal -> {
                        authenticatedRequests.incrementAndGet();
                        authenticatedPrincipalIds.add(principal.getName());
                        transportBoundaryEvents.add("AUTHENTICATED");
                        return routed.handle(exchange);
                    });
            WebHandler secured = exchange ->
                    securityFilter.filter(exchange, authenticatedRoutes::handle);
            WebHandler observedBodies = exchange -> {
                ServerHttpRequestDecorator observedRequest =
                        new ServerHttpRequestDecorator(exchange.getRequest()) {
                            @Override
                            public Flux<DataBuffer> getBody() {
                                return super.getBody()
                                        .doOnSubscribe(ignored -> {
                                            requestBodySubscriptions.incrementAndGet();
                                            transportBoundaryEvents.add(
                                                    "BODY_SUBSCRIBED");
                                        });
                            }
                        };
                return secured.handle(exchange.mutate()
                        .request(observedRequest)
                        .build());
            };
            client = WebTestClient.bindToWebHandler(observedBodies)
                    .configureClient()
                    .responseTimeout(Duration.ofSeconds(15))
                    .build();
        } catch (IOException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IOException("Cannot assemble the READY-creation boundary", failure);
        }
    }

    void seedRootGroup(String slug, String groupId) {
        Group admitted = Group.admitRoot(
                GroupId.of(canonicalUuid(groupId)), GroupSlug.of(slug));
        catalogAdapter.createRootGroup(new NamespaceGroupRow(
                        admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block(Duration.ofSeconds(10));
    }

    void seedSubgroupWithCurrentRoute(
            String canonicalRoute,
            String groupId,
            String declaredCurrentRoute) {
        requireEqual(canonicalRoute, declaredCurrentRoute,
                "The declared current subgroup route changed");
        List<String> segments = List.of(canonicalRoute.split("/"));
        require(segments.size() == 2,
                "The focused parent fixture must have two route segments");
        NamespaceGroupRow parent = catalogAdapter.findGroupByCanonicalPath(
                        new NamespacePath(List.of(segments.getFirst())))
                .block(Duration.ofSeconds(10));
        if (parent == null) {
            seedRootGroup(segments.getFirst(), EXPECTED_ROOT_ID);
            parent = catalogAdapter.findGroupByCanonicalPath(
                            new NamespacePath(List.of(segments.getFirst())))
                    .block(Duration.ofSeconds(10));
        }
        require(parent != null, "The stable root parent could not be seeded");
        stableParentId = GroupId.of(canonicalUuid(groupId));
        stableParentRoute = canonicalRoute;
        Group admitted = Group.admitSubgroup(
                stableParentId,
                GroupSlug.of(segments.getLast()),
                SubgroupScope.of(parent.id()),
                List.of(segments.getFirst()));
        catalogAdapter.createSubgroup(new NamespaceGroupRow(
                        admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                .block(Duration.ofSeconds(10));
    }

    void requireAdmittedName(String name, String grammar) {
        require(name.matches(grammar), "The declared repository name violates its grammar");
        requireEqual(name, new RepositoryName(name).value(),
                "The admitted RepositoryName changed");
    }

    void requireProductionBoundary() {
        require(client != null
                        && catalogAdapter != null
                        && beginTransaction != null
                        && completionTransaction != null
                        && hostedRepositories != null,
                "The production in-process boundary is incomplete");
        require(Files.isRegularFile(database), "The catalog is not a real SQLite file");
        requireEqual(database.getFileName().toString(), "namespace-catalog.sqlite",
                "The production catalog filename changed");
        requireEqual(hostedRoot.getFileName().toString(), "hosted-repositories",
                "The production hosted-storage directory changed");
    }

    void requireNoPackagedApplicationOrLiveSocket() {
        require(workDirectory != null && client != null,
                "The fixture-bound in-process boundary was not assembled");
    }

    void requireSecurityPrincipal(String principalId) {
        requireEqual(ADMINISTRATOR_ID, canonicalUuid(principalId),
                "The production LOCAL principal changed");
    }

    void captureInvalidHeaderBaseline() {
        requireProductionBoundary();
        require(stableParentId != null,
                "The stable parent must be seeded before capturing state");
        requireEqual(0, requestCount,
                "The invalid-header baseline followed an undeclared request");

        invalidCreationBefore = creationSnapshot();
        invalidExcludedBefore = excludedSnapshot();
        invalidLogicalCountsBefore = logicalCounts();
        invalidDatabaseHashBefore = sha256(database);
        invalidHostedHashBefore = sha256Tree(hostedRoot);
        invalidHostedCountBefore = immediateChildCount(hostedRoot);
        invalidRequestCountBefore = requestCount;
        invalidAuthenticationCountBefore = authenticatedRequests.get();
        invalidRouteCountBefore = parsedStableParentIds.size();
        invalidHandlerEntriesBefore = handlerEntries.get();
        invalidHandlerSubscriptionsBefore = handlerPublisherSubscriptions.get();
        invalidBodySubscriptionsBefore = requestBodySubscriptions.get();
        invalidTransportEventStart = transportBoundaryEvents.size();
        invalidAuthorizationCallsBefore = authorizationCalls.size();
        invalidFingerprintCallsBefore = fingerprintCalls.get();
        invalidBeginComparisonsBefore = beginComparisonCalls.get();
        invalidAllocationsBefore = repositoryIdAllocations.get();
        invalidHostedCallsBefore = hostedReadinessCalls.get();
        invalidCoordinatorDelegationsBefore = readyCoordinatorDelegations.get();
        invalidCommandsBefore = delegatedCommands.size();
        invalidReadyResultsBefore = readyResults.size();
        invalidCoordinatorFailuresBefore = coordinatorFailures.size();
        recordingDriver.reset();
    }

    void stageInvalidHeaderRequestBody(String body) {
        requireEqual(EXPECTED_REQUEST_BODY, body,
                "The invalid-header request body is not the exact valid name-only JSON");
        invalidRequestBody = body;
    }

    void sendInvalidHeaderCases(
            String methodAndPath, List<Map<String, String>> rows) {
        require(invalidCreationBefore != null && invalidLogicalCountsBefore != null,
                "The real store baseline was not captured");
        requireEqual(EXPECTED_REQUEST_BODY, invalidRequestBody,
                "The exact valid request body was not staged");
        stageFirstRequest(methodAndPath);

        List<InvalidHeaderCase> declaredCases = new ArrayList<>();
        for (Map<String, String> row : rows) {
            List<String> values = new ArrayList<>(2);
            String first = row.get("first value");
            String second = row.get("second value");
            if (!"[absent]".equals(first)) {
                values.add(first);
            }
            if (!"[absent]".equals(second)) {
                values.add(second);
            }
            declaredCases.add(new InvalidHeaderCase(
                    row.get("Idempotency-Key header form"), values));
        }
        requireEqual(EXPECTED_INVALID_HEADER_CASES, declaredCases,
                "The invalid Idempotency-Key header-form table changed");

        List<InvalidHeaderExchange> exchanges = new ArrayList<>();
        for (InvalidHeaderCase invalidCase : declaredCases) {
            ExchangeResult response = exchange(
                    requestPath,
                    "Idempotency-Key",
                    invalidCase.values(),
                    invalidRequestBody);
            exchanges.add(new InvalidHeaderExchange(invalidCase, response));
        }
        invalidHeaderExchanges = List.copyOf(exchanges);
        invalidHeaderJdbcRecording = recordingDriver.snapshot();
        invalidCreationAfter = creationSnapshot();
        invalidExcludedAfter = excludedSnapshot();
        invalidLogicalCountsAfter = logicalCounts();
        invalidDatabaseHashAfter = sha256(database);
        invalidHostedHashAfter = sha256Tree(hostedRoot);
        invalidHostedCountAfter = immediateChildCount(hostedRoot);
    }

    void requireEveryInvalidRequestAuthenticatedAndRouteParsed() {
        requireEqual(4,
                authenticatedRequests.get() - invalidAuthenticationCountBefore,
                "Production LOCAL security did not authenticate every request once");
        requireEqual(
                List.of(
                        ADMINISTRATOR_ID.toString(),
                        ADMINISTRATOR_ID.toString(),
                        ADMINISTRATOR_ID.toString(),
                        ADMINISTRATOR_ID.toString()),
                List.copyOf(authenticatedPrincipalIds.subList(
                        invalidAuthenticationCountBefore,
                        authenticatedPrincipalIds.size())),
                "A request principal did not come from production LOCAL security");
        requireEqual(4, parsedStableParentIds.size() - invalidRouteCountBefore,
                "The production router did not parse every stable-parent route once");
        requireEqual(
                List.of(
                        EXPECTED_PARENT_ID,
                        EXPECTED_PARENT_ID,
                        EXPECTED_PARENT_ID,
                        EXPECTED_PARENT_ID),
                List.copyOf(parsedStableParentIds.subList(
                        invalidRouteCountBefore,
                        parsedStableParentIds.size())),
                "A parsed stable-parent route changed");
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            requireEqual(400, exchange.response().status(),
                    "A valid stable-parent route did not reach header validation");
        }
    }

    void requireEveryInvalidRequestEnteredHandlerOnce() {
        requireEqual(4, requestCount - invalidRequestCountBefore,
                "The table did not produce exactly four independent requests");
        requireEqual(4, handlerEntries.get() - invalidHandlerEntriesBefore,
                "A request entered the production handler more or less than once");
        requireEqual(EXPECTED_INVALID_HEADER_CASES,
                invalidHeaderExchanges.stream()
                        .map(InvalidHeaderExchange::request)
                        .toList(),
                "The production handler observed an undeclared header variant");
    }

    void requireInvalidHeaderValidationBeforeBodyOrCoordination() {
        requireEqual(invalidBodySubscriptionsBefore, requestBodySubscriptions.get(),
                "The request body was subscribed before header-shape rejection");
        requireEqual(invalidCommandsBefore, delegatedCommands.size(),
                "An invalid header was mapped to an application command");
        requireEqual(invalidCoordinatorDelegationsBefore,
                readyCoordinatorDelegations.get(),
                "An invalid header reached ready-creation coordination");
    }

    void requireReactiveInvalidHeaderBoundary() {
        requireEqual(4,
                handlerPublisherSubscriptions.get()
                        - invalidHandlerSubscriptionsBefore,
                "The WebFlux runtime did not subscribe once per handler result");
        requireEqual(invalidBodySubscriptionsBefore, requestBodySubscriptions.get(),
                "The adapter internally subscribed to a request body");
        requireEqual(invalidCoordinatorDelegationsBefore,
                readyCoordinatorDelegations.get(),
                "The adapter internally subscribed to coordination");
        List<String> expectedEvents = new ArrayList<>();
        for (int request = 0; request < 4; request++) {
            expectedEvents.add("AUTHENTICATED");
            expectedEvents.add("ROUTE_PARSED");
            expectedEvents.add("HANDLER_ENTERED");
            expectedEvents.add("HANDLER_PUBLISHER_SUBSCRIBED");
        }
        requireEqual(expectedEvents,
                List.copyOf(transportBoundaryEvents.subList(
                        invalidTransportEventStart,
                        transportBoundaryEvents.size())),
                "Authentication, routing, and reactive handler order changed");
    }

    void requireInvalidHeaderProblemResponses(int status, String mediaType) {
        requireEqual(400, status,
                "The invalid-header transport status changed");
        requireEqual("application/problem+json", mediaType,
                "The invalid-header media type changed");
        requireEqual(4, invalidHeaderExchanges.size(),
                "The invalid-header response batch is incomplete");
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            exchange.response().requireStatus(status);
            exchange.response().requireMediaType(mediaType);
        }
    }

    void requireExactInvalidHeaderProblems(
            List<Map<String, String>> expectedMembers) {
        Map<String, String> declared = new LinkedHashMap<>();
        for (Map<String, String> row : expectedMembers) {
            declared.put(row.get("member"), row.get("exact value"));
        }
        requireEqual(
                Set.of("type", "title", "status", "detail", "instance"),
                declared.keySet(),
                "The declared invalid-request-shape member set changed");
        requireEqual(INVALID_REQUEST_TYPE, declared.get("type"),
                "The declared invalid-request-shape type changed");
        requireEqual(INVALID_REQUEST_TITLE, declared.get("title"),
                "The declared invalid-request-shape title changed");
        requireEqual("400", declared.get("status"),
                "The declared invalid-request-shape status changed");
        requireEqual(INVALID_REQUEST_DETAIL, declared.get("detail"),
                "The declared invalid-request-shape detail changed");
        requireEqual("one opaque urn:uuid:<correlation-id>",
                declared.get("instance"),
                "The declared invalid-request-shape instance changed");

        List<UUID> instances = new ArrayList<>();
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            Map<String, Object> actual = exchange.response().checkedJson();
            requireEqual(5, actual.size(),
                    "An invalid-header problem does not have exactly five members");
            requireEqual(declared.keySet(), actual.keySet(),
                    "An invalid-header problem member set changed");
            requireEqual(INVALID_REQUEST_TYPE, String.valueOf(actual.get("type")),
                    "An invalid-header problem type changed");
            requireEqual(INVALID_REQUEST_TITLE, String.valueOf(actual.get("title")),
                    "An invalid-header problem title changed");
            requireEqual("400", String.valueOf(actual.get("status")),
                    "An invalid-header problem status member changed");
            requireEqual(INVALID_REQUEST_DETAIL,
                    String.valueOf(actual.get("detail")),
                    "An invalid-header problem used a body-specific detail");
            instances.add(problemInstance(actual));
        }
        invalidProblemInstances = List.copyOf(instances);
    }

    void requireNoInvalidHeaderProblemExtensions() {
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            Map<String, Object> problem = exchange.response().checkedJson();
            requireEqual(5, problem.size(),
                    "An invalid-header problem contains a sixth member");
            require(!problem.containsKey("errors"),
                    "An invalid-header problem contains an errors extension");
        }
    }

    void requireCommonInvalidHeaderSafeMembers() {
        Map<String, Object> expected = null;
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            Map<String, Object> safe = exchange.response().checkedJson();
            safe.remove("instance");
            if (expected == null) {
                expected = safe;
            } else {
                requireEqual(expected, safe,
                        "Safe problem members vary by invalid header form");
            }
        }
        requireEqual(4, Set.copyOf(invalidProblemInstances).size(),
                "Opaque problem instances were reused across requests");
    }

    void requireSanitizedInvalidHeaderResponses() {
        requireEqual(4, invalidProblemInstances.size(),
                "Opaque problem instances were not validated first");
        for (int index = 0; index < invalidHeaderExchanges.size(); index++) {
            InvalidHeaderExchange exchange = invalidHeaderExchanges.get(index);
            UUID allowedCorrelationId = invalidProblemInstances.get(index);
            String exposed = exchange.response().body()
                    + "\n" + exchange.response().headers();
            List<String> forbidden = new ArrayList<>(List.of(
                    exchange.request().form(),
                    EXPECTED_KEY,
                    "2D6F1C8A-23E4-4A5B-8C6D-7E8F9012A3B4",
                    "not-a-uuid",
                    ADMINISTRATOR_ID.toString(),
                    EXPECTED_PARENT_ID,
                    EXPECTED_REPOSITORY_ID.toString(),
                    EXPECTED_REQUEST_BODY,
                    EXPECTED_NAME,
                    requestPath,
                    database.toString(),
                    hostedRoot.toString(),
                    "IllegalArgumentException",
                    "InvalidIdempotencyKeyShapeException"));
            forbidden.addAll(exchange.request().values());
            for (String value : forbidden) {
                require(!exposed.contains(value),
                        "An invalid-header response exposed request or internal data");
            }

            List<UUID> exposedUuids = new ArrayList<>();
            Matcher matcher = UUID_TEXT.matcher(exposed);
            while (matcher.find()) {
                exposedUuids.add(UUID.fromString(matcher.group()));
            }
            requireEqual(List.of(allowedCorrelationId), exposedUuids,
                    "A response exposed a request or domain UUID");

            String lowercase = exposed.toLowerCase(java.util.Locale.ROOT);
            for (String internal : List.of(
                    "non-canonical", "noncanonical", "header is required",
                    "exactly one idempotency", "parser", "cause",
                    "exception", "stack trace", "\tat ",
                    "authorization", "fingerprint", "select ", "insert ",
                    "update ", "delete ", "sqlite", "jgit")) {
                require(!lowercase.contains(internal),
                        "An invalid-header response exposed diagnostics or reasoning");
            }
        }
    }

    void requireNoInvalidHeaderResponseHeaders() {
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            Set<String> names = exchange.response().headers().keySet();
            for (String prohibited : List.of(
                    "Idempotency-Key", "Location", "Retry-After")) {
                require(names.stream().noneMatch(
                                name -> name.equalsIgnoreCase(prohibited)),
                        "An invalid-header response carried " + prohibited);
            }
        }
    }

    void requireZeroInvalidHeaderDownstreamWork(
            List<Map<String, String>> prohibitedWork) {
        List<String> descriptions = prohibitedWork.stream()
                .map(row -> row.get("prohibited downstream work or outcome"))
                .toList();
        requireEqual(EXPECTED_INVALID_DOWNSTREAM_WORK, Set.copyOf(descriptions),
                "The invalid-header prohibited-work matrix changed");
        requireEqual(EXPECTED_INVALID_DOWNSTREAM_WORK.size(), descriptions.size(),
                "The invalid-header prohibited-work matrix contains duplicates");
        requireEqual(invalidCoordinatorDelegationsBefore,
                readyCoordinatorDelegations.get(),
                "An invalid header reached the ready-creation coordinator");
        requireEqual(invalidAuthorizationCallsBefore, authorizationCalls.size(),
                "An invalid header reached Namespace Catalog authorization");
        requireEqual(invalidFingerprintCallsBefore, fingerprintCalls.get(),
                "An invalid header reached request fingerprinting");
        requireEqual(invalidAllocationsBefore, repositoryIdAllocations.get(),
                "An invalid header allocated a RepositoryId");
        requireEqual(invalidBeginComparisonsBefore, beginComparisonCalls.get(),
                "An invalid header reached WAL or retained-key comparison");
        require(invalidHeaderJdbcRecording.operations().isEmpty(),
                "An invalid header performed Namespace Catalog JDBC work: "
                        + invalidHeaderJdbcRecording.operations());
        requireEqual(invalidHostedCallsBefore, hostedReadinessCalls.get(),
                "An invalid header reached JGit or readiness verification");
        requireEqual(invalidExcludedBefore, invalidExcludedAfter,
                "An invalid header changed Governance or legacy state");
        requireEqual(invalidCommandsBefore, delegatedCommands.size(),
                "An invalid header emitted an application command");
        requireEqual(invalidReadyResultsBefore, readyResults.size(),
                "An invalid header emitted an onNext READY result");
        requireEqual(invalidCoordinatorFailuresBefore, coordinatorFailures.size(),
                "An invalid header reached a coordinator failure path");
        for (InvalidHeaderExchange exchange : invalidHeaderExchanges) {
            require(exchange.response().status() != 201,
                    "An invalid header emitted a 201 response");
            require(exchange.response().location() == null,
                    "An invalid header emitted a Location header");
            Map<String, Object> problem = exchange.response().checkedJson();
            for (String successMember : List.of(
                    "repositoryId", "parentGroupId", "name", "repositoryKind",
                    "repositoryState", "canonicalPath", "_links")) {
                require(!problem.containsKey(successMember),
                        "An invalid header emitted success member " + successMember);
            }
            require(!exchange.response().body().contains("READY"),
                    "An invalid header emitted a READY representation");
        }
    }

    void requireInvalidHeaderStateAndBytesUnchanged() {
        requireEqual(invalidCreationBefore, invalidCreationAfter,
                "Invalid headers changed aggregate, reservation, grant, or WAL state");
        requireEqual(invalidLogicalCountsBefore, invalidLogicalCountsAfter,
                "Invalid headers changed a real catalog logical count");
        requireEqual(invalidDatabaseHashBefore, invalidDatabaseHashAfter,
                "Invalid headers changed the real SQLite file bytes");
        requireEqual(invalidHostedCountBefore, invalidHostedCountAfter,
                "Invalid headers changed hosted-repository count");
        requireEqual(invalidHostedHashBefore, invalidHostedHashAfter,
                "Invalid headers changed real hosted-storage bytes");
    }

    void requireInvalidHeaderScenarioExclusions() {
        requireEqual(4, invalidHeaderExchanges.size(),
                "The focused scenario exercised a non-table request");
        requireEqual(EXPECTED_INVALID_HEADER_CASES,
                invalidHeaderExchanges.stream()
                        .map(InvalidHeaderExchange::request)
                        .toList(),
                "The focused scenario exercised a different header variant");
        requireEqual(invalidRequestCountBefore + 4, requestCount,
                "The focused scenario exercised another request behavior");
        require(workDirectory != null && client != null,
                "The focused boundary did not remain in-process");
    }

    void requireAuthorizationFixture(String capability, String parentGroupId) {
        requireEqual("CREATE_REPOSITORY", capability,
                "The focused current capability changed");
        requireEqual(stableParentId.value(), canonicalUuid(parentGroupId),
                "Current authorization is not scoped to the stable parent");
        Set<String> current = security.authorization()
                .resolveCurrentPrincipalCapabilities(
                        ADMINISTRATOR_ID.toString(), stableParentId)
                .block(Duration.ofSeconds(10));
        require(current != null && current.contains(capability),
                "Production LOCAL authorization did not grant the required capability");
    }

    void stageFirstRequest(String methodAndPath) {
        String prefix = "POST ";
        require(methodAndPath.startsWith(prefix),
                "The focused request must use POST");
        requestPath = methodAndPath.substring(prefix.length());
        requireEqual(
                "/api/groups/" + stableParentId.value() + "/repositories",
                requestPath,
                "The stable-parent request route changed");
    }

    void stageSoleIdempotencyHeader(String header, String key) {
        requireEqual("Idempotency-Key", header,
                "The idempotency header name changed");
        idempotencyHeader = header;
        idempotencyKey = canonicalUuid(key).toString();
        requireEqual(key, idempotencyKey,
                "The idempotency key is not canonical lowercase UUID text");
    }

    void sendExactBody(String body) {
        if (changedRequestStaged) {
            sendChangedNameBody(body);
            return;
        }
        sendFirstBody(body);
    }

    void completeOriginalCreation(
            String methodAndPath, String header, String key, String body) {
        require(firstResponse == null,
                "The original creation request was already sent");
        stageFirstRequest(methodAndPath);
        stageSoleIdempotencyHeader(header, key);
        sendFirstBody(body);
        requireEqual(1, requestCount,
                "REQ-WEB-022 did not complete exactly one original request");
    }

    private void sendFirstBody(String body) {
        require(firstResponse == null,
                "The original creation response already exists");
        exactRequestBody = Objects.requireNonNull(body, "body");
        requireEqual(EXPECTED_REQUEST_BODY, body,
                "The request body is not the exact name-only JSON document");
        excludedBeforeRequest = excludedSnapshot();
        recordingDriver.reset();
        firstResponse = exchange(requestPath, idempotencyHeader, idempotencyKey, body);
        firstJdbcRecording = recordingDriver.snapshot();
        afterFirstCreation = creationSnapshot();
        authorizationCallsAfterFirst = authorizationCalls.size();
        allocationsAfterFirst = repositoryIdAllocations.get();
        fingerprintsAfterFirst = fingerprintCalls.get();
        hostedCallsAfterFirst = hostedReadinessCalls.get();
        delegationsAfterFirst = readyCoordinatorDelegations.get();
    }

    void requireOriginalResponse(int status, String mediaType, String location) {
        firstResponse.requireStatus(status);
        firstResponse.requireMediaType(mediaType);
        requireEqual(201, status, "The retained original status changed");
        requireEqual("application/json", mediaType,
                "The retained original media type changed");
        requireEqual(EXPECTED_LOCATION, location,
                "The declared original Location changed");
        requireEqual(location, firstResponse.location(),
                "The original response Location was not retained");
        requireEqual(EXPECTED_BODY, firstResponse.body(),
                "The original deterministic response bytes changed");
    }

    void requireOriginalCompletedState(
            String readGrant, String pushGrant, String repositoryId) {
        requireEqual("REPOSITORY_READ", readGrant,
                "The retained creator read grant changed");
        requireEqual("REPOSITORY_PUSH", pushGrant,
                "The retained creator push grant changed");
        requireEqual(EXPECTED_REPOSITORY_ID, canonicalUuid(repositoryId),
                "The retained RepositoryId changed");
        requireEqual(1, requestCount,
                "The original completed state followed more than one request");
        requireEqual(1, repositoryIdAllocations.get(),
                "The original request did not allocate exactly one RepositoryId");
        requireEqual(1, readyCoordinatorDelegations.get(),
                "The original request did not delegate exactly once");
        requireEqual(1, readyResults.size(),
                "The original request did not emit exactly one READY result");
        requireEqual(1, hostedReadinessCalls.get(),
                "The original request did not perform one hosted readiness check");
        requireExactCreationSnapshot(afterFirstCreation);
        requireEqual(1L, immediateChildCount(hostedRoot),
                "The original request did not retain one hosted repository");
    }

    void captureCompletedStateBytes() {
        require(afterFirstCreation != null,
                "The completed logical state was not captured first");
        firstDatabaseHash = sha256(database);
        firstHostedHash = sha256Tree(hostedRoot);
    }

    void requireChangedName(
            String proposedName, String grammar, String retainedName) {
        requireAdmittedName(proposedName, grammar);
        requireEqual(EXPECTED_NAME, retainedName,
                "The retained RepositoryName changed");
        require(!proposedName.equals(retainedName),
                "The changed RepositoryName equals the retained name");
        requireEqual(CHANGED_NAME, proposedName,
                "The focused changed RepositoryName changed");
        changedName = proposedName;
    }

    void stageChangedRequest() {
        require(firstResponse != null && afterFirstCreation != null,
                "The completed original request is absent");
        require(firstDatabaseHash != null && firstHostedHash != null,
                "The completed-state bytes were not captured");
        requireEqual(CHANGED_NAME, changedName,
                "The changed RepositoryName was not admitted");
        require(!changedRequestStaged && changedResponse == null,
                "The changed-name request was already staged or sent");
        changedRequestStaged = true;
        requestCountBeforeChanged = requestCount;
        authorizationCallsBeforeChanged = authorizationCalls.size();
        allocationsBeforeChanged = repositoryIdAllocations.get();
        fingerprintsBeforeChanged = fingerprintCalls.get();
        beginComparisonsBeforeChanged = beginComparisonCalls.get();
        hostedCallsBeforeChanged = hostedReadinessCalls.get();
        delegationsBeforeChanged = readyCoordinatorDelegations.get();
        commandsBeforeChanged = delegatedCommands.size();
        readyResultsBeforeChanged = readyResults.size();
        failuresBeforeChanged = coordinatorFailures.size();
        changedEventStart = boundaryEvents.size();
        recordingDriver.reset();
    }

    void requireRetainedChangedRequestFacts(String header) {
        require(changedRequestStaged,
                "The changed-name request was not staged");
        requireEqual("Idempotency-Key", header,
                "The retained idempotency header name changed");
        requireEqual(idempotencyHeader, header,
                "The changed request did not retain the original header");
        requireEqual(EXPECTED_KEY, idempotencyKey,
                "The changed request did not retain the original key");
        requireEqual(
                "/api/groups/" + EXPECTED_PARENT_ID + "/repositories",
                requestPath,
                "The changed request did not retain the original route");
    }

    private void sendChangedNameBody(String body) {
        requireEqual(CHANGED_REQUEST_BODY, body,
                "The changed-name body is not byte-for-byte exact");
        changedResponse = exchange(
                requestPath, idempotencyHeader, idempotencyKey, body);
        changedJdbcRecording = recordingDriver.snapshot();
        afterChangedRequest = creationSnapshot();
        excludedAfterChanged = excludedSnapshot();
        changedDatabaseHash = sha256(database);
        changedHostedHash = sha256Tree(hostedRoot);
        requestCountAfterChanged = requestCount;
        authorizationCallsAfterChanged = authorizationCalls.size();
        allocationsAfterChanged = repositoryIdAllocations.get();
        fingerprintsAfterChanged = fingerprintCalls.get();
        beginComparisonsAfterChanged = beginComparisonCalls.get();
        hostedCallsAfterChanged = hostedReadinessCalls.get();
        delegationsAfterChanged = readyCoordinatorDelegations.get();
        commandsAfterChanged = delegatedCommands.size();
        readyResultsAfterChanged = readyResults.size();
        failuresAfterChanged = coordinatorFailures.size();
        changedRequestStaged = false;
    }

    void requireChangedThinHandler() {
        requireEqual(requestCountBeforeChanged + 1, requestCountAfterChanged,
                "The changed request entered the production route more than once");
        requireEqual(delegationsBeforeChanged + 1, delegationsAfterChanged,
                "The changed request did not make exactly one coordinator delegation");
        requireEqual(commandsBeforeChanged + 1, commandsAfterChanged,
                "The handler extracted an unexpected number of changed commands");
        OnlineVanillaRepositoryCreationCommand command =
                delegatedCommands.get(commandsBeforeChanged);
        requireEqual(ADMINISTRATOR_ID, command.principalId(),
                "The changed command principal did not come from production security");
        requireEqual(stableParentId, command.parentGroupId(),
                "The changed command parent did not come from the stable route");
        requireEqual(UUID.fromString(EXPECTED_KEY), command.idempotencyKey(),
                "The changed command key did not come from the sole header");
        requireEqual(new RepositoryName(CHANGED_NAME), command.repositoryName(),
                "The changed command name did not come from the exact body");
        requireEqual(failuresBeforeChanged + 1, failuresAfterChanged,
                "The coordinator did not terminate exactly once");
    }

    void requireChangedAuthorizationBeforeComparison(
            String capability, String parentGroupId) {
        requireEqual("CREATE_REPOSITORY", capability,
                "The conflict authorization capability changed");
        requireEqual(stableParentId.value(), canonicalUuid(parentGroupId),
                "Conflict authorization did not use the stable parent");
        requireEqual(authorizationCallsBeforeChanged + 1,
                authorizationCallsAfterChanged,
                "The changed request did not reauthorize exactly once");
        AuthorizationCall call = authorizationCalls.get(authorizationCallsBeforeChanged);
        requireEqual(ADMINISTRATOR_ID.toString(), call.principalId(),
                "Conflict authorization used a non-security principal");
        requireEqual(stableParentId, call.parentGroupId(),
                "Conflict authorization used a different stable parent");
        require(call.capabilities().contains(capability),
                "Current authorization did not permit the conflict comparison");
        requireEqual(fingerprintsBeforeChanged + 1, fingerprintsAfterChanged,
                "The changed request did not fingerprint exactly once");
        requireEqual(beginComparisonsBeforeChanged + 1,
                beginComparisonsAfterChanged,
                "The changed request did not compare the retained key exactly once");
        requireBoundaryEvents(
                changedEventStart,
                List.of("AUTHORIZATION", "FINGERPRINT", "BEGIN_COMPARISON"),
                "Changed-name authorization/fingerprint/comparison order changed");
    }

    void requireTypedRequestFingerprintConflict(String requirement, String reason) {
        requireEqual("012", requirement,
                "The authoritative SQLite conflict prerequisite changed");
        requireEqual("REQUEST_FINGERPRINT_CONFLICT", reason,
                "The declared typed conflict reason changed");
        Facts changedFacts = fingerprintFacts.get(fingerprintsBeforeChanged);
        requireEqual(OnlineVanillaRepositoryCreationUseCase.CONTRACT_VERSION,
                changedFacts.contractVersion(),
                "The changed fingerprint contract version changed");
        requireEqual(new RepositoryName(CHANGED_NAME), changedFacts.repositoryName(),
                "The changed fingerprint did not contain the exact changed name");
        requireEqual(ADMINISTRATOR_ID, changedFacts.principalId(),
                "The changed fingerprint principal changed");
        requireEqual(stableParentId, changedFacts.parentGroupId(),
                "The changed fingerprint parent changed");
        requireEqual(RepositoryKind.VANILLA, changedFacts.repositoryKind(),
                "The changed fingerprint RepositoryKind changed");
        Fingerprint originalFingerprint = fingerprints.getFirst();
        Fingerprint changedFingerprint = fingerprints.get(fingerprintsBeforeChanged);
        require(changedFingerprint.value().matches("sha256:[0-9a-f]{64}"),
                "The changed contract-version-1 fingerprint is invalid");
        require(!originalFingerprint.equals(changedFingerprint),
                "The changed fingerprint equals the retained fingerprint");
        OnlineVanillaRepositoryCreationBeginPort.Request comparison =
                beginRequests.get(beginComparisonsBeforeChanged);
        requireEqual(changedFingerprint.contractVersion(), comparison.contractVersion(),
                "The comparison contract version changed");
        requireEqual(changedFingerprint.value(), comparison.requestFingerprint(),
                "The comparison did not receive the recomputed fingerprint");
        requireEqual(new RepositoryName(CHANGED_NAME), comparison.repositoryName(),
                "The comparison did not receive the changed name");
        Throwable failure = coordinatorFailures.get(failuresBeforeChanged);
        require(failure instanceof OnlineVanillaRepositoryCreationIntegrityException,
                "The coordinator did not preserve the typed integrity conflict");
        OnlineVanillaRepositoryCreationIntegrityException integrity =
                (OnlineVanillaRepositoryCreationIntegrityException) failure;
        requireEqual(
                OnlineVanillaRepositoryCreationIntegrityException.Reason.valueOf(reason),
                integrity.reason(),
                "The exact typed integrity reason changed");
        requireEqual(UUID.fromString(EXPECTED_KEY), integrity.idempotencyKey(),
                "The typed conflict did not retain the compared key internally");
    }

    void requireNoChangedSuccessSignalOrRepresentation() {
        requireEqual(readyResultsBeforeChanged, readyResultsAfterChanged,
                "The changed coordinator emitted an onNext READY result");
        require(changedResponse.status() != 201,
                "The changed request emitted a 201 response");
        require(changedResponse.location() == null,
                "The changed request emitted a Location header");
        Map<String, Object> body = changedResponse.checkedJson();
        for (String successMember : List.of(
                "repositoryId", "parentGroupId", "name", "repositoryKind",
                "repositoryState", "canonicalPath", "_links")) {
            require(!body.containsKey(successMember),
                    "The changed response exposed success member " + successMember);
        }
        require(!changedResponse.body().contains("READY"),
                "The changed response exposed a READY representation");
    }

    void requireChangedProblemMapping(int status, String mediaType) {
        changedResponse.requireStatus(status);
        changedResponse.requireMediaType(mediaType);
        requireEqual(409, status, "The idempotency conflict status changed");
        requireEqual("application/problem+json", mediaType,
                "The idempotency conflict media type changed");
        requireEqual(requestCountBeforeChanged + 1, requestCountAfterChanged,
                "More than one conflict response was produced");
    }

    void requireExactConflictProblem(List<Map<String, String>> expectedMembers) {
        Map<String, String> declared = new LinkedHashMap<>();
        for (Map<String, String> row : expectedMembers) {
            declared.put(row.get("member"), row.get("required value"));
        }
        requireEqual(
                Set.of("type", "title", "status", "detail", "instance"),
                declared.keySet(),
                "The declared RFC 9457 member set changed");
        requireEqual(CONFLICT_TYPE, declared.get("type"),
                "The declared conflict problem type changed");
        requireEqual(CONFLICT_TITLE, declared.get("title"),
                "The declared conflict problem title changed");
        requireEqual("409", declared.get("status"),
                "The declared conflict problem status changed");
        requireEqual(CONFLICT_DETAIL, declared.get("detail"),
                "The declared conflict problem detail changed");
        requireEqual("one opaque urn:uuid:<correlation-id>", declared.get("instance"),
                "The declared conflict problem instance shape changed");

        Map<String, Object> actual = changedResponse.checkedJson();
        requireEqual(5, actual.size(),
                "The conflict problem contains an extension or missing member");
        requireEqual(declared.keySet(), actual.keySet(),
                "The conflict problem member set changed");
        requireEqual(CONFLICT_TYPE, String.valueOf(actual.get("type")),
                "The conflict problem type changed");
        requireEqual(CONFLICT_TITLE, String.valueOf(actual.get("title")),
                "The conflict problem title changed");
        requireEqual("409", String.valueOf(actual.get("status")),
                "The conflict problem status member changed");
        requireEqual(CONFLICT_DETAIL, String.valueOf(actual.get("detail")),
                "The conflict problem detail changed");
        String instance = String.valueOf(actual.get("instance"));
        require(instance.startsWith("urn:uuid:"),
                "The conflict problem instance is not an opaque UUID URN");
        String correlationId = instance.substring("urn:uuid:".length());
        UUID parsed = canonicalUuid(correlationId);
        require(!Set.of(ADMINISTRATOR_ID, stableParentId.value(), EXPECTED_REPOSITORY_ID,
                        UUID.fromString(EXPECTED_KEY)).contains(parsed),
                "The problem instance reused a request or domain identity");
    }

    void requireSanitizedConflictResponse() {
        String exposed = changedResponse.body() + "\n" + changedResponse.headers();
        List<String> forbidden = new ArrayList<>(List.of(
                EXPECTED_KEY,
                ADMINISTRATOR_ID.toString(),
                EXPECTED_PARENT_ID,
                CHANGED_NAME,
                EXPECTED_NAME,
                requestPath,
                "POST",
                EXPECTED_REPOSITORY_ID.toString(),
                "namespace_repository_catalog",
                "namespace_stable_sibling_reservation",
                "vanilla_repository_creation_wal",
                database.toString(),
                hostedRoot.toString(),
                OnlineVanillaRepositoryCreationIntegrityException.class.getName(),
                OnlineVanillaRepositoryCreationIntegrityException.class.getSimpleName(),
                "REQUEST_FINGERPRINT_CONFLICT",
                "\tat "));
        for (Fingerprint fingerprint : fingerprints) {
            forbidden.add(fingerprint.value());
        }
        for (String value : forbidden) {
            require(!exposed.contains(value),
                    "The conflict response exposed a prohibited request or internal value");
        }
        String lowercase = exposed.toLowerCase(java.util.Locale.ROOT);
        for (String internal : List.of(
                "select ", "insert ", "update ", "delete ",
                "sqlite", "authorization", "fingerprint", "comparison")) {
            require(!lowercase.contains(internal),
                    "The conflict response exposed internal reasoning or storage details");
        }
        require(changedResponse.headers().keySet().stream()
                        .noneMatch(name -> name.equalsIgnoreCase("Idempotency-Key")),
                "The conflict response echoed the Idempotency-Key header");
    }

    void requireChangedZeroEffects(List<Map<String, String>> prohibitedEffects) {
        List<String> descriptions = prohibitedEffects.stream()
                .map(row -> row.get("prohibited effect"))
                .toList();
        requireEqual(EXPECTED_PROHIBITED_EFFECTS, Set.copyOf(descriptions),
                "The changed-request prohibited-effect matrix changed");
        requireEqual(EXPECTED_PROHIBITED_EFFECTS.size(), descriptions.size(),
                "The changed-request effect matrix contains duplicates");
        require(changedJdbcRecording.dml().isEmpty(),
                "The changed request executed SQLite DML: "
                        + changedJdbcRecording.dml());
        requireEqual(0L, changedJdbcRecording.count(INSERT),
                "The changed request inserted SQLite state");
        requireEqual(0L, changedJdbcRecording.count(UPDATE),
                "The changed request updated SQLite state");
        requireEqual(0L, changedJdbcRecording.count(DELETE),
                "The changed request deleted SQLite state");
        requireEqual(allocationsBeforeChanged, allocationsAfterChanged,
                "The changed request allocated a RepositoryId");
        requireEqual(hostedCallsBeforeChanged, hostedCallsAfterChanged,
                "The changed request invoked hosted provisioning or readiness");
        requireEqual(readyResultsBeforeChanged, readyResultsAfterChanged,
                "The changed request emitted a READY result");
        requireEqual(excludedBeforeRequest, excludedAfterChanged,
                "The changed request wrote Governance or legacy state");
        requireEqual(afterFirstCreation, afterChangedRequest,
                "The changed request altered or duplicated creation state");
        requireEqual(commandsBeforeChanged + 1, commandsAfterChanged,
                "The changed request used a handler or coordinator retry");
        requireEqual(UUID.fromString(EXPECTED_KEY),
                delegatedCommands.get(commandsBeforeChanged).idempotencyKey(),
                "The changed request substituted its idempotency key");
        requireEqual(UUID.fromString(EXPECTED_KEY),
                beginRequests.get(beginComparisonsBeforeChanged).idempotencyKey(),
                "The changed comparison used a replacement idempotency key");
    }

    void requireOriginalStateAfterConflict() {
        requireEqual(afterFirstCreation, afterChangedRequest,
                "The conflict changed the original completed logical state");
        requireExactCreationSnapshot(afterChangedRequest);
        requireEqual(excludedBeforeRequest, excludedAfterChanged,
                "The conflict changed Governance or legacy state");
        requireEqual(1L, immediateChildCount(hostedRoot),
                "The conflict changed the hosted-repository count");
    }

    void requireOriginalBytesAfterConflict() {
        requireEqual(firstDatabaseHash, changedDatabaseHash,
                "The conflict changed SQLite file bytes");
        requireEqual(firstHostedHash, changedHostedHash,
                "The conflict changed hosted-repository bytes");
    }

    void repeatOriginalAfterConflict(String body) {
        requireEqual(EXPECTED_REQUEST_BODY, body,
                "The subsequent replay body differs from the original bytes");
        require(changedResponse != null,
                "The changed-name conflict did not complete before replay");
        replayEventStart = boundaryEvents.size();
        recordingDriver.reset();
        repeatedResponse = exchange(
                requestPath, idempotencyHeader, idempotencyKey, body);
        replayJdbcRecording = recordingDriver.snapshot();
        afterReplay = creationSnapshot();
        replayDatabaseHash = sha256(database);
        replayHostedHash = sha256Tree(hostedRoot);
    }

    void requireReplayAfterConflictAuthorization(
            String capability, String prerequisiteRequirement) {
        requireEqual("CREATE_REPOSITORY", capability,
                "The post-conflict replay capability changed");
        requireEqual("007", prerequisiteRequirement,
                "The completed-result replay prerequisite changed");
        requireEqual(authorizationCallsAfterChanged + 1, authorizationCalls.size(),
                "Post-conflict replay did not reauthorize exactly once");
        AuthorizationCall replay = authorizationCalls.getLast();
        requireEqual(ADMINISTRATOR_ID.toString(), replay.principalId(),
                "Post-conflict replay used a non-security principal");
        requireEqual(stableParentId, replay.parentGroupId(),
                "Post-conflict replay used a different stable parent");
        require(replay.capabilities().contains(capability),
                "Post-conflict replay was not currently authorized");
        requireBoundaryEvents(
                replayEventStart,
                List.of("AUTHORIZATION", "FINGERPRINT", "BEGIN_COMPARISON"),
                "Post-conflict replay authorization/fingerprint/comparison order changed");
        requireEqual(fingerprintsAfterChanged + 1, fingerprintCalls.get(),
                "Post-conflict replay did not fingerprint exactly once");
        requireEqual(beginComparisonsAfterChanged + 1, beginComparisonCalls.get(),
                "Post-conflict replay did not use one retained-result comparison");
        requireEqual(fingerprints.getFirst(), fingerprints.getLast(),
                "Post-conflict replay did not recompute the original fingerprint");
        OnlineVanillaRepositoryCreationBeginPort.Request replayRequest =
                beginRequests.getLast();
        requireEqual(new RepositoryName(EXPECTED_NAME), replayRequest.repositoryName(),
                "Post-conflict replay did not use the original RepositoryName");
        requireEqual(UUID.fromString(EXPECTED_KEY), replayRequest.idempotencyKey(),
                "Post-conflict replay did not use the original key");
        requireEqual(hostedCallsAfterChanged, hostedReadinessCalls.get(),
                "Post-conflict replay invoked hosted readiness or Git");
    }

    void requireSubsequentResponseIdentical(int status, String mediaType) {
        repeatedResponse.requireStatus(status);
        repeatedResponse.requireMediaType(mediaType);
        requireEqual(201, status, "The subsequent replay status changed");
        requireEqual("application/json", mediaType,
                "The subsequent replay media type changed");
        requireEqual(firstResponse.status(), repeatedResponse.status(),
                "The subsequent replay status differs from the original");
        requireEqual(firstResponse.mediaType(), repeatedResponse.mediaType(),
                "The subsequent replay media type differs from the original");
        requireEqual(firstResponse.location(), repeatedResponse.location(),
                "The subsequent replay Location differs from the original");
        requireEqual(firstResponse.body(), repeatedResponse.body(),
                "The subsequent replay JSON bytes differ from the original");
    }

    void requireReplayAfterConflictZeroEffects() {
        require(replayJdbcRecording.dml().isEmpty(),
                "Post-conflict replay executed SQLite DML: "
                        + replayJdbcRecording.dml());
        requireEqual(1L, replayJdbcRecording.count(COMMIT),
                "Post-conflict replay did not use one read-only begin snapshot");
        requireEqual(allocationsAfterChanged, repositoryIdAllocations.get(),
                "Post-conflict replay allocated a RepositoryId");
        requireEqual(hostedCallsAfterChanged, hostedReadinessCalls.get(),
                "Post-conflict replay invoked hosted provisioning or readiness");
        requireEqual(delegationsAfterChanged + 1, readyCoordinatorDelegations.get(),
                "Post-conflict replay retried handler coordination");
        requireEqual(commandsAfterChanged + 1, delegatedCommands.size(),
                "Post-conflict replay emitted an unexpected command count");
        requireEqual(readyResultsAfterChanged + 1, readyResults.size(),
                "Post-conflict replay did not emit exactly one retained READY result");
        requireEqual(failuresAfterChanged, coordinatorFailures.size(),
                "Post-conflict replay emitted another coordinator failure");
        requireEqual(requestCountAfterChanged + 1, requestCount,
                "Post-conflict replay entered the route more than once");
        requireEqual(afterFirstCreation, afterReplay,
                "Post-conflict replay changed or duplicated logical state");
        requireEqual(excludedBeforeRequest, excludedSnapshot(),
                "Post-conflict replay changed Governance or legacy state");
        requireEqual(1L, immediateChildCount(hostedRoot),
                "Post-conflict replay duplicated hosted storage");
    }

    void requireOriginalStateAndBytesAfterReplay() {
        requireEqual(afterFirstCreation, afterReplay,
                "The conflict poisoned the original completed logical result");
        requireExactCreationSnapshot(afterReplay);
        requireEqual(firstDatabaseHash, replayDatabaseHash,
                "Post-conflict exact replay changed SQLite file bytes");
        requireEqual(firstHostedHash, replayHostedHash,
                "Post-conflict exact replay changed hosted-repository bytes");
    }

    void requireConflictScenarioExclusions(String headerName) {
        requireEqual("Idempotency-Key", headerName,
                "The excluded idempotency header variants changed");
        requireEqual(3, requestCount,
                "The focused scenario exercised requests beyond original, conflict, and replay");
        requireEqual(3, delegatedCommands.size(),
                "The focused scenario used a hidden handler or coordinator attempt");
        requireEqual(
                List.of(EXPECTED_NAME, CHANGED_NAME, EXPECTED_NAME),
                delegatedCommands.stream()
                        .map(command -> command.repositoryName().value())
                        .toList(),
                "The focused scenario exercised an undeclared name variant");
        for (OnlineVanillaRepositoryCreationCommand command : delegatedCommands) {
            requireEqual(ADMINISTRATOR_ID, command.principalId(),
                    "The focused scenario exercised a changed-principal variant");
            requireEqual(stableParentId, command.parentGroupId(),
                    "The focused scenario exercised a changed-parent variant");
            requireEqual(UUID.fromString(EXPECTED_KEY), command.idempotencyKey(),
                    "The focused scenario exercised a key variant or fallback");
        }
        requireEqual(1, repositoryIdAllocations.get(),
                "The focused scenario exercised failure recovery or reallocation");
        requireEqual(1, hostedReadinessCalls.get(),
                "The focused scenario exercised reconciliation or repeated readiness");
        requireEqual(1, coordinatorFailures.size(),
                "The focused scenario exercised another problem mapping");
        require(workDirectory != null && client != null && stableParentRoute != null,
                "The focused in-process boundary was not retained");
    }

    void requireThinExtractionAndSingleDelegation() {
        requireEqual(1, readyCoordinatorDelegations.get(),
                "The handler did not delegate exactly once");
        requireEqual(1, delegatedCommands.size(),
                "The handler emitted an unexpected number of application commands");
        OnlineVanillaRepositoryCreationCommand command = delegatedCommands.getFirst();
        requireEqual(ADMINISTRATOR_ID, command.principalId(),
                "The principal was not extracted solely from production security");
        requireEqual(stableParentId, command.parentGroupId(),
                "The stable parent was not extracted solely from the route");
        requireEqual(UUID.fromString(EXPECTED_KEY), command.idempotencyKey(),
                "The key was not extracted solely from Idempotency-Key");
        requireEqual(new RepositoryName(EXPECTED_NAME), command.repositoryName(),
                "The name was not extracted solely from the body");
    }

    void requireServerFixedFacts(String operation, int contractVersion, String kind) {
        requireEqual(1, fingerprintFacts.size(),
                "The first coordination did not fingerprint exactly once");
        Facts facts = fingerprintFacts.getFirst();
        requireEqual(Operation.valueOf(operation), facts.operation(),
                "The application did not fix the operation");
        requireEqual(contractVersion, facts.contractVersion(),
                "The application did not fix the contract version");
        requireEqual(RepositoryKind.valueOf(kind), facts.repositoryKind(),
                "The application did not fix RepositoryKind");
        requireEqual(ADMINISTRATOR_ID, facts.principalId(),
                "A client principal entered the fingerprint facts");
        requireEqual(stableParentId, facts.parentGroupId(),
                "A client route entered the fingerprint facts");
        requireEqual(new RepositoryName(EXPECTED_NAME), facts.repositoryName(),
                "A client operation fallback entered the fingerprint facts");
    }

    void requireHandlerBoundary() {
        requireEqual(1, delegationsAfterFirst,
                "The handler did not perform exactly one coordinator delegation");
        requireEqual(1, readyResults.size(),
                "The coordinator did not emit exactly one READY result");
        Result result = readyResults.getFirst();
        requireEqual(RepositoryState.READY, result.repositoryState(),
                "The handler received a non-READY application result");
        requireEqual(RepositoryKind.VANILLA, result.repositoryKind(),
                "The handler received a non-VANILLA application result");
    }

    void requireFirstAuthorization(String capability) {
        requireEqual("CREATE_REPOSITORY", capability,
                "The execution-time capability changed");
        requireEqual(3, authorizationCallsAfterFirst,
                "Fresh creation did not authorize at begin and both completion boundaries");
        for (AuthorizationCall call : authorizationCalls) {
            requireEqual(ADMINISTRATOR_ID.toString(), call.principalId(),
                    "Authorization used a non-security principal");
            requireEqual(stableParentId, call.parentGroupId(),
                    "Authorization did not use the stable parent GroupId");
            require(call.capabilities().contains(capability),
                    "A required current authorization boundary did not allow creation");
        }
    }

    void requireBeginState(String readGrant, String pushGrant) {
        requireEqual("REPOSITORY_READ", readGrant, "The creator read grant changed");
        requireEqual("REPOSITORY_PUSH", pushGrant, "The creator push grant changed");
        requireEqual(5L, firstJdbcRecording.count(INSERT),
                "The begin transaction did not make exactly five inserts");
        requireEqual(2L, firstJdbcRecording.count(UPDATE),
                "The completion transaction did not make exactly two updates");
        requireEqual(0L, firstJdbcRecording.count(DELETE),
                "Fresh creation unexpectedly deleted SQLite state");
        requireEqual(2L, firstJdbcRecording.count(COMMIT),
                "Fresh creation did not commit exactly one begin and one completion writer");
        requireExactCreationSnapshot(afterFirstCreation);
    }

    void requireWalCanonicalPath(String expectedPath) {
        requireEqual(EXPECTED_ROUTE, expectedPath,
                "The expected WAL canonical path changed");
        requireEqual(expectedPath, afterFirstCreation.wal().getFirst().get(8),
                "The WAL did not retain the derived canonical path");
    }

    void requireRealHostedRepository() {
        requireEqual(1, hostedReadinessCalls.get(),
                "The real hosted-readiness boundary was not invoked exactly once");
        requireEqual(List.of(new RepositoryId(EXPECTED_REPOSITORY_ID)), hostedInputs,
                "Hosted Git received facts other than the stable RepositoryId");
        Path expected = hostedRepositories.repositoryDirectory(EXPECTED_REPOSITORY_ID);
        require(Files.isDirectory(expected, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(expected),
                "The UUID-addressed real hosted JGit repository is absent or unsafe");
        requireEqual(1L, immediateChildCount(hostedRoot),
                "Hosted storage contains an unexpected repository count");
    }

    void requireCompletionRevision(int revision) {
        requireEqual(2, revision, "The completed WAL revision changed");
        List<String> repository = afterFirstCreation.repositories().getFirst();
        List<String> wal = afterFirstCreation.wal().getFirst();
        requireEqual("READY", repository.get(4),
                "The aggregate was not committed READY");
        requireEqual("COMPLETED", wal.get(9),
                "The WAL was not committed COMPLETED");
        requireEqual(Integer.toString(revision), wal.get(11),
                "The WAL revision was not committed at revision 2");
    }

    void requireNoGovernanceOrLegacyEffects() {
        ExcludedSnapshot after = excludedSnapshot();
        requireEqual(excludedBeforeRequest, after,
                "Fresh creation changed Repository Governance or legacy state");
        requireEqual(0L, after.legacyRepositories(),
                "Fresh creation wrote legacy RepositoryRow state");
        requireEqual(0L, after.legacyProvisioning(),
                "Fresh creation wrote legacy provisioning state");
        requireEqual(0L, after.governanceRows(),
                "Fresh creation wrote Repository Governance state");
    }

    void requireNoPrematureResponse(int status, int revision) {
        requireEqual(201, status, "The success status changed");
        requireEqual(2, revision, "The READY response revision changed");
        requireEqual(1, readyResults.size(),
                "The application did not complete before response mapping");
        requireExactCreationSnapshot(afterFirstCreation);
        requireEqual(RepositoryState.READY,
                readyResults.getFirst().repositoryState(),
                "A pre-READY application result reached the handler");
    }

    void requireFirstResponse(int status, String mediaType) {
        firstResponse.requireStatus(status);
        firstResponse.requireMediaType(mediaType);
    }

    void requireLocation(String header, String expected) {
        requireEqual("Location", header, "The response location header changed");
        requireEqual(expected, firstResponse.location(),
                "The stable relative Location changed");
        requireEqual(EXPECTED_LOCATION, firstResponse.location(),
                "The deterministic Location did not use the allocated identity");
    }

    void requireExactResponseBody(String soleLink, List<Map<String, String>> expectedMembers) {
        requireEqual("self", soleLink, "The sole response relation changed");
        requireEqual(EXPECTED_BODY, firstResponse.body(),
                "The first JSON response bytes or member order changed");
        Map<String, Object> json = firstResponse.checkedJson();
        requireEqual(
                List.of("repositoryId", "parentGroupId", "name", "repositoryKind",
                        "repositoryState", "canonicalPath", "_links"),
                List.copyOf(json.keySet()),
                "The exact top-level response member order changed");
        Map<String, String> actual = flattenResponse(json);
        Map<String, String> expected = new LinkedHashMap<>();
        for (Map<String, String> row : expectedMembers) {
            expected.put(row.get("JSON member"), row.get("exact value"));
        }
        requireEqual(expected, actual,
                "The exact response-member table does not match the response");
        @SuppressWarnings("unchecked")
        Map<String, Object> links = (Map<String, Object>) json.get("_links");
        requireEqual(Set.of("self"), links.keySet(),
                "The READY response advertised a non-self link");
    }

    void loseCompletedFirstResponse() {
        require(firstResponse != null, "No completed first response exists to lose");
        firstDatabaseHash = sha256(database);
        firstHostedHash = sha256Tree(hostedRoot);
    }

    void repeatExactRequest() {
        recordingDriver.reset();
        repeatedResponse = exchange(
                requestPath, idempotencyHeader, idempotencyKey, exactRequestBody);
        replayJdbcRecording = recordingDriver.snapshot();
        afterReplay = creationSnapshot();
    }

    void requireReplayAuthorization(String capability, int prerequisiteRequirement) {
        requireEqual("CREATE_REPOSITORY", capability,
                "Replay authorization capability changed");
        requireEqual(7, prerequisiteRequirement,
                "The completed replay prerequisite changed");
        requireEqual(authorizationCallsAfterFirst + 1, authorizationCalls.size(),
                "Completed replay did not perform exactly one fresh authorization");
        AuthorizationCall replayAuthorization = authorizationCalls.getLast();
        requireEqual(ADMINISTRATOR_ID.toString(), replayAuthorization.principalId(),
                "Replay authorization used a different principal");
        requireEqual(stableParentId, replayAuthorization.parentGroupId(),
                "Replay authorization used a different stable parent");
        require(replayAuthorization.capabilities().contains(capability),
                "Replay current authorization did not permit creation");
        requireEqual(hostedCallsAfterFirst, hostedReadinessCalls.get(),
                "Completed replay invoked hosted readiness or Git");
    }

    void requireIdenticalRepeatedResponse(
            int status, String mediaType, String locationHeader) {
        repeatedResponse.requireStatus(status);
        repeatedResponse.requireMediaType(mediaType);
        requireEqual("Location", locationHeader,
                "The replay comparison header changed");
        requireEqual(firstResponse.location(), repeatedResponse.location(),
                "The replay Location differs");
        requireEqual(firstResponse.body(), repeatedResponse.body(),
                "The replay JSON bytes differ");
        requireEqual(EXPECTED_BODY, repeatedResponse.body(),
                "The replay response differs from the deterministic contract");
    }

    void requireZeroAdditionalEffects(List<Map<String, String>> effects) {
        requireEqual(7, effects.size(), "The replay zero-effect matrix changed");
        require(replayJdbcRecording.dml().isEmpty(),
                "Completed replay executed SQLite DML: " + replayJdbcRecording.dml());
        requireEqual(1L, replayJdbcRecording.count(COMMIT),
                "Completed replay did not use exactly one read-only begin snapshot");
        requireEqual(allocationsAfterFirst, repositoryIdAllocations.get(),
                "Completed replay allocated another RepositoryId");
        requireEqual(fingerprintsAfterFirst + 1, fingerprintCalls.get(),
                "Completed replay did not compute exactly one fresh request fingerprint");
        requireEqual(hostedCallsAfterFirst, hostedReadinessCalls.get(),
                "Completed replay invoked hosted provisioning or readiness");
        requireEqual(delegationsAfterFirst + 1, readyCoordinatorDelegations.get(),
                "The repeated handler invocation did not delegate exactly once");
        requireEqual(afterFirstCreation, afterReplay,
                "Completed replay changed durable logical creation state");
        requireEqual(excludedBeforeRequest, excludedSnapshot(),
                "Completed replay changed Governance or legacy state");
        requireEqual(firstDatabaseHash, sha256(database),
                "Completed replay changed SQLite file bytes");
        requireEqual(firstHostedHash, sha256Tree(hostedRoot),
                "Completed replay changed hosted JGit bytes");
        requireEqual(1L, immediateChildCount(hostedRoot),
                "Completed replay duplicated hosted storage");
    }

    void requireFinalCounts(List<Map<String, String>> expectedCounts) {
        Map<String, Long> actual = new LinkedHashMap<>();
        actual.put("READY Repository aggregate",
                (long) afterReplay.repositories().size());
        actual.put("stable Repository sibling reservation",
                afterReplay.reservations().stream().filter(row -> row.get(2).equals("REPOSITORY")).count());
        actual.put("existing stable Group sibling reservation",
                afterReplay.reservations().stream().filter(row -> row.get(2).equals("GROUP")).count());
        actual.put("direct REPOSITORY_READ and REPOSITORY_PUSH grant pair",
                afterReplay.grants().size() == 2 ? 1L : 0L);
        actual.put("COMPLETED revision-2 creation WAL",
                (long) afterReplay.wal().size());
        actual.put("UUID-addressed hosted JGit repository",
                immediateChildCount(hostedRoot));
        for (Map<String, String> row : expectedCounts) {
            String description = row.get("durable or hosted result");
            long expected = Long.parseLong(row.get("exact count"));
            requireEqual(expected, actual.get(description),
                    "The final exact count changed for " + description);
        }
        requireExactCreationSnapshot(afterReplay);
    }

    void requireLaterRequirementsExcluded(String headerName) {
        requireEqual("Idempotency-Key", headerName,
                "The excluded idempotency problem header changed");
        requireEqual(2, requestCount,
                "The focused slice exercised requests beyond success and exact replay");
        requireEqual(2, readyCoordinatorDelegations.get(),
                "The focused slice delegated beyond its two declared requests");
    }

    private ExchangeResult exchange(
            String path, String header, String key, String body) {
        return exchange(path, header, List.of(key), body);
    }

    private ExchangeResult exchange(
            String path, String header, List<String> headerValues, String body) {
        WebTestClient.RequestBodySpec request = client.post()
                .uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + security.bearerToken())
                .contentType(MediaType.APPLICATION_JSON);
        for (String value : headerValues) {
            request.header(header, value);
        }
        EntityExchangeResult<byte[]> result = request
                .bodyValue(body)
                .exchange()
                .expectBody()
                .returnResult();
        requestCount++;
        byte[] responseBytes = java.util.Optional.ofNullable(result.getResponseBody())
                .orElseGet(() -> new byte[0]);
        String responseBody = new String(responseBytes, StandardCharsets.UTF_8);
        MediaType responseType = result.getResponseHeaders().getContentType();
        Map<String, Object> json = null;
        if (responseType != null && responseType.toString().contains("json")
                && responseBytes.length != 0) {
            json = JSON.readValue(responseBytes, Map.class);
        }
        Map<String, List<String>> responseHeaders = new LinkedHashMap<>();
        result.getResponseHeaders().forEach((name, values) ->
                responseHeaders.put(name, List.copyOf(values)));
        return new ExchangeResult(
                result.getStatus().value(),
                responseType == null ? null : responseType.toString(),
                result.getResponseHeaders().getFirst(HttpHeaders.LOCATION),
                responseBody,
                json,
                Map.copyOf(responseHeaders));
    }

    private CreationSnapshot creationSnapshot() {
        try (Connection connection = DriverManager.getConnection(directJdbcUrl)) {
            return new CreationSnapshot(
                    queryRows(connection, """
                            SELECT repository_id, parent_group_id, repository_name,
                                   repository_kind, repository_state
                            FROM namespace_repository_catalog
                            ORDER BY repository_id
                            """),
                    queryRows(connection, """
                            SELECT parent_group_id, admitted_name, owner_type, owner_id
                            FROM namespace_stable_sibling_reservation
                            ORDER BY parent_group_id, admitted_name
                            """),
                    queryRows(connection, """
                            SELECT principal_id, repository_id, permission
                            FROM current_repository_permission_grant
                            ORDER BY principal_id, repository_id, permission
                            """),
                    queryRows(connection, """
                            SELECT idempotency_key, contract_version, request_fingerprint,
                                   principal_id, parent_group_id, repository_name,
                                   repository_kind, repository_id, canonical_route,
                                   status, result_repository_state, revision, blocked_reason
                            FROM vanilla_repository_creation_wal
                            ORDER BY idempotency_key
                            """));
        } catch (Exception failure) {
            throw new AssertionError("Cannot read exact creation state", failure);
        }
    }

    private ExcludedSnapshot excludedSnapshot() {
        try (Connection connection = DriverManager.getConnection(directJdbcUrl)) {
            return new ExcludedSnapshot(
                    count(connection, "catalog_repository"),
                    count(connection, "namespace_sibling_reservation"),
                    count(connection, "vanilla_repository_provisioning"),
                    governanceRowCount(connection));
        } catch (Exception failure) {
            throw new AssertionError("Cannot read excluded legacy/Governance state", failure);
        }
    }

    private Map<String, Long> logicalCounts() {
        try (Connection connection = DriverManager.getConnection(directJdbcUrl);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND name NOT LIKE 'sqlite_%'
                        ORDER BY name
                        """)) {
            List<String> tables = new ArrayList<>();
            while (result.next()) {
                tables.add(result.getString(1));
            }
            Map<String, Long> counts = new LinkedHashMap<>();
            for (String table : tables) {
                counts.put(table, count(connection, table));
            }
            return Map.copyOf(counts);
        } catch (Exception failure) {
            throw new AssertionError("Cannot capture real catalog logical counts", failure);
        }
    }

    private static UUID problemInstance(Map<String, Object> problem) {
        String instance = String.valueOf(problem.get("instance"));
        require(instance.startsWith("urn:uuid:"),
                "The problem instance is not an opaque UUID URN");
        UUID parsed = canonicalUuid(instance.substring("urn:uuid:".length()));
        require(!Set.of(
                        ADMINISTRATOR_ID,
                        UUID.fromString(EXPECTED_PARENT_ID),
                        UUID.fromString(EXPECTED_KEY),
                        EXPECTED_REPOSITORY_ID)
                        .contains(parsed),
                "The problem instance reused a request or domain identity");
        return parsed;
    }

    private void requireExactCreationSnapshot(CreationSnapshot snapshot) {
        requireEqual(List.of(List.of(
                        EXPECTED_REPOSITORY_ID.toString(),
                        EXPECTED_PARENT_ID,
                        EXPECTED_NAME,
                        "VANILLA",
                        "READY")),
                snapshot.repositories(),
                "The exact READY aggregate state changed");
        requireEqual(List.of(
                        List.of(EXPECTED_PARENT_ID, EXPECTED_NAME, "REPOSITORY", EXPECTED_REPOSITORY_ID.toString()),
                        List.of(EXPECTED_ROOT_ID, "platform", "GROUP", EXPECTED_PARENT_ID)),
                snapshot.reservations(),
                "The exact Repository and pre-existing Group sibling reservations changed");
        requireEqual(Set.of(
                        List.of(ADMINISTRATOR_ID.toString(),
                                EXPECTED_REPOSITORY_ID.toString(), "REPOSITORY_READ"),
                        List.of(ADMINISTRATOR_ID.toString(),
                                EXPECTED_REPOSITORY_ID.toString(), "REPOSITORY_PUSH")),
                Set.copyOf(snapshot.grants()),
                "The exact creator grant pair changed");
        requireEqual(1, snapshot.wal().size(),
                "The creation WAL does not contain exactly one result");
        require(!fingerprints.isEmpty(), "No production fingerprint was observed");
        requireEqual(java.util.Arrays.asList(
                        EXPECTED_KEY,
                        "1",
                        fingerprints.getFirst().value(),
                        ADMINISTRATOR_ID.toString(),
                        EXPECTED_PARENT_ID,
                        EXPECTED_NAME,
                        "VANILLA",
                        EXPECTED_REPOSITORY_ID.toString(),
                        EXPECTED_ROUTE,
                        "COMPLETED",
                        "READY",
                        "2",
                        null),
                snapshot.wal().getFirst(),
                "The exact COMPLETED revision-2 WAL result changed");
    }

    private static List<List<String>> queryRows(Connection connection, String sql)
            throws Exception {
        List<List<String>> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            ResultSetMetaData metadata = result.getMetaData();
            while (result.next()) {
                List<String> row = new ArrayList<>(metadata.getColumnCount());
                for (int column = 1; column <= metadata.getColumnCount(); column++) {
                    row.add(result.getString(column));
                }
                rows.add(java.util.Collections.unmodifiableList(row));
            }
        }
        return List.copyOf(rows);
    }

    private static long count(Connection connection, String table) throws Exception {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "SELECT COUNT(*) FROM \"" + table + "\"")) {
            return result.next() ? result.getLong(1) : 0L;
        }
    }

    private static long governanceRowCount(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND name LIKE '%governance%'
                        ORDER BY name
                        """)) {
            while (result.next()) {
                tables.add(result.getString(1));
            }
        }
        long rows = 0L;
        for (String table : tables) {
            rows += count(connection, table);
        }
        return rows;
    }

    private static Map<String, String> flattenResponse(Map<String, Object> json) {
        Map<String, String> flattened = new LinkedHashMap<>();
        for (String key : List.of(
                "repositoryId", "parentGroupId", "name", "repositoryKind",
                "repositoryState", "canonicalPath")) {
            flattened.put(key, String.valueOf(json.get(key)));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> links = (Map<String, Object>) json.get("_links");
        @SuppressWarnings("unchecked")
        Map<String, Object> self = (Map<String, Object>) links.get("self");
        flattened.put("_links.self.href", String.valueOf(self.get("href")));
        flattened.put("_links.self.templated", String.valueOf(self.get("templated")));
        return flattened;
    }

    private void requireBoundaryEvents(
            int start, List<String> expected, String message) {
        List<String> actual = List.copyOf(
                boundaryEvents.subList(start, boundaryEvents.size()));
        requireEqual(expected, actual, message);
    }

    private static UUID canonicalUuid(String raw) {
        UUID parsed = UUID.fromString(raw);
        if (!parsed.toString().equals(raw)) {
            throw new AssertionError("UUID text is not canonical: " + raw);
        }
        return parsed;
    }

    private static long immediateChildCount(Path root) {
        if (Files.notExists(root)) {
            return 0L;
        }
        try (var children = Files.list(root)) {
            return children.count();
        } catch (IOException failure) {
            throw new AssertionError("Cannot count hosted repositories", failure);
        }
    }

    private static String sha256(Path path) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
        } catch (Exception failure) {
            throw new AssertionError("Cannot hash acceptance artifact " + path.getFileName(), failure);
        }
    }

    private static String sha256Tree(Path root) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            if (Files.notExists(root)) {
                return HexFormat.of().formatHex(digest.digest());
            }
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted().toList()) {
                    Path relative = root.relativize(path);
                    digest.update(relative.toString().getBytes(StandardCharsets.UTF_8));
                    if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                        digest.update(Files.readAllBytes(path));
                    }
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception failure) {
            throw new AssertionError("Cannot hash hosted acceptance storage", failure);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEqual(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() throws IOException {
        if (completionTransaction != null) {
            completionTransaction.close();
        }
        if (beginTransaction != null) {
            beginTransaction.close();
        }
        if (hostedRepositories != null) {
            hostedRepositories.close();
        }
        if (catalogAdapter != null) {
            catalogAdapter.close();
        }
        if (recordingDriver != null) {
            try {
                recordingDriver.close();
            } catch (Exception failure) {
                throw new IOException("Cannot deregister the acceptance JDBC recorder", failure);
            }
        }
        if (security != null) {
            security.close();
        }
        if (workDirectory != null && Files.exists(workDirectory)) {
            try (var paths = Files.walk(workDirectory)) {
                for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private record AuthorizationCall(
            String principalId,
            GroupId parentGroupId,
            Set<String> capabilities) {

        private AuthorizationCall {
            capabilities = Set.copyOf(capabilities);
        }
    }

    private record CreationSnapshot(
            List<List<String>> repositories,
            List<List<String>> reservations,
            List<List<String>> grants,
            List<List<String>> wal) {
    }

    private record ExcludedSnapshot(
            long legacyRepositories,
            long legacyReservations,
            long legacyProvisioning,
            long governanceRows) {
    }

    private record InvalidHeaderCase(String form, List<String> values) {

        private InvalidHeaderCase {
            Objects.requireNonNull(form, "form");
            values = List.copyOf(values);
        }
    }

    private record InvalidHeaderExchange(
            InvalidHeaderCase request, ExchangeResult response) {
    }

    /** Observable real RouterFunction exchange. */
    record ExchangeResult(
            int status,
            String mediaType,
            String location,
            String body,
            Map<String, Object> json,
            Map<String, List<String>> headers) {

        ExchangeResult {
            headers = Map.copyOf(headers);
        }

        Map<String, Object> checkedJson() {
            if (json == null) {
                throw new AssertionError("The production exchange returned no JSON: " + body);
            }
            return new LinkedHashMap<>(json);
        }

        void requireStatus(int expected) {
            requireEqual(expected, status, "The production response status changed");
        }

        void requireMediaType(String expected) {
            requireEqual(expected, mediaType, "The production response media type changed");
        }
    }
}
