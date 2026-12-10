package works.magrathea.git.git.repository.application;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagObjectSelection;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchIntegrationFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ResolvedCommit;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;

/**
 * UUID-only boundary for bounded reads from Git-authoritative refs and objects.
 *
 * <p>Snapshot reads materialize immutable results and close storage resources before emitting.
 * Source archives expose their byte stream within a request-scoped consumer.
 * Canonical namespace routes never cross this boundary.</p>
 */
public interface HostedRepositoryReadPort {

    default Mono<ResolvedCommit> resolveCommit(UUID repositoryId, CommitIdPrefix prefix) {
        return Mono.error(new UnsupportedOperationException("The hosted reader does not support abbreviated object IDs"));
    }

    Mono<GitRepositoryStatistics> statistics(UUID repositoryId);

    Mono<GitSourceInventory> defaultBranchSource(UUID repositoryId);

    default Mono<GitSourceInventory.Selection> defaultBranchSourceSelection(UUID repositoryId) {
        return defaultBranchSource(repositoryId).map(GitSourceInventory::selection);
    }

    default Mono<GitCommitAuthors> commitAuthors(UUID repositoryId, String commitId) {
        return Mono.error(new UnsupportedOperationException("Git author observations are unavailable"));
    }

    Mono<RepositoryBrowsingResults.BranchFeed> branchFeed(UUID repositoryId, String exactRef);

    Mono<RepositoryBrowsingResults.CommitSearchPage> searchCommits(UUID repositoryId, RepositoryBrowsingResults.CommitSearchQuery query);

    default Mono<RepositoryBrowsingResults.FileSearchResult> searchFiles(UUID repositoryId,
            RepositoryBrowsingResults.FileSearchQuery query) {
        return Mono.error(new UnsupportedOperationException("File search is unavailable"));
    }

    default Mono<RepositoryBrowsingResults.CodeSearchResult> searchCode(UUID repositoryId,
            RepositoryBrowsingResults.CodeSearchQuery query, int maximumBlobBytes) {
        return Mono.error(new UnsupportedOperationException("Code search is unavailable"));
    }

    Mono<RepositoryBrowsingResults.FileBlame> blame(UUID repositoryId, RepositoryBrowsingResults.BlameQuery query);

