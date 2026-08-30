package works.magrathea.git.namespace.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationDecision;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationOutcome;
import works.magrathea.git.namespace.catalog.application.RepositoryCreationResult;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryAvailable;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryDenied;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryRequestResult;
import works.magrathea.git.namespace.catalog.application.RequestRepositorySummaryUseCase;
import works.magrathea.git.acceptance.StableNamespaceGroupFixture;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

final class NestedNamespaceAuthorizationHarness implements AutoCloseable {

    private static final RepositoryPermission READ = RepositoryPermission.REPOSITORY_READ;

    private Path database;
    private SqliteNamespaceCatalogAdapter adapter;
    private NamespaceCatalogService catalog;
    private RecordingNamespaceCatalogQueries authorizationQueries;
    private RequestRepositorySummaryUseCase requestRepositorySummary;
    private final Map<String, UUID> repositoriesByCanonicalPath = new LinkedHashMap<>();
    private final Map<String, UUID> repositoryLabels = new LinkedHashMap<>();
    private String requestedCanonicalPath;
    private UUID expectedRepositoryId;
    private String expectedPrincipalId;
    private RepositorySummaryRequestResult requestResult;

    void start() throws IOException {
        database = Files.createTempFile("req-ns-authorization-", ".sqlite");
        adapter = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        adapter.initialize().block();
        catalog = new NamespaceCatalogService(adapter, adapter);
        authorizationQueries = new RecordingNamespaceCatalogQueries(adapter);
        requestRepositorySummary = new RequestRepositorySummaryUseCase(
                authorizationQueries, adapter);
    }

    void createRepository(String canonicalPath) {
        int separator = canonicalPath.lastIndexOf('/');
        String groupPath = canonicalPath.substring(0, separator);
        String repositoryName = canonicalPath.substring(separator + 1);
        catalog.createHierarchy(path(groupPath)).block();
        StableNamespaceGroupFixture.ensure(adapter, path(groupPath));
        RepositoryCreationResult created = catalog.createForAuthorizedCollaborator(
                        new CreateRepositoryCommand(path(groupPath), repositoryName))
                .block();
        if (created == null) {
            throw new AssertionError("Production repository creation returned no result");
        }
        repositoriesByCanonicalPath.put(canonicalPath, created.repositoryId());
        requestedCanonicalPath = canonicalPath;
    }

    void resolveRepositoryLabel(String canonicalPath, String repositoryLabel) {
        createRepository(canonicalPath);
        RepositoryRow resolved = adapter.findRepositoryByCanonicalPath(path(canonicalPath)).block();
        UUID createdRepositoryId = repositoriesByCanonicalPath.get(canonicalPath);
        if (resolved == null || !createdRepositoryId.equals(resolved.repositoryId())) {
            throw new AssertionError("Production canonical-path resolution did not retain the created stable UUID");
        }
        repositoryLabels.put(repositoryLabel, resolved.repositoryId());
    }

