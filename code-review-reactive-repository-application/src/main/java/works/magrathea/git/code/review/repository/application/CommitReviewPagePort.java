package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Pages current viewable reviews associated with an exact recorded Git commit. */
@FunctionalInterface
public interface CommitReviewPagePort {
    Mono<Page> listCommitPage(UUID repositoryId, String principal, String commitId, Optional<String> after, int limit);

    enum Association { RECORDED_SOURCE, INTEGRATED_SOURCE, MERGE_RESULT }

    record Entry(String pullRequestId, String title, PullRequestStatus status, List<Association> associations) {
        public Entry {
            if (pullRequestId == null || pullRequestId.isBlank()) throw new IllegalArgumentException("Review ID is required");
            Objects.requireNonNull(title);
            Objects.requireNonNull(status);
            associations = List.copyOf(associations);
            if (associations.isEmpty() || associations.stream().distinct().count() != associations.size()
                    || status != PullRequestStatus.MERGED && associations.stream().anyMatch(role -> role != Association.RECORDED_SOURCE)) {
                throw new IllegalArgumentException("Inconsistent recorded review associations");
            }
        }
    }

    record Page(UUID repositoryId, String commitId, Optional<String> after, List<Entry> entries, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(after);
            entries = List.copyOf(entries);
        }
    }
}
