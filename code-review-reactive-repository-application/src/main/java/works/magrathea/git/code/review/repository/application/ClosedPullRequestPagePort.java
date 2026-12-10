package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Pages terminal reviews visible to the actor. An out-of-scope anchor yields an empty publisher. */
@FunctionalInterface
public interface ClosedPullRequestPagePort {
    Mono<Page> listClosedPage(UUID repositoryId, String principalId, Optional<String> after, int limit);

    default Mono<Page> listMergedPage(UUID repositoryId, String principalId, Optional<String> after, int limit) {
        return Mono.error(new UnsupportedOperationException("The review store does not support the merged collection"));
    }

    record Entry(String pullRequestId, String title, PullRequestStatus status) {
        public Entry {
            if (pullRequestId == null || pullRequestId.isBlank()) throw new IllegalArgumentException("Review ID is required");
            Objects.requireNonNull(title, "title");
            if (status != PullRequestStatus.CLOSED && status != PullRequestStatus.MERGED) {
                throw new IllegalArgumentException("A terminal review status is required");
            }
        }
    }

    record Page(UUID repositoryId, Optional<String> after, List<Entry> entries, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(after, "after");
            entries = List.copyOf(entries);
        }
    }
}
