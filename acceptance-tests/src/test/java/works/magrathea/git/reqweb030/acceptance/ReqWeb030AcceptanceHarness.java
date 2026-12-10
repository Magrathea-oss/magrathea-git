package works.magrathea.git.reqweb030.acceptance;

import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetail;
import java.util.Optional;
import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchFeed;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlame;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPath;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.server.WebHandler;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.CurrentRepositoryRefDiscoveryAuthorizationAcl;
import works.magrathea.git.bootstrap.GroupCatalogRepositoryRefDiscoveryContextAcl;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge.RuntimeSurface;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.namespace.catalog.application.CurrentRepositoryReadAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationCoordinator;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryRefRestHandler;

/** Real SQLite, production RouterFunction, and real reftable/JGit harness for REQ-WEB-030. */
final class ReqWeb030AcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String REPOSITORY_READ = "REPOSITORY_READ";
    private static final String LIST_REPOSITORIES = "LIST_REPOSITORIES";
    private static final String READ_REPOSITORY = "READ_REPOSITORY";
    private static final String CREATE_REPOSITORY = "CREATE_REPOSITORY";
    private static final int THREAD_CAP = 2;
    private static final int QUEUE_CAP = 64;
    private static final UUID FIXED_PROBLEM_INSTANCE =
            UUID.fromString("00000000-0000-4000-8000-000000000030");
    private static final UUID CATALOG_CREATOR_ID =
            UUID.fromString("00000000-0000-4000-8000-000000000032");

    private final AtomicReference<String> currentPrincipal = new AtomicReference<>("alice");
    private final AtomicLong eventSequence = new AtomicLong();
    private final List<AclCall> aclCalls = new CopyOnWriteArrayList<>();
    private final List<GitCall> gitCalls = new CopyOnWriteArrayList<>();
    private final AtomicBoolean revokeAfterNextAllowedDecision = new AtomicBoolean();
    private final AtomicInteger hostedSubscriptions = new AtomicInteger();
    private final AtomicInteger hostedEmissions = new AtomicInteger();
    private final AtomicInteger hostedCompletions = new AtomicInteger();
    private final Map<String, String> objectIds = new LinkedHashMap<>();
    private final List<Exchange> problemExchanges = new ArrayList<>();

    private Path scenarioRoot;
    private Path hostedRoot;
    private Path catalogDatabase;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private GroupCatalogService catalog;
    private OnlineVanillaRepositoryReadyCreationCoordinator readyCreation;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private HostedRepositoryReadPort observedHostedReads;
    private CurrentRepositoryReadAuthorizationPort observedCurrentAcl;
    private StableRepositoryRefDiscoveryContextPort discoveryContext;
    private StableRepositoryRefDiscoveryAuthorizationPort stableAcl;
    private StableRepositoryRefDiscoveryUseCase discovery;
    private NamespaceCatalogRestHandler catalogHandler;
    private RepositoryRefRestHandler refHandler;
    private WebHandler combinedRoutes;
    private WebTestClient client;
    private WebTestClient anonymousClient;
    private URI publicOrigin;
    private UUID repositoryId;
    private NamespacePath repositoryPath;
    private GroupId parentGroupId;
    private String allowedPrincipal;
    private String advertisedTemplate;
    private URI followedUri;
    private Exchange mainResponse;
    private List<AclCall> mainAclCalls = List.of();
    private List<GitCall> mainGitCalls = List.of();
    private int mainSubscriptions;
    private int mainEmissions;
    private int mainCompletions;
    private Exchange revocationDenial;
    private List<AclCall> revocationAclCalls = List.of();
    private List<GitCall> revocationGitCalls = List.of();
    private GitFixture git;
    private Map<String, RefObservation> baselineRefs = Map.of();
    private Map<String, String> baselineGitFiles = Map.of();
    private CatalogFactSnapshot baselineCatalogFacts;

    void start() throws IOException {
        scenarioRoot = Path.of("target", "req-web-030", UUID.randomUUID().toString());
        Files.createDirectories(scenarioRoot);
        hostedRoot = scenarioRoot.resolve("hosted");
        catalogDatabase = scenarioRoot.resolve("catalog.sqlite");
        String jdbcUrl = "jdbc:sqlite:" + catalogDatabase;
        catalogStore = new SqliteNamespaceCatalogAdapter(
                jdbcUrl, THREAD_CAP, QUEUE_CAP);
        catalogStore.initialize().block();

        GroupCatalogAuthorizationPort capabilities = (principalId, groupId) -> {
            Set<String> current = new LinkedHashSet<>();
            current.add(LIST_REPOSITORIES);
            current.add(READ_REPOSITORY);
            if (CATALOG_CREATOR_ID.toString().equals(principalId)) {
                current.add(CREATE_REPOSITORY);
            }
            return Mono.just(Set.copyOf(current));
        };
        observedCurrentAcl = this::authorizeCurrentRead;
        catalog = new GroupCatalogService(
                catalogStore,
                catalogStore,
                capabilities,
                catalogStore,
                catalogStore,
                catalogStore,
                observedCurrentAcl,
                catalogStore);

        provisioning = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP);
        beginTransaction =
                new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                        jdbcUrl, THREAD_CAP, QUEUE_CAP);
        completionTransaction =
                new SqliteOnlineVanillaRepositoryCompletionTransaction(
                        jdbcUrl, THREAD_CAP, QUEUE_CAP);
        OnlineVanillaRepositoryCreationUseCase creation =
                new OnlineVanillaRepositoryCreationUseCase(
                        capabilities,
                        new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint(),
                        beginTransaction);
        OnlineVanillaRepositoryCompletionUseCase completion =
                new OnlineVanillaRepositoryCompletionUseCase(
                        capabilities,
                        completionTransaction,
                        new LocalHostedRepositoryReadinessAcl(provisioning),
                        completionTransaction);
        readyCreation = new OnlineVanillaRepositoryReadyCreationCoordinator(
                creation, completion);
        hostedReads = new LocalBareHostedRepositoryReadAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP);
        observedHostedReads = new ObservedHostedReadPort(hostedReads);
        discoveryContext = new GroupCatalogRepositoryRefDiscoveryContextAcl(catalog);
        stableAcl = new CurrentRepositoryRefDiscoveryAuthorizationAcl(observedCurrentAcl);
        discovery = new StableRepositoryRefDiscoveryUseCase(
                discoveryContext, stableAcl, observedHostedReads, (principal, id, namespace, refs) -> unexpectedRefPolicy());
    }

    void configurePublicOrigin(String origin) {
        publicOrigin = URI.create(origin);
        require(publicOrigin.isAbsolute() && publicOrigin.getHost() != null,
                "REQ-WEB-030 requires an absolute configured public origin");
        catalogHandler = new NamespaceCatalogRestHandler(
                publicOrigin, catalog, readyCreation);
        refHandler = new RepositoryRefRestHandler(
                publicOrigin,
                discovery,
                () -> FIXED_PROBLEM_INSTANCE);
        combinedRoutes = RouterFunctions.toWebHandler(
                catalogHandler.routes().and(refHandler.routes()));
        client = authenticatedClient(combinedRoutes);
        anonymousClient = WebTestClient.bindToWebHandler(combinedRoutes)
                .configureClient()
                .build();
    }

    void seedRepository(String route, String selectedRepositoryId, String canonicalPath) {
        require(route.equals(canonicalPath), "Canonical fixture route differs from canonicalPath");
        repositoryId = UUID.fromString(selectedRepositoryId);
        repositoryPath = path(canonicalPath);
        List<String> segments = repositoryPath.segments();
        require(segments.size() == 3, "Expected group/subgroup/repository fixture route");
        NamespacePath groupPath = new NamespacePath(List.copyOf(segments.subList(0, 2)));
        seedGroup(groupPath);
        RepositoryRow created = catalogStore.createRepository(new RepositoryRow(
                repositoryId,
                groupPath,
                segments.getLast(),
                repositoryPath)).block();
        require(created != null && repositoryId.equals(created.repositoryId()),
                "Real SQLite did not retain the stable repository identity");
        var provisioned = provisioning.provision(repositoryId).block();
        require(provisioned != null && repositoryId.equals(provisioned.repositoryId()),
                "Real hosted repository was not provisioned by stable UUID");
        git = new GitFixture(provisioning.repositoryDirectory(repositoryId));
        require(git.isReftable(), "Hosted fixture is not a real reftable repository");
    }

    void grantCurrentRead(String principal, String permission) {
        require(REPOSITORY_READ.equals(permission), "Unexpected Repository permission");
        allowedPrincipal = principal;
        grantDirectRead();
    }

    void requireDetailTemplate(String relation, String expectedTemplate) {
        currentPrincipal.set(allowedPrincipal);
        Exchange detail = exchange(client.get().uri(
                "/api/repositories/{repositoryId}", repositoryId));
        detail.requireStatus(200);
        Map<String, Object> links = map(detail.json().get("_links"), "detail _links");
        Map<String, Object> link = map(links.get(relation), relation);
        require(expectedTemplate.equals(link.get("href")),
                "Repository refs URI template differs: " + link.get("href"));
        require(Boolean.TRUE.equals(link.get("templated")),
                "Repository refs relation is not marked templated");
        require(expectedTemplate.endsWith("{?branchLimit,tagLimit}"),
                "Repository refs relation is not the required RFC 6570 query template");
        advertisedTemplate = expectedTemplate;
    }

    void requireUnauthorizedRepresentationOmission(String permission, String relation) {
        require(REPOSITORY_READ.equals(permission), "Unexpected omitted permission");

        currentPrincipal.set("ungranted-reader");
        Exchange listing = exchange(client.get().uri(
                "/api/groups/{groupId}/repositories", parentGroupId.value()));
        listing.requireStatus(200);
        require(!listing.body().contains(relation),
                "A legacy listing advertised repository refs without current stable-ID read");

        currentPrincipal.set(CATALOG_CREATOR_ID.toString());
        Exchange creation = exchange(client.post()
                .uri("/api/groups/{groupId}/repositories", parentGroupId.value())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "catalog-only")));
        creation.requireStatus(201);
        require(!creation.body().contains(relation),
                "An authoritative create response advertised repository refs without current read");
        Map<String, Object> creationLinks = map(
                creation.json().get("_links"), "create response _links");
        require(creationLinks.keySet().equals(Set.of("self")),
                "READY creation must expose only its stable self link");

        currentPrincipal.set(allowedPrincipal);
    }

    void declareObjectLabels(
            String develop,
            String feature,
            String lightweight,
            String annotated,
            String peeled) {
        require(List.of("D", "F", "L", "T", "P").equals(
                        List.of(develop, feature, lightweight, annotated, peeled)),
                "The fixed object labels changed");
    }

    void seedBranches(
            String head,
            String defaultRef,
            String defaultLabel,
            String featureRef,
            String featureLabel) {
        require(Constants.HEAD.equals(head), "The symbolic HEAD name changed");
        objectIds.put(defaultLabel, git.createCommit(defaultLabel));
        objectIds.put(featureLabel, git.createCommit(featureLabel));
        objectIds.put("M", git.createCommit("M"));
        git.setRef(defaultRef, defaultLabel);
        git.setRef(featureRef, featureLabel);
        git.setRef("refs/heads/main", "M");
        git.linkHead(defaultRef);
        RefObservation symbolicHead = git.refs().get(Constants.HEAD);
        require(symbolicHead != null && defaultRef.equals(symbolicHead.symbolicTarget()),
                "Real symbolic HEAD does not target the born develop branch");
    }

    void seedLightweightTag(String ref, String label) {
        objectIds.put(label, git.createCommit(label));
        git.setRef(ref, label);
        require(objectIds.get(label).equals(git.refs().get(ref).objectId()),
                "Lightweight tag does not directly resolve to its commit");
    }

    void seedAnnotatedTag(String ref, String tagLabel, String peeledLabel) {
        objectIds.put(peeledLabel, git.createCommit(peeledLabel));
        objectIds.put(tagLabel, git.createAnnotatedTag(
                ref, tagLabel, peeledLabel, shortTagName(ref)));
        RefObservation annotated = git.refs().get(ref);
        require(annotated != null && objectIds.get(tagLabel).equals(annotated.objectId()),
                "Annotated tag does not directly target the tag object");
        captureBaseline();
    }

    void followAdvertisedTemplate(String principal, int branchLimit, int tagLimit) {
        require(allowedPrincipal.equals(principal), "Unexpected template follower");
        require(advertisedTemplate != null, "No advertised repository-refs template was read");
        followedUri = expand(advertisedTemplate, branchLimit, tagLimit);
        resetObservations();
        currentPrincipal.set(principal);
        mainResponse = exchange(client.get().uri(followedUri));
        mainAclCalls = List.copyOf(aclCalls);
        mainGitCalls = List.copyOf(gitCalls);
        mainSubscriptions = hostedSubscriptions.get();
        mainEmissions = hostedEmissions.get();
        mainCompletions = hostedCompletions.get();
    }

    void requireProductionDelegation() {
        long directUseCaseDelegates = java.util.Arrays.stream(
                        RepositoryRefRestHandler.class.getDeclaredFields())
                .filter(field -> StableRepositoryRefDiscoveryUseCase.class
                        .isAssignableFrom(field.getType()))
                .count();
        boolean hasCatalogCollaborator = java.util.Arrays.stream(
                        RepositoryRefRestHandler.class.getDeclaredFields())
                .anyMatch(field -> GroupCatalogService.class
                        .isAssignableFrom(field.getType()));
        require(directUseCaseDelegates == 1 && !hasCatalogCollaborator,
                "Repository refs handler is not extract -> one use-case delegate -> response");
        require(mainResponse != null, "No reference-discovery response was captured");
        mainResponse.requireStatus(200);
        require(mainGitCalls.size() == 1,
                "The production route did not invoke hosted Git exactly once");
        GitCall call = mainGitCalls.getFirst();
        require(repositoryId.equals(call.repositoryId())
                        && call.branchLimit() == 2
                        && call.tagLimit() == 2,
                "Only UUID and the two bounded windows may cross hosted Git");
        require(hostedReads.getClass() == LocalBareHostedRepositoryReadAdapter.class,
                "Reference success did not delegate to the real JGit-backed adapter");
        require(git.isReftable(), "Reference success fixture ceased to use reftable");
        requireSecurityAdmissionUsesProductionChain();
    }

    void requireFreshStableAuthorizationBeforeGit(String principal, String permission) {
        require(REPOSITORY_READ.equals(permission), "Unexpected current permission");
        require(mainAclCalls.size() == 2,
                "Repository detail and stable-ID discovery must each authorize once");
        for (AclCall call : mainAclCalls) {
            require(principal.equals(call.principalId())
                            && repositoryId.equals(call.repositoryId().value())
                            && call.allowed(),
                    "Fresh ACL input/decision was not principal plus stable RepositoryId");
        }
        require(mainGitCalls.size() == 1
                        && mainAclCalls.getFirst().sequence() + 1
                                == mainAclCalls.getLast().sequence()
                        && mainAclCalls.getLast().sequence() + 1
                                == mainGitCalls.getFirst().sequence(),
                "The separate fresh stable-ID ACL did not immediately precede Git");
        try {
            var contextMethod = StableRepositoryRefDiscoveryContextPort.class.getMethod(
                    "resolveAuthorizedContext", String.class, UUID.class);
            require(List.of(contextMethod.getParameterTypes())
                            .equals(List.of(String.class, UUID.class)),
                    "Catalog context protocol accepts more than principal plus UUID");
            List<String> contextComponents = java.util.Arrays.stream(
                            StableRepositoryRefDiscoveryContextPort.RepositoryContext.class
                                    .getRecordComponents())
                    .map(java.lang.reflect.RecordComponent::getName)
                    .toList();
            require(contextComponents.equals(List.of("repositoryId", "canonicalPath")),
                    "Catalog context exposes route, grant, provenance, or unrelated projection");

            var authorizationMethod = StableRepositoryRefDiscoveryAuthorizationPort.class.getMethod(
                    "authorize", String.class, UUID.class);
            require(List.of(authorizationMethod.getParameterTypes())
                            .equals(List.of(String.class, UUID.class)),
                    "Stable-ID authorization protocol accepts more than principal plus UUID");
        } catch (NoSuchMethodException failure) {
            throw new AssertionError("Stable-ID context or authorization protocol is absent", failure);
        }
    }

    void requireSuccess(int status, String mediaType) {
        mainResponse.requireStatus(status);
        mainResponse.requireMediaType(mediaType);
    }

    void requireIdentity(String selectedRepositoryId, String canonicalPath) {
        Map<String, Object> body = mainResponse.json();
        require(selectedRepositoryId.equals(body.get("repositoryId")),
                "HAL repositoryId differs");
        require(canonicalPath.equals(body.get("canonicalPath")),
                "HAL canonicalPath differs");
    }

    void requireDefaultBranch(DataTable expected) {
        List<Map<String, String>> rows = expected.asMaps(String.class, String.class);
        require(rows.size() == 1, "Expected exactly one born default branch");
        Map<String, String> row = rows.getFirst();
        Map<String, Object> actual = map(
                mainResponse.json().get("defaultBranch"), "defaultBranch");
        require(row.get("full ref name").equals(actual.get("fullRefName")),
                "Default full ref name differs");
        require(row.get("short name").equals(actual.get("shortName")),
                "Default short name differs");
        require(objectId(row.get("full commit OID")).equals(actual.get("fullCommitOid")),
                "Default full commit OID differs");
    }

    void requireActualSymbolicDefault(String head, String hardcodedRef) {
        require(Constants.HEAD.equals(head), "Unexpected symbolic default source");
        RefObservation actualHead = git.refs().get(Constants.HEAD);
        Map<String, Object> defaultBranch = map(
                mainResponse.json().get("defaultBranch"), "defaultBranch");
        require(actualHead != null
                        && actualHead.symbolicTarget().equals(defaultBranch.get("fullRefName")),
                "Default branch was not discovered from actual symbolic HEAD");
        require(!hardcodedRef.equals(defaultBranch.get("fullRefName")),
                "Default branch was hardcoded to main");
    }

    void requireBoundedPage(
            String page,
            int limit,
            boolean hasMore,
            DataTable expected) {
        Map<String, Object> actualPage = map(mainResponse.json().get(page), page);
        require(number(actualPage.get("limit")) == limit,
                page + " limit differs");
        require(Boolean.valueOf(hasMore).equals(actualPage.get("hasMore")),
                page + " hasMore differs");
        List<Map<String, Object>> items = maps(actualPage.get("items"), page + " items");
        List<Map<String, String>> expectedRows = expected.asMaps(String.class, String.class);
        require(items.size() == expectedRows.size(), page + " item cardinality differs");
        for (int index = 0; index < expectedRows.size(); index++) {
            if ("branches".equals(page)) {
                requireBranchRow(expectedRows.get(index), items.get(index));
            } else if ("tags".equals(page)) {
                requireTagRow(expectedRows.get(index), items.get(index));
            } else {
                throw new AssertionError("Unexpected bounded page " + page);
            }
        }
        List<String> fullRefs = items.stream()
                .map(item -> (String) item.get("fullRefName"))
                .toList();
        List<String> sorted = fullRefs.stream().sorted().toList();
        require(fullRefs.equals(sorted), page + " is not full-ref ascending");
    }

    void requireFullObjectIds() {
        Set<String> expected = Set.of(
                objectId("D"), objectId("F"), objectId("L"), objectId("T"), objectId("P"));
        Set<String> returned = new LinkedHashSet<>();
        collectOidValues(mainResponse.json(), returned);
        require(returned.equals(expected),
                "Returned object IDs differ from the exact fixture IDs: " + returned);
        require(returned.stream().allMatch(value -> value.matches("[0-9a-f]{40}")),
                "A returned object ID is abbreviated or noncanonical");
    }

    void requireNoTotals() {
        Map<String, Object> body = mainResponse.json();
        require(body.keySet().equals(Set.of(
                        "repositoryId",
                        "canonicalPath",
                        "defaultBranch",
                        "branches",
                        "tags",
                        "_links")),
                "HAL document exposes an unexpected top-level field");
        for (String pageName : List.of("branches", "tags")) {
            Map<String, Object> page = map(body.get(pageName), pageName);
            require(page.keySet().equals(Set.of("limit", "hasMore", "items")),
                    pageName + " page exposes a total or unexpected field");
        }
        require(noCountKey(body), "A branch, tag, or ref total/count escaped");
    }

    void requireLinks(
            String linksMember,
            String self,
            String codeTree,
            String commits,
            String repositoryDetail) {
        require("_links".equals(linksMember), "Unexpected HAL links member");
        Map<String, Object> links = map(mainResponse.json().get(linksMember), linksMember);
        Set<String> expectedRelations = Set.of(self, codeTree, commits, repositoryDetail);
        require(links.keySet().equals(expectedRelations),
                "Repository refs HAL relations differ: " + links.keySet());
        for (String relation : expectedRelations) {
            Map<String, Object> link = map(links.get(relation), relation);
            require(Boolean.FALSE.equals(link.get("templated")),
                    "A concrete response relation was unexpectedly templated");
            URI href = URI.create((String) link.get("href"));
            require(publicOrigin.getScheme().equals(href.getScheme())
                            && publicOrigin.getAuthority().equals(href.getAuthority()),
                    relation + " does not use the configured public origin");
            require(href.toASCIIString().contains(repositoryId.toString()),
                    relation + " does not retain the stable RepositoryId");
        }
        require(followedUri.equals(URI.create((String) map(links.get(self), self).get("href"))),
                "Self did not preserve the followed concrete window URI");
    }

    void requireRevocationDenialWithoutGit() {
        int gitCallsBefore = gitCalls.size();
        resetObservations();
        revokeAfterNextAllowedDecision.set(true);
        currentPrincipal.set(allowedPrincipal);
        revocationDenial = exchange(client.get().uri(followedUri));
        revocationAclCalls = List.copyOf(aclCalls);
        revocationGitCalls = List.copyOf(gitCalls);

        revocationDenial.requireStatus(404);
        revocationDenial.requireMediaType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        require(revocationAclCalls.size() == 2
                        && revocationAclCalls.getFirst().allowed()
                        && !revocationAclCalls.getLast().allowed(),
                "Revocation was not observed between detail ACL and fresh stable-ID ACL");
        require(revocationGitCalls.isEmpty() && gitCallsBefore >= 0,
                "A denied fresh stable-ID ACL still accessed Git");
        require(catalogStore.findCurrentRepositoryPermission(
                        allowedPrincipal,
                        repositoryId,
                        RepositoryPermission.REPOSITORY_READ)
                .block() == null,
                "The committed revocation fixture did not remove current authorization");
        grantDirectRead();
    }

    void requireSingleReactiveResponse() {
        require(mainSubscriptions == 1,
                "Hosted reference discovery did not have exactly one subscription");
        require(mainEmissions == 1 && mainCompletions == 1,
                "One hosted Mono did not emit and complete exactly once");
        require(mainResponse != null && !mainResponse.body().isEmpty(),
                "The combined response did not emit exactly one body");
    }

    void requireNoMutation() {
        require(baselineRefs.equals(git.refs()),
                "Reference discovery changed a ref, target, or update index");
        require(baselineGitFiles.equals(git.physicalSnapshot()),
                "Reference discovery changed a hosted Git object or reftable file");
        require(Objects.equals(baselineCatalogFacts, catalogFacts()),
                "Reference discovery changed catalog or authorization facts");
    }

    void requireSafeFailureMatrix(String mediaType) {
        require(MediaType.APPLICATION_PROBLEM_JSON_VALUE.equals(mediaType),
                "Unexpected required problem media type");
        problemExchanges.clear();

        Exchange authentication = exchange(anonymousClient.get().uri(followedUri));
        requireProblem(authentication, 401,
                "urn:magrathea-git:problem:authentication-failed", mediaType);
        problemExchanges.add(authentication);

        require(revocationDenial != null, "No fresh-authorization denial was captured");
        requireProblem(revocationDenial, 404,
                "urn:magrathea-git:problem:resource-not-found", mediaType);
        problemExchanges.add(revocationDenial);

        URI base = templateBase();
        for (URI invalid : List.of(
                UriComponentsBuilder.fromUri(base)
                        .queryParam("tagLimit", 2).build().toUri(),
                expandRaw(base, "branchLimit=0&tagLimit=2"),
                expandRaw(base, "branchLimit=01&tagLimit=2"),
                expandRaw(base, "branchLimit=%2B1&tagLimit=2"),
                expandRaw(base, "branchLimit=2&branchLimit=3&tagLimit=2"),
                expandRaw(base, "branchLimit=2&tagLimit=2147483648"))) {
            Exchange validation = exchangeAs(allowedPrincipal, invalid, combinedRoutes);
            requireProblem(validation, 400,
                    "urn:magrathea-git:problem:invalid-request-shape", mediaType);
            problemExchanges.add(validation);
        }

        Exchange requestLimit = exchangeAs(
                allowedPrincipal, expand(advertisedTemplate, 65, 2), combinedRoutes);
        requireProblem(requestLimit, 422,
                "urn:magrathea-git:problem:reference-window-limit-exceeded", mediaType);
        problemExchanges.add(requestLimit);

        requireTypedFailure(
                RepositoryBrowsingException.Reason.REF_LIMIT_EXCEEDED,
                422,
                "urn:magrathea-git:problem:repository-ref-limit-exceeded",
                mediaType);
        requireTypedFailure(
                RepositoryBrowsingException.Reason.TAG_PEEL_DEPTH_EXCEEDED,
                422,
                "urn:magrathea-git:problem:tag-peel-depth-exceeded",
                mediaType);
        requireTypedFailure(
                RepositoryBrowsingException.Reason.TAG_OBJECT_TOO_LARGE,
                422,
                "urn:magrathea-git:problem:tag-object-too-large",
                mediaType);
        requireTypedFailure(
                RepositoryBrowsingException.Reason.REF_STATE_CHANGED,
                409,
                "urn:magrathea-git:problem:concurrent-change",
                mediaType);
        requireTypedFailure(
                RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE,
                503,
                "urn:magrathea-git:problem:storage-unavailable",
                mediaType);

        Exchange identityMismatch = identityMismatchExchange();
        requireProblem(identityMismatch, 500,
                "urn:magrathea-git:problem:internal-error", mediaType);
        problemExchanges.add(identityMismatch);

        Exchange unexpected = failureExchange(new IllegalStateException(
                "raw org.eclipse.jgit failure at " + scenarioRoot.resolve("private.git")));
        requireProblem(unexpected, 500,
                "urn:magrathea-git:problem:internal-error", mediaType);
        problemExchanges.add(unexpected);

        for (Exchange problem : problemExchanges) {
            require(problem.json().keySet().equals(Set.of(
                            "type", "title", "status", "detail", "instance")),
                    "Problem response shape is unstable or contains a partial page");
            String lower = problem.body().toLowerCase(Locale.ROOT);
            require(!lower.contains("branches")
                            && !lower.contains("tags")
                            && !lower.contains("target/")
                            && !lower.contains("private.git")
                            && !lower.contains("org.eclipse.jgit")
                            && !lower.contains("repositorybrowsingexception")
                            && !lower.contains("stacktrace"),
                    "A problem response leaked a partial page or implementation detail: "
                            + problem.body());
        }
    }

    void requireNoRawJgitTypes() {
        List<Exchange> representations = new ArrayList<>(problemExchanges);
        representations.add(mainResponse);
        for (Exchange representation : representations) {
            String lower = representation.body().toLowerCase(Locale.ROOT);
            for (String forbidden : List.of(
                    "org.eclipse.jgit",
                    "revcommit",
                    "objectid",
                    "refdatabase",
                    "repository@",
                    "autocloseable")) {
                require(!lower.contains(forbidden),
                        "A raw JGit type/resource escaped: " + forbidden);
            }
        }
    }

    void requireOutOfScopeBoundaries() {
        Map<String, Object> links = map(mainResponse.json().get("_links"), "_links");
        String body = mainResponse.body().toLowerCase(Locale.ROOT);
        require(links.keySet().stream().noneMatch(relation ->
                        relation.contains("create")
                                || relation.contains("update")
                                || relation.contains("delete")),
                "The read response advertised a ref mutation");
        require(!body.contains("selector") && !body.contains("branch ui")
                        && !body.contains("tag ui"),
                "The backend response fabricated selector UI");

        URI concrete = followedUri;
        for (HttpMethod method : List.of(
                HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)) {
            var request = MockServerHttpRequest.method(method, concrete).build();
            var exchange = MockServerWebExchange.from(request);
            ServerRequest serverRequest = ServerRequest.create(
                    exchange, HandlerStrategies.withDefaults().messageReaders());
            var unexpected = refHandler.routes().route(serverRequest).block();
            require(unexpected == null,
                    method + " unexpectedly mapped to the repository refs route");
        }
        require(baselineRefs.equals(git.refs()),
                "Out-of-scope checks changed a repository ref");
    }

    private Mono<RepositoryReadDecision> authorizeCurrentRead(
            String principalId, RepositoryId selectedRepositoryId) {
        return Mono.defer(() -> {
            long sequence = eventSequence.incrementAndGet();
            return catalogStore.authorizeRepositoryRead(principalId, selectedRepositoryId)
                    .doOnNext(decision -> {
                        boolean allowed = decision instanceof RepositoryReadDecision.Allowed;
                        aclCalls.add(new AclCall(
                                sequence, principalId, selectedRepositoryId, allowed));
                        if (allowed && revokeAfterNextAllowedDecision.compareAndSet(true, false)) {
                            revokeDirectRead();
                        }
                    });
        });
    }

    private void requireSecurityAdmissionUsesProductionChain() {
        ReactiveAuthenticationManager fixtureAuthentication = authentication -> Mono.just(
                UsernamePasswordAuthenticationToken.authenticated(
                        allowedPrincipal,
                        "fixture",
                        List.of()));
        RuntimeSurface surface = ReqWeb020SecurityBridge.local(fixtureAuthentication);
        WebFilterChainProxy security = new WebFilterChainProxy(surface.security());
        WebHandler routed = RouterFunctions.toWebHandler(refHandler.routes());
        WebHandler securedRouted = exchange -> security.filter(exchange, routed::handle);
        WebTestClient secureClient = WebTestClient.bindToWebHandler(securedRouted)
                .configureClient()
                .build();
        Exchange anonymous = exchange(secureClient.get().uri(followedUri));
        anonymous.requireStatus(401);
        Exchange admitted = exchange(secureClient.get()
                .uri(followedUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer fixture-token"));
        admitted.requireStatus(200);
        admitted.requireMediaType(MediaType.parseMediaType("application/hal+json").toString());
    }

    private void requireTypedFailure(
            RepositoryBrowsingException.Reason reason,
            int status,
            String type,
            String mediaType) {
        Exchange failure = failureExchange(new RepositoryBrowsingException(
                reason,
                "raw " + reason + " from org.eclipse.jgit at "
                        + scenarioRoot.resolve("private.git")));
        requireProblem(failure, status, type, mediaType);
        problemExchanges.add(failure);
    }

    private static Mono<works.magrathea.git.git.repository.application.RefProtectionPort.RefPolicy> unexpectedRefPolicy() {
        return Mono.error(new AssertionError("Combined ref discovery queried ref protection"));
    }

    private Exchange identityMismatchExchange() {
        int authorizationCallsBefore = aclCalls.size();
        int gitCallsBefore = gitCalls.size();
        StableRepositoryRefDiscoveryContextPort mismatchedContext =
                (principalId, selectedRepositoryId) -> Mono.just(
                        new StableRepositoryRefDiscoveryContextPort.RepositoryContext(
                                UUID.fromString("00000000-0000-4000-8000-000000000031"),
                                "mismatched/context"));
        StableRepositoryRefDiscoveryUseCase mismatchedUseCase =
                new StableRepositoryRefDiscoveryUseCase(
                        mismatchedContext, stableAcl, observedHostedReads, (principal, id, namespace, refs) -> unexpectedRefPolicy());
        RepositoryRefRestHandler mismatchedHandler = new RepositoryRefRestHandler(
                publicOrigin,
                mismatchedUseCase,
                () -> FIXED_PROBLEM_INSTANCE);
        Exchange response = exchangeAs(
                allowedPrincipal,
                followedUri,
                RouterFunctions.toWebHandler(mismatchedHandler.routes()));
        require(aclCalls.size() == authorizationCallsBefore,
                "A mismatched catalog UUID reached the separate stable-ID ACL");
        require(gitCalls.size() == gitCallsBefore,
                "A mismatched catalog UUID reached hosted Git");
        return response;
    }

    private Exchange failureExchange(Throwable failure) {
        HostedRepositoryReadPort failingHosted = new HostedRepositoryReadPort() {
            @Override
            public Mono<GitRepositoryStatistics> statistics(UUID id) {
                return hostedReads.statistics(id);
            }
            @Override
            public Mono<GitSourceInventory> defaultBranchSource(UUID id) {
                return hostedReads.defaultBranchSource(id);
            }

            public Mono<BranchFeed> branchFeed(UUID id, String ref) {
                return hostedReads.branchFeed(id, ref);
            }

            @Override
            public Mono<CommitSearchPage> searchCommits(UUID id, CommitSearchQuery query) {
                return hostedReads.searchCommits(id, query);
            }

            @Override
            public Mono<FileBlame> blame(UUID id, BlameQuery query) {
                return hostedReads.blame(id, query);
            }

            @Override
            public Mono<FileHistoryPage> fileHistory(UUID id, FileHistoryQuery query) {
                return hostedReads.fileHistory(id, query);
            }

            @Override
            public Mono<RevisionComparison> compare(UUID id, String base, String head, ComparisonMethod method,
                    ComparisonCommitPage commitPage, ComparisonFilePage filePage, boolean detectCopies, Optional<ComparisonPath> path) {
                return hostedReads.compare(id, base, head, method, commitPage, filePage, detectCopies, path);
            }

            @Override
            public Mono<CommitDetail> inspectCommit(UUID id, String commit, Optional<String> parent) {
                return hostedReads.inspectCommit(id, commit, parent);
            }

            @Override
            public Mono<TreeSnapshot> browseTreeAtCommit(UUID id, String commit, String path, int limit) {
                return hostedReads.browseTreeAtCommit(id, commit, path, limit);
            }

            @Override
            public Mono<HistorySnapshot> browseHistoryAtCommit(UUID id, String commit, int limit) {
                return hostedReads.browseHistoryAtCommit(id, commit, limit);
            }

            @Override
            public Mono<TreeSnapshot> browseTree(
                    UUID selectedRepositoryId, String treePath, int entryLimit) {
                return hostedReads.browseTree(selectedRepositoryId, treePath, entryLimit);
            }

            @Override
            public Mono<FileSnapshot> openFileAtCommit(
                    UUID selectedRepositoryId,
                    String commitId,
                    String path,
                    int maximumBlobBytes) {
                return hostedReads.openFileAtCommit(
                        selectedRepositoryId, commitId, path, maximumBlobBytes);
            }

            @Override
            public Mono<HistorySnapshot> browseHistory(
                    UUID selectedRepositoryId, String exactRef, int commitLimit) {
                return hostedReads.browseHistory(selectedRepositoryId, exactRef, commitLimit);
            }

            @Override
            public Mono<HistorySnapshot> browseDefaultHistory(UUID selectedRepositoryId, int commitLimit) {
                return hostedReads.browseDefaultHistory(selectedRepositoryId, commitLimit);
            }

            @Override
            public Mono<RepositoryRefPage> discoverRefs(
                    UUID selectedRepositoryId, int branchLimit, int tagLimit, java.util.Optional<String> nameContains,
                    java.util.Optional<RefSearchCursor> continuation, boolean branchesOnly) {
                return Mono.defer(() -> Mono.error(failure));
            }

            @Override
            public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, java.util.Optional<String> term,
                    java.util.Optional<RefSearchCursor> continuation) {
                return Mono.defer(() -> Mono.error(failure));
            }
        };
        StableRepositoryRefDiscoveryUseCase failingUseCase =
                new StableRepositoryRefDiscoveryUseCase(
                        discoveryContext, stableAcl, failingHosted, (principal, id, namespace, refs) -> unexpectedRefPolicy());
        RepositoryRefRestHandler failingHandler = new RepositoryRefRestHandler(
                publicOrigin,
                failingUseCase,
                () -> FIXED_PROBLEM_INSTANCE);
        WebHandler routes = RouterFunctions.toWebHandler(failingHandler.routes());
        return exchangeAs(allowedPrincipal, followedUri, routes);
    }

    private static void requireProblem(
            Exchange exchange, int status, String type, String mediaType) {
        exchange.requireStatus(status);
        exchange.requireMediaType(mediaType);
        require(type.equals(exchange.json().get("type")),
                "Problem type differs: " + exchange.body());
        require(number(exchange.json().get("status")) == status,
                "Problem body status differs");
    }

    private void requireBranchRow(
            Map<String, String> expected, Map<String, Object> actual) {
        require(expected.get("full ref name").equals(actual.get("fullRefName")),
                "Branch full ref differs");
        require(expected.get("short name").equals(actual.get("shortName")),
                "Branch short name differs");
        require(objectId(expected.get("full commit OID")).equals(actual.get("fullCommitOid")),
                "Branch full commit OID differs");
        require(Boolean.valueOf(expected.get("default")).equals(actual.get("default")),
                "Branch default marker differs");
    }

    private void requireTagRow(
            Map<String, String> expected, Map<String, Object> actual) {
        require(expected.get("full ref name").equals(actual.get("fullRefName")),
                "Tag full ref differs");
        require(expected.get("short name").equals(actual.get("shortName")),
                "Tag short name differs");
        require(expected.get("form").equals(actual.get("form")), "Tag form differs");
        require(objectId(expected.get("full direct OID")).equals(actual.get("fullDirectOid")),
                "Tag direct OID differs");
        require(objectId(expected.get("full peeled OID")).equals(actual.get("fullPeeledOid")),
                "Tag peeled OID differs");
        require(expected.get("peeled type").equals(actual.get("peeledType")),
                "Tag peeled type differs");
    }

    private void captureBaseline() {
        baselineRefs = git.refs();
        baselineGitFiles = git.physicalSnapshot();
        baselineCatalogFacts = catalogFacts();
    }

    private CatalogFactSnapshot catalogFacts() {
        RepositoryRow row = catalogStore.findRepositoryByCanonicalPath(repositoryPath).block();
        CurrentRepositoryPermissionGrantRow grant = catalogStore
                .findCurrentRepositoryPermission(
                        allowedPrincipal,
                        repositoryId,
                        RepositoryPermission.REPOSITORY_READ)
                .block();
        try (Connection connection = connection();
                PreparedStatement repositories = connection.prepareStatement(
                        "SELECT COUNT(*) FROM catalog_repository");
                PreparedStatement grants = connection.prepareStatement(
                        "SELECT COUNT(*) FROM current_repository_permission_grant")) {
            return new CatalogFactSnapshot(
                    row,
                    grant,
                    scalar(repositories),
                    scalar(grants));
        } catch (SQLException failure) {
            throw new AssertionError("Cannot capture catalog facts", failure);
        }
    }

    private static int scalar(PreparedStatement statement) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            require(result.next(), "Count query returned no row");
            return result.getInt(1);
        }
    }

    private void grantDirectRead() {
        if (catalogStore.findCurrentRepositoryPermission(
                        allowedPrincipal,
                        repositoryId,
                        RepositoryPermission.REPOSITORY_READ)
                .block() == null) {
            catalogStore.saveCurrentRepositoryPermissionGrant(
                    new CurrentRepositoryPermissionGrantRow(
                            allowedPrincipal,
                            repositoryId,
                            RepositoryPermission.REPOSITORY_READ))
                    .block();
        }
    }

    private void revokeDirectRead() {
        try (Connection connection = connection();
                PreparedStatement statement = connection.prepareStatement("""
                        DELETE FROM current_repository_permission_grant
                        WHERE principal_id = ?
                          AND repository_id = ?
                          AND permission = 'REPOSITORY_READ'
                        """)) {
            statement.setString(1, allowedPrincipal);
            statement.setString(2, repositoryId.toString());
            require(statement.executeUpdate() == 1,
                    "Committed revocation did not remove exactly one direct grant");
        } catch (SQLException failure) {
            throw new AssertionError("Cannot commit the revocation fixture", failure);
        }
    }

    private Connection connection() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + catalogDatabase);
        try (PreparedStatement pragma = connection.prepareStatement("PRAGMA foreign_keys = ON")) {
            pragma.execute();
        }
        return connection;
    }

    private void seedGroup(NamespacePath groupPath) {
        List<String> prefix = new ArrayList<>();
        GroupId currentParent = null;
        for (int index = 0; index < groupPath.segments().size(); index++) {
            prefix.add(groupPath.segments().get(index));
            NamespacePath current = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = index == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, index)));
            catalogStore.createGroup(new GroupRow(current, parent)).block();
            GroupId groupId = GroupId.of(UUID.randomUUID());
            if (index == 0) {
                Group root = Group.admitRoot(groupId, GroupSlug.of(prefix.getFirst()));
                catalogStore.createRootGroup(new NamespaceGroupRow(
                        root.id(), root.slug(), root.scope(), root.route())).block();
            } else {
                Group subgroup = Group.admitSubgroup(
                        groupId,
                        GroupSlug.of(prefix.getLast()),
                        SubgroupScope.of(currentParent),
                        prefix.subList(0, index));
                catalogStore.createSubgroup(new NamespaceGroupRow(
                        subgroup.id(), subgroup.slug(), subgroup.scope(), subgroup.route())).block();
            }
            currentParent = groupId;
        }
        parentGroupId = currentParent;
    }

    private void resetObservations() {
        eventSequence.set(0);
        aclCalls.clear();
        gitCalls.clear();
        hostedSubscriptions.set(0);
        hostedEmissions.set(0);
        hostedCompletions.set(0);
        revokeAfterNextAllowedDecision.set(false);
    }

    private WebTestClient authenticatedClient(WebHandler routes) {
        WebHandler authenticated = exchange -> routes.handle(exchange.mutate()
                .principal(Mono.just((Principal) currentPrincipal::get))
                .build());
        return WebTestClient.bindToWebHandler(authenticated)
                .configureClient()
                .build();
    }

    private Exchange exchangeAs(String principal, URI uri, WebHandler routes) {
        currentPrincipal.set(principal);
        return exchange(authenticatedClient(routes).get().uri(uri));
    }

    private static Exchange exchange(WebTestClient.RequestHeadersSpec<?> request) {
        EntityExchangeResult<byte[]> result = request.exchange().expectBody().returnResult();
        String body = new String(
                java.util.Optional.ofNullable(result.getResponseBody())
                        .orElseGet(() -> new byte[0]),
                StandardCharsets.UTF_8);
        MediaType contentType = result.getResponseHeaders().getContentType();
        Map<String, Object> json = Map.of();
        if (contentType != null && contentType.toString().contains("json") && !body.isEmpty()) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = JSON.readValue(body, Map.class);
                json = parsed;
            } catch (Exception failure) {
                throw new AssertionError("Response is not JSON: " + body, failure);
            }
        }
        return new Exchange(
                result.getStatus().value(),
                contentType == null ? null : contentType.toString(),
                body,
                json);
    }

    private URI templateBase() {
        require(advertisedTemplate != null, "No advertised template exists");
        return URI.create(advertisedTemplate.substring(
                0, advertisedTemplate.indexOf("{?branchLimit,tagLimit}")));
    }

    private static URI expand(String template, int branchLimit, int tagLimit) {
        String expression = "{?branchLimit,tagLimit}";
        require(template.endsWith(expression), "Unsupported advertised URI template");
        URI base = URI.create(template.substring(0, template.length() - expression.length()));
        return UriComponentsBuilder.fromUri(base)
                .queryParam("branchLimit", branchLimit)
                .queryParam("tagLimit", tagLimit)
                .build()
                .toUri();
    }

    private static URI expandRaw(URI base, String rawQuery) {
        try {
            return new URI(
                    base.getScheme(),
                    base.getAuthority(),
                    base.getPath(),
                    rawQuery,
                    null);
        } catch (java.net.URISyntaxException failure) {
            throw new AssertionError("Cannot build bounded invalid-query fixture", failure);
        }
    }

    private String objectId(String label) {
        String value = objectIds.get(label);
        if (value == null) {
            throw new AssertionError("No Git object is labelled " + label);
        }
        return value;
    }

    private static String shortTagName(String exactRef) {
        String prefix = Constants.R_TAGS;
        require(exactRef.startsWith(prefix) && exactRef.length() > prefix.length(),
                "Tag ref is not under refs/tags/");
        return exactRef.substring(prefix.length());
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(List.of(canonicalPath.split("/"))));
    }

    private static int number(Object value) {
        if (!(value instanceof Number number)) {
            throw new AssertionError("Expected a numeric JSON value but got " + value);
        }
        return number.intValue();
    }

    private static Map<String, Object> map(Object value, String label) {
        if (!(value instanceof Map<?, ?> raw)) {
            throw new AssertionError(label + " is absent or not an object");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> typed = (Map<String, Object>) raw;
        return typed;
    }

    private static List<Map<String, Object>> maps(Object value, String label) {
        if (!(value instanceof List<?> raw)) {
            throw new AssertionError(label + " is absent or not an array");
        }
        List<Map<String, Object>> typed = new ArrayList<>();
        for (Object item : raw) {
            typed.add(map(item, label + " item"));
        }
        return List.copyOf(typed);
    }

    private static void collectOidValues(Object value, Set<String> sink) {
        if (value instanceof Map<?, ?> object) {
            for (Map.Entry<?, ?> entry : object.entrySet()) {
                if (entry.getKey() instanceof String key
                        && key.toLowerCase(Locale.ROOT).endsWith("oid")
                        && entry.getValue() instanceof String oid) {
                    sink.add(oid);
                }
                collectOidValues(entry.getValue(), sink);
            }
        } else if (value instanceof List<?> list) {
            list.forEach(item -> collectOidValues(item, sink));
        }
    }

    private static boolean noCountKey(Object value) {
        if (value instanceof Map<?, ?> object) {
            for (Map.Entry<?, ?> entry : object.entrySet()) {
                if (entry.getKey() instanceof String key) {
                    String lower = key.toLowerCase(Locale.ROOT);
                    if (lower.contains("total") || lower.endsWith("count")) {
                        return false;
                    }
                }
                if (!noCountKey(entry.getValue())) {
                    return false;
                }
            }
        } else if (value instanceof List<?> list) {
            for (Object item : list) {
                if (!noCountKey(item)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws IOException {
        RuntimeException failure = null;
        for (AutoCloseable closeable : List.of(
                completionTransaction,
                beginTransaction,
                hostedReads,
                provisioning,
                catalogStore)) {
            if (closeable == null) {
                continue;
            }
            try {
                closeable.close();
            } catch (Exception closeFailure) {
                if (failure == null) {
                    failure = new IllegalStateException("Could not close REQ-WEB-030 fixture");
                }
                failure.addSuppressed(closeFailure);
            }
        }
        if (scenarioRoot != null && Files.exists(scenarioRoot)) {
            try (var paths = Files.walk(scenarioRoot)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException deleteFailure) {
                        throw new IllegalStateException(deleteFailure);
                    }
                });
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private final class ObservedHostedReadPort implements HostedRepositoryReadPort {
        private final HostedRepositoryReadPort delegate;

        @Override
        public Mono<GitRepositoryStatistics> statistics(UUID id) {
            return delegate.statistics(id);
        }

        public Mono<GitSourceInventory> defaultBranchSource(UUID id) {
            return delegate.defaultBranchSource(id);
        }

        public Mono<BranchFeed> branchFeed(UUID id, String ref) {
            return delegate.branchFeed(id, ref);
        }

        @Override
        public Mono<CommitSearchPage> searchCommits(UUID id, CommitSearchQuery query) {
            return delegate.searchCommits(id, query);
        }

        @Override
        public Mono<FileBlame> blame(UUID id, BlameQuery query) {
            return delegate.blame(id, query);
        }

        @Override
        public Mono<FileHistoryPage> fileHistory(UUID id, FileHistoryQuery query) {
            return delegate.fileHistory(id, query);
        }

        @Override
        public Mono<RevisionComparison> compare(UUID id, String base, String head, ComparisonMethod method,
                ComparisonCommitPage commitPage, ComparisonFilePage filePage, boolean detectCopies, Optional<ComparisonPath> path) {
            return delegate.compare(id, base, head, method, commitPage, filePage, detectCopies, path);
        }

        @Override
        public Mono<CommitDetail> inspectCommit(UUID id, String commit, Optional<String> parent) {
            return delegate.inspectCommit(id, commit, parent);
        }

        @Override
        public Mono<TreeSnapshot> browseTreeAtCommit(UUID id, String commit, String path, int limit) {
            return delegate.browseTreeAtCommit(id, commit, path, limit);
        }

        @Override
        public Mono<HistorySnapshot> browseHistoryAtCommit(UUID id, String commit, int limit) {
            return delegate.browseHistoryAtCommit(id, commit, limit);
        }

        private ObservedHostedReadPort(HostedRepositoryReadPort delegate) {
            this.delegate = delegate;
        }

        @Override
        public Mono<TreeSnapshot> browseTree(
                UUID selectedRepositoryId, String treePath, int entryLimit) {
            return delegate.browseTree(selectedRepositoryId, treePath, entryLimit);
        }

        @Override
        public Mono<FileSnapshot> openFileAtCommit(
                UUID selectedRepositoryId,
                String commitId,
                String path,
                int maximumBlobBytes) {
            return delegate.openFileAtCommit(
                    selectedRepositoryId, commitId, path, maximumBlobBytes);
        }

        @Override
        public Mono<HistorySnapshot> browseHistory(
                UUID selectedRepositoryId, String exactRef, int commitLimit) {
            return delegate.browseHistory(selectedRepositoryId, exactRef, commitLimit);
        }

        @Override
        public Mono<HistorySnapshot> browseDefaultHistory(UUID selectedRepositoryId, int commitLimit) {
            return delegate.browseDefaultHistory(selectedRepositoryId, commitLimit);
        }

        @Override
        public Mono<RepositoryRefPage> discoverRefs(
                UUID selectedRepositoryId, int branchLimit, int tagLimit, java.util.Optional<String> nameContains,
                    java.util.Optional<RefSearchCursor> continuation, boolean branchesOnly) {
            return Mono.defer(() -> {
                long sequence = eventSequence.incrementAndGet();
                gitCalls.add(new GitCall(
                        sequence, selectedRepositoryId, branchLimit, tagLimit));
                return delegate.discoverRefs(selectedRepositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly)
                        .doOnSubscribe(ignored -> hostedSubscriptions.incrementAndGet())
                        .doOnNext(ignored -> hostedEmissions.incrementAndGet())
                        .doOnSuccess(ignored -> hostedCompletions.incrementAndGet());
            });
        }

        @Override
        public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, java.util.Optional<String> term,
                java.util.Optional<RefSearchCursor> continuation) {
            return delegate.discoverTags(id, limit, term, continuation);
        }
    }

    private static final class GitFixture {
        private final Path gitDirectory;
        private final Map<String, ObjectId> labelledObjects = new LinkedHashMap<>();
        private int timestampSequence;

        private GitFixture(Path gitDirectory) {
            this.gitDirectory = gitDirectory;
        }

        private boolean isReftable() {
            try (Repository repository = open()) {
                return "reftable".equals(repository.getConfig()
                        .getString("extensions", null, "refStorage"));
            } catch (IOException failure) {
                throw new AssertionError("Cannot inspect hosted ref storage", failure);
            }
        }

        private String createCommit(String label) {
            try (Repository repository = open();
                    ObjectInserter inserter = repository.newObjectInserter()) {
                ObjectId tree = inserter.insert(new TreeFormatter());
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                PersonIdent identity = new PersonIdent(
                        "REQ-WEB-030 Acceptance",
                        "req-web-030@localhost",
                        Instant.ofEpochSecond(++timestampSequence * 60L),
                        ZoneOffset.UTC);
                commit.setAuthor(identity);
                commit.setCommitter(identity);
                commit.setMessage(label);
                ObjectId objectId = inserter.insert(commit);
                inserter.flush();
                labelledObjects.put(label, objectId);
                return objectId.name();
            } catch (IOException failure) {
                throw new AssertionError("Cannot create fixture commit " + label, failure);
            }
        }

        private String createAnnotatedTag(
                String exactRef,
                String tagObjectLabel,
                String targetLabel,
                String tagName) {
            ObjectId target = requiredObject(targetLabel);
            try (Repository repository = open();
                    ObjectInserter inserter = repository.newObjectInserter()) {
                TagBuilder tag = new TagBuilder();
                tag.setObjectId(target, Constants.OBJ_COMMIT);
                tag.setTag(tagName);
                tag.setMessage("annotated " + tagName);
                ObjectId tagObject = inserter.insert(tag);
                inserter.flush();
                labelledObjects.put(tagObjectLabel, tagObject);
                updateRef(exactRef, tagObject);
                return tagObject.name();
            } catch (IOException failure) {
                throw new AssertionError("Cannot create annotated tag " + exactRef, failure);
            }
        }

        private void setRef(String exactRef, String label) {
            updateRef(exactRef, requiredObject(label));
        }

        private void linkHead(String exactTarget) {
            try (Repository repository = open()) {
                RefUpdate update = repository.updateRef(Constants.HEAD);
                update.disableRefLog();
                RefUpdate.Result result = update.link(exactTarget);
                require(Set.of(
                                RefUpdate.Result.NEW,
                                RefUpdate.Result.NO_CHANGE,
                                RefUpdate.Result.FORCED)
                                .contains(result),
                        "Cannot link fixture HEAD: " + result);
            } catch (IOException failure) {
                throw new AssertionError("Cannot link fixture HEAD", failure);
            }
        }

        private Map<String, RefObservation> refs() {
            try (Repository repository = open()) {
                List<Ref> refs = new ArrayList<>();
                Ref head = repository.exactRef(Constants.HEAD);
                if (head != null) {
                    refs.add(head);
                }
                refs.addAll(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS));
                refs.sort(Comparator.comparing(Ref::getName));
                Map<String, RefObservation> result = new LinkedHashMap<>();
                for (Ref ref : refs) {
                    result.put(ref.getName(), new RefObservation(
                            ref.isSymbolic() ? ref.getTarget().getName() : "",
                            ref.getObjectId() == null ? "" : ref.getObjectId().name(),
                            updateIndex(ref)));
                }
                return Map.copyOf(result);
            } catch (IOException failure) {
                throw new AssertionError("Cannot observe fixture refs", failure);
            }
        }

        private Map<String, String> physicalSnapshot() {
            try (var paths = Files.walk(gitDirectory)) {
                Map<String, String> result = new LinkedHashMap<>();
                paths.filter(Files::isRegularFile)
                        .sorted()
                        .forEach(path -> result.put(
                                gitDirectory.relativize(path).toString(), sha256(path)));
                return Map.copyOf(result);
            } catch (IOException failure) {
                throw new AssertionError("Cannot capture hosted Git files", failure);
            }
        }

        private void updateRef(String exactRef, ObjectId target) {
            try (Repository repository = open()) {
                RefUpdate update = repository.updateRef(exactRef);
                update.disableRefLog();
                update.setForceUpdate(true);
                update.setNewObjectId(target);
                RefUpdate.Result result = update.update();
                require(Set.of(
                                RefUpdate.Result.NEW,
                                RefUpdate.Result.FAST_FORWARD,
                                RefUpdate.Result.FORCED,
                                RefUpdate.Result.NO_CHANGE)
                                .contains(result),
                        "Cannot update fixture ref " + exactRef + ": " + result);
            } catch (IOException failure) {
                throw new AssertionError("Cannot update fixture ref " + exactRef, failure);
            }
        }

        private ObjectId requiredObject(String label) {
            ObjectId objectId = labelledObjects.get(label);
            if (objectId == null) {
                throw new AssertionError("No fixture object is labelled " + label);
            }
            return objectId;
        }

        private Repository open() throws IOException {
            return new FileRepositoryBuilder()
                    .setGitDir(gitDirectory.toFile())
                    .setBare()
                    .build();
        }

        private static long updateIndex(Ref ref) {
            try {
                return ref.getUpdateIndex();
            } catch (UnsupportedOperationException failure) {
                throw new AssertionError("Reftable ref has no update index", failure);
            }
        }

        private static String sha256(Path path) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(path)));
            } catch (IOException | NoSuchAlgorithmException failure) {
                throw new AssertionError("Cannot hash hosted Git file " + path, failure);
            }
        }
    }

    private record AclCall(
            long sequence,
            String principalId,
            RepositoryId repositoryId,
            boolean allowed) {
    }

    private record GitCall(
            long sequence,
            UUID repositoryId,
            int branchLimit,
            int tagLimit) {
    }

    private record RefObservation(String symbolicTarget, String objectId, long updateIndex) {
    }

    private record CatalogFactSnapshot(
            RepositoryRow repository,
            CurrentRepositoryPermissionGrantRow grant,
            int repositoryCount,
            int directGrantCount) {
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
