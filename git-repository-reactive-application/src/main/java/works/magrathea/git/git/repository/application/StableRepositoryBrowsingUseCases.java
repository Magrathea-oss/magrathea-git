package works.magrathea.git.git.repository.application;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DirectoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.GitObjectKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ResolvedCommit;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort.RepositoryContext;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Denied;

/**
 * Stateless application service for stable-ID web reads after online repository creation.
 * Reuses ref discovery's catalog-context and fresh UUID authorization contracts. Canonical paths
 * are response projections only; every hosted read is addressed by the requested stable UUID.
 */
public final class StableRepositoryBrowsingUseCases {
    private static final int MAX_SOURCE_TEXT_BYTES = 1024 * 1024;
    private final StableRepositoryRefDiscoveryContextPort context;
    private final StableRepositoryRefDiscoveryAuthorizationPort authorization;
    private final HostedRepositoryReadPort hosted;
    private final RepositoryBrowsingUseCases.Limits limits;
    private final RepositoryPushActivityPort pushActivity;

    public StableRepositoryBrowsingUseCases(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            HostedRepositoryReadPort hosted,
            RepositoryBrowsingUseCases.Limits limits) {
        this(context, authorization, hosted, limits, (id, before) -> Mono.error(
                new UnsupportedOperationException("Recorded push activity is unavailable")));
    }

    public StableRepositoryBrowsingUseCases(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            HostedRepositoryReadPort hosted,
            RepositoryBrowsingUseCases.Limits limits,
            RepositoryPushActivityPort pushActivity) {
        this.context = Objects.requireNonNull(context, "context");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.hosted = Objects.requireNonNull(hosted, "hosted");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.pushActivity = Objects.requireNonNull(pushActivity, "pushActivity");
    }

    public Mono<Content<ResolvedCommit>> resolveCommit(String principal, UUID id, CommitIdPrefix prefix) {
        Objects.requireNonNull(prefix, "prefix");
        return read(principal, id, key -> hosted.resolveCommit(key, prefix), ResolvedCommit::repositoryId)
                .map(content -> {
                    if (!prefix.matches(content.snapshot().commitId())) {
                        throw new IllegalStateException("Hosted commit does not match the requested object prefix");
                    }
                    return content;
                });
    }

    public Mono<Content<TreeSnapshot>> browseTree(String principal, UUID id, String path) {
        return browseTree(principal, id, path, Optional.empty());
    }

    public Mono<Content<TreeSnapshot>> browseTree(
            String principal, UUID id, String path, Optional<String> commitId) {
        return findDirectory(principal, id, path, commitId, Optional.empty(), false);
    }

    public Mono<Content<DirectoryPage>> browseDirectory(String principal, UUID id, String path,
            Optional<String> commitId, Optional<String> cursor) {
        return browseDirectory(principal, id, path, commitId, cursor, false);
    }

    public Mono<Content<DirectoryPage>> browseDirectory(String principal, UUID id, String path,
            Optional<String> commitId, Optional<String> cursor, boolean includeLastChanges) {
        if (cursor.isPresent() && commitId.isEmpty()) {
            return Mono.error(new IllegalArgumentException("A directory cursor requires a captured commit"));
        }
        return findDirectory(principal, id, path, commitId, cursor, includeLastChanges).map(content -> {
            var tree = content.snapshot();
            int offset = tree.offset();
            int limit = tree.configuredLimit();
            var scope = new DirectoryCursor(id, tree.commitId(), path, limit);
            Optional<String> previous = offset > limit ? Optional.of(scope.encode(offset - limit)) : Optional.empty();
            Optional<String> next = tree.completeness() == Completeness.TRUNCATED
                    ? Optional.of(scope.encode(Math.addExact(offset, limit))) : Optional.empty();
            return new Content<>(content.canonicalPath(), new DirectoryPage(tree, cursor, previous, next));
        });
    }