    void grantInheritedRepositoryRead(String principalId, String permissionScope) {
        adapter.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                        principalId,
                        StableNamespaceGroupFixture.ensure(adapter, path(permissionScope)),
                        READ))
                .block();
    }

    void recordNoRepositoryRead(String principalId, String repositoryLabel) {
        expectedRepositoryId = requireKnownLabel(repositoryLabel);
        GroupId matchedGroupId = adapter.findCurrentPermissionGroup(
                        principalId,
                        expectedRepositoryId,
                        READ)
                .block();
        if (matchedGroupId != null) {
            throw new AssertionError(
                    "Principal unexpectedly had a current repository-read grant");
        }
    }

    void requestRepositorySummary(String principalId) {
        expectedPrincipalId = principalId;
        requestResult = requestRepositorySummary.request(
                        principalId,
                        path(requestedCanonicalPath))
                .block();
        if (requestResult == null) {
            throw new AssertionError("Production repository summary request returned no typed result");
        }
    }

    void requireSummaryAvailable(String principalId) {
        if (!(requestResult instanceof RepositorySummaryAvailable available)) {
            throw new AssertionError("Expected an available repository summary but received " + requestResult);
        }
        UUID createdRepositoryId = requireCreatedRepositoryId();
        RepositoryAuthorizationDecision decision = available.authorizationDecision();
        requireEqual(principalId, decision.principalId(), "authorized principal");
        requireEqual(createdRepositoryId, decision.repositoryId(), "decision stable repository UUID");
        requireEqual(READ, decision.permission(), "decision permission fact");
        requireEqual(RepositoryAuthorizationOutcome.ALLOWED, decision.outcome(), "decision outcome");
        requireEqual(createdRepositoryId, available.summary().repositoryId(), "summary stable repository UUID");
        requireEqual(requestedCanonicalPath,
                available.summary().canonicalNamespacePath(),
                "summary canonical namespace path");
    }

    void requireInheritedPermissionScope(String permissionScope) {
        RepositoryAuthorizationDecision decision = requireDecision();
        String actualScope = decision.inheritedPermissionScope().orElseThrow(
                () -> new AssertionError("Allowed decision omitted the inherited permission scope"));
        requireEqual(permissionScope, actualScope, "inherited permission scope");
    }

    void requireAccessDenied() {
        if (!(requestResult instanceof RepositorySummaryDenied denied)) {
            throw new AssertionError("Expected typed denial with no summary but received " + requestResult);
        }
        RepositoryAuthorizationDecision decision = denied.authorizationDecision();
        UUID resolvedRepositoryId = expectedRepositoryId != null
                ? expectedRepositoryId
                : requireCreatedRepositoryId();
        requireEqual(expectedPrincipalId, decision.principalId(), "denied principal");
        requireEqual(resolvedRepositoryId, decision.repositoryId(), "denied stable repository UUID");
        requireEqual(READ, decision.permission(), "denied permission fact");
        requireEqual(RepositoryAuthorizationOutcome.DENIED, decision.outcome(), "denied outcome");
        if (decision.inheritedPermissionScope().isPresent()) {
            throw new AssertionError("Denied decision unexpectedly included a permission scope");
        }
        requireEqual(
                new RepositorySummaryDenied(decision),
                denied,
                "typed denial carrying only its authorization decision");
    }

    void requireNoStoragePathEvidence() {
        RepositoryAuthorizationDecision decision = requireDecision();
        AuthorizationCall authorizationCall = authorizationQueries.lastAuthorizationCall;
        if (authorizationCall == null) {
            throw new AssertionError("No production authorization query was recorded");
        }
        UUID resolvedRepositoryId = expectedRepositoryId != null
                ? expectedRepositoryId
                : requireCreatedRepositoryId();
        requireEqual(expectedPrincipalId, authorizationCall.principalId(), "authorization principal");
        requireEqual(resolvedRepositoryId, authorizationCall.repositoryId(), "authorization stable UUID");
        requireEqual(READ, authorizationCall.permission(), "authorization permission fact");
        if (authorizationQueries.resolutionSequence <= 0
                || authorizationQueries.authorizationSequence <= authorizationQueries.resolutionSequence) {
            throw new AssertionError("Authorization did not follow production canonical-path resolution");
        }
        requireNoPathEvidence("decision principal", decision.principalId());
        requireNoPathEvidence("decision repository UUID", decision.repositoryId().toString());
        requireNoPathEvidence("decision permission", decision.permission().name());
        requireNoPathEvidence("decision outcome", decision.outcome().name());
        requireNoPathEvidence("authorization principal", authorizationCall.principalId());
        requireNoPathEvidence(
                "authorization repository UUID", authorizationCall.repositoryId().toString());
        requireNoPathEvidence("authorization permission", authorizationCall.permission().name());
    }

    @Override
    public void close() throws IOException {
        if (adapter != null) {
            adapter.close();
        }
        if (database != null) {
            Files.deleteIfExists(Path.of(database + "-wal"));
            Files.deleteIfExists(Path.of(database + "-shm"));
            Files.deleteIfExists(database);
        }
    }

    private RepositoryAuthorizationDecision requireDecision() {
        if (requestResult == null) {
            throw new AssertionError("No repository authorization decision was produced");
        }
        return requestResult.authorizationDecision();
    }

    private UUID requireCreatedRepositoryId() {
        UUID repositoryId = repositoriesByCanonicalPath.get(requestedCanonicalPath);
        if (repositoryId == null) {
            throw new AssertionError("No real repository UUID was created for " + requestedCanonicalPath);
        }
        return repositoryId;
    }

    private UUID requireKnownLabel(String repositoryLabel) {
        UUID repositoryId = repositoryLabels.get(repositoryLabel);
        if (repositoryId == null) {
            throw new AssertionError("Unknown repository acceptance label: " + repositoryLabel);
        }
        return repositoryId;
    }

    private void requireNoPathEvidence(String description, String typedValue) {
        String sqliteFilePath = database.toAbsolutePath().toString();
        if (typedValue.equals(requestedCanonicalPath)
                || typedValue.contains(requestedCanonicalPath)
                || typedValue.equals(sqliteFilePath)
                || typedValue.contains(sqliteFilePath)) {
            throw new AssertionError(description + " exposes a route or SQLite file path");
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static final class RecordingNamespaceCatalogQueries
            implements NamespaceCatalogQueryRepository {

        private final NamespaceCatalogQueryRepository delegate;
        private int sequence;
        private int resolutionSequence;
        private int authorizationSequence;
        private AuthorizationCall lastAuthorizationCall;

        private RecordingNamespaceCatalogQueries(NamespaceCatalogQueryRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath) {
            return delegate.findRepositoriesIn(groupPath);
        }

        @Override
        public Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath) {
            return Mono.defer(() -> {
                resolutionSequence = ++sequence;
                return delegate.findRepositoryByCanonicalPath(canonicalPath);
            });
        }

        @Override
        public Mono<RepositoryRow> findRepositoryById(java.util.UUID repositoryId) {
            return Mono.defer(() -> delegate.findRepositoryById(repositoryId));
        }

        @Override
        public Mono<GroupId> findCurrentPermissionGroup(
                String principalId,
                UUID repositoryId,
                RepositoryPermission permission) {
            return Mono.defer(() -> {
                authorizationSequence = ++sequence;
                lastAuthorizationCall = new AuthorizationCall(
                        principalId, repositoryId, permission);
                return delegate.findCurrentPermissionGroup(
                        principalId, repositoryId, permission);
            });
        }

        @Override
        public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
            return delegate.findGovernanceByCanonicalPath(canonicalPath);
        }
    }

    private record AuthorizationCall(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission) {
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }
}
