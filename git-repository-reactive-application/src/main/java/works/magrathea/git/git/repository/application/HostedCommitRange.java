package works.magrathea.git.git.repository.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;

/** Reads a bounded head-only window between two exact commit IDs on a reserved storage worker. */
@FunctionalInterface
public interface HostedCommitRange {
    Window readHeadOnly(UUID repository, String base, String head, ComparisonCommitPage page);

    record Window(UUID repository, String base, String head, ComparisonCommitPage page,
            Optional<Integer> total, List<CommitSnapshot> commits) {
        public Window { commits = List.copyOf(commits); }
    }
}
