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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.WebHandler;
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
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;

/**
 * Focused in-process production-boundary harness for REQ-WEB-022.
 *
 * <p>The real RouterFunction is wrapped by the production LOCAL bearer chain,
 * while the Namespace Catalog, creation WAL, and current grants share one real
 * file SQLite database. The real UUID-only JGit adapter owns hosted storage.
 * Test-only decorators observe calls and a JDBC proxy records effects; every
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

    private static final String EXPECTED_PARENT_ID =
            "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d";
    private static final String EXPECTED_KEY =
            "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4";
    private static final String EXPECTED_NAME = "road-runner";
    private static final String EXPECTED_ROUTE = "engineering/platform/road-runner";
    private static final String EXPECTED_LOCATION =
            "/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9";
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
    private final AtomicInteger hostedReadinessCalls = new AtomicInteger();
    private final AtomicInteger readyCoordinatorDelegations = new AtomicInteger();
    private final List<AuthorizationCall> authorizationCalls =
            new CopyOnWriteArrayList<>();
    private final List<Facts> fingerprintFacts = new CopyOnWriteArrayList<>();
    private final List<Fingerprint> fingerprints = new CopyOnWriteArrayList<>();
    private final List<RepositoryId> hostedInputs = new CopyOnWriteArrayList<>();
    private final List<OnlineVanillaRepositoryCreationCommand> delegatedCommands =
            new CopyOnWriteArrayList<>();
    private final List<Result> readyResults = new CopyOnWriteArrayList<>();

    private String requestPath;
    private String idempotencyHeader;
    private String idempotencyKey;
    private String exactRequestBody;
    private ExchangeResult firstResponse;
    private ExchangeResult repeatedResponse;
    private GroupId stableParentId;
    private String stableParentRoute;
    private ExcludedSnapshot excludedBeforeRequest;
    private CreationSnapshot afterFirstCreation;
    private CreationSnapshot afterReplay;
    private RecordingSqliteDriver.JdbcRecording firstJdbcRecording;
    private RecordingSqliteDriver.JdbcRecording replayJdbcRecording;
    private int authorizationCallsAfterFirst;
    private int allocationsAfterFirst;
    private int fingerprintsAfterFirst;
    private int hostedCallsAfterFirst;
    private int delegationsAfterFirst;
    private String firstDatabaseHash;
    private String firstHostedHash;
    private int requestCount;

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

            catalogAdapter = new SqliteNamespaceCatalogAdapter(directJdbcUrl, 1, 32);
            catalogAdapter.initialize().block(Duration.ofSeconds(10));

            GroupCatalogAuthorizationPort observedAuthorization =
                    (principalId, parentGroupId) -> security.authorization()
                            .resolveCurrentPrincipalCapabilities(principalId, parentGroupId)
                            .doOnNext(capabilities -> authorizationCalls.add(
                                    new AuthorizationCall(
                                            principalId,
                                            parentGroupId,
                                            capabilities)));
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
                            beginTransaction);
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
                        .doOnNext(readyResults::add);
            };

            NamespaceCatalogRestHandler handler = new NamespaceCatalogRestHandler(
                    PUBLIC_ORIGIN, catalog, observedCoordinator);
            WebHandler routed = RouterFunctions.toWebHandler(handler.routes());
            WebFilterChainProxy securityFilter =
                    new WebFilterChainProxy(security.security());
            WebHandler secured = exchange ->
                    securityFilter.filter(exchange, routed::handle);
            client = WebTestClient.bindToWebHandler(secured)
                    .configureClient()
                    .responseTimeout(Duration.ofSeconds(15))
                    .build();
        } catch (IOException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IOException("Cannot assemble the REQ-WEB-022 boundary", failure);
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
        require(parent != null, "The stable root parent was not seeded first");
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
        exactRequestBody = Objects.requireNonNull(body, "body");
        requireEqual("{\"name\":\"road-runner\"}", body,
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
        actual.put("stable sibling reservation",
                (long) afterReplay.reservations().size());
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
        EntityExchangeResult<byte[]> result = client.post()
                .uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + security.bearerToken())
                .header(header, key)
                .contentType(MediaType.APPLICATION_JSON)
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
        return new ExchangeResult(
                result.getStatus().value(),
                responseType == null ? null : responseType.toString(),
                result.getResponseHeaders().getFirst(HttpHeaders.LOCATION),
                responseBody,
                json);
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

    private void requireExactCreationSnapshot(CreationSnapshot snapshot) {
        requireEqual(List.of(List.of(
                        EXPECTED_REPOSITORY_ID.toString(),
                        EXPECTED_PARENT_ID,
                        EXPECTED_NAME,
                        "VANILLA",
                        "READY")),
                snapshot.repositories(),
                "The exact READY aggregate state changed");
        requireEqual(List.of(List.of(
                        EXPECTED_PARENT_ID,
                        EXPECTED_NAME,
                        "REPOSITORY",
                        EXPECTED_REPOSITORY_ID.toString())),
                snapshot.reservations(),
                "The exact stable sibling reservation changed");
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

    /** Observable real RouterFunction exchange. */
    record ExchangeResult(
            int status,
            String mediaType,
            String location,
            String body,
            Map<String, Object> json) {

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