    private Mono<Content<TreeSnapshot>> findDirectory(String principal, UUID id, String path,
            Optional<String> commitId, Optional<String> cursor, boolean includeLastChanges) {
        int limit = limits.treeEntries();
        return commitId.map(commit -> {
            var scope = new DirectoryCursor(id, commit, path, limit);
            return readAtCommit(principal, id, commit, key -> {
                int offset = cursor.map(scope::decode).orElse(0);
                return hosted.readDirectory(key, commitId, path, limit, offset, includeLastChanges)
                        .map(tree -> requireDirectory(tree, path, limit, offset, includeLastChanges));
            }, TreeSnapshot::repositoryId, TreeSnapshot::commitId);
        }).orElseGet(() -> read(principal, id,
                key -> hosted.readDirectory(key, commitId, path, limit, 0, includeLastChanges)
                        .map(tree -> requireDirectory(tree, path, limit, 0, includeLastChanges)),
                TreeSnapshot::repositoryId));
    }

    private static TreeSnapshot requireDirectory(TreeSnapshot tree, String path, int limit, int offset, boolean includeLastChanges) {
        if (!tree.treePath().equals(path) || tree.configuredLimit() != limit || tree.offset() != offset
                || tree.lastChanges().isPresent() != includeLastChanges
                || (offset > 0 && tree.entries().isEmpty())
                || (tree.completeness() == Completeness.TRUNCATED && tree.entries().size() != limit)) {
            throw new IllegalStateException("Hosted directory differs from the requested path or window");
        }
        String prefix = path.isEmpty() ? "" : path + "/";
        var children = new HashSet<String>();
        for (var entry : tree.entries()) {
            String child = entry.path();
            int separator = child.lastIndexOf('/');
            String name = child.substring(separator + 1);
            if (!child.startsWith(prefix) || separator + 1 != prefix.length()
                    || name.isEmpty() || name.equals(".") || name.equals("..") || !children.add(child)) {
                throw new IllegalStateException("Hosted entry is not a unique immediate directory child");
            }
        }
        return tree;
    }

    public Mono<Content<FileSnapshot>> openFile(String principal, UUID id, String commitId, String path) {
        return readFile(principal, id, commitId, path, limits.blobBytes());
    }

    public Mono<Content<SubmoduleSnapshot>> readSubmodule(String principal, UUID id, String commitId, String path) {
        return readAtCommit(principal, id, commitId, key -> hosted.readSubmodule(key, commitId, path),
                SubmoduleSnapshot::repositoryId, SubmoduleSnapshot::commitId).map(content -> {
                    if (!path.equals(content.snapshot().path())) {
                        throw new IllegalStateException("Hosted gitlink differs from the requested path");
                    }
                    return content;
                });
    }

    public Mono<Content<SymlinkSnapshot>> readSymlink(String principal, UUID id, String commitId, String path) {
        return readAtCommit(principal, id, commitId, key -> hosted.readSymlink(key, commitId, path),
                SymlinkSnapshot::repositoryId, SymlinkSnapshot::commitId).map(content -> {
                    if (!path.equals(content.snapshot().path())) {
                        throw new IllegalStateException("Hosted symbolic link differs from the requested path");
                    }
                    return content;
                });
    }

    public Mono<Content<FileAttachment>> downloadFile(String principal, UUID id, String commitId, String path) {
        return readAtCommit(principal, id, commitId, key -> hosted.openFileAttachment(key, commitId, path, FileAttachment.MAXIMUM_BYTES),
                FileAttachment::repositoryId, FileAttachment::commitId).map(content -> {
                    var file = content.snapshot();
                    if (!path.equals(file.path()) || file.byteLength() > FileAttachment.MAXIMUM_BYTES) {
                        throw new IllegalStateException("Hosted attachment differs from the selected file or exceeds its bound");
                    }
                    return content;
                });
    }

