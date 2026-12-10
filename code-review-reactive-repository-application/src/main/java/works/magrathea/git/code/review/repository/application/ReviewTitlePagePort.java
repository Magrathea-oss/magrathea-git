package works.magrathea.git.code.review.repository.application;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Reads title matches and their current individual grants in the same repository snapshot. */
@FunctionalInterface
public interface ReviewTitlePagePort {
    Mono<Page> searchTitles(UUID repositoryId, String principalId, Criteria criteria, Optional<String> after, int limit);

    record Criteria(ReviewCollection collection, String title) {
        public Criteria(boolean closed, String title) {
            this(closed ? ReviewCollection.CLOSED : ReviewCollection.OPEN, title);
        }

        public Criteria {
            Objects.requireNonNull(collection, "collection");
            if (title == null || title.isBlank() || title.codePointCount(0, title.length()) > 128
                    || title.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("A title search needs 1 to 128 non-control characters");
            }
        }

        public boolean includes(Entry entry) {
            return collection.includes(entry.status()) && fold(entry.title()).contains(fold(title));
        }

        public static String fold(String title) {
            return Normalizer.normalize(title, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        }
    }

    record Entry(String pullRequestId, String title, PullRequestStatus status) {
        public Entry {
            if (pullRequestId == null || pullRequestId.isBlank()) throw new IllegalArgumentException("Review ID is required");
            Objects.requireNonNull(title, "title");
            Objects.requireNonNull(status, "status");
        }
    }

    record Page(UUID repositoryId, Criteria criteria, Optional<String> after, List<Entry> entries, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(criteria);
            Objects.requireNonNull(after);
            entries = List.copyOf(entries);
        }
    }
}
