package works.magrathea.git.architecture.acceptance;

import works.magrathea.git.git.repository.application.BranchActivity;
import works.magrathea.git.git.repository.application.RefProtectionPort;
import works.magrathea.git.git.repository.application.RefProtectionPort.Namespace;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagInventoryEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagObjectSelection;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LightweightTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.GitObjectKind;
import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitCommitAuthors;
import works.magrathea.git.git.repository.application.RepositoryPushActivity;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetail;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetailQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDiffContext;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathHistoryMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitFileFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCopyMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonRenameMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ContainingBranches;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ContainingTags;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefContainmentWindow;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.MergeCombinedDiff;
import java.util.Optional;
import java.time.Instant;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparisonQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchFeed;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchMatch;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchResult;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTraversal;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchMatch;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchResult;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlame;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparedFiles;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitSide;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCopyMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import java.util.function.Supplier;
import java.util.function.Function;
import java.nio.ByteBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.CommitIdPrefix;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.FileAttachment;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.*;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.SourceArchive;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase;

/** Controlled-port integration contract; real SQLite/JGit/browser behavior remains in its existing stories. */
public final class StableRepositoryReadBoundarySteps {
    private static final String TAG = "refs/tags/v2";
    private static final UUID ID = UUID.fromString("21f070a9-7bfa-4d26-9451-cc8c5795f842");
    private static final UUID OTHER = UUID.fromString("40e6c403-2815-4efc-a678-97d867f17e24");
    private static final String PRINCIPAL = "read-boundary-operator";
    private static final String OID = "1234567890123456789012345678901234567890";
    private static final String PATCH_BASE = "1".repeat(40);
    private static final String REF = "refs/heads/development";
    private static final RefSearchCursor REF_CONTINUATION = new RefSearchCursor(1, "1".repeat(64));
    private static final String ROUTE = "team/project";
    private static final RefReadProof PROOF = new RefReadProof(List.of(), List.of());
    private final List<String> calls = new ArrayList<>();
    private final RuntimeException failure = new IllegalStateException("Controlled port failure");
    private boolean allowed = true;
    private boolean visible = true;
    private boolean revokeAfterContext;
    private boolean wrongContext;
    private boolean wrongSnapshot;
    private boolean wrongCommit;
    private boolean wrongHistoryPath;
    private boolean wrongArchiveFormat;
    private boolean wrongHistoryWindow;
    private boolean wrongBase;
    private boolean wrongMethod;
    private boolean wrongDiffBase;
    private String failureStage = "";
    private String requestedTree = "";
    private String treeFault = "";
    private String operation;
    private Mono<?> publisher;
    private StableRepositoryBrowsingUseCases browsing;
    private StableRepositoryRefDiscoveryUseCase refs;