    Mono<RepositoryBrowsingResults.FileHistoryPage> fileHistory(UUID repositoryId, RepositoryBrowsingResults.FileHistoryQuery query);

    Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID repositoryId, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonCommitPage commitPage,
            RepositoryBrowsingResults.ComparisonFilePage filePage, boolean detectCopies,
            Optional<RepositoryBrowsingResults.ComparisonPath> path);

    default Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID repositoryId, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonCommitPage commitPage,
            RepositoryBrowsingResults.ComparisonFilePage filePage, RepositoryBrowsingResults.ComparisonCopyMode copyMode,
            Optional<RepositoryBrowsingResults.ComparisonPath> path, boolean ignoreWhitespace) {
        if (ignoreWhitespace || copyMode == RepositoryBrowsingResults.ComparisonCopyMode.ALL_SOURCES) {
            return Mono.error(new UnsupportedOperationException("The selected comparison options are unavailable"));
        }
        return compare(repositoryId, base, head, method, commitPage, filePage,
                copyMode == RepositoryBrowsingResults.ComparisonCopyMode.CHANGED_SOURCES, path);
    }

    default Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID repositoryId,
            RepositoryBrowsingResults.RevisionComparisonQuery query) {
        if (query.diffContext() != RepositoryBrowsingResults.CommitDiffContext.STANDARD) {
            return Mono.error(new UnsupportedOperationException("Expanded comparison context is unavailable"));
        }
        if (query.commitSide() != RepositoryBrowsingResults.ComparisonCommitSide.HEAD) {
            return Mono.error(new UnsupportedOperationException("Base commit windows are unavailable"));
        }
        if (query.ancestor().isPresent()) {
            return Mono.error(new UnsupportedOperationException("Explicit merge-base selection is unavailable"));
        }
        if (query.markEquivalentPatches()) {
            return Mono.error(new UnsupportedOperationException("Comparison patch equivalence is unavailable"));
        }
        if (query.renameMode() != RepositoryBrowsingResults.ComparisonRenameMode.DETECT) {
            return Mono.error(new UnsupportedOperationException("Ungrouped comparison paths are unavailable"));
        }
        return compare(repositoryId, query.base(), query.head(), query.method(), query.commitPage(), query.filePage(), query.copyMode(),
                query.path(), query.ignoreWhitespace());
    }

    Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID repositoryId, String commitId,
            java.util.Optional<String> parentId);

    default Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID repositoryId, String commitId,
            Optional<String> parentId, boolean ignoreWhitespace) {
        if (ignoreWhitespace) return Mono.error(new UnsupportedOperationException("Whitespace filtering is unavailable"));
        return inspectCommit(repositoryId, commitId, parentId);
    }

    default Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID repositoryId, String commitId,
            Optional<String> parentId, boolean ignoreWhitespace, RepositoryBrowsingResults.ComparisonFilePage filePage) {
        if (!filePage.equals(RepositoryBrowsingResults.ComparisonFilePage.FIRST)) {
            return Mono.error(new UnsupportedOperationException("Commit file paging is unavailable"));
        }
        return inspectCommit(repositoryId, commitId, parentId, ignoreWhitespace);
    }

    default Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID repositoryId, RepositoryBrowsingResults.CommitDetailQuery query) {
        if (query.diffContext() != RepositoryBrowsingResults.CommitDiffContext.STANDARD) {
            return Mono.error(new UnsupportedOperationException("Expanded commit context is unavailable"));
        }
        if (query.copyMode() != RepositoryBrowsingResults.ComparisonCopyMode.OFF) {
            return Mono.error(new UnsupportedOperationException("Commit copy detection is unavailable"));
        }
        if (query.fileFilter().isPresent()) return Mono.error(new UnsupportedOperationException("Commit file filtering is unavailable"));
        return inspectCommit(repositoryId, query.commitId(), query.parentId(), query.ignoreWhitespace(), query.filePage());
    }

    default Mono<RepositoryBrowsingResults.ContainingBranches> containingBranches(UUID repositoryId, String commitId) {
        return containingBranches(repositoryId, commitId, Optional.empty());
    }

    default Mono<RepositoryBrowsingResults.ContainingBranches> containingBranches(UUID repositoryId, String commitId,
            Optional<RefSearchCursor> cursor) {
        return Mono.error(new UnsupportedOperationException("Containing branches are unavailable"));
    }

    default Mono<RepositoryBrowsingResults.ContainingTags> containingTags(UUID repositoryId, String commitId) {
        return containingTags(repositoryId, commitId, Optional.empty());
    }

    default Mono<RepositoryBrowsingResults.ContainingTags> containingTags(UUID repositoryId, String commitId,
            Optional<RefSearchCursor> cursor) {
        return Mono.error(new UnsupportedOperationException("Containing tags are unavailable"));
    }

    default Mono<RepositoryBrowsingResults.MergeCombinedDiff> mergeCombinedDiff(UUID repositoryId, String commitId) {
        return Mono.error(new UnsupportedOperationException("Combined merge diffs are unavailable"));
    }

    default Mono<RepositoryBrowsingResults.CommitPatch> downloadCommitPatch(UUID repositoryId, String commitId,
            java.util.Optional<String> parentId) {
        return Mono.error(new UnsupportedOperationException("Commit patch downloads are unavailable"));
    }

    default Mono<RepositoryBrowsingResults.CommitMailboxPatch> downloadCommitMailboxPatch(UUID repositoryId, String commitId) {
        return Mono.error(new UnsupportedOperationException("Commit mailbox patch downloads are unavailable"));
    }

    Mono<TreeSnapshot> browseTree(UUID repositoryId, String treePath, int entryLimit);

    Mono<TreeSnapshot> browseTreeAtCommit(UUID repositoryId, String commitId, String treePath, int entryLimit);

    default Mono<TreeSnapshot> browseTreeAtCommit(UUID repositoryId, String commitId, String treePath,
            int entryLimit, int offset) {
        if (offset == 0) return browseTreeAtCommit(repositoryId, commitId, treePath, entryLimit);
        return Mono.error(new UnsupportedOperationException("Directory continuation is unavailable"));
    }

    default Mono<TreeSnapshot> readDirectory(UUID repositoryId, Optional<String> commitId, String treePath,
            int entryLimit, int offset, boolean includeLastChanges) {
        return commitId.isPresent() ? browseTreeAtCommit(repositoryId, commitId.orElseThrow(), treePath, entryLimit, offset)
                : browseTree(repositoryId, treePath, entryLimit);
    }

    Mono<FileSnapshot> openFileAtCommit(
            UUID repositoryId,
            String commitId,
            String path,
            int maximumBlobBytes);

    default Mono<SubmoduleSnapshot> readSubmodule(UUID repositoryId, String commitId, String path) {
        return Mono.error(new UnsupportedOperationException("Submodule reads are unavailable"));
    }

    default Mono<SymlinkSnapshot> readSymlink(UUID repositoryId, String commitId, String path) {
        return Mono.error(new UnsupportedOperationException("Symbolic link reads are unavailable"));
    }

    default Mono<FileAttachment> openFileAttachment(UUID repositoryId, String commitId, String path, long maximumBytes) {
        return Mono.error(new UnsupportedOperationException("Streamed file attachments are unavailable"));
    }

    /**
     * Supplies one complete bounded archive to the consumer and closes its resources on
     * completion, error or cancellation.
     */
    default <T> Mono<T> withSourceArchive(UUID repositoryId, String commitId, String treePath, SourceArchive.Format format,
            Function<SourceArchive, Mono<T>> consume) {
        return Mono.error(new UnsupportedOperationException("Source archives are unavailable"));
    }

    Mono<HistorySnapshot> browseHistory(
            UUID repositoryId,
            String exactRef,
            int commitLimit);

    /** Reads the current Git HEAD and its bounded history in the same Git operation. */
    Mono<HistorySnapshot> browseDefaultHistory(UUID repositoryId, int commitLimit);

    Mono<HistorySnapshot> browseHistoryAtCommit(UUID repositoryId, String commitId, int commitLimit);

    default Mono<HistorySnapshot> browseHistoryAtCommit(UUID repositoryId, String commitId, int commitLimit, int offset) {
        if (offset == 0) return browseHistoryAtCommit(repositoryId, commitId, commitLimit);
        return Mono.error(new UnsupportedOperationException("History continuation is unavailable"));
    }

    default Mono<RepositoryRefSnapshot> discoverRefs(UUID repositoryId, int branchLimit, int tagLimit) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, Optional.empty());
    }

    default Mono<RepositoryRefSnapshot> discoverRefs(
            UUID repositoryId, int branchLimit, int tagLimit, Optional<String> nameContains) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, Optional.empty())
                .map(RepositoryRefPage::snapshot);
    }

    default Mono<RepositoryRefPage> discoverRefs(
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            Optional<String> nameContains,
            Optional<RefSearchCursor> continuation) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, false);
    }

    Mono<RepositoryRefPage> discoverRefs(
            UUID repositoryId, int branchLimit, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, boolean branchesOnly);

    default Mono<RepositoryRefPage> discoverRefs(
            UUID repositoryId, int branchLimit, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, boolean branchesOnly, BranchActivity.Search activity) {
        if (!BranchActivity.Search.ALL.equals(activity)) {
            return Mono.error(new UnsupportedOperationException("This hosted reader does not support activity filtering"));
        }
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly);
    }

    default Mono<RepositoryRefPage> discoverRefs(UUID repositoryId, int branchLimit, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, boolean branchesOnly, BranchActivity.Search activity,
            BranchIntegrationFilter integration) {
        if (integration != BranchIntegrationFilter.ALL) {
            return Mono.error(new UnsupportedOperationException("This hosted reader does not support integration filtering"));
        }
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, activity);
    }

    /** Reads branch and tag inventory from local heads and tags, with a bound on the selected namespaces. */
    default Mono<RepositoryRefPage> discoverRefInventory(UUID repositoryId, int branchLimit, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly,
            BranchActivity.Search activity, BranchIntegrationFilter integration) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, activity, integration);
    }

    Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation);

    default Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order) {
        if (order != TagOrder.NAME) {
            return Mono.error(new UnsupportedOperationException("The hosted reader does not support that tag order"));
        }
        return discoverTags(repositoryId, tagLimit, nameContains, continuation);
    }

    default Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order, Optional<String> mergedInto) {
        if (mergedInto.isPresent()) {
            return Mono.error(new UnsupportedOperationException("The hosted reader does not support tag reachability filtering"));
        }
        return discoverTags(repositoryId, tagLimit, nameContains, continuation, order);
    }

    default Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order, TagObjectSelection selection) {
        if (selection.pointsAt().isPresent()) {
            return Mono.error(new UnsupportedOperationException("The hosted reader does not support exact-object tag filtering"));
        }
        return discoverTags(repositoryId, tagLimit, nameContains, continuation, order, selection.mergedInto());
    }
}
