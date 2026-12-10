package works.magrathea.git.repository.browsing.acceptance;

import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetail;
import java.util.Optional;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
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
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefReadProof;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.BrowseHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.BrowseTreeQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.Limits;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.OpenFileQuery;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Denied;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.acceptance.StableNamespaceGroupFixture;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationOutcome;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryAvailable;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryRequestResult;
import works.magrathea.git.namespace.catalog.application.RequestRepositorySummaryUseCase;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Production-backed Cucumber journey for the coherent repository browsing slice. */
final class RepositoryBrowsingProductionJourney
        implements RepositoryBrowsingAcceptanceHarness.Journey {

    private static final int TREE_LIMIT = 16;
    private static final int HISTORY_LIMIT = 8;
    private static final int BLOB_LIMIT = 4096;
    private static final String READ_PERMISSION = "REPOSITORY_READ";

    private final AtomicLong eventSequence = new AtomicLong();
    private final List<AuthorizationEvidence> authorizations = new ArrayList<>();
    private final List<AuthorizationEvidence> denials = new ArrayList<>();
    private final List<StorageEvidence> storageReads = new ArrayList<>();
    private final List<String> storageThreads = new ArrayList<>();
    private final List<RefReadProof> additionalProofs = new ArrayList<>();
    private final Map<String, String> readmeContents = new HashMap<>();
    private final Map<String, List<String>> historyParents = new HashMap<>();

    private Path scenarioRoot;
    private Path hostedRoot;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private NamespaceCatalogService catalog;
    private RequestRepositorySummaryUseCase repositorySummaries;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private HostedRepositoryReadPort monitoredHostedReads;
    private RepositoryReadAuthorizationPort currentReadAuthorization;
    private RepositoryBrowsingUseCases browsing;
    private RepositoryBrowsingGitFixture git;
    private NamespacePath canonicalPath;
    private NamespacePath groupPath;
    private String canonicalRoute;
    private UUID repositoryId;
    private String allowedPrincipal;

    private String headName;
    private String headRef;
    private String headCommitLabel;
    private boolean snapshotFixturePrepared;
    private TreeSnapshot treeResult;
    private FileSnapshot fileResult;
    private Map<String, String> treeRefsBefore;
    private Map<String, String> treeRefsAfter;
    private Map<String, String> fileRefsBefore;
    private Map<String, String> fileRefsAfter;

    private String historyRef;
    private String historyTipLabel;
    private String unrelatedLabel;
    private String unrelatedFromLabel;
    private boolean historyFixturePrepared;
    private HistorySnapshot historyResult;
    private Map<String, String> historyRefsBefore;

    @Override
    public void resolveCanonicalRoute(String selectedRoute) {
        initialize(selectedRoute);
        var resolved = catalogStore.findRepositoryByCanonicalPath(canonicalPath).block();
        require(resolved != null, "canonical catalog route resolves");
        requireEqual(repositoryId, resolved.repositoryId(), "stable catalog repository UUID");
        requireEqual(selectedRoute, resolved.canonicalPath().canonicalPath(), "canonical route");
    }

    @Override
    public void allowCurrentRead(String permission, String principalId) {
        requireEqual(READ_PERMISSION, permission, "fixed repository read permission");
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
    public void symbolicHeadPointsTo(String selectedHead, String exactRef, String commitLabel) {
        requireEqual("HEAD", selectedHead, "symbolic Git HEAD name");
        headName = selectedHead;
        headRef = exactRef;
        headCommitLabel = commitLabel;
    }

    @Override
    public void rootFileContains(String path, String commitLabel, String content) {
        requireEqual("README.md", path, "exact root README path");
        readmeContents.put(commitLabel, content);
    }

    @Override
    public void browseRoot(String principalId, String selectedRoute) {
        requireEqual(allowedPrincipal, principalId, "authorized browsing principal");
        requireEqual(canonicalRoute, selectedRoute, "canonical browsing route");
        prepareSnapshotFixture();
        treeRefsBefore = git.refsAndTargets();
        treeResult = requireResult(browsing.browseTree(
                new BrowseTreeQuery(principalId, selectedRoute, "")), "tree result");
        treeRefsAfter = git.refsAndTargets();
    }

    @Override
    public void moveRef(String exactRef, String oldCommitLabel, String newCommitLabel) {
        requireEqual(headRef, exactRef, "exact moved branch");
        requireEqual(headCommitLabel, oldCommitLabel, "captured branch label");
        git.moveRef(exactRef, oldCommitLabel, newCommitLabel);
    }

    @Override
    public void openRootFileFromBrowse(String principalId, String path) {
        require(treeResult != null, "tree result precedes file open");
        fileRefsBefore = git.refsAndTargets();
        fileResult = requireResult(browsing.openFile(new OpenFileQuery(
                principalId,
                canonicalRoute,
                treeResult.commitId(),
                path)), "file result");
        fileRefsAfter = git.refsAndTargets();
    }

    @Override
    public void requireEachReadAuthorizedBeforeStorage(String principalId, String permission) {
        requireEqual(READ_PERMISSION, permission, "read permission evidence");
        requireEqual(2, authorizations.size(), "one current authorization per browsing read");
        requireEqual(2, storageReads.size(), "two hosted Git reads");
        for (int index = 0; index < 2; index++) {
            AuthorizationEvidence authorization = authorizations.get(index);
            StorageEvidence storage = storageReads.get(index);
            requireEqual(principalId, authorization.principalId(), "authorization principal");
            requireEqual(repositoryId, authorization.repositoryId(), "authorization stable UUID");
            requireEqual(permission, authorization.permission(), "authorization permission");
            requireEqual(repositoryId, storage.repositoryId(), "UUID-only hosted storage address");
            require(authorization.event() < storage.event(),
                    "authorization completes before hosted Git invocation");
        }
        require(storageThreads.stream().allMatch(name -> name.startsWith("hosted-repository-read-")),
                "all hosted Git reads execute on the dedicated bounded scheduler");

        int storageBeforeDenial = storageReads.size();
        Map<String, String> refsBeforeDenial = git.refsAndTargets();
        expectReason(Reason.ACCESS_DENIED, () -> browsing.browseTree(
                new BrowseTreeQuery("denied-reader", canonicalRoute, "")).block());
        requireEqual(storageBeforeDenial, storageReads.size(), "denied read storage invocations");
        requireEqual(refsBeforeDenial, git.refsAndTargets(), "denied read ref state");
        AuthorizationEvidence denial = denials.getLast();
        requireEqual(repositoryId, denial.repositoryId(), "denial stable UUID resolution");
        requireEqual(permission, denial.permission(), "denial current permission check");
    }

    @Override
    public void requireTreeAndFileAtCommit(String commitLabel) {
        String expectedCommit = git.commitId(commitLabel);
        requireEqual(expectedCommit, treeResult.commitId(), "captured tree commit");
        requireEqual(expectedCommit, fileResult.commitId(), "exact file commit");
        requireEqual(headRef, treeResult.exactRef(), "Git symbolic HEAD target");
        require(!treeResult.commitId().equals(git.commitId("B")),
                "tree snapshot does not move with main");
    }

    @Override
    public void requireTreeEntry(String path) {
        long exactEntries = treeResult.entries().stream()
                .filter(entry -> entry.path().equals(path))
                .count();
        requireEqual(1L, exactEntries, "one exact root tree entry");

        Map<String, String> beforePathProbes = git.refsAndTargets();
        expectFileFailure("../README.md", Reason.INVALID_PATH);
        expectFileFailure("README.md\\nested", Reason.INVALID_PATH);
        expectFileFailure("README.md\u0001", Reason.INVALID_PATH);
        expectFileFailure("docs", Reason.NOT_A_BLOB);
        requireEqual(beforePathProbes, git.refsAndTargets(), "safe-path rejection ref state");
    }

    @Override
    public void requireOpenedContent(String expected, String rejected) {
        String opened = new String(fileResult.bytes(), StandardCharsets.UTF_8);
        requireEqual(expected, opened, "README bytes from captured commit");
        require(!opened.equals(rejected), "moved-main README bytes are not substituted");
    }

    @Override
    public void requireTreeBoundedWithExplicitCompleteness() {
        require(treeResult.entries().size() <= treeResult.configuredLimit(),
                "tree entry bound");
        requireEqual(Completeness.COMPLETE, treeResult.completeness(),
                "complete primary tree result");

        RepositoryBrowsingUseCases oneEntryBrowsing = new RepositoryBrowsingUseCases(
                currentReadAuthorization,
                monitoredHostedReads,
                new Limits(1, HISTORY_LIMIT, BLOB_LIMIT));
        TreeSnapshot truncated = requireResult(oneEntryBrowsing.browseTree(
                new BrowseTreeQuery(allowedPrincipal, canonicalRoute, "")),
                "truncated tree result");
        requireEqual(1, truncated.entries().size(), "bounded truncated tree size");
        requireEqual(Completeness.TRUNCATED, truncated.completeness(),
                "explicit tree truncation");
        additionalProofs.add(truncated.refProof());
    }

    @Override
    public void requireBrowsingRefsUnchanged() {
        requireEqual(treeRefsBefore, treeRefsAfter, "refs across tree read");
        requireEqual(fileRefsBefore, fileRefsAfter, "refs across exact-commit file read");
        require(treeResult.refProof().unchanged(), "tree read unchanged-ref proof");
        require(fileResult.refProof().unchanged(), "file read unchanged-ref proof");
        require(additionalProofs.stream().allMatch(RefReadProof::unchanged),
                "additional browsing unchanged-ref proofs");
    }

    @Override
    public void exactRefPointsToMerge(String exactRef, String commitLabel) {
        historyRef = exactRef;
        historyTipLabel = commitLabel;
    }

    @Override
    public void commitHasParent(String commitLabel, String parentLabel) {
        historyParents.put(commitLabel, List.of(parentLabel));
    }

    @Override
    public void mergeHasParents(String commitLabel, String firstParent, String secondParent) {
        historyParents.put(commitLabel, List.of(firstParent, secondParent));
    }

    @Override
    public void unrelatedCommit(String commitLabel, String reachableFromLabel) {
        unrelatedLabel = commitLabel;
        unrelatedFromLabel = reachableFromLabel;
    }

    @Override
    public void browseHistory(String principalId, String exactRef) {
        requireEqual(allowedPrincipal, principalId, "authorized history principal");
        requireEqual(historyRef, exactRef, "exact requested history ref");
        prepareHistoryFixture();
        historyRefsBefore = git.refsAndTargets();
        historyResult = requireResult(browsing.browseHistory(
                new BrowseHistoryQuery(principalId, canonicalRoute, exactRef)),
                "history result");
    }

    @Override
    public void requireHistoryAuthorizedBeforeStorage(String principalId, String permission) {
        requireEqual(READ_PERMISSION, permission, "history permission evidence");
        AuthorizationEvidence authorization = authorizations.getFirst();
        StorageEvidence storage = storageReads.getFirst();
        requireEqual(principalId, authorization.principalId(), "history authorization principal");
        requireEqual(repositoryId, authorization.repositoryId(), "history authorization UUID");
        requireEqual(permission, authorization.permission(), "history authorization permission");
        requireEqual(repositoryId, storage.repositoryId(), "history UUID-only storage address");
        require(authorization.event() < storage.event(),
                "history authorization completes before hosted Git invocation");
        require(storageThreads.getFirst().startsWith("hosted-repository-read-"),
                "history uses dedicated bounded scheduler");

        int storageBeforeDenial = storageReads.size();
        expectReason(Reason.ACCESS_DENIED, () -> browsing.browseHistory(
                new BrowseHistoryQuery("denied-reader", canonicalRoute, historyRef)).block());
        requireEqual(storageBeforeDenial, storageReads.size(), "denied history storage invocations");
    }

    @Override
    public void requireCapturedHistoryTip(String commitLabel) {
        requireEqual(git.commitId(commitLabel), historyResult.capturedTip(),
                "captured exact main tip");
        requireEqual(historyRef, historyResult.exactRef(), "exact history ref");
    }

    @Override
    public void requireCommitsExactlyOnce(String labels) {
        List<String> expectedLabels = List.of(labels.split(","));
        List<String> resultIds = historyResult.commits().stream()
                .map(commit -> commit.objectId())
                .toList();
        requireEqual(expectedLabels.size(), resultIds.size(), "complete reachable commit count");
        for (String label : expectedLabels) {
            String id = git.commitId(label);
            requireEqual(1L, resultIds.stream().filter(id::equals).count(),
                    "reachable commit " + label + " appears exactly once");
        }

        HistorySnapshot repeated = requireResult(browsing.browseHistory(
                new BrowseHistoryQuery(allowedPrincipal, canonicalRoute, historyRef)),
                "repeated deterministic history result");
        requireEqual(historyResult.commits(), repeated.commits(),
                "deterministic bounded history materialization");
        additionalProofs.add(repeated.refProof());
    }

    @Override
    public void requireSideHistory(String commitLabel) {
        String sideId = git.commitId(commitLabel);
        require(historyResult.commits().stream().anyMatch(commit -> commit.objectId().equals(sideId)),
                "merged side history is reachable");
    }

    @Override
    public void requireCommitExcluded(String commitLabel) {
        requireEqual(unrelatedLabel, commitLabel, "unrelated fixture label");
        requireEqual(historyTipLabel, unrelatedFromLabel, "unrelated reachability root");
        String unrelatedId = git.commitId(commitLabel);
        require(historyResult.commits().stream()
                        .noneMatch(commit -> commit.objectId().equals(unrelatedId)),
                "unreachable commit is excluded");
    }

    @Override
    public void requireHistoryBoundedWithExplicitCompleteness() {
        require(historyResult.commits().size() <= historyResult.configuredLimit(),
                "history commit bound");
        requireEqual(Completeness.COMPLETE, historyResult.completeness(),
                "complete primary history result");

        RepositoryBrowsingUseCases twoCommitBrowsing = new RepositoryBrowsingUseCases(
                currentReadAuthorization,
                monitoredHostedReads,
                new Limits(TREE_LIMIT, 2, BLOB_LIMIT));
        HistorySnapshot truncated = requireResult(twoCommitBrowsing.browseHistory(
                new BrowseHistoryQuery(allowedPrincipal, canonicalRoute, historyRef)),
                "truncated history result");
        requireEqual(2, truncated.commits().size(), "bounded truncated history size");
        requireEqual(Completeness.TRUNCATED, truncated.completeness(),
                "explicit history truncation");
        requireEqual(historyResult.capturedTip(), truncated.capturedTip(),
                "truncated result captured tip");
        additionalProofs.add(truncated.refProof());
    }

    @Override
    public void requireHistoryRefsUnchanged() {
        requireEqual(historyRefsBefore, git.refsAndTargets(),
                "all exact refs and targets across history reads");
        require(historyResult.refProof().unchanged(), "history unchanged-ref proof");
        require(additionalProofs.stream().allMatch(RefReadProof::unchanged),
                "additional history unchanged-ref proofs");
    }

    private void initialize(String selectedRoute) {
        if (scenarioRoot != null) {
            requireEqual(canonicalRoute, selectedRoute, "single canonical scenario route");
            return;
        }
        try {
            canonicalRoute = selectedRoute;
            canonicalPath = path(selectedRoute);
            List<String> segments = canonicalPath.segments();
            require(segments.size() > 1, "repository route includes a group and name");
            groupPath = new NamespacePath(List.copyOf(segments.subList(0, segments.size() - 1)));
            String repositoryName = segments.getLast();

            scenarioRoot = Path.of(
                    "target", "req-repo-002-003", UUID.randomUUID().toString());
            Files.createDirectories(scenarioRoot);
            hostedRoot = scenarioRoot.resolve("hosted");
            catalogStore = new SqliteNamespaceCatalogAdapter(
                    "jdbc:sqlite:" + scenarioRoot.resolve("catalog.sqlite"), 1, 32);
            catalogStore.initialize().block();
            catalog = new NamespaceCatalogService(catalogStore, catalogStore);
            catalog.createHierarchy(groupPath).block();
            StableNamespaceGroupFixture.ensure(catalogStore, groupPath);
            var creation = catalog.createForAuthorizedCollaborator(
                            new CreateRepositoryCommand(groupPath, repositoryName))
                    .block();
            require(creation != null, "catalog repository creation");
            repositoryId = creation.repositoryId();
            requireEqual(selectedRoute, creation.canonicalPath(), "created canonical route");

            provisioning = new LocalBareHostedRepositoryProvisioningAdapter(hostedRoot, 1, 32);
            provisioning.provision(repositoryId).block();
            git = new RepositoryBrowsingGitFixture(
                    provisioning.repositoryDirectory(repositoryId));
            repositorySummaries = new RequestRepositorySummaryUseCase(
                    catalogStore, catalogStore);
            currentReadAuthorization = this::authorizeCurrentRead;
            hostedReads = new LocalBareHostedRepositoryReadAdapter(hostedRoot, 2, 32);
            monitoredHostedReads = monitored(hostedReads);
            browsing = new RepositoryBrowsingUseCases(
                    currentReadAuthorization,
                    monitoredHostedReads,
                    new Limits(TREE_LIMIT, HISTORY_LIMIT, BLOB_LIMIT));
        } catch (Exception failure) {
            close();
            throw new IllegalStateException("Cannot initialize repository browsing journey", failure);
        }
    }

    private Mono<Decision> authorizeCurrentRead(String principalId, String selectedRoute) {
        return repositorySummaries.request(principalId, path(selectedRoute))
                .map(result -> authorizationDecision(principalId, result))
                .switchIfEmpty(Mono.fromSupplier(Denied::new));
    }

    private Decision authorizationDecision(
            String principalId,
            RepositorySummaryRequestResult result) {
        long event = eventSequence.incrementAndGet();
        if (result instanceof RepositorySummaryAvailable available
                && available.authorizationDecision().outcome()
                        == RepositoryAuthorizationOutcome.ALLOWED) {
            AuthorizationEvidence evidence = new AuthorizationEvidence(
                    principalId,
                    available.summary().repositoryId(),
                    available.authorizationDecision().permission().name(),
                    event);
            authorizations.add(evidence);
            return new Allowed(evidence.repositoryId());
        }
        UUID deniedRepository = result.authorizationDecision().repositoryId();
        denials.add(new AuthorizationEvidence(
                principalId, deniedRepository, READ_PERMISSION, event));
        return new Denied();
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
                recordStorage("TREE_AT_COMMIT", id);
                return observeThread(delegate.browseTreeAtCommit(id, commit, path, limit));
            }

            @Override
            public Mono<HistorySnapshot> browseHistoryAtCommit(UUID id, String commit, int limit) {
                recordStorage("HISTORY_AT_COMMIT", id);
                return observeThread(delegate.browseHistoryAtCommit(id, commit, limit));
            }

            @Override
            public Mono<TreeSnapshot> browseTree(
                    UUID selectedRepositoryId,
                    String treePath,
                    int entryLimit) {
                recordStorage("TREE", selectedRepositoryId);
                return observeThread(delegate.browseTree(
                        selectedRepositoryId, treePath, entryLimit));
            }

            @Override
            public Mono<FileSnapshot> openFileAtCommit(
                    UUID selectedRepositoryId,
                    String commitId,
                    String path,
                    int maximumBlobBytes) {
                recordStorage("FILE", selectedRepositoryId);
                return observeThread(delegate.openFileAtCommit(
                        selectedRepositoryId, commitId, path, maximumBlobBytes));
            }

            @Override
            public Mono<HistorySnapshot> browseHistory(
                    UUID selectedRepositoryId,
                    String exactRef,
                    int commitLimit) {
                recordStorage("HISTORY", selectedRepositoryId);
                return observeThread(delegate.browseHistory(
                        selectedRepositoryId, exactRef, commitLimit));
            }

            @Override
            public Mono<HistorySnapshot> browseDefaultHistory(UUID selectedRepositoryId, int commitLimit) {
                recordStorage("HISTORY", selectedRepositoryId);
                return observeThread(delegate.browseDefaultHistory(selectedRepositoryId, commitLimit));
            }

            @Override
            public Mono<RepositoryRefPage> discoverRefs(
                    UUID selectedRepositoryId,
                    int branchLimit,
                    int tagLimit, java.util.Optional<String> nameContains,
                    java.util.Optional<RefSearchCursor> continuation, boolean branchesOnly) {
                recordStorage("REFS", selectedRepositoryId);
                return observeThread(delegate.discoverRefs(
                        selectedRepositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly));
            }

            @Override
            public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, java.util.Optional<String> term,
                    java.util.Optional<RefSearchCursor> continuation) {
                recordStorage("TAGS", id);
                return observeThread(delegate.discoverTags(id, limit, term, continuation));
            }
        };
    }

    private void recordStorage(String operation, UUID selectedRepositoryId) {
        storageReads.add(new StorageEvidence(
                operation, selectedRepositoryId, eventSequence.incrementAndGet()));
    }

    private <T> Mono<T> observeThread(Mono<T> read) {
        return read.doOnEach(signal -> {
            if (signal.isOnNext() || signal.isOnError()) {
                storageThreads.add(Thread.currentThread().getName());
            }
        });
    }

    private void prepareSnapshotFixture() {
        if (snapshotFixturePrepared) return;
        requireEqual("HEAD", headName, "recorded symbolic HEAD");
        require(readmeContents.containsKey(headCommitLabel), "README at captured commit");
        require(readmeContents.containsKey("B"), "README at moved commit");
        git.createReadmeCommit(
                headCommitLabel,
                List.of(),
                readmeContents.get(headCommitLabel),
                true);
        git.createReadmeCommit(
                "B",
                List.of(headCommitLabel),
                readmeContents.get("B"),
                true);
        git.setRef(headRef, headCommitLabel);
        String headState = git.refsAndTargets().get("HEAD");
        requireEqual(headRef + "\u0000" + git.commitId(headCommitLabel), headState,
                "symbolic HEAD and exact target");
        snapshotFixturePrepared = true;
    }

    private void prepareHistoryFixture() {
        if (historyFixturePrepared) return;
        requireEqual("refs/heads/main", historyRef, "exact main history ref");
        require(unrelatedLabel != null, "unrelated history fixture");
        createHistoryCommit(historyTipLabel, new HashSet<>());
        createHistoryCommit(unrelatedLabel, new HashSet<>());
        git.setRef(historyRef, historyTipLabel);
        historyFixturePrepared = true;
    }

    private void createHistoryCommit(String label, Set<String> active) {
        if (historyCommitExists(label)) return;
        require(active.add(label), "acyclic history fixture");
        List<String> parents = historyParents.getOrDefault(label, List.of());
        for (String parent : parents) {
            createHistoryCommit(parent, active);
        }
        git.createHistoryCommit(label, parents);
        active.remove(label);
    }

    private boolean historyCommitExists(String label) {
        try {
            git.commitId(label);
            return true;
        } catch (AssertionError missing) {
            return false;
        }
    }

    private void expectFileFailure(String path, Reason reason) {
        expectReason(reason, () -> browsing.openFile(new OpenFileQuery(
                allowedPrincipal,
                canonicalRoute,
                treeResult.commitId(),
                path)).block());
    }

    private static void expectReason(Reason expected, Runnable action) {
        try {
            action.run();
        } catch (RepositoryBrowsingException failure) {
            requireEqual(expected, failure.reason(), "typed browsing failure");
            return;
        }
        throw new AssertionError("Expected repository browsing failure " + expected);
    }

    private static <T> T requireResult(Mono<T> result, String description) {
        return requireValue(result::block, description);
    }

    private static <T> T requireValue(Supplier<T> supplier, String description) {
        T value = supplier.get();
        if (value == null) {
            throw new AssertionError("Expected " + description);
        }
        return value;
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() {
        if (hostedReads != null) hostedReads.close();
        if (provisioning != null) provisioning.close();
        if (catalogStore != null) catalogStore.close();
        if (scenarioRoot != null) {
            try (var paths = Files.walk(scenarioRoot)) {
                paths.sorted((left, right) -> right.compareTo(left))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException failure) {
                                throw new IllegalStateException(
                                        "Cannot close repository browsing fixture resources",
                                        failure);
                            }
                        });
            } catch (IOException failure) {
                throw new IllegalStateException(
                        "Cannot close repository browsing fixture resources", failure);
            }
            scenarioRoot = null;
        }
    }

    private record AuthorizationEvidence(
            String principalId,
            UUID repositoryId,
            String permission,
            long event) {
    }

    private record StorageEvidence(String operation, UUID repositoryId, long event) {
    }
}
