package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;

/** Pages open reviews at a recorded source ref and commit, after current individual VIEW filtering. */
@FunctionalInterface
public interface BranchReviewPagePort {
    Mono<Page> listBranchPage(UUID repositoryId, String principal, Source source, Optional<String> after, int limit);

    /** The exact source coordinate recorded by Code Review. */
    record Source(String ref, String tip) {
        public Source {
            if (ref == null || !ref.startsWith("refs/heads/") || ref.length() == "refs/heads/".length()
                    || ref.chars().anyMatch(character -> character <= 32 || character == 127)
                    || !PullRequest.isRecordedCommit(tip)) {
                throw new IllegalArgumentException("A branch review query requires a local ref and a full commit ID");
            }
        }
    }

    record Entry(String pullRequestId, String title) {
        public Entry {
            if (pullRequestId == null || pullRequestId.isBlank()) throw new IllegalArgumentException("Review ID is required");
            Objects.requireNonNull(title);
        }
    }

    record Page(UUID repositoryId, Source source, Optional<String> after, List<Entry> entries, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(source);
            Objects.requireNonNull(after);
            entries = List.copyOf(entries);
        }
    }
}