    /** Original Git bytes admitted for a raw UTF-8 text representation. */
    public Mono<Content<FileSnapshot>> readRawText(String principal, UUID id, String commitId, String path) {
        return readFile(principal, id, commitId, path, MAX_SOURCE_TEXT_BYTES).map(content -> {
            try {
                var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content.snapshot().bytes()));
                if (text.chars().anyMatch(character -> character == 0x7f
                        || character < 0x20 && character != '\t' && character != '\r' && character != '\n')) {
                    throw new RepositoryBrowsingException(Reason.NOT_UTF8_TEXT, "Raw view requires UTF-8 text");
                }
            } catch (CharacterCodingException failure) {
                throw new RepositoryBrowsingException(Reason.NOT_UTF8_TEXT, "Raw view requires UTF-8 text", failure);
            }
            return content;
        });
    }

    public <T> Mono<T> withSourceArchive(String principal, UUID id, String commitId, String treePath,
            SourceArchive.Format format,
            Function<Content<SourceArchive>, Mono<T>> consume) {
        Objects.requireNonNull(commitId, "commitId");
        Objects.requireNonNull(treePath, "treePath");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(consume, "consume");
        return authorizedContext(principal, id)
                .flatMap(resolved -> hosted.withSourceArchive(id, commitId, treePath, format, archive -> {
                    requireHostedIdentity(id, archive.repositoryId());
                    if (!commitId.equals(archive.commitId()) || !treePath.equals(archive.treePath()) || archive.format() != format) {
                        return Mono.error(new IllegalStateException("Hosted archive differs from the selected Git tree or format"));
                    }
                    return consume.apply(new Content<>(resolved.canonicalPath(), archive));
                }));
    }

    private Mono<Content<FileSnapshot>> readFile(String principal, UUID id, String commitId, String path, int byteLimit) {
        return readAtCommit(principal, id, commitId,
                key -> hosted.openFileAtCommit(key, commitId, path, byteLimit)
                        .onErrorMap(RepositoryBrowsingException.FilePreviewLimit.class, limit -> {
                            var blob = limit.blob();
                            if (!key.equals(blob.repositoryId()) || !commitId.equals(blob.commitId()) || !path.equals(blob.path())) {
                                return new IllegalStateException("Hosted file preview limit differs from the requested location");
                            }
                            return limit;
                        }),
                FileSnapshot::repositoryId, FileSnapshot::commitId).map(content -> {
                    if (!path.equals(content.snapshot().path()) || content.snapshot().byteLength() > byteLimit) {
                        throw new IllegalStateException("Hosted file differs from the requested path or exceeds its bound");
                    }
                    return content;
                });
    }

    public Mono<Content<HistorySnapshot>> browseHistory(String principal, UUID id, String ref) {
        return read(principal, id, key -> hosted.browseHistory(key, ref, limits.historyCommits()),
                HistorySnapshot::repositoryId);
    }

    public Mono<Content<HistorySnapshot>> browseHistory(
            String principal, UUID id, Optional<String> ref, Optional<String> commitId) {
        if (commitId.isPresent()) {
            String commit = commitId.get();
            return readAtCommit(principal, id, commit,
                    key -> hosted.browseHistoryAtCommit(key, commit, limits.historyCommits()),
                    HistorySnapshot::repositoryId, HistorySnapshot::capturedTip);
        }
        if (ref.isPresent()) return browseHistory(principal, id, ref.get());
        return read(principal, id, key -> hosted.browseDefaultHistory(key, limits.historyCommits()),
                HistorySnapshot::repositoryId);
    }

    public Mono<Content<HistoryPage>> browseHistoryPage(String principal, UUID id,
            Optional<String> ref, Optional<String> commitId, Optional<String> cursor) {
        if (cursor.isPresent() && (commitId.isEmpty() || ref.isPresent())) {
            return Mono.error(new IllegalArgumentException("A history cursor requires only an exact commit"));
        }
        int limit = limits.historyCommits();
        Mono<Content<HistorySnapshot>> window = cursor.isEmpty()
                ? browseHistory(principal, id, ref, commitId)
                : readAtCommit(principal, id, commitId.orElseThrow(), key -> {
                    String commit = commitId.orElseThrow();
                    int offset = new HistoryCursor(id, commit, limit).decode(cursor.orElseThrow());
                    return hosted.browseHistoryAtCommit(key, commit, limit, offset)
                            .map(snapshot -> requireHistoryWindow(snapshot, limit, offset));
                }, HistorySnapshot::repositoryId, HistorySnapshot::capturedTip);
        return window.map(content -> {
            var history = content.snapshot();
            if (cursor.isEmpty()) requireHistoryWindow(history, limit, 0);
            int offset = history.offset();
            var scope = new HistoryCursor(id, history.capturedTip(), limit);
            Optional<String> previous = offset > limit ? Optional.of(scope.encode(offset - limit)) : Optional.empty();
            Optional<String> next = history.completeness() == Completeness.TRUNCATED && !history.limitReached()
                    && limit < HistorySnapshot.MAXIMUM_GRAPH_COMMITS - offset
                    ? Optional.of(scope.encode(offset + limit)) : Optional.empty();
            return new Content<>(content.canonicalPath(), new HistoryPage(history, cursor, previous, next));
        });
    }

    private static HistorySnapshot requireHistoryWindow(HistorySnapshot history, int limit, int offset) {
        var commits = history.commits();
        if (history.configuredLimit() != limit || history.offset() != offset || (offset > 0 && commits.isEmpty())
                || (history.completeness() == Completeness.TRUNCATED && !history.limitReached() && commits.size() != limit)
                || (offset == 0 && !commits.isEmpty() && !history.capturedTip().equals(commits.getFirst().objectId()))
                || (offset > 0 && commits.stream().anyMatch(commit -> history.capturedTip().equals(commit.objectId())))
                || commits.stream().map(RepositoryBrowsingResults.CommitSnapshot::objectId).distinct().count() != commits.size()) {
            throw new IllegalStateException("Hosted history differs from the requested window");
        }
        return history;
    }

    public Mono<Content<RepositoryBrowsingResults.CommitDetail>> inspectCommit(
            String principal, UUID id, String commitId, Optional<String> parentId) {
        return inspectCommit(principal, id, commitId, parentId, false);
    }

    public Mono<Content<RepositoryBrowsingResults.CommitDetail>> inspectCommit(
            String principal, UUID id, String commitId, Optional<String> parentId, boolean ignoreWhitespace) {
        return inspectCommit(principal, id, commitId, parentId, ignoreWhitespace, RepositoryBrowsingResults.ComparisonFilePage.FIRST);
    }

    public Mono<Content<RepositoryBrowsingResults.CommitDetail>> inspectCommit(
            String principal, UUID id, String commitId, Optional<String> parentId, boolean ignoreWhitespace,
            RepositoryBrowsingResults.ComparisonFilePage filePage) {
        return inspectCommit(principal, id, new RepositoryBrowsingResults.CommitDetailQuery(commitId, parentId, ignoreWhitespace,
                filePage, Optional.empty()));
    }

    public Mono<Content<RepositoryBrowsingResults.CommitDetail>> inspectCommit(String principal, UUID id,
            RepositoryBrowsingResults.CommitDetailQuery query) {
        String commitId = query.commitId();
        return readAtCommit(principal, id, commitId, key -> hosted.inspectCommit(key, query),
                RepositoryBrowsingResults.CommitDetail::repositoryId, RepositoryBrowsingResults.CommitDetail::objectId)
                .map(content -> {
                    var detail = content.snapshot();
                    var expected = query.parentId().or(() -> detail.commit().parentIds().stream().findFirst());
                    if (!detail.base().equals(expected) || !detail.commit().parentIds().containsAll(expected.stream().toList())) {
                        throw new IllegalStateException("Hosted comparison parent differs from the requested base");
                    }
                    if (detail.ignoreWhitespace() != query.ignoreWhitespace()) {
                        throw new IllegalStateException("Hosted commit detail differs from the requested whitespace view");
                    }
                    if (!detail.files().page().equals(query.filePage())) {
                        throw new IllegalStateException("Hosted commit detail differs from the requested file page");
                    }
                    if (!detail.fileFilter().equals(query.fileFilter())) {
                        throw new IllegalStateException("Hosted commit detail differs from the requested file filter");
                    }
                    if (detail.copyMode() != query.copyMode()) {
                        throw new IllegalStateException("Hosted commit detail differs from the requested copy mode");
                    }
                    if (detail.diffContext() != query.diffContext()) {
                        throw new IllegalStateException("Hosted commit detail differs from the requested diff context");
                    }
                    detail.references().ifPresent(refs -> {
                        if (refs.branches().items().stream().anyMatch(branch -> !commitId.equals(branch.targetObjectId())
                                        || !branch.exactRef().equals("refs/heads/" + branch.shortName()))
                                || refs.tags().items().stream().anyMatch(tag -> !commitId.equals(tag.target().peeledTargetObjectId())
                                        || tag.target().peeledTargetKind() != GitObjectKind.COMMIT
                                        || !tag.exactRef().equals("refs/tags/" + tag.shortName()))) {
                            throw new IllegalStateException("Hosted refs differ from the selected commit");
                        }
                    });
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.ContainingBranches>> containingBranches(String principal, UUID id,
            String commitId, Optional<RefSearchCursor> cursor) {
        return readAtCommit(principal, id, commitId, key -> hosted.containingBranches(key, commitId, cursor),
                RepositoryBrowsingResults.ContainingBranches::repositoryId, RepositoryBrowsingResults.ContainingBranches::commitId)
                .doOnNext(content -> verifyContainmentPosition(cursor, content.snapshot().window().position()));
    }

    public Mono<Content<RepositoryBrowsingResults.ContainingTags>> containingTags(String principal, UUID id,
            String commitId, Optional<RefSearchCursor> cursor) {
        return readAtCommit(principal, id, commitId, key -> hosted.containingTags(key, commitId, cursor),
                RepositoryBrowsingResults.ContainingTags::repositoryId, RepositoryBrowsingResults.ContainingTags::commitId)
                .doOnNext(content -> verifyContainmentPosition(cursor, content.snapshot().window().position()));
    }

    private static void verifyContainmentPosition(Optional<RefSearchCursor> requested, RefSearchCursor returned) {
        if (requested.isPresent() ? !requested.get().equals(returned) : returned.pageIndex() != 0) {
            throw new IllegalStateException("Hosted containment page differs from the selected position");
        }
    }

    public Mono<Content<RepositoryBrowsingResults.MergeCombinedDiff>> mergeCombinedDiff(String principal, UUID id, String commitId) {
        return readAtCommit(principal, id, commitId, key -> hosted.mergeCombinedDiff(key, commitId),
                RepositoryBrowsingResults.MergeCombinedDiff::repositoryId, RepositoryBrowsingResults.MergeCombinedDiff::commitId);
    }

    public Mono<Content<GitRepositoryStatistics>> statistics(String principal, UUID id) {
        return read(principal, id, hosted::statistics, GitRepositoryStatistics::repositoryId);
    }

    public Mono<Content<RepositoryBrowsingResults.CommitPatch>> downloadCommitPatch(
            String principal, UUID id, String commitId, Optional<String> parentId) {
        return readAtCommit(principal, id, commitId, key -> hosted.downloadCommitPatch(key, commitId, parentId),
                RepositoryBrowsingResults.CommitPatch::repositoryId, RepositoryBrowsingResults.CommitPatch::objectId)
                .map(content -> {
                    if (!parentId.equals(content.snapshot().base())) {
                        throw new IllegalStateException("Hosted patch differs from the selected parent");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.CommitMailboxPatch>> downloadCommitMailboxPatch(
            String principal, UUID id, String commitId) {
        return readAtCommit(principal, id, commitId, key -> hosted.downloadCommitMailboxPatch(key, commitId),
                RepositoryBrowsingResults.CommitMailboxPatch::repositoryId, RepositoryBrowsingResults.CommitMailboxPatch::objectId);
    }

    public Mono<Content<GitSourceInventory>> defaultBranchSource(String principal, UUID id) {
        return read(principal, id, hosted::defaultBranchSource, GitSourceInventory::repositoryId);
    }

    public Mono<Content<GitSourceInventory.Selection>> defaultBranchSourceSelection(String principal, UUID id) {
        return read(principal, id, hosted::defaultBranchSourceSelection, GitSourceInventory.Selection::repositoryId);
    }

    public Mono<Content<GitCommitAuthors>> commitAuthors(String principal, UUID id, String commitId) {
        return readAtCommit(principal, id, commitId, key -> hosted.commitAuthors(key, commitId),
                GitCommitAuthors::repositoryId, GitCommitAuthors::commitId);
    }

    public Mono<Content<RepositoryPushActivity.Page>> pushActivity(String principal, UUID id, Optional<UUID> before) {
        return read(principal, id, repository -> pushActivity.page(repository, before), RepositoryPushActivity.Page::repositoryId)
                .map(content -> {
                    if (!before.equals(content.snapshot().before())) {
                        throw new IllegalStateException("Recorded activity differs from the requested page");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.BranchFeed>> branchFeed(String principal, UUID id, String exactRef) {
        return read(principal, id, key -> hosted.branchFeed(key, exactRef), RepositoryBrowsingResults.BranchFeed::repositoryId)
                .map(content -> {
                    if (!exactRef.equals(content.snapshot().ref())) {
                        throw new IllegalStateException("Hosted branch feed returned another branch");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.CommitSearchPage>> searchCommits(String principal, UUID id,
            RepositoryBrowsingResults.CommitSearchQuery query) {
        return read(principal, id, key -> hosted.searchCommits(key, query), RepositoryBrowsingResults.CommitSearchPage::repositoryId)
                .map(content -> {
                    if (!query.equals(content.snapshot().query())) {
                        throw new IllegalStateException("Hosted commit search returned another selection or query");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.FileSearchResult>> searchFiles(String principal, UUID id,
            RepositoryBrowsingResults.FileSearchQuery query) {
        return read(principal, id, key -> hosted.searchFiles(key, query),
                RepositoryBrowsingResults.FileSearchResult::repositoryId).map(content -> {
                    var result = content.snapshot();
                    var paths = new HashSet<String>();
                    if (!query.equals(result.query()) || result.paths().stream().anyMatch(path ->
                            !RepositoryBrowsingResults.FileSearchQuery.openablePath(path)
                                    || !query.includesPath(path) || !query.matches(path) || !paths.add(path))) {
                        throw new IllegalStateException("Hosted file search differs from the requested tree, path or term");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.CodeSearchResult>> searchCode(String principal, UUID id,
            RepositoryBrowsingResults.CodeSearchQuery query) {
        return read(principal, id, key -> hosted.searchCode(key, query, MAX_SOURCE_TEXT_BYTES),
                RepositoryBrowsingResults.CodeSearchResult::repositoryId).map(content -> {
                    var result = content.snapshot();
                    var locations = new HashSet<java.util.Map.Entry<String, Integer>>();
                    if (!query.equals(result.query()) || result.matches().stream().anyMatch(match ->
                            !RepositoryBrowsingResults.FileSearchQuery.openablePath(match.path())
                                    || !query.includesPath(match.path()) || !match.preview().contains(query.term())
                                    || !locations.add(java.util.Map.entry(match.path(), match.line())))) {
                        throw new IllegalStateException("Hosted code search differs from the requested tree, path or term");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.FileBlame>> blame(String principal, UUID id,
            RepositoryBrowsingResults.BlameQuery query) {
        return read(principal, id, key -> hosted.blame(key, query), RepositoryBrowsingResults.FileBlame::repositoryId)
                .map(content -> {
                    if (!query.equals(content.snapshot().query())) {
                        throw new IllegalStateException("Hosted blame differs from the requested file, mode or window");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.FileHistoryPage>> fileHistory(String principal, UUID id,
            RepositoryBrowsingResults.FileHistoryQuery query) {
        return read(principal, id, key -> hosted.fileHistory(key, query), RepositoryBrowsingResults.FileHistoryPage::repositoryId)
                .map(content -> {
                    if (!query.equals(content.snapshot().query())) {
                        throw new IllegalStateException("Hosted file history differs from the requested file or window");
                    }
                    return content;
                });
    }

    public Mono<Content<RepositoryBrowsingResults.RevisionComparison>> compare(String principal, UUID id,
            String base, String head, RepositoryBrowsingResults.ComparisonMethod method,
            RepositoryBrowsingResults.ComparisonCommitPage commitPage, RepositoryBrowsingResults.ComparisonFilePage filePage,
            boolean detectCopies, Optional<RepositoryBrowsingResults.ComparisonPath> path) {
        return compare(principal, id, base, head, method, commitPage, filePage,
                RepositoryBrowsingResults.ComparisonCopyMode.fromLegacySelection(detectCopies), path, false);
    }

    public Mono<Content<RepositoryBrowsingResults.RevisionComparison>> compare(String principal, UUID id,
            String base, String head, RepositoryBrowsingResults.ComparisonMethod method,
            RepositoryBrowsingResults.ComparisonCommitPage commitPage, RepositoryBrowsingResults.ComparisonFilePage filePage,
            RepositoryBrowsingResults.ComparisonCopyMode copyMode, Optional<RepositoryBrowsingResults.ComparisonPath> path,
            boolean ignoreWhitespace) {
        return compare(principal, id, new RepositoryBrowsingResults.RevisionComparisonQuery(base, head, method, commitPage, filePage,
                copyMode, path, ignoreWhitespace, RepositoryBrowsingResults.CommitDiffContext.STANDARD));
    }

    public Mono<Content<RepositoryBrowsingResults.RevisionComparison>> compare(String principal, UUID id,
            RepositoryBrowsingResults.RevisionComparisonQuery query) {
        return readAtCommit(principal, id, query.head(), key -> hosted.compare(key, query),
                RepositoryBrowsingResults.RevisionComparison::repositoryId, RepositoryBrowsingResults.RevisionComparison::head)
                .map(content -> {
                    var comparison = content.snapshot();
                    var expected = query.diffBase(query.base(), comparison.mergeBases(), Function.identity());
                    if (!query.base().equals(comparison.base()) || query.method() != comparison.method() || !expected.equals(comparison.diffBase())
                            || !query.ancestor().equals(comparison.ancestor()) || (query.ancestor().isPresent() && expected.isEmpty())
                            || !query.commitPage().equals(comparison.commitPage()) || !query.filePage().equals(comparison.files().page())
                            || query.commitSide() != comparison.commitSide()
                            || query.markEquivalentPatches() != comparison.patchEquivalence().isPresent()
                            || query.renameMode() != comparison.renameMode()
                            || query.copyMode() != comparison.copyMode() || !query.path().equals(comparison.path())
                            || query.ignoreWhitespace() != comparison.ignoreWhitespace() || query.diffContext() != comparison.diffContext()) {
                        throw new IllegalStateException("Hosted comparison differs from the requested selection");
                    }
                    return content;
                });
    }

    private <T> Mono<Content<T>> readAtCommit(
            String principal, UUID id, String expectedCommit, Function<UUID, Mono<T>> operation,
            Function<T, UUID> identity, Function<T, String> capturedCommit) {
        Objects.requireNonNull(expectedCommit, "expectedCommit");
        return read(principal, id, operation, identity).map(content -> {
            if (!expectedCommit.equals(capturedCommit.apply(content.snapshot()))) {
                throw new IllegalStateException("Hosted snapshot commit differs from the selected commit");
            }
            return content;
        });
    }

    private <T> Mono<Content<T>> read(
            String principal, UUID id, Function<UUID, Mono<T>> operation, Function<T, UUID> identity) {
        return authorizedContext(principal, id)
                .flatMap(resolved -> Mono.defer(() -> operation.apply(id)).map(snapshot -> {
                    requireHostedIdentity(id, identity.apply(snapshot));
                    return new Content<>(resolved.canonicalPath(), snapshot);
                }));
    }

    private Mono<RepositoryContext> authorizedContext(String principal, UUID id) {
        Objects.requireNonNull(principal, "principal");
        Objects.requireNonNull(id, "id");
        return Mono.defer(() -> context.resolveAuthorizedContext(principal, id))
                .switchIfEmpty(Mono.defer(() -> Mono.error(denied())))
                .flatMap(resolved -> {
                    if (!id.equals(resolved.repositoryId())) {
                        return Mono.error(new IllegalStateException("Catalog context identity differs"));
                    }
                    return Mono.defer(() -> authorization.authorize(principal, id))
                            .defaultIfEmpty(new Denied())
                            .flatMap(decision -> decision instanceof Allowed
                                    ? Mono.just(resolved)
                                    : Mono.error(denied()));
                });
    }

    private static void requireHostedIdentity(UUID expected, UUID actual) {
        if (!expected.equals(actual)) {
            throw new IllegalStateException("Hosted snapshot identity differs");
        }
    }

    private static RepositoryBrowsingException denied() {
        return new RepositoryBrowsingException(Reason.ACCESS_DENIED,
                "Repository is absent or current read permission is denied");
    }

    /** Immutable per-request projection; no independent identity, state, or persistence. */
    public record Content<T>(String canonicalPath, T snapshot) {
        public Content {
            Objects.requireNonNull(canonicalPath, "canonicalPath");
            Objects.requireNonNull(snapshot, "snapshot");
        }
    }
}
