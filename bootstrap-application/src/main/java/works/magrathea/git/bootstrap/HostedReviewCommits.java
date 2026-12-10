package works.magrathea.git.bootstrap;

import java.util.UUID;
import works.magrathea.git.code.review.application.ReviewCommits;
import works.magrathea.git.git.repository.application.HostedCommitRange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;

/** Translates Git's head-only comparison projection into Code Review's recorded window. */
record HostedReviewCommits(HostedCommitRange git) implements ReviewCommits.Source {
    @Override
    public ReviewCommits.Window read(UUID repository, String target, String head, ReviewCommits.Position position) {
        try {
            var observed = git.readHeadOnly(repository, target, head, new ComparisonCommitPage(position.number()));
            return new ReviewCommits.Window(observed.repository(), observed.base(), observed.head(),
                    new ReviewCommits.Position(observed.page().number()), observed.total(),
                    observed.commits().stream().map(HostedReviewCommits::commit).toList());
        } catch (RepositoryBrowsingException failure) {
            throw switch (failure.reason()) {
                case COMPARISON_PAGE_UNAVAILABLE -> new ReviewCommits.WindowUnavailable();
                case STORAGE_UNAVAILABLE -> new ReviewCommits.StorageUnavailable(failure);
                case MISSING_OBJECT, INVALID_HEAD -> new ReviewCommits.RecordedObjectsUnavailable();
                default -> failure;
            };
        }
    }

    private static ReviewCommits.Commit commit(CommitSnapshot observed) {
        return observed.metadata().map(metadata -> new ReviewCommits.Commit(observed.objectId(),
                metadata.title(), metadata.author(), metadata.authoredAt()))
                .orElseGet(() -> new ReviewCommits.Commit(observed.objectId(), "", "", ""));
    }
}
