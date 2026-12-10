package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.ReviewLineAnchor;

/** A keyed submission by one authenticated viewer in one repository and review. */
@FunctionalInterface
public interface SubmitReviewComment {
    Mono<Receipt> submit(Command command);

    record Command(UUID repositoryId, String reviewId, String principalId, UUID key, String body,
            ReviewLineAnchor anchor, ReviewFiles.FilePage filePage) {
        public Command(UUID repositoryId, String reviewId, String principalId, UUID key, String body) {
            this(repositoryId, reviewId, principalId, key, body, null, ReviewFiles.FilePage.FIRST);
        }
        public Command onLine(ReviewFiles.Position position, ReviewFiles.FilePage filePage) {
            return new Command(repositoryId, reviewId, principalId, key, body, position.toAnchor(), filePage);
        }

        public Command {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(key);
            Objects.requireNonNull(filePage);
            if (reviewId == null || reviewId.isBlank() || principalId == null || principalId.isBlank()) {
                throw new IllegalArgumentException("A submission needs a review and an author");
            }
            if (body == null || body.isBlank() || body.length() > 4096) {
                throw new IllegalArgumentException("A comment needs 1 to 4096 characters");
            }
        }
    }

    /** The previous comment is a cursor for opening the page containing this exact result. */
    record Receipt(UUID repositoryId, String reviewId, ReviewConversationPort.Comment comment, long previousId) {
        public Receipt {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(reviewId);
            Objects.requireNonNull(comment);
            if (previousId < 0 || previousId >= comment.id()) throw new IllegalStateException("Invalid preceding comment");
        }
    }

    final class Denied extends RuntimeException {}
    final class ReviewNotOpen extends RuntimeException {}
    final class KeyConflict extends RuntimeException {}
}