    @Given("a bounded {string} read using controlled catalog and Git application ports")
    public void readBoundary(String operation) {
        this.operation = operation;
        StableRepositoryRefDiscoveryContextPort context = (principal, id) -> Mono.defer(() -> {
            require(PRINCIPAL.equals(principal) && ID.equals(id), "Context received a different identity");
            calls.add("context");
            if (failureStage.equals("context")) return Mono.error(failure);
            if (!visible) return Mono.empty();
            if (revokeAfterContext) allowed = false;
            return Mono.just(new StableRepositoryRefDiscoveryContextPort.RepositoryContext(wrongContext ? OTHER : id, ROUTE));
        });
        StableRepositoryRefDiscoveryAuthorizationPort authorization = (principal, id) -> Mono.defer(() -> {
            require(PRINCIPAL.equals(principal) && ID.equals(id), "Authorization received a different identity");
            calls.add("authorize");
            if (failureStage.equals("authorize")) return Mono.error(failure);
            return Mono.just(allowed ? new StableRepositoryRefDiscoveryAuthorizationPort.Allowed()
                    : new StableRepositoryRefDiscoveryAuthorizationPort.Denied());
        });
        HostedRepositoryReadPort hosted = new HostedRepositoryReadPort() {
            public Mono<TreeSnapshot> browseTree(UUID id, String path, int limit) {
                require(operation.equals("tree") && path.equals(requestedTree) && limit == 7, "Tree parameters changed");
                return content(id, () -> treeSnapshot(REF, OID, path, limit));
            }
            public Mono<FileSnapshot> openFileAtCommit(UUID id, String commit, String path, int limit) {
                require((List.of("file", "file-raw").contains(operation)) && commit.equals(OID)
                        && path.equals("README.md") && limit == (operation.equals("file") ? 1024 : 1024 * 1024),
                        "Exact-file parameters changed");
                var blob = new FileBlobIdentity(snapshotId(), snapshotCommit(), wrongHistoryPath ? "other" : path, OID);
                if (failureStage.equals("preview-limit")) {
                    return content(id, () -> blob).flatMap(selected -> Mono.error(new RepositoryBrowsingException.FilePreviewLimit(selected)));
                }
                return content(id, () -> new FileSnapshot(blob,
                        wrongHistoryWindow ? new byte[limit + 1] : "# Project\n".getBytes(StandardCharsets.UTF_8), PROOF));
            }
            @Override
            public Mono<FileAttachment> openFileAttachment(UUID id, String commit, String path, long maximumBytes) {
                require(operation.equals("file-download") && commit.equals(OID) && path.equals("README.md")
                        && maximumBytes == 32L * 1024 * 1024, "Exact attachment parameters changed");
                return content(id, () -> new FileAttachment(snapshotId(), snapshotCommit(),
                        wrongHistoryPath ? "other" : path, OID, wrongHistoryWindow ? maximumBytes + 1 : 1,
                        (offset, size) -> Flux.just(ByteBuffer.wrap(new byte[] {1}))));
            }
            @Override
            public <T> Mono<T> withSourceArchive(UUID id, String commit, String path, SourceArchive.Format format,
                    Function<SourceArchive, Mono<T>> consume) {
                require(operation.startsWith("source-archive") && format == archiveFormat() && commit.equals(OID) && path.equals("docs"),
                        "Archive parameters changed");
                var returnedFormat = wrongArchiveFormat
                        ? (format == SourceArchive.Format.ZIP ? SourceArchive.Format.TAR_GZ : SourceArchive.Format.ZIP)
                        : format;
                return content(id, () -> new SourceArchive(snapshotId(), snapshotCommit(),
                        wrongHistoryPath ? "other" : path, returnedFormat, "1".repeat(64), 1,
                        (offset, length) -> Flux.just(ByteBuffer.wrap(new byte[] {1}))))
                        .flatMap(consume);
            }
            public Mono<GitRepositoryStatistics> statistics(UUID id) {
                return content(id, () -> new GitRepositoryStatistics(snapshotId(), REF, Optional.of(OID), java.time.Instant.EPOCH,
                    new GitRepositoryStatistics.Exact(1), new GitRepositoryStatistics.Exact(0), new GitRepositoryStatistics.Exact(1)));
            }
            @Override
            public Mono<GitSourceInventory> defaultBranchSource(UUID id) {
                return content(id, () -> new GitSourceInventory(snapshotId(), REF, Optional.of(OID),
                        GitSourceInventory.Status.COMPLETE, List.of()));
            }

            @Override
            public Mono<GitSourceInventory.Selection> defaultBranchSourceSelection(UUID id) {
                return content(id, () -> new GitSourceInventory.Selection(snapshotId(), REF, Optional.of(OID)));
            }

            public Mono<BranchFeed> branchFeed(UUID id, String ref) {
                require(operation.equals("branch-feed") && REF.equals(ref), "Feed branch changed");
                return content(id, () -> new BranchFeed(snapshotId(), wrongHistoryPath ? "refs/heads/other" : ref,
                        OID, List.of(new CommitSnapshot(OID, List.of(), Optional.empty()))));
            }
            public Mono<GitCommitAuthors> commitAuthors(UUID id, String commitId) {
                require(operation.equals("commit-authors") && OID.equals(commitId), "Git author commit changed");
                return content(id, () -> new GitCommitAuthors(snapshotId(), snapshotCommit(), 1, false,
                        List.of(new GitCommitAuthors.Author("Ada", 1)),
                        Optional.of(List.of(new GitCommitAuthors.DatedCommit(Instant.EPOCH, Optional.of("Ada"))))));
            }
            public Mono<CommitSearchPage> searchCommits(UUID id, CommitSearchQuery query) {
                boolean patternSearch = operation.equals("commit-pattern-search");
                boolean objectSearch = operation.equals("commit-object-search");
                boolean literalSearch = operation.equals("commit-search");
                require((patternSearch || objectSearch || literalSearch) && OID.equals(query.commitId())
                        && query.author().equals(Optional.of("Ada"))
                        && query.traversal() == CommitTraversal.FIRST_PARENT && query.path().equals(Optional.of("docs"))
                        && query.changedText().equals(literalSearch ? Optional.of("-Dflag") : Optional.empty())
                        && query.patchPattern().equals(patternSearch ? Optional.of("^setting=") : Optional.empty())
                        && query.changedObject().equals(objectSearch ? Optional.of(OID) : Optional.empty())
                        && query.excludeCommit().equals(literalSearch ? Optional.of("c".repeat(40)) : Optional.empty())
                        && query.pathHistory() == (literalSearch ? PathHistoryMode.FULL : PathHistoryMode.SIMPLIFIED)
                        && query.ancestryPath() == literalSearch
                        && query.commitType() == (literalSearch ? CommitTypeFilter.MERGES : CommitTypeFilter.ALL),
                        "Search criteria changed");
                var returned = new CommitSearchQuery(snapshotCommit(), wrongHistoryPath ? Optional.empty() : query.author(),
                        query.message(), query.since(), query.until(), wrongMethod ? CommitTraversal.ALL_PARENTS : query.traversal(),
                        wrongHistoryWindow ? Optional.of("other") : query.cursor(),
                        failureStage.equals("wrong-search-path") ? Optional.of("src") : query.path(),
                        failureStage.equals("wrong-changed-text") ? Optional.of("another term") : query.changedText(),
                        failureStage.equals("wrong-patch-pattern") ? Optional.of("^different=") : query.patchPattern(),
                        failureStage.equals("wrong-changed-object") ? Optional.of("b".repeat(40)) : query.changedObject(),
                        failureStage.equals("wrong-commit-type") ? CommitTypeFilter.ALL : query.commitType(),
                        failureStage.equals("wrong-exclude-commit") ? Optional.empty() : query.excludeCommit(),
                        failureStage.equals("wrong-path-history") ? PathHistoryMode.SIMPLIFIED : query.pathHistory(),
                        query.ancestryPath() && !List.of("wrong-exclude-commit", "wrong-ancestry-path").contains(failureStage));
                return content(id, () -> new CommitSearchPage(snapshotId(), returned, List.of(),
                        works.magrathea.git.git.repository.application.RepositoryBrowsingResults.SearchStatus.COMPLETE, Optional.empty()));
            }
            @Override
            public Mono<FileSearchResult> searchFiles(UUID id, FileSearchQuery query) {
                var expectedScope = operation.equals("file-search") ? Optional.<String>empty() : Optional.of("docs");
                int expectedPage = operation.equals("file-search-page") ? 2 : 1;
                require(List.of("file-search", "scoped-file-search", "file-search-page").contains(operation) && OID.equals(query.commitId())
                                && query.term().equals("read") && query.path().equals(expectedScope) && query.page() == expectedPage,
                        "File search criteria changed");
                var scope = failureStage.equals("wrong-search-path") ? Optional.of("docs-other") : query.path();
                var path = wrongHistoryWindow ? (expectedScope.isPresent() ? "docs-other/README.md" : "../README.md") : "docs/README.md";
                int page = failureStage.equals("wrong-file-search-page") ? 1 : query.page();
                return content(id, () -> new FileSearchResult(snapshotId(),
                        new FileSearchQuery(snapshotCommit(), wrongHistoryPath ? "other" : query.term(), scope, page),
                        List.of(new FileSearchMatch(path, TreeEntryKind.BLOB)),
                        FileSearchStatus.COMPLETE));
            }
            public Mono<CodeSearchResult> searchCode(UUID id, CodeSearchQuery query, int maximumBlobBytes) {
                require(operation.equals("code-search") && OID.equals(query.commitId()) && query.term().equals("search")
                                && query.path().equals(Optional.of("docs")) && query.mode() == CodeSearchMode.WHOLE_WORD
                                && maximumBlobBytes == 1024 * 1024,
                        "Code search criteria changed");
                var match = new CodeSearchMatch(wrongHistoryPath ? "docs-other/README.md" : "docs/README.md",
                        12, wrongHistoryWindow ? "unrelated preview" : "exact search preview");
                var returnedPath = failureStage.equals("wrong-search-path") ? Optional.of("src") : query.path();
                return content(id, () -> new CodeSearchResult(snapshotId(),
                        new CodeSearchQuery(snapshotCommit(), query.term(), returnedPath,
                                failureStage.equals("wrong-code-search-mode") ? CodeSearchMode.SUBSTRING : query.mode()),
                        List.of(match), FileSearchStatus.COMPLETE));
            }
            public Mono<FileBlame> blame(UUID id, BlameQuery query) {
                require(operation.equals("blame") && OID.equals(query.commitId()) && query.path().equals("README.md")
                        && query.start() == 1 && query.mode() == BlameMode.REPOSITORY && query.traceMovement()
                        && query.ignoreWhitespace() && query.traversal() == CommitTraversal.FIRST_PARENT, "Blame query changed");
                return content(id, () -> new FileBlame(snapshotId(),
                        new BlameQuery(snapshotCommit(), wrongHistoryPath ? "other.md" : query.path(),
                                wrongHistoryWindow ? 7 : query.start(), wrongMethod ? BlameMode.ALL : query.mode(),
                                query.traceMovement() && !failureStage.equals("wrong-blame-movement"),
                                query.ignoreWhitespace() && !failureStage.equals("wrong-blame-whitespace"),
                                failureStage.equals("wrong-blame-traversal") ? CommitTraversal.ALL_PARENTS : query.traversal()),
                        BlameStatus.BINARY, Optional.empty(), List.of()));
            }
            public Mono<FileHistoryPage> fileHistory(UUID id, FileHistoryQuery query) {
                require(operation.equals("file-history") && OID.equals(query.commitId()) && query.path().equals("README.md")
                        && query.traversal() == CommitTraversal.FIRST_PARENT, "File history query changed");
                return content(id, () -> new FileHistoryPage(snapshotId(), new FileHistoryQuery(snapshotCommit(), wrongHistoryPath ? "other.md" : query.path(),
                        wrongHistoryWindow ? Optional.of(java.time.LocalDate.of(2025, 1, 1)) : query.since(), query.until(), query.cursor(),
                        failureStage.equals("wrong-history-traversal") ? CommitTraversal.ALL_PARENTS : query.traversal()), List.of(),
                        works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryStatus.COMPLETE, Optional.empty()));
            }
            @Override
            public Mono<RevisionComparison> compare(UUID id, RevisionComparisonQuery query) {
                if (query.diffContext() == CommitDiffContext.STANDARD) return HostedRepositoryReadPort.super.compare(id, query);
                require(operation.equals("compare-context") && query.base().equals(PATCH_BASE) && query.head().equals(OID)
                        && query.method() == ComparisonMethod.MERGE_BASE && query.commitPage().equals(ComparisonCommitPage.FIRST)
                        && query.filePage().equals(ComparisonFilePage.FIRST) && query.copyMode() == ComparisonCopyMode.OFF
                        && query.path().equals(Optional.of(new ComparisonPath("src"))) && query.ignoreWhitespace()
                        && query.commitSide() == ComparisonCommitSide.BASE && query.ancestor().equals(Optional.of(PATCH_BASE))
                        && query.markEquivalentPatches() && query.renameMode() == ComparisonRenameMode.OFF,
                        "Expanded comparison selection changed");
                var context = wrongHistoryWindow ? CommitDiffContext.STANDARD : query.diffContext();
                return content(id, () -> new RevisionComparison(snapshotId(), query.base(), snapshotCommit(), query.method(),
                        works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonGraphStatus.COMPLETE,
                        List.of(failureStage.equals("wrong-comparison-ancestor") ? OID : PATCH_BASE),
                        Optional.of(0), Optional.of(0), query.commitPage(), List.of(), false, Optional.of(query.base()),
                        new ComparedFiles(query.filePage(), List.of(), 0, false), Optional.of(""), query.copyMode(), false, query.path(),
                        query.ignoreWhitespace(), context,
                        failureStage.equals("wrong-comparison-side") ? ComparisonCommitSide.HEAD : query.commitSide(),
                        query.ancestor(), Optional.empty(), failureStage.equals("missing-patch-equivalence") ? Optional.empty()
                                : Optional.of(new ComparisonPatchEquivalence(PatchEquivalenceStatus.AVAILABLE, List.of())),
                        failureStage.equals("wrong-comparison-renames") ? ComparisonRenameMode.DETECT : query.renameMode()));
            }

            public Mono<RevisionComparison> compare(UUID id, String base, String head, ComparisonMethod method,
                    ComparisonCommitPage commitPage, ComparisonFilePage filePage, boolean detectCopies, Optional<ComparisonPath> path) {
                require(operation.equals("compare") && base.equals(OID) && head.equals(OID)
                        && method == ComparisonMethod.DIRECT && commitPage.equals(ComparisonCommitPage.FIRST)
                        && filePage.equals(ComparisonFilePage.FIRST) && !detectCopies && path.equals(Optional.of(new ComparisonPath("src"))),
                        "Comparison parameters changed");
                return content(id, () -> new RevisionComparison(snapshotId(), wrongBase ? "0".repeat(40) : base,
                        snapshotCommit(), wrongMethod ? ComparisonMethod.MERGE_BASE : method,
                        works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonGraphStatus.COMPLETE,
                        Optional.of(base), Optional.of(0), Optional.of(0), wrongHistoryWindow ? new ComparisonCommitPage(2) : commitPage,
                        List.of(), false, Optional.of(wrongDiffBase ? "0".repeat(40) : base),
                        new ComparedFiles(failureStage.equals("wrong-file-page") ? new ComparisonFilePage(2) : filePage,
                                List.of(), 0, false), Optional.of(""), failureStage.equals("wrong-copy-selection")
                                ? ComparisonCopyMode.ALL_SOURCES : ComparisonCopyMode.OFF, false,
                        failureStage.equals("wrong-comparison-path") ? Optional.of(new ComparisonPath("docs")) : path,
                        failureStage.equals("wrong-whitespace")));
            }

            public Mono<CommitDetail> inspectCommit(UUID id, String commit, Optional<String> parent) {
                return inspectCommit(id, commit, parent, false);
            }

            @Override
            public Mono<CommitDetail> inspectCommit(UUID id, String commit, Optional<String> parent, boolean ignoreWhitespace) {
                return inspectCommit(id, commit, parent, ignoreWhitespace, ComparisonFilePage.FIRST);
            }

            @Override
            public Mono<CommitDetail> inspectCommit(UUID id, String commit, Optional<String> parent, boolean ignoreWhitespace,
                    ComparisonFilePage page) {
                String expectedOperation = page.number() > 1 ? "commit-file-page" : ignoreWhitespace ? "commit-whitespace" : "commit-detail";
                require(operation.equals(expectedOperation)
                        && OID.equals(commit) && parent.isEmpty(), "Detail parameters changed");
                var branch = new LocalBranchRef(REF, "development", failureStage.equals("wrong-commit-branch") ? "0".repeat(40) : commit);
                var tag = new TagRef(TAG, "v2", new LightweightTarget(commit,
                        failureStage.equals("wrong-commit-tag-type") ? GitObjectKind.BLOB : GitObjectKind.COMMIT));
                var refs = new CommitReferences(new BoundedRefPage<>(List.of(branch), CommitReferences.WINDOW_LIMIT, false),
                        new BoundedRefPage<>(List.of(tag), CommitReferences.WINDOW_LIMIT, false));
                var returnedPage = wrongHistoryWindow ? ComparisonFilePage.FIRST : page;
                var changes = returnedPage.number() == 1 ? List.<FileChange>of() : List.of(
                        new FileChange("later.txt", "ADD", 0, 0100644, "0".repeat(40), OID, PatchStatus.TEXT, ""));
                var files = new ComparedFiles(returnedPage, changes, returnedPage.offset() + changes.size(), false);
                return content(id, () -> new CommitDetail(snapshotId(), new CommitSnapshot(snapshotCommit(), List.of(), Optional.empty()),
                        "", Optional.empty(), files, Optional.of(refs), java.util.Set.of(), false, ignoreWhitespace && !wrongHistoryWindow));
            }

            @Override
            public Mono<CommitDetail> inspectCommit(UUID id, CommitDetailQuery query) {
                if (query.diffContext() == CommitDiffContext.EXPANDED) {
                    require(operation.equals("commit-diff-context") && query.commitId().equals(OID)
                            && query.parentId().equals(Optional.of(PATCH_BASE)) && query.filePage().equals(ComparisonFilePage.FIRST)
                            && query.fileFilter().isEmpty() && !query.ignoreWhitespace() && query.copyMode() == ComparisonCopyMode.OFF,
                            "Commit context selection changed");
                    var context = wrongHistoryWindow ? CommitDiffContext.STANDARD : query.diffContext();
                    var files = new ComparedFiles(query.filePage(), List.of(), 0, false);
                    return content(id, () -> new CommitDetail(snapshotId(),
                            new CommitSnapshot(snapshotCommit(), List.of(PATCH_BASE), Optional.empty()), "", query.parentId(),
                            files, Optional.empty(), java.util.Set.of(), false, false, query.fileFilter(), query.copyMode(), false, context));
                }
                if (query.copyMode() != ComparisonCopyMode.OFF) {
                    require(operation.equals("commit-copy-mode") && query.commitId().equals(OID)
                            && query.parentId().equals(Optional.of(PATCH_BASE)) && query.copyMode() == ComparisonCopyMode.ALL_SOURCES
                            && query.filePage().equals(ComparisonFilePage.FIRST) && query.fileFilter().isEmpty() && !query.ignoreWhitespace(),
                            "Commit copy selection changed");
                    var mode = wrongHistoryWindow ? ComparisonCopyMode.CHANGED_SOURCES : query.copyMode();
                    var files = new ComparedFiles(query.filePage(), List.of(), 0, false);
                    return content(id, () -> new CommitDetail(snapshotId(),
                            new CommitSnapshot(snapshotCommit(), List.of(PATCH_BASE), Optional.empty()), "", query.parentId(),
                            files, Optional.empty(), java.util.Set.of(), false, false, query.fileFilter(), mode, false));
                }
                if (query.fileFilter().isEmpty()) return HostedRepositoryReadPort.super.inspectCommit(id, query);
                require(operation.equals("commit-file-filter") && query.commitId().equals(OID)
                        && query.parentId().isEmpty() && !query.ignoreWhitespace()
                        && query.filePage().equals(ComparisonFilePage.FIRST)
                        && query.fileFilter().equals(Optional.of(new CommitFileFilter("files/"))), "Commit filter selection changed");
                var files = new ComparedFiles(query.filePage(), List.of(), 0, false);
                var filter = wrongHistoryWindow ? Optional.of(new CommitFileFilter("another")) : query.fileFilter();
                return content(id, () -> new CommitDetail(snapshotId(), new CommitSnapshot(snapshotCommit(), List.of(), Optional.empty()),
                        "", Optional.empty(), files, Optional.empty(), java.util.Set.of(), false, false, filter));
            }

            @Override
            public Mono<ContainingBranches> containingBranches(UUID id, String commit, Optional<RefSearchCursor> position) {
                require(operation.equals("containing-branches") && commit.equals(OID)
                        && position.equals(Optional.of(REF_CONTINUATION)), "Containment query changed");
                return content(id, () -> new ContainingBranches(snapshotId(), snapshotCommit(),
                        containmentWindow(new LocalBranchRef("refs/heads/main", "main", OID))));
            }

            @Override
            public Mono<ContainingTags> containingTags(UUID id, String commit, Optional<RefSearchCursor> position) {
                require(operation.equals("containing-tags") && commit.equals(OID)
                        && position.equals(Optional.of(REF_CONTINUATION)), "Tag containment query changed");
                return content(id, () -> new ContainingTags(snapshotId(), snapshotCommit(),
                        containmentWindow(new TagRef(TAG, "v2", new LightweightTarget(OID, GitObjectKind.COMMIT)))));
            }

            @Override
            public Mono<MergeCombinedDiff> mergeCombinedDiff(UUID id, String commit) {
                require(operation.equals("merge-combined-diff") && commit.equals(OID), "Combined merge diff query changed");
                return content(id, () -> new MergeCombinedDiff(snapshotId(), snapshotCommit(), List.of(PATCH_BASE, "e".repeat(40)), ""));
            }

            @Override
            public Mono<CommitPatch> downloadCommitPatch(UUID id, String commit, Optional<String> parent) {
                require(operation.equals("commit-patch") && OID.equals(commit) && parent.equals(Optional.of(PATCH_BASE)),
                        "Patch parameters changed");
                return content(id, () -> new CommitPatch(snapshotId(), snapshotCommit(),
                        wrongBase ? Optional.of("0".repeat(40)) : parent, "diff --git a/README.md b/README.md\n"));
            }

            @Override
            public Mono<CommitMailboxPatch> downloadCommitMailboxPatch(UUID id, String commit) {
                require(operation.equals("commit-mailbox-patch") && OID.equals(commit), "Mailbox commit selection changed");
                return content(id, () -> new CommitMailboxPatch(snapshotId(), snapshotCommit(), new byte[]{1}));
            }

            @Override
            public Mono<TreeSnapshot> browseTreeAtCommit(UUID id, String commit, String path, int limit) {
                require(operation.equals("tree-at-commit") && commit.equals(OID) && path.equals(requestedTree) && limit == 7,
                        "Selected tree parameters changed");
                return content(id, () -> treeSnapshot("", snapshotCommit(), path, limit));
            }
            public Mono<HistorySnapshot> browseHistoryAtCommit(UUID id, String commit, int limit) {
                require(operation.equals("history-at-commit") && commit.equals(OID) && limit == 5,
                        "Selected history parameters changed");
                if (failureStage.equals("pageable-history")) {
                    var rows = java.util.stream.IntStream.range(0, limit).mapToObj(index -> new CommitSnapshot(
                            index == 0 ? commit : "%040x".formatted(index), List.of(), Optional.empty())).toList();
                    return content(id, () -> new HistorySnapshot(snapshotId(), "", snapshotCommit(),
                            rows, limit, Completeness.TRUNCATED, PROOF));
                }
                String tagCommit = failureStage.equals("foreign-history-tag") ? PATCH_BASE : snapshotCommit();
                var tag = new TagRef(TAG, "v2", new LightweightTarget(tagCommit,
                        failureStage.equals("non-commit-history-tag") ? GitObjectKind.BLOB : GitObjectKind.COMMIT));
                return content(id, () -> new HistorySnapshot(snapshotId(), "", snapshotCommit(),
                        List.of(new CommitSnapshot(snapshotCommit(), List.of(), Optional.empty())), limit, Completeness.COMPLETE, PROOF,
                        Optional.of(new HistoryTagLabels(Map.of(tagCommit, new BoundedRefPage<>(List.of(tag), 16, false))))));
            }
            @Override
            public Mono<HistorySnapshot> browseHistoryAtCommit(UUID id, String commit, int limit, int offset) {
                require(operation.equals("history-at-commit") && commit.equals(OID) && limit == 5 && offset == 5,
                        "Continued history parameters changed");
                return content(id, () -> new HistorySnapshot(snapshotId(), "", snapshotCommit(),
                        List.of(new CommitSnapshot(PATCH_BASE, List.of(), Optional.empty())), limit, Completeness.COMPLETE,
                        PROOF, Optional.empty(), failureStage.equals("unexpected-history-offset") ? 0 : offset, false));
            }

            public Mono<HistorySnapshot> browseHistory(UUID id, String ref, int limit) {
                require(operation.equals("history") && ref.equals(REF) && limit == 5, "History parameters changed");
                return content(id, () -> new HistorySnapshot(snapshotId(), ref, OID,
                        List.of(new CommitSnapshot(OID, List.of(), Optional.empty())), limit, Completeness.COMPLETE, PROOF));
            }
            public Mono<ResolvedCommit> resolveCommit(UUID id, CommitIdPrefix prefix) {
                require(operation.equals("commit-lookup") && prefix.value().equals("12345678"), "Commit lookup input changed");
                return content(id, () -> new ResolvedCommit(snapshotId(),
                        failureStage.equals("wrong-object-prefix") ? "f".repeat(40) : OID));
            }

            public Mono<HistorySnapshot> browseDefaultHistory(UUID id, int limit) {
                require(operation.equals("default-history") && limit == 5, "Default history parameters changed");
                return content(id, () -> new HistorySnapshot(snapshotId(), REF, OID,
                        List.of(new CommitSnapshot(OID, List.of(), Optional.empty())), limit, Completeness.COMPLETE, PROOF));
            }
            public Mono<RepositoryRefPage> discoverRefs(UUID id, int branchLimit, int tagLimit, Optional<String> term,
                    Optional<RefSearchCursor> continuation, boolean branchesOnly) {
                return discoverRefs(id, branchLimit, tagLimit, term, continuation, branchesOnly,
                        BranchActivity.Search.ALL, BranchIntegrationFilter.ALL);
            }

            public Mono<RepositoryRefPage> discoverRefs(UUID id, int branchLimit, int tagLimit, Optional<String> term,
                    Optional<RefSearchCursor> continuation, boolean branchesOnly, BranchActivity.Search activity,
                    BranchIntegrationFilter integration) {
                require((List.of("refs", "branch-inventory").contains(operation) && term.isEmpty() || operation.startsWith("ref-")
                        && term.equals(Optional.of("velop"))) && branchLimit == 3 && tagLimit == 2,
                        "Ref-window parameters changed");
                require(branchesOnly == operation.equals("branch-inventory"), "Branch inventory mode changed");
                require(activity.equals(BranchActivity.Search.ALL)
                        && integration == (branchesOnly ? BranchIntegrationFilter.MERGED : BranchIntegrationFilter.ALL),
                        "Branch inventory selection changed");
                require(continuation.equals(operation.equals("ref-continuation") ? Optional.of(REF_CONTINUATION) : Optional.empty()),
                        "Ref continuation changed");
                var page = continuation.or(() -> branchesOnly || term.isPresent()
                        ? Optional.of(new RefSearchCursor(0, "1".repeat(64))) : Optional.empty());
                var branch = wrongHistoryPath ? new LocalBranchRef("refs/heads/other", "other", OID)
                        : new LocalBranchRef(REF, "development", OID);
                return content(id, () -> new RepositoryRefPage(new RepositoryRefSnapshot(snapshotId(), new BornDefaultRef(REF, OID),
                        new BoundedRefPage<>(List.of(branch), branchLimit, false),
                        new BoundedRefPage<>(List.of(), tagLimit, false)),
                        wrongHistoryWindow ? Optional.of(new RefSearchCursor(0, "2".repeat(64))) : page,
                        java.time.Instant.EPOCH, branchesOnly
                                ? java.util.Map.of(OID, new BranchDivergence(BranchDivergenceStatus.EXACT, Optional.of(0), Optional.of(0)))
                                : java.util.Map.of(), branchesOnly ? Optional.of(new BranchActivity.Window(
                                        BranchActivity.Filter.ALL, java.time.LocalDate.EPOCH,
                                        java.util.Map.of(failureStage.equals("wrong-activity-tip") ? "b".repeat(40) : OID,
                                                failureStage.equals("wrong-activity-status")
                                                        ? new BranchActivity(BranchActivity.Status.STALE, Optional.of(java.time.Instant.EPOCH))
                                                        : BranchActivity.observe(Optional.of(java.time.Instant.EPOCH), java.time.LocalDate.EPOCH))))
                                        : Optional.empty(), failureStage.equals("wrong-branch-integration")
                                                ? BranchIntegrationFilter.UNMERGED : integration));
            }

            public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, Optional<String> term,
                    Optional<RefSearchCursor> continuation) {
                throw new AssertionError("Tag discovery lost its selected constraints");
            }

            public Mono<RepositoryTagPage> discoverTags(UUID id, int limit, Optional<String> term,
                    Optional<RefSearchCursor> continuation, TagOrder order, TagObjectSelection selection) {
                require(operation.equals("tag-inventory") && limit == 2 && term.equals(Optional.of("v2"))
                        && continuation.equals(Optional.of(REF_CONTINUATION)) && order == TagOrder.DATE_DESC
                        && selection.equals(new TagObjectSelection(Optional.of(OID), Optional.of(OID))),
                        "Tag window parameters changed");
                var entry = new TagInventoryEntry(new TagRef(TAG, "v2", new LightweightTarget(OID, GitObjectKind.COMMIT)), Optional.empty());
                return content(id, () -> new RepositoryTagPage(snapshotId(), new BoundedRefPage<>(List.of(entry), limit, false),
                        continuation.orElseThrow(), java.time.Instant.EPOCH,
                        failureStage.equals("wrong-tag-order") ? TagOrder.VERSION_DESC : order,
                        new TagObjectSelection(failureStage.equals("wrong-tag-merge-commit") ? Optional.empty() : selection.mergedInto(),
                                failureStage.equals("wrong-tag-point") ? Optional.empty() : selection.pointsAt())));
            }
        };
        browsing = new StableRepositoryBrowsingUseCases(context, authorization, hosted,
                new RepositoryBrowsingUseCases.Limits(7, 5, 1024), (id, before) ->
                        content(id, () -> new RepositoryPushActivity.Page(snapshotId(), before,
                                RepositoryPushActivity.Status.READY, List.of(), Optional.empty())));
        refs = new StableRepositoryRefDiscoveryUseCase(context, authorization, hosted, (principal, id, namespace, window) -> Mono.defer(() -> {
            boolean branches = operation.equals("branch-inventory");
            String name = branches ? REF : TAG;
            require((branches || operation.equals("tag-inventory")) && PRINCIPAL.equals(principal) && id.equals(ID)
                            && namespace == (branches ? Namespace.BRANCHES : Namespace.TAGS) && window.equals(java.util.Set.of(name)),
                    "Governance received a different ref window");
            calls.add("policy");
            if (failureStage.equals("policy-admission")) return Mono.error(new RepositoryBrowsingException(
                    RepositoryBrowsingException.Reason.ACCESS_DENIED, "Governance context no longer admits this principal"));
            var merge = failureStage.equals("tag-merge-rule") ? Optional.of(new RefProtectionPort.MergeRequirements(
                    1, 0, List.of(RefProtectionPort.MergeStrategy.MERGE_COMMIT))) : Optional.<RefProtectionPort.MergeRequirements>empty();
            var rules = new RefProtectionPort.Rules(false, merge);
            return Mono.just(new RefProtectionPort.RefPolicy(
                    failureStage.equals("foreign-policy") ? OTHER : id,
                    failureStage.equals("wrong-policy-namespace") ? (branches ? Namespace.TAGS : Namespace.BRANCHES) : namespace,
                    RefProtectionPort.Status.PROFILE_APPLIED,
                    java.util.Map.of(failureStage.equals("wrong-policy-ref") ? name + "-other" : name, rules)));
        }));
        publisher = read();
        require(calls.isEmpty(), "Constructing a publisher performed work before subscription");
    }

    @When("the same read publisher is subscribed before and after revoking current read permission")
    public void subscribeAndRevoke() {
        Object result = publisher.block(Duration.ofSeconds(5));
        require(result != null, "Authorized read emitted no content");
        String canonicalPath = switch (result) {
            case StableRepositoryBrowsingUseCases.Content<?> content -> content.canonicalPath();
            case StableRepositoryRefDiscoveryUseCase.RepositoryRefDiscoveryResult refs -> refs.canonicalPath();
            case StableRepositoryRefDiscoveryUseCase.TagInventoryResult tags -> tags.canonicalPath();
            default -> throw new AssertionError("Unexpected response projection");
        };
        require(ROUTE.equals(canonicalPath), "Response context changed");
        allowed = false;
        expectDenied(publisher);
    }

    @Then("only the authorized subscription reaches hosted Git with the requested repository identity")
    public void freshAuthorization() {
        var expected = usesRefPolicy()
                ? List.of("context", "authorize", "git", "policy", "context", "authorize")
                : List.of("context", "authorize", "git", "context", "authorize");
        require(calls.equals(expected),
                "A subscription reused authorization or reordered work: " + calls);
    }

    @Then("a concealed context or a revocation after context resolution prevents every hosted read")
    public void denyBeforeStorage() {
        reset(); visible = false;
        expectDenied(read());
        require(calls.equals(List.of("context")), "Concealed context reached downstream ports: " + calls);
        reset(); revokeAfterContext = true;
        expectDenied(read());
        require(calls.equals(List.of("context", "authorize")), "Revocation after context did not stop Git: " + calls);
        if (usesRefPolicy()) {
            reset();
            failureStage = "policy-admission";
            expectDenied(read());
            require(calls.equals(List.of("context", "authorize", "git", "policy")), "A denied policy context exposed captured refs");
        }
    }

    @Then("mismatched context and snapshot identities are rejected without publishing content")
    public void rejectIdentityMismatch() {
        reset(); wrongContext = true;
        expectFailure(read(), IllegalStateException.class);
        require(calls.equals(List.of("context")), "Wrong context identity reached authorization or Git: " + calls);
        reset(); wrongSnapshot = true;
        expectFailure(read(), IllegalStateException.class);
        require(calls.equals(List.of("context", "authorize", "git")), "Unexpected snapshot mismatch flow: " + calls);
        if (operation.equals("commit-lookup")) {
            reset();
            failureStage = "wrong-object-prefix";
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "A different object prefix reached the caller");
        }
        if (operation.equals("branch-inventory")) {
            for (String stage : List.of("wrong-activity-tip", "wrong-activity-status", "wrong-branch-integration")) {
                reset();
                failureStage = stage;
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "An inconsistent branch selection reached the policy boundary");
            }
        }
        if (operation.equals("tag-inventory")) {
            for (String stage : List.of("wrong-tag-order", "wrong-tag-merge-commit", "wrong-tag-point")) {
                reset();
                failureStage = stage;
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "Incorrect tag selection reached the policy boundary");
            }
        }
        if (usesRefPolicy()) {
            var stages = operation.equals("tag-inventory")
                    ? List.of("foreign-policy", "wrong-policy-ref", "wrong-policy-namespace", "tag-merge-rule")
                    : List.of("foreign-policy", "wrong-policy-ref", "wrong-policy-namespace");
            for (String stage : stages) {
                reset();
                failureStage = stage;
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git", "policy")), "An inconsistent ref policy escaped admission");
            }
        }
        if (operation.equals("branch-feed")) rejectUnexpectedFeedBranch();
        if (operation.equals("commit-detail")) {
            for (String stage : List.of("wrong-commit-branch", "wrong-commit-tag-type")) {
                reset();
                failureStage = stage;
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "An invalid commit reference escaped admission");
            }
        }
        if (operation.equals("ref-search") || operation.equals("ref-continuation")) {
            reset();
            wrongHistoryPath = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "A nonmatching ref triggered a fallback");
        }
        if (operation.equals("ref-continuation")) {
            reset();
            wrongHistoryWindow = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "A mismatched continuation triggered a fallback");
        }
    }

    private boolean usesRefPolicy() {
        return operation.equals("branch-inventory") || operation.equals("tag-inventory");
    }

    @Then("catalog authorization and storage failures propagate without fallback reads")
    public void failWithoutFallback() {
        for (String stage : List.of("context", "authorize", "git")) {
            reset(); failureStage = stage;
            RuntimeException observed = expectFailure(read(), RuntimeException.class);
            require(observed == failure, "A port failure was converted to success or a different failure");
            int count = List.of("context", "authorize", "git").indexOf(stage) + 1;
            require(calls.equals(List.of("context", "authorize", "git").subList(0, count)),
                    "Port failure caused fallback or later I/O: " + calls);
        }
    }

    private Mono<?> read() {
        return switch (operation) {
            case "tree" -> browsing.browseTree(PRINCIPAL, ID, requestedTree);
            case "file-download" -> browsing.downloadFile(PRINCIPAL, ID, OID, "README.md");
            case "file-raw" -> browsing.readRawText(PRINCIPAL, ID, OID, "README.md");
            case "source-archive", "source-archive-tar-gz" -> browsing.withSourceArchive(PRINCIPAL, ID, OID, "docs", archiveFormat(), content ->
                    content.snapshot().read(0, 1).single().map(chunk -> {
                        require(chunk.get() == 1 && !chunk.hasRemaining(), "Archive callback changed the byte stream");
                        return content;
                    }));
            case "file" -> browsing.openFile(PRINCIPAL, ID, OID, "README.md");
            case "history" -> browsing.browseHistory(PRINCIPAL, ID, REF);
            case "default-history" -> browsing.browseHistory(PRINCIPAL, ID, Optional.empty(), Optional.empty());
            case "tree-at-commit" -> browsing.browseTree(PRINCIPAL, ID, requestedTree, java.util.Optional.of(OID));
            case "statistics" -> browsing.statistics(PRINCIPAL, ID);
            case "language-source" -> browsing.defaultBranchSource(PRINCIPAL, ID);
            case "language-source-selection" -> browsing.defaultBranchSourceSelection(PRINCIPAL, ID);
            case "push-activity" -> browsing.pushActivity(PRINCIPAL, ID, Optional.empty());
            case "commit-authors" -> browsing.commitAuthors(PRINCIPAL, ID, OID);
            case "branch-feed" -> browsing.branchFeed(PRINCIPAL, ID, REF);
            case "file-search" -> browsing.searchFiles(PRINCIPAL, ID, new FileSearchQuery(OID, "read"));
            case "scoped-file-search" -> browsing.searchFiles(PRINCIPAL, ID, new FileSearchQuery(OID, "read", Optional.of("docs")));
            case "file-search-page" -> browsing.searchFiles(PRINCIPAL, ID, new FileSearchQuery(OID, "read", Optional.of("docs"), 2));
            case "code-search" -> browsing.searchCode(PRINCIPAL, ID,
                    new CodeSearchQuery(OID, "search", Optional.of("docs"), CodeSearchMode.WHOLE_WORD));
            case "commit-search" -> browsing.searchCommits(PRINCIPAL, ID, new CommitSearchQuery(OID, Optional.of("Ada"),
                    Optional.empty(), Optional.empty(), Optional.empty(), CommitTraversal.FIRST_PARENT,
                    Optional.empty(), Optional.of("docs"), Optional.of("-Dflag"), Optional.empty(), Optional.empty(),
                    CommitTypeFilter.MERGES, Optional.of("c".repeat(40)), PathHistoryMode.FULL, true));
            case "commit-pattern-search" -> browsing.searchCommits(PRINCIPAL, ID, new CommitSearchQuery(OID, Optional.of("Ada"),
                    Optional.empty(), Optional.empty(), Optional.empty(), CommitTraversal.FIRST_PARENT,
                    Optional.empty(), Optional.of("docs"), Optional.empty(), Optional.of("^setting=")));
            case "commit-object-search" -> browsing.searchCommits(PRINCIPAL, ID, new CommitSearchQuery(OID, Optional.of("Ada"),
                    Optional.empty(), Optional.empty(), Optional.empty(), CommitTraversal.FIRST_PARENT,
                    Optional.empty(), Optional.of("docs"), Optional.empty(), Optional.empty(), Optional.of(OID)));
            case "blame" -> browsing.blame(PRINCIPAL, ID, new BlameQuery(OID, "README.md", 1, BlameMode.REPOSITORY,
                    true, true, CommitTraversal.FIRST_PARENT));
            case "file-history" -> browsing.fileHistory(PRINCIPAL, ID, new FileHistoryQuery(OID, "README.md",
                    Optional.empty(), Optional.empty(), Optional.empty(), CommitTraversal.FIRST_PARENT));
            case "compare" -> browsing.compare(PRINCIPAL, ID, OID, OID, ComparisonMethod.DIRECT,
                    ComparisonCommitPage.FIRST, ComparisonFilePage.FIRST, false, Optional.of(new ComparisonPath("src")));
            case "compare-context" -> browsing.compare(PRINCIPAL, ID, new RevisionComparisonQuery(PATCH_BASE, OID, ComparisonMethod.MERGE_BASE,
                    ComparisonCommitPage.FIRST, ComparisonFilePage.FIRST, ComparisonCopyMode.OFF, Optional.of(new ComparisonPath("src")),
                    true, CommitDiffContext.EXPANDED, ComparisonCommitSide.BASE, Optional.of(PATCH_BASE), true, ComparisonRenameMode.OFF));
            case "commit-detail" -> browsing.inspectCommit(PRINCIPAL, ID, OID, Optional.empty());
            case "commit-whitespace" -> browsing.inspectCommit(PRINCIPAL, ID, OID, Optional.empty(), true);
            case "commit-file-page" -> browsing.inspectCommit(PRINCIPAL, ID, OID, Optional.empty(), false, new ComparisonFilePage(2));
            case "commit-file-filter" -> browsing.inspectCommit(PRINCIPAL, ID, new CommitDetailQuery(OID, Optional.empty(), false,
                    ComparisonFilePage.FIRST, Optional.of(new CommitFileFilter("files/"))));
            case "commit-copy-mode" -> browsing.inspectCommit(PRINCIPAL, ID, new CommitDetailQuery(OID, Optional.of(PATCH_BASE), false,
                    ComparisonFilePage.FIRST, Optional.empty(), ComparisonCopyMode.ALL_SOURCES));
            case "commit-diff-context" -> browsing.inspectCommit(PRINCIPAL, ID, new CommitDetailQuery(OID, Optional.of(PATCH_BASE), false,
                    ComparisonFilePage.FIRST, Optional.empty(), ComparisonCopyMode.OFF, CommitDiffContext.EXPANDED));
            case "containing-branches" -> browsing.containingBranches(PRINCIPAL, ID, OID, Optional.of(REF_CONTINUATION));
            case "containing-tags" -> browsing.containingTags(PRINCIPAL, ID, OID, Optional.of(REF_CONTINUATION));
            case "merge-combined-diff" -> browsing.mergeCombinedDiff(PRINCIPAL, ID, OID);
            case "commit-patch" -> browsing.downloadCommitPatch(PRINCIPAL, ID, OID, Optional.of(PATCH_BASE));
            case "commit-mailbox-patch" -> browsing.downloadCommitMailboxPatch(PRINCIPAL, ID, OID);
            case "history-at-commit" -> browsing.browseHistory(PRINCIPAL, ID, Optional.empty(), Optional.of(OID));
            case "commit-lookup" -> browsing.resolveCommit(PRINCIPAL, ID, new CommitIdPrefix("12345678"));
            case "refs" -> refs.discover(new StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery(PRINCIPAL, ID, 3, 2));
            case "ref-search" -> refs.discover(new StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery(
                    PRINCIPAL, ID, 3, 2, Optional.of("velop")));
            case "ref-continuation" -> refs.discover(new StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery(
                    PRINCIPAL, ID, 3, 2, Optional.of("velop"), Optional.of(REF_CONTINUATION)));
            case "branch-inventory" -> refs.discover(new StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery(
                    PRINCIPAL, ID, 3, 2, Optional.empty(), Optional.empty(), true, BranchActivity.Search.ALL, BranchIntegrationFilter.MERGED));
            case "tag-inventory" -> refs.discoverTags(new StableRepositoryRefDiscoveryUseCase.TagInventoryQuery(
                    PRINCIPAL, ID, 2, Optional.of("v2"), Optional.of(REF_CONTINUATION), TagOrder.DATE_DESC,
                    new TagObjectSelection(Optional.of(OID), Optional.of(OID))));
            default -> throw new AssertionError("Unknown operation: " + operation);
        };
    }

    @Then("a different tree path, escaped child, duplicate child or inconsistent window is rejected after one authorized read")
    public void containUnexpectedTree() {
        requestedTree = "docs/api";
        for (String fault : List.of("path", "sibling", "descendant", "dot", "duplicate", "limit", "short-truncation")) {
            reset();
            treeFault = fault;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Tree mismatch triggered a fallback");
        }
    }

    private TreeSnapshot treeSnapshot(String ref, String commit, String path, int limit) {
        String prefix = path.isEmpty() ? "" : path + "/";
        String name = switch (treeFault) {
            case "sibling" -> "elsewhere/file.txt";
            case "descendant" -> prefix + "deeper/file.txt";
            case "dot" -> prefix + "..";
            default -> prefix + "README.md";
        };
        var entry = new TreeEntry(name, OID, 0100644, TreeEntryKind.BLOB);
        return new TreeSnapshot(snapshotId(), ref, commit, treeFault.equals("path") ? "other" : path,
                treeFault.equals("duplicate") ? List.of(entry, entry) : List.of(entry),
                treeFault.equals("limit") ? limit + 1 : limit,
                treeFault.equals("short-truncation") ? Completeness.TRUNCATED : Completeness.COMPLETE, PROOF);
    }

    private <T> Mono<T> content(UUID id, Supplier<T> snapshot) {
        require(ID.equals(id), "Hosted Git was addressed by a different identity");
        calls.add("git");
        return Mono.defer(() -> {
            return failureStage.equals("git") ? Mono.error(failure) : Mono.just(snapshot.get());
        });
    }

    private void rejectUnexpectedFeedBranch() {
        reset();
        wrongHistoryPath = true;
        expectFailure(read(), IllegalStateException.class);
        require(calls.equals(List.of("context", "authorize", "git")), "Feed mismatch triggered a fallback");
    }

    private UUID snapshotId() { return wrongSnapshot ? OTHER : ID; }

    private <T> RefContainmentWindow<T> containmentWindow(T ref) {
        var position = wrongHistoryWindow ? new RefSearchCursor(REF_CONTINUATION.pageIndex(), "2".repeat(64)) : REF_CONTINUATION;
        return new RefContainmentWindow<>(new BoundedRefPage<>(List.of(ref), 16, false), position);
    }

    private String snapshotCommit() { return wrongCommit ? "abcdef1234567890123456789012345678901234" : OID; }

    private SourceArchive.Format archiveFormat() {
        return operation.equals("source-archive-tar-gz") ? SourceArchive.Format.TAR_GZ : SourceArchive.Format.ZIP;
    }

    @Then("an unexpected hosted commit identity or read selection fails without publishing content")
    public void rejectUnexpectedCommit() {
        reset(); wrongCommit = true;
        expectFailure(read(), IllegalStateException.class);
        require(calls.equals(List.of("context", "authorize", "git")),
                "Commit mismatch changed authorization or triggered fallback reads: " + calls);
        if (operation.equals("containing-tags") || operation.equals("containing-branches")) {
            reset();
            wrongHistoryWindow = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Containment mismatch triggered a fallback read");
        }
        if (List.of("commit-whitespace", "commit-file-page", "commit-file-filter", "commit-copy-mode", "commit-diff-context").contains(operation)) {
            reset();
            wrongHistoryWindow = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Commit selection mismatch triggered a fallback read");
        }
        if (operation.equals("compare-context")) {
            reset();
            wrongHistoryWindow = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Comparison context mismatch triggered a fallback read");
            reset();
            failureStage = "wrong-comparison-side";
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Comparison side mismatch triggered a fallback read");
            reset();
            failureStage = "wrong-comparison-ancestor";
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Unproven comparison ancestor triggered a fallback read");
            reset();
            failureStage = "missing-patch-equivalence";
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Missing requested patch equivalence triggered a fallback read");
            reset();
            failureStage = "wrong-comparison-renames";
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Comparison rename grouping mismatch triggered a fallback read");
        }
        if (operation.equals("file")) {
            reset();
            failureStage = "preview-limit";
            expectFailure(read(), RepositoryBrowsingException.FilePreviewLimit.class);
            for (String field : List.of("repository", "commit", "path")) {
                reset();
                failureStage = "preview-limit";
                wrongSnapshot = field.equals("repository");
                wrongCommit = field.equals("commit");
                wrongHistoryPath = field.equals("path");
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "Inconsistent preview identity triggered a fallback");
            }
        }
        if (operation.equals("commit-patch")) {
            reset();
            wrongBase = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Patch parent mismatch triggered a fallback");
        }
        if (operation.equals("history-at-commit")) {
            for (String stage : List.of("foreign-history-tag", "non-commit-history-tag")) {
                reset();
                failureStage = stage;
                expectFailure(read(), IllegalArgumentException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "An inconsistent history tag triggered a fallback");
            }
            rejectUnexpectedHistoryWindow();
        }
        if (List.of("file", "file-download", "file-raw", "file-history", "blame", "commit-search", "commit-pattern-search",
                "commit-object-search", "file-search", "scoped-file-search", "file-search-page", "code-search").contains(operation)) {
            var fields = switch (operation) {
                case "blame" -> List.of("path", "window", "mode", "movement", "blame-whitespace", "blame-traversal");
                case "file-history" -> List.of("path", "window", "history-traversal");
                case "commit-search" -> List.of("path", "window", "mode", "search-path", "changed-text", "commit-type", "exclude-commit",
                        "path-history", "ancestry-path");
                case "commit-pattern-search" -> List.of("path", "window", "mode", "search-path", "patch-pattern");
                case "commit-object-search" -> List.of("path", "window", "mode", "search-path", "changed-object");
                case "code-search" -> List.of("path", "window", "search-path", "code-search-mode");
                case "scoped-file-search" -> List.of("path", "window", "search-path");
                case "file-search-page" -> List.of("path", "window", "search-path", "file-search-page");
                default -> List.of("path", "window");
            };
            for (String field : fields) {
                reset();
                wrongMethod = field.equals("mode");
                wrongHistoryPath = field.equals("path");
                wrongHistoryWindow = field.equals("window");
                if (field.equals("movement")) failureStage = "wrong-blame-movement";
                if (field.equals("blame-whitespace")) failureStage = "wrong-blame-whitespace";
                if (field.equals("blame-traversal")) failureStage = "wrong-blame-traversal";
                if (field.equals("history-traversal")) failureStage = "wrong-history-traversal";
                if (field.equals("search-path")) failureStage = "wrong-search-path";
                if (field.equals("code-search-mode")) failureStage = "wrong-code-search-mode";
                if (field.equals("file-search-page")) failureStage = "wrong-file-search-page";
                if (field.equals("changed-text")) failureStage = "wrong-changed-text";
                if (field.equals("patch-pattern")) failureStage = "wrong-patch-pattern";
                if (field.equals("changed-object")) failureStage = "wrong-changed-object";
                if (field.equals("commit-type")) failureStage = "wrong-commit-type";
                if (field.equals("exclude-commit")) failureStage = "wrong-exclude-commit";
                if (field.equals("path-history")) failureStage = "wrong-path-history";
                if (field.equals("ancestry-path")) failureStage = "wrong-ancestry-path";
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "Query mismatch triggered a fallback");
            }
        }
        if (operation.startsWith("source-archive")) {
            reset();
            wrongHistoryPath = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Archive path mismatch triggered a fallback");
            reset();
            wrongArchiveFormat = true;
            expectFailure(read(), IllegalStateException.class);
            require(calls.equals(List.of("context", "authorize", "git")), "Archive format mismatch triggered a fallback");
        }
        if (operation.equals("compare")) {
            for (String field : List.of("base", "method", "diffBase", "commitPage", "filePage", "copies", "path", "whitespace")) {
                reset();
                wrongBase = field.equals("base");
                wrongMethod = field.equals("method");
                wrongDiffBase = field.equals("diffBase");
                wrongHistoryWindow = field.equals("commitPage");
                if (field.equals("filePage")) failureStage = "wrong-file-page";
                if (field.equals("copies")) failureStage = "wrong-copy-selection";
                if (field.equals("path")) failureStage = "wrong-comparison-path";
                if (field.equals("whitespace")) failureStage = "wrong-whitespace";
                expectFailure(read(), IllegalStateException.class);
                require(calls.equals(List.of("context", "authorize", "git")), "Comparison mismatch triggered a fallback");
            }
        }
    }

    private void rejectUnexpectedHistoryWindow() {
        reset();
        failureStage = "pageable-history";
        var first = browsing.browseHistoryPage(PRINCIPAL, ID, Optional.empty(), Optional.of(OID), Optional.empty())
                .block(Duration.ofSeconds(5));
        var cursor = first.snapshot().nextCursor();
        require(cursor.isPresent() && calls.equals(List.of("context", "authorize", "git")),
                "The first page failed to bind its exact continued window");

        reset();
        failureStage = "unexpected-history-offset";
        var continued = browsing.browseHistoryPage(PRINCIPAL, ID, Optional.empty(), Optional.of(OID), cursor);
        expectFailure(continued, IllegalStateException.class);
        require(calls.equals(List.of("context", "authorize", "git")), "A different history offset triggered a fallback");

        reset();
        allowed = false;
        expectDenied(continued);
        require(calls.equals(List.of("context", "authorize")), "A revoked continuation reached Git");
    }

    private void reset() {
        calls.clear(); allowed = true; visible = true; revokeAfterContext = false;
        wrongContext = false; wrongSnapshot = false; wrongCommit = false; wrongHistoryPath = false; wrongHistoryWindow = false;
        wrongArchiveFormat = false;
        wrongBase = false; wrongMethod = false; wrongDiffBase = false; failureStage = "";
    }

    private static void expectDenied(Mono<?> value) {
        RuntimeException failure = expectFailure(value, RepositoryBrowsingException.class);
        require(((RepositoryBrowsingException) failure).reason() == RepositoryBrowsingException.Reason.ACCESS_DENIED,
                "Denial lost its application reason");
    }

    private static RuntimeException expectFailure(Mono<?> value, Class<? extends RuntimeException> type) {
        try { value.block(Duration.ofSeconds(5)); }
        catch (RuntimeException error) {
            require(type.isInstance(error), "Wrong failure type: " + error);
            return error;
        }
        throw new AssertionError("A failed read published content or completed without an error");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
