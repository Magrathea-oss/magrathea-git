package works.magrathea.git.reqrepo006.acceptance;

import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetail;
import java.util.Optional;
import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.AnnotatedTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BornDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DetachedHead;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BoundedRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.GitObjectKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LightweightTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.SymbolicDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryHead;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.DiscoverRefsQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.Limits;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Denied;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter.RefDiscoveryObserver;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter.RefDiscoveryStage;
import works.magrathea.git.acceptance.StableNamespaceGroupFixture;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationOutcome;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryAvailable;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryRequestResult;
import works.magrathea.git.namespace.catalog.application.RequestRepositorySummaryUseCase;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** Production-backed Cucumber journey for bounded Git-authoritative reference discovery. */
final class RepositoryRefDiscoveryProductionJourney
        implements RepositoryRefDiscoveryAcceptanceHarness.Journey {

    private static final int THREAD_CAP = 2;
    private static final int QUEUE_CAP = 64;
    private static final int TREE_LIMIT = 16;
    private static final int HISTORY_LIMIT = 8;
    private static final int BLOB_LIMIT = 4096;
    private static final String READ_PERMISSION = "REPOSITORY_READ";

    private final AtomicLong eventSequence = new AtomicLong();
    private final List<AuthorizationEvidence> authorizations = new ArrayList<>();
    private final List<StorageEvidence> storageCalls = new ArrayList<>();
    private final List<StageEvidence> stages = new ArrayList<>();
    private final AtomicInteger snapshotEmissions = new AtomicInteger();
    private final AtomicInteger successfulCompletions = new AtomicInteger();
    private final Set<String> exercisedRejects = new HashSet<>();

    private Path scenarioRoot;
    private Path hostedRoot;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private RequestRepositorySummaryUseCase repositorySummaries;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private RepositoryRefDiscoveryGitFixture git;
    private HostedRefLimits refLimits;
    private RepositoryBrowsingUseCases browsing;
    private NamespacePath canonicalPath;
    private NamespacePath groupPath;
    private String canonicalRoute;
    private String allowedPrincipal;
    private UUID repositoryId;
    private List<String> objectLabels = List.of();
    private RepositoryRefSnapshot snapshot;
    private long emissionEvent;
    private String emissionThread;
    private Map<String, RepositoryRefDiscoveryGitFixture.RefObservation> baselineRefs;
    private Map<String, String> baselinePhysicalState;

    @Override
    public void resolveCanonicalRoute(String selectedRoute, String selectedRepositoryId) {
        require(scenarioRoot == null, "one repository-ref scenario initialization");
        canonicalRoute = selectedRoute;
        repositoryId = UUID.fromString(selectedRepositoryId);
        canonicalPath = path(selectedRoute);
        List<String> segments = canonicalPath.segments();
        require(segments.size() > 1, "canonical repository route has parent segments");
        groupPath = new NamespacePath(List.copyOf(segments.subList(0, segments.size() - 1)));
        String repositoryName = segments.getLast();

        try {
            scenarioRoot = Path.of("target", "req-repo-006", UUID.randomUUID().toString());
            Files.createDirectories(scenarioRoot);
            hostedRoot = scenarioRoot.resolve("hosted");
            catalogStore = new SqliteNamespaceCatalogAdapter(
                    "jdbc:sqlite:" + scenarioRoot.resolve("catalog.sqlite"),
                    THREAD_CAP,
                    QUEUE_CAP);
            catalogStore.initialize().block();
            NamespaceCatalogService catalog = new NamespaceCatalogService(catalogStore, catalogStore);
            catalog.createHierarchy(groupPath).block();
            StableNamespaceGroupFixture.ensure(catalogStore, groupPath);
            RepositoryRow expected = new RepositoryRow(
                    repositoryId, groupPath, repositoryName, canonicalPath);
            RepositoryRow created = catalogStore.createRepository(expected).block();
            requireEqual(expected, created, "fixed repository catalog row");
            repositorySummaries = new RequestRepositorySummaryUseCase(
                    catalogStore, catalogStore);

            RepositoryRow resolved = catalogStore.findRepositoryByCanonicalPath(canonicalPath).block();
            require(resolved != null, "canonical catalog route resolves");
            requireEqual(repositoryId, resolved.repositoryId(), "stable catalog RepositoryId");
            requireEqual(canonicalRoute, resolved.canonicalPath().canonicalPath(), "canonical route");
        } catch (Exception failure) {
            close();
            throw new IllegalStateException("Cannot initialize REQ-REPO-006 catalog", failure);
        }
    }

    @Override
    public void allowCurrentRead(
            String permission,
            String principalId,
            String selectedRepositoryId) {
        requireEqual(READ_PERMISSION, permission, "fixed current permission");
        requireEqual(repositoryId, UUID.fromString(selectedRepositoryId), "grant RepositoryId");
        allowedPrincipal = principalId;
        var groupId = StableNamespaceGroupFixture.ensure(catalogStore, groupPath);
        catalogStore.saveCurrentGroupPermissionGrant(
                        new CurrentGroupPermissionGrantRow(
                                principalId,
                                groupId,
                                RepositoryPermission.REPOSITORY_READ))
                .block();
        var grantedGroupId = catalogStore.findCurrentPermissionGroup(
                        principalId,
                        repositoryId,
                        RepositoryPermission.REPOSITORY_READ)
                .block();
        requireEqual(groupId, grantedGroupId,
                "current inherited repository read GroupId");
    }

    @Override
    public void addressManagedReftableRepository(
            String selectedRepositoryId,
            String profile) {
        requireEqual(repositoryId, UUID.fromString(selectedRepositoryId), "hosted RepositoryId");
        requireEqual(HostedRefLimits.HOSTED_REF_LIMITS_V1, profile, "hosted ref profile");
        provisioning = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP);
        var provisioned = provisioning.provision(repositoryId).block();
        require(provisioned != null, "real hosted repository provisioned");
        requireEqual(repositoryId, provisioned.repositoryId(), "provisioned RepositoryId");
        git = new RepositoryRefDiscoveryGitFixture(
                provisioning.repositoryDirectory(repositoryId));
    }

    @Override
    public void configureProfileCeilings(DataTable ceilings) {
        Map<String, String> configured = twoColumnRows(ceilings);
        requireEqual(Set.of(
                        "total refs",
                        "recursive annotated-tag peel depth",
                        "each traversed tag-object size",
                        "requested branch window",
                        "requested tag window"),
                configured.keySet(),
                "hosted-ref-limits-v1 configured quantities");
        refLimits = new HostedRefLimits(
                integer(configured.get("total refs")),
                integer(configured.get("recursive annotated-tag peel depth")),
                bytes(configured.get("each traversed tag-object size")),
                integer(configured.get("requested branch window")),
                integer(configured.get("requested tag window")));
        requireEqual(HostedRefLimits.hostedRefLimitsV1(), refLimits, "exact admitted profile");
        requireInvalidLimitConfigurations();

        hostedReads = new LocalBareHostedRepositoryReadAdapter(
                hostedRoot,
                THREAD_CAP,
                QUEUE_CAP,
                refLimits,
                this::observeStage);
        RepositoryReadAuthorizationPort authorization = this::authorizeCurrentRead;
        browsing = new RepositoryBrowsingUseCases(
                authorization,
                monitored(hostedReads),
                new Limits(TREE_LIMIT, HISTORY_LIMIT, BLOB_LIMIT));
    }

    @Override
    public void recordObjectLabels(String labels) {
        objectLabels = List.of(labels.split(","));
        requireEqual(List.of("D", "F", "M", "L", "T", "P"), objectLabels,
                "declared object labels");
    }

    @Override
    public void establishAuthoritativeRefState(DataTable referenceState) {
        List<Map<String, String>> rows = referenceState.asMaps(String.class, String.class);
        requireEqual(6, rows.size(), "declared reference fixture rows");
        requireEqual(Set.of(
                        "symbolic HEAD", "branch", "lightweight tag", "annotated tag"),
                rows.stream().map(row -> row.get("ref form")).collect(java.util.stream.Collectors.toSet()),
                "declared ref forms");

        for (String label : List.of("D", "F", "M", "L", "P")) {
            git.createCommit(label);
        }
        for (Map<String, String> row : rows) {
            String form = row.get("ref form");
            switch (form) {
                case "branch" -> {
                    requireEqual("commit", row.get("direct type"), "branch direct type");
                    git.setRef(row.get("exact ref name"), row.get("direct or resolved OID"));
                }
                case "lightweight tag" -> {
                    requireEqual("commit", row.get("direct type"), "lightweight direct type");
                    git.setRef(row.get("exact ref name"), row.get("direct or resolved OID"));
                }
                case "annotated tag" -> {
                    requireEqual("tag", row.get("direct type"), "annotated direct type");
                    requireEqual("commit", row.get("final type"), "annotated final type");
                    git.createAnnotatedTag(
                            row.get("exact ref name"),
                            row.get("direct or resolved OID"),
                            row.get("recursively peeled OID"),
                            shortTagName(row.get("exact ref name")));
                }
                case "symbolic HEAD" -> git.linkHead(row.get("symbolic target"));
                default -> throw new AssertionError("Unexpected ref fixture form " + form);
            }
        }

        Map<String, RepositoryRefDiscoveryGitFixture.RefObservation> observed =
                git.refsAndUpdateIndexes();
        for (Map<String, String> row : rows) {
            RepositoryRefDiscoveryGitFixture.RefObservation ref =
                    observed.get(row.get("exact ref name"));
            require(ref != null, "real fixture ref " + row.get("exact ref name"));
            if ("symbolic HEAD".equals(row.get("ref form"))) {
                requireEqual(row.get("symbolic target"), ref.symbolicTarget(), "symbolic HEAD target");
            }
            requireEqual(
                    git.objectId(row.get("direct or resolved OID")),
                    ref.directObjectId(),
                    "full direct fixture object ID");
            require(ref.updateIndex() >= 0, "reftable update index is available");
        }
        baselineRefs = observed;
        baselinePhysicalState = git.physicalSnapshot();
    }

    @Override
    public void requestSnapshot(
            String principalId,
            String selectedRoute,
            DataTable windows) {
        requireEqual(allowedPrincipal, principalId, "authorized discovery principal");
        requireEqual(canonicalRoute, selectedRoute, "canonical discovery route");
        Map<String, String> requested = twoColumnRows(windows);
        requireEqual(Set.of("branches", "tags"), requested.keySet(), "requested windows");
        int branchLimit = integer(requested.get("branches"));
        int tagLimit = integer(requested.get("tags"));

        snapshot = browsing.discoverRefs(new DiscoverRefsQuery(
                        principalId, selectedRoute, branchLimit, tagLimit))
                .doOnNext(result -> {
                    snapshotEmissions.incrementAndGet();
                    emissionEvent = eventSequence.incrementAndGet();
                    emissionThread = Thread.currentThread().getName();
                })
                .doOnSuccess(result -> {
                    if (result != null) {
                        successfulCompletions.incrementAndGet();
                    }
                })
                .block();
        require(snapshot != null, "one repository-reference snapshot");
    }

    @Override
    public void requireAuthorizationBeforeGit(
            String permission,
            String selectedRoute,
            String selectedRepositoryId) {
        requireEqual(READ_PERMISSION, permission, "authorization permission");
        requireEqual(canonicalRoute, selectedRoute, "authorization route");
        requireEqual(repositoryId, UUID.fromString(selectedRepositoryId), "authorized RepositoryId");
        requireEqual(1, authorizations.size(), "one current authorization");
        requireEqual(1, storageCalls.size(), "one hosted ref invocation");
        AuthorizationEvidence authorization = authorizations.getFirst();
        StorageEvidence storage = storageCalls.getFirst();
        require(authorization.allowed(), "current authorization allowed");
        requireEqual(allowedPrincipal, authorization.principalId(), "authorization principal");
        requireEqual(canonicalRoute, authorization.canonicalRoute(), "authorization route");
        requireEqual(repositoryId, authorization.repositoryId(), "authorization RepositoryId");
        requireEqual(repositoryId, storage.repositoryId(), "hosted RepositoryId");
        require(authorization.event() < storage.event(), "authorization precedes Git access");

        int storageBeforeDenial = storageCalls.size();
        Map<String, String> physicalBeforeDenial = git.physicalSnapshot();
        expectReason(Reason.ACCESS_DENIED, () -> browsing.discoverRefs(new DiscoverRefsQuery(
                "mallory", canonicalRoute, 1, 1)).block());
        requireEqual(storageBeforeDenial, storageCalls.size(), "denial invokes no hosted storage");
        requireEqual(physicalBeforeDenial, git.physicalSnapshot(), "denial does not mutate Git");
        requireEqual(2, authorizations.size(), "allowed and denied current authorizations");
        require(!authorizations.getLast().allowed(), "ungranted principal is denied");
    }

    @Override
    public void requireUuidOnlyPort() {
        StorageEvidence storage = storageCalls.getFirst();
        requireEqual(repositoryId, storage.repositoryId(), "only stable UUID crosses Git port");
        requireEqual(2, storage.branchLimit(), "UUID-port branch limit");
        requireEqual(2, storage.tagLimit(), "UUID-port tag limit");
        try {
            Method method = HostedRepositoryReadPort.class.getMethod(
                    "discoverRefs", UUID.class, int.class, int.class);
            requireEqual(Mono.class, method.getReturnType(), "single Mono port cardinality");
            requireEqual(List.of(UUID.class, int.class, int.class),
                    List.of(method.getParameterTypes()), "UUID-only discoverRefs signature");
        } catch (NoSuchMethodException failure) {
            throw new AssertionError("UUID-only discoverRefs port is absent", failure);
        }
    }

    @Override
    public void requireNoNamespaceFactsInHostedStorage() {
        Path repositoryDirectory = provisioning.repositoryDirectory(repositoryId);
        String encoded = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        requireEqual(encoded + ".git", repositoryDirectory.getFileName().toString(),
                "UUID-derived hosted directory");
        require(!repositoryDirectory.toString().contains(canonicalRoute),
                "canonical route does not enter hosted address");
        require(!repositoryDirectory.toString().contains(allowedPrincipal),
                "principal does not enter hosted address");
        requireEqual(baselinePhysicalState, git.physicalSnapshot(),
                "hosted files remain unchanged after discovery and denial");
    }

    @Override
    public void requireOneImmutableMonoSnapshot() {
        requireEqual(1, snapshotEmissions.get(), "snapshot onNext cardinality");
        requireEqual(1, successfulCompletions.get(), "snapshot completion cardinality");
        require(RepositoryRefSnapshot.class.isRecord(), "snapshot is an immutable record");
        require(BornDefaultRef.class.isRecord(), "born default ref is an immutable record");
        require(DetachedHead.class.isRecord(), "detached HEAD is an immutable record");
        require(LocalBranchRef.class.isRecord(), "branch projection is an immutable record");
        require(TagRef.class.isRecord(), "tag projection is an immutable record");
        require(SymbolicDefaultRef.class.isSealed(), "default ref hierarchy is sealed");
        require(RepositoryHead.class.isSealed(), "captured HEAD hierarchy is sealed");
        require(TagTarget.class.isSealed(), "tag target hierarchy is sealed");

        List<LocalBranchRef> mutable = new ArrayList<>(snapshot.branches().items());
        BoundedRefPage<LocalBranchRef> copied = new BoundedRefPage<>(
                mutable, snapshot.branches().configuredLimit(), snapshot.branches().hasMore());
        mutable.clear();
        requireEqual(snapshot.branches().items(), copied.items(), "branch page defensive copy");
        expectUnsupported(() -> copied.items().add(snapshot.branches().items().getFirst()));
        requireNoJgitProjectionType();
    }

    @Override
    public void requireDefaultBranch(
            String exactRef,
            String head,
            String rejectedHardcode) {
        requireEqual("HEAD", head, "symbolic default-ref source");
        require(snapshot.head() instanceof BornDefaultRef,
                "born symbolic default ref");
        BornDefaultRef born = (BornDefaultRef) snapshot.head();
        requireEqual(exactRef, born.exactRef(), "actual symbolic HEAD target");
        requireEqual(git.objectId("D"), born.targetObjectId(), "default target OID");
        require(!born.exactRef().equals(rejectedHardcode), "default ref is not hardcoded main");
    }

    @Override
    public void requireBranchWindow(DataTable expected) {
        List<Map<String, String>> rows = expected.asMaps(String.class, String.class);
        requireEqual(rows.size(), snapshot.branches().items().size(), "branch page size");
        BornDefaultRef born = (BornDefaultRef) snapshot.head();
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            LocalBranchRef branch = snapshot.branches().items().get(index);
            requireEqual(row.get("exact full ref name"), branch.exactRef(),
                    "ordered exact branch ref");
            requireEqual(git.objectId(row.get("full commit OID")), branch.targetObjectId(),
                    "full branch commit OID");
            requireEqual(Boolean.parseBoolean(row.get("default")),
                    branch.exactRef().equals(born.exactRef()), "default branch marker");
            requireEqual(shortBranchName(branch.exactRef()), branch.shortName(),
                    "derived branch short name");
        }
        requireStrictAscending(snapshot.branches().items().stream()
                .map(LocalBranchRef::exactRef).toList(), "branch ordering");
    }

    @Override
    public void requireBranchHasMore() {
        require(snapshot.branches().hasMore(), "independent branch lookahead");
        requireEqual(2, snapshot.branches().configuredLimit(), "branch configured limit");
        require(snapshot.branches().items().stream().anyMatch(branch ->
                        branch.exactRef().equals(snapshot.head().symbolicBranch().orElseThrow())),
                "default branch is present in bounded page");
    }

    @Override
    public void requireTagWindow(DataTable expected) {
        List<Map<String, String>> rows = expected.asMaps(String.class, String.class);
        requireEqual(rows.size(), snapshot.tags().items().size(), "tag page size");
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            TagRef tag = snapshot.tags().items().get(index);
            requireEqual(row.get("exact full ref name"), tag.exactRef(), "ordered exact tag ref");
            requireEqual(shortTagName(tag.exactRef()), tag.shortName(), "derived tag short name");
            requireEqual(git.objectId(row.get("full direct OID")),
                    tag.target().directObjectId(), "full direct tag OID");
            requireEqual(git.objectId(row.get("full recursively peeled OID")),
                    tag.target().peeledTargetObjectId(), "full recursive peeled OID");
            requireEqual(GitObjectKind.valueOf(row.get("final type").toUpperCase()),
                    tag.target().peeledTargetKind(), "final tag target kind");
            if ("lightweight".equals(row.get("form"))) {
                require(tag.target() instanceof LightweightTarget, "lightweight target shape");
            } else {
                require(tag.target() instanceof AnnotatedTarget, "annotated target shape");
            }
        }
        requireStrictAscending(snapshot.tags().items().stream()
                .map(TagRef::exactRef).toList(), "tag ordering");
    }

    @Override
    public void requireTagComplete() {
        require(!snapshot.tags().hasMore(), "independent complete tag page");
        requireEqual(2, snapshot.tags().configuredLimit(), "tag configured limit");
    }

    @Override
    public void requireFullObjectIds() {
        Set<String> exactFixtureIds = new HashSet<>();
        for (String label : objectLabels) {
            exactFixtureIds.add(git.objectId(label));
        }
        List<String> returnedIds = new ArrayList<>();
        BornDefaultRef born = (BornDefaultRef) snapshot.head();
        returnedIds.add(born.targetObjectId());
        snapshot.branches().items().forEach(branch -> returnedIds.add(branch.targetObjectId()));
        snapshot.tags().items().forEach(tag -> {
            returnedIds.add(tag.target().directObjectId());
            returnedIds.add(tag.target().peeledTargetObjectId());
        });
        for (String objectId : returnedIds) {
            require(objectId.matches("[0-9a-f]{40}"), "full exact SHA-1 object ID");
            require(exactFixtureIds.contains(objectId), "returned object ID belongs to fixture");
        }
    }

    @Override
    public void requireNoTotals() {
        requireEqual(List.of("repositoryId", "head", "branches", "tags"),
                recordComponentNames(RepositoryRefSnapshot.class), "snapshot components without totals");
        requireEqual(List.of("items", "configuredLimit", "hasMore"),
                recordComponentNames(BoundedRefPage.class), "bounded page components without totals");
    }

    @Override
    public void requireCaptureAndRecapture() {
        requireEqual(List.of(
                        RefDiscoveryStage.INITIAL_REFS_CAPTURED,
                        RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE,
                        RefDiscoveryStage.FINAL_CAPTURE_COMPLETE,
                        RefDiscoveryStage.RESOURCES_CLOSED),
                stages.stream().map(StageEvidence::stage).toList(),
                "capture, recapture, and closure stages");
        require(stages.stream().allMatch(stage ->
                        stage.threadName().startsWith("hosted-repository-read-")),
                "all JGit discovery stages use the bounded scheduler");
        require(stages.get(0).event() < stages.get(1).event()
                        && stages.get(1).event() < stages.get(2).event(),
                "initial capture precedes final recapture");
    }

    @Override
    public void requireMatchingCaptures() {
        require(snapshot != null, "matching captures emitted a snapshot");
        requireEqual(baselineRefs, git.refsAndUpdateIndexes(),
                "HEAD, names, direct targets, and update indexes match");
    }

    @Override
    public void requireResourcesClosedBeforeEmission() {
        StageEvidence closed = stages.stream()
                .filter(stage -> stage.stage() == RefDiscoveryStage.RESOURCES_CLOSED)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No resource-closure evidence"));
        require(closed.event() < emissionEvent, "Git resources close before Mono onNext");
        requireEqual(closed.threadName(), emissionThread, "closure and emission scheduler thread");
        require(emissionThread.startsWith("hosted-repository-read-"),
                "snapshot emission follows bounded-scheduler materialization");
    }

    @Override
    public void requireDiscoveryDoesNotMutateGit() {
        requireEqual(baselineRefs, git.refsAndUpdateIndexes(),
                "refs, targets, and update indexes remain unchanged");
        requireEqual(baselinePhysicalState, git.physicalSnapshot(),
                "Git refs and objects remain physically unchanged");
    }

    @Override
    public void requireIndependentRejectMatrix(DataTable rejectedConditions) {
        List<Map<String, String>> rows = rejectedConditions.asMaps(String.class, String.class);
        requireEqual(List.of(
                        "requested branch window exceeds its ceiling",
                        "requested tag window exceeds its ceiling",
                        "total refs exceed the admitted repository ceiling",
                        "recursive annotated-tag peel depth exceeds its ceiling",
                        "a traversed tag object exceeds its byte ceiling",
                        "response-determining state changes before recapture"),
                rows.stream().map(row -> row.get("rejected condition")).toList(),
                "fixed rejection matrix conditions");
        requireEqual(List.of("65", "65", "1025", "9", "16385 bytes"),
                rows.subList(0, 5).stream()
                        .map(row -> row.get("first rejected value or mismatch")).toList(),
                "fixed first-rejected boundary values");

        verifyRequestedBranchLimit();
        verifyRequestedTagLimit();
        verifyTotalRefLimit();
        verifyPeelDepthLimit();
        verifyTagObjectByteLimit();
        verifyResponseDeterminingRace();
        requireEqual(6, exercisedRejects.size(), "all rejection cases exercised independently");
    }

    @Override
    public void requireOwnerTamperCaveat() {
        require(exercisedRejects.contains("total-refs"), "legacy over-cap discovery rejection");
        require(exercisedRejects.contains("race"), "one controlled relevant-ref race");
        for (Method method : HostedRepositoryReadPort.class.getMethods()) {
            String name = method.getName().toLowerCase();
            require(!name.contains("create")
                            && !name.contains("update")
                            && !name.contains("delete"),
                    "read port does not claim hosted-ref mutation enforcement");
        }
    }

    @Override
    public void requireExcludedCapabilities() {
        Set<String> exposed = Set.of(recordComponentNames(RepositoryRefSnapshot.class).toArray(String[]::new));
        for (String excluded : List.of(
                "rest", "hal", "ui", "mutation", "ahead", "behind",
                "protection", "release", "signature")) {
            require(exposed.stream().noneMatch(name -> name.toLowerCase().contains(excluded)),
                    "snapshot excludes " + excluded);
        }
    }

    private Mono<Decision> authorizeCurrentRead(String principalId, String selectedRoute) {
        return repositorySummaries.request(principalId, path(selectedRoute))
                .map(result -> authorizationDecision(principalId, selectedRoute, result))
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    authorizations.add(new AuthorizationEvidence(
                            principalId,
                            selectedRoute,
                            repositoryId,
                            false,
                            eventSequence.incrementAndGet()));
                    return new Denied();
                }));
    }

    private Decision authorizationDecision(
            String principalId,
            String selectedRoute,
            RepositorySummaryRequestResult result) {
        boolean allowed = result instanceof RepositorySummaryAvailable available
                && available.authorizationDecision().outcome()
                        == RepositoryAuthorizationOutcome.ALLOWED;
        UUID resolvedRepositoryId = result.authorizationDecision().repositoryId();
        authorizations.add(new AuthorizationEvidence(
                principalId,
                selectedRoute,
                resolvedRepositoryId,
                allowed,
                eventSequence.incrementAndGet()));
        return allowed ? new Allowed(resolvedRepositoryId) : new Denied();
    }

    private HostedRepositoryReadPort monitored(HostedRepositoryReadPort delegate) {
        return new HostedRepositoryReadPort() {
            @Override
            public Mono<GitRepositoryStatistics> statistics(UUID id) {
                return delegate.statistics(id);
            }
            @Override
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

            @Override
            public Mono<TreeSnapshot> browseTree(
                    UUID selectedRepositoryId,
                    String treePath,
                    int entryLimit) {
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
                    UUID selectedRepositoryId,
                    String exactRef,
                    int commitLimit) {
                return delegate.browseHistory(selectedRepositoryId, exactRef, commitLimit);
            }

            @Override
            public Mono<HistorySnapshot> browseDefaultHistory(UUID selectedRepositoryId, int commitLimit) {
                return delegate.browseDefaultHistory(selectedRepositoryId, commitLimit);
            }

            @Override
            public Mono<RepositoryRefPage> discoverRefs(
                    UUID selectedRepositoryId,
                    int branchLimit,
                    int tagLimit, java.util.Optional<String> nameContains,
                    java.util.Optional<RefSearchCursor> continuation, boolean branchesOnly) {
                storageCalls.add(new StorageEvidence(
                        selectedRepositoryId,
                        branchLimit,
                        tagLimit,
                        eventSequence.incrementAndGet()));
                return delegate.discoverRefs(selectedRepositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly);
            }

            @Override
            public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, java.util.Optional<String> term,
                    java.util.Optional<RefSearchCursor> continuation) {
                return delegate.discoverTags(id, limit, term, continuation);
            }
        };
    }

    private void observeStage(UUID selectedRepositoryId, RefDiscoveryStage stage) {
        requireEqual(repositoryId, selectedRepositoryId, "observer RepositoryId");
        stages.add(new StageEvidence(
                stage,
                eventSequence.incrementAndGet(),
                Thread.currentThread().getName()));
    }

    private void requireInvalidLimitConfigurations() {
        int[] admitted = {1024, 8, 16384, 64, 64};
        for (int index = 0; index < admitted.length; index++) {
            int[] zero = admitted.clone();
            zero[index] = 0;
            expectIllegalArgument(() -> limits(zero));
            int[] above = admitted.clone();
            above[index]++;
            expectIllegalArgument(() -> limits(above));
        }
    }

    private static HostedRefLimits limits(int[] values) {
        return new HostedRefLimits(values[0], values[1], values[2], values[3], values[4]);
    }

    private void verifyRequestedBranchLimit() {
        try (IndependentRepository repository = independent("branch-window-65")) {
            assertRejectedWithoutMutation(
                    repository,
                    Reason.REQUEST_LIMIT_EXCEEDED,
                    repository.reader((ignoredId, ignoredStage) -> { })
                            .discoverRefs(repository.repositoryId(), 65, 1),
                    "branch-window-65");
        }
    }

    private void verifyRequestedTagLimit() {
        try (IndependentRepository repository = independent("tag-window-65")) {
            assertRejectedWithoutMutation(
                    repository,
                    Reason.REQUEST_LIMIT_EXCEEDED,
                    repository.reader((ignoredId, ignoredStage) -> { })
                            .discoverRefs(repository.repositoryId(), 1, 65),
                    "tag-window-65");
        }
    }

    private void verifyTotalRefLimit() {
        try (IndependentRepository repository = independent("total-refs-1025")) {
            repository.git().createRefsUnderRefs(1025);
            assertRejectedWithoutMutation(
                    repository,
                    Reason.REF_LIMIT_EXCEEDED,
                    repository.reader((ignoredId, ignoredStage) -> { })
                            .discoverRefs(repository.repositoryId(), 1, 1),
                    "total-refs");
        }
    }

    private void verifyPeelDepthLimit() {
        try (IndependentRepository repository = independent("tag-depth-9")) {
            repository.git().createNestedAnnotatedTag("refs/tags/depth-9", 9);
            assertRejectedWithoutMutation(
                    repository,
                    Reason.TAG_PEEL_DEPTH_EXCEEDED,
                    repository.reader((ignoredId, ignoredStage) -> { })
                            .discoverRefs(repository.repositoryId(), 1, 1),
                    "tag-depth");
        }
    }

    private void verifyTagObjectByteLimit() {
        try (IndependentRepository repository = independent("tag-bytes-16385")) {
            repository.git().createExactSizeAnnotatedTag("refs/tags/oversized", 16385);
            assertRejectedWithoutMutation(
                    repository,
                    Reason.TAG_OBJECT_TOO_LARGE,
                    repository.reader((ignoredId, ignoredStage) -> { })
                            .discoverRefs(repository.repositoryId(), 1, 1),
                    "tag-bytes");
        }
    }

    private void verifyResponseDeterminingRace() {
        try (IndependentRepository repository = independent("ref-race")) {
            RepositoryRefDiscoveryGitFixture fixture = repository.git();
            fixture.createCommit("race-D");
            fixture.createCommit("race-M");
            fixture.setRef("refs/heads/develop", "race-D");
            fixture.setRef("refs/heads/main", "race-M");
            fixture.linkHead("refs/heads/develop");
            Map<String, RepositoryRefDiscoveryGitFixture.RefObservation> beforeRefs =
                    fixture.refsAndUpdateIndexes();
            Map<String, String> beforePhysical = fixture.physicalSnapshot();
            AtomicBoolean moved = new AtomicBoolean();
            RefDiscoveryObserver race = (ignoredId, stage) -> {
                if (stage == RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE
                        && moved.compareAndSet(false, true)) {
                    fixture.moveRef("refs/heads/develop", "race-D", "race-M");
                }
            };
            AtomicInteger emissions = new AtomicInteger();
            expectReason(Reason.REF_STATE_CHANGED, () -> repository.reader(race)
                    .discoverRefs(repository.repositoryId(), 2, 1)
                    .doOnNext(ignored -> emissions.incrementAndGet())
                    .block());
            requireEqual(0, emissions.get(), "race emits no partial projection");
            require(moved.get(), "controlled race seam moved one response-determining ref");

            Map<String, RepositoryRefDiscoveryGitFixture.RefObservation> afterRefs =
                    fixture.refsAndUpdateIndexes();
            requireEqual(beforeRefs.keySet(), afterRefs.keySet(), "race preserves exact ref names");
            for (String exactRef : beforeRefs.keySet()) {
                if ("HEAD".equals(exactRef)) {
                    requireEqual("refs/heads/develop", afterRefs.get(exactRef).symbolicTarget(),
                            "race preserves symbolic HEAD target");
                    requireEqual(fixture.objectId("race-M"), afterRefs.get(exactRef).directObjectId(),
                            "race changes only resolved HEAD OID");
                } else if ("refs/heads/develop".equals(exactRef)) {
                    requireEqual(fixture.objectId("race-M"), afterRefs.get(exactRef).directObjectId(),
                            "controlled branch race target");
                } else {
                    requireEqual(beforeRefs.get(exactRef), afterRefs.get(exactRef),
                            "unrelated ref remains unchanged during race");
                }
            }
            requireEqual(objectFiles(beforePhysical), objectFiles(fixture.physicalSnapshot()),
                    "race and failed discovery do not mutate Git objects");
            exercisedRejects.add("race");
        }
    }

    private void assertRejectedWithoutMutation(
            IndependentRepository repository,
            Reason reason,
            Mono<RepositoryRefSnapshot> result,
            String caseName) {
        Map<String, RepositoryRefDiscoveryGitFixture.RefObservation> refsBefore =
                repository.git().refsAndUpdateIndexes();
        Map<String, String> physicalBefore = repository.git().physicalSnapshot();
        AtomicInteger emissions = new AtomicInteger();
        expectReason(reason, () -> result
                .doOnNext(ignored -> emissions.incrementAndGet())
                .block());
        requireEqual(0, emissions.get(), caseName + " emits no partial projection");
        requireEqual(refsBefore, repository.git().refsAndUpdateIndexes(),
                caseName + " refs and update indexes unchanged");
        requireEqual(physicalBefore, repository.git().physicalSnapshot(),
                caseName + " hosted state unchanged");
        exercisedRejects.add(caseName);
    }

    private IndependentRepository independent(String name) {
        Path root = scenarioRoot.resolve("rejections").resolve(name);
        try {
            Files.createDirectories(root);
        } catch (IOException failure) {
            throw new AssertionError("Cannot create independent rejection root " + name, failure);
        }
        return new IndependentRepository(root);
    }

    private final class IndependentRepository implements AutoCloseable {
        private final UUID independentRepositoryId = UUID.randomUUID();
        private final LocalBareHostedRepositoryProvisioningAdapter independentProvisioning;
        private final RepositoryRefDiscoveryGitFixture independentGit;
        private final List<LocalBareHostedRepositoryReadAdapter> readers = new ArrayList<>();

        private IndependentRepository(Path root) {
            independentProvisioning = new LocalBareHostedRepositoryProvisioningAdapter(
                    root, 1, QUEUE_CAP);
            independentProvisioning.provision(independentRepositoryId).block();
            independentGit = new RepositoryRefDiscoveryGitFixture(
                    independentProvisioning.repositoryDirectory(independentRepositoryId));
        }

        UUID repositoryId() {
            return independentRepositoryId;
        }

        RepositoryRefDiscoveryGitFixture git() {
            return independentGit;
        }

        LocalBareHostedRepositoryReadAdapter reader(RefDiscoveryObserver observer) {
            LocalBareHostedRepositoryReadAdapter reader =
                    new LocalBareHostedRepositoryReadAdapter(
                            independentProvisioning.repositoryDirectory(independentRepositoryId)
                                    .getParent(),
                            1,
                            QUEUE_CAP,
                            refLimits,
                            observer);
            readers.add(reader);
            return reader;
        }

        @Override
        public void close() {
            readers.forEach(LocalBareHostedRepositoryReadAdapter::close);
            independentProvisioning.close();
        }
    }

    private static Map<String, String> objectFiles(Map<String, String> physical) {
        return physical.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith("objects/"))
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, Map.Entry::getValue));
    }

    private static void requireNoJgitProjectionType() {
        for (Class<?> type : List.of(
                RepositoryRefSnapshot.class,
                BornDefaultRef.class,
                DetachedHead.class,
                LocalBranchRef.class,
                TagRef.class,
                LightweightTarget.class,
                AnnotatedTarget.class,
                BoundedRefPage.class)) {
            for (RecordComponent component : type.getRecordComponents()) {
                require(!component.getType().getName().startsWith("org.eclipse.jgit"),
                        "application projection exposes no raw JGit type");
            }
        }
    }

    private static List<String> recordComponentNames(Class<?> recordType) {
        return java.util.Arrays.stream(recordType.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
    }

    private static void requireStrictAscending(List<String> values, String description) {
        for (int index = 1; index < values.size(); index++) {
            require(values.get(index - 1).compareTo(values.get(index)) < 0, description);
        }
    }

    private static Map<String, String> twoColumnRows(DataTable table) {
        return table.asLists(String.class).stream()
                .skip(1)
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        row -> row.get(0), row -> row.get(1)));
    }

    private static int integer(String value) {
        return Integer.parseInt(value);
    }

    private static int bytes(String value) {
        return Integer.parseInt(value.replace(" bytes", ""));
    }

    private static String shortBranchName(String exactRef) {
        return exactRef.substring("refs/heads/".length());
    }

    private static String shortTagName(String exactRef) {
        return exactRef.substring("refs/tags/".length());
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void expectReason(Reason expected, Runnable action) {
        try {
            action.run();
        } catch (RepositoryBrowsingException failure) {
            requireEqual(expected, failure.reason(), "typed repository discovery failure");
            return;
        }
        throw new AssertionError("Expected repository discovery failure " + expected);
    }

    private static void expectIllegalArgument(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid hosted-ref configuration");
    }

    private static void expectUnsupported(Runnable action) {
        try {
            action.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("Expected immutable projection collection");
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() {
        if (hostedReads != null) {
            hostedReads.close();
        }
        if (provisioning != null) {
            provisioning.close();
        }
        if (catalogStore != null) {
            catalogStore.close();
        }
        if (scenarioRoot != null) {
            try (var paths = Files.walk(scenarioRoot)) {
                paths.sorted((left, right) -> right.compareTo(left))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException failure) {
                                throw new IllegalStateException(
                                        "Cannot close REQ-REPO-006 fixture", failure);
                            }
                        });
            } catch (IOException failure) {
                throw new IllegalStateException("Cannot close REQ-REPO-006 fixture", failure);
            }
            scenarioRoot = null;
        }
    }

    private record AuthorizationEvidence(
            String principalId,
            String canonicalRoute,
            UUID repositoryId,
            boolean allowed,
            long event) {
    }

    private record StorageEvidence(
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            long event) {
    }

    private record StageEvidence(
            RefDiscoveryStage stage,
            long event,
            String threadName) {
    }
}
