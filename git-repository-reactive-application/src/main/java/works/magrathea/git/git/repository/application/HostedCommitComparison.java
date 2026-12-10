package works.magrathea.git.git.repository.application;

import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;

/** Synchronous bounded Git comparison for callers already running on a reserved storage worker. */
public interface HostedCommitComparison {
    RevisionComparison compareCommits(UUID repository, String base, String head, ComparisonMethod method, ComparisonFilePage filePage);

    RevisionComparison compareWithCompletePatch(UUID repository, String base, String head, ComparisonMethod method);

    RevisionComparison compareContaining(UUID repository, String base, String head, ComparisonMethod method, String path);

    /** Locates an exact side path in the same file window shown by the standalone comparison. */
    VisibleChange locateBrowsableChange(UUID repository, String diffBase, String head, ComparisonSide side, String path);

    LineMapping mapLine(UUID repository, String recordedCommit, String currentCommit, String recordedBlob, String currentBlob, int line);

    PathMapping findRenamedPath(UUID repository, String recordedCommit, String currentTarget, String currentHead,
            ComparisonSide side, String recordedPath);

    enum ComparisonSide { MERGE_BASE, SOURCE }

    record VisibleChange(ComparisonFilePage page, FileChange file) {}

    sealed interface PathMapping {
        record Rename(String original, String destination) implements PathMapping {}
        enum NoRename implements PathMapping { ABSENT, AMBIGUOUS, UNAVAILABLE }
    }

    sealed interface LineMapping {
        record Match(int line) implements LineMapping {}
        enum NoMatch implements LineMapping { OUTDATED, AMBIGUOUS, UNAVAILABLE }
    }

    default RevisionComparison compareCommits(UUID repository, String base, String head, ComparisonMethod method) {
        return compareCommits(repository, base, head, method, ComparisonFilePage.FIRST);
    }
}
