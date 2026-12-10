package works.magrathea.git.code.review.application;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.ReviewLineAnchor;

/** Reads stored comments in insertion order for one exact review. Zero starts the conversation. */
@FunctionalInterface
public interface ReviewConversationPort {
    int PAGE_SIZE = 25;

    /** An absent review or a cursor from outside this conversation yields an empty publisher. */
    Mono<Page> readConversation(UUID repositoryId, String reviewId, long after);

    record Comment(long id, String authorId, String body, Instant createdAt, ReviewLineAnchor anchor, Long threadRootId, String discussionStatus) {
        public Comment(long id, String authorId, String body, Instant createdAt, ReviewLineAnchor anchor, Long threadRootId) {
            this(id, authorId, body, createdAt, anchor, threadRootId, null);
        }

        public Comment(long id, String authorId, String body, Instant createdAt, ReviewLineAnchor anchor) {
            this(id, authorId, body, createdAt, anchor, null);
        }

        public ReviewFiles.Position position() {
            return anchor == null ? null : ReviewFiles.Position.of(anchor);
        }

        public Comment(long id, String authorId, String body, Instant createdAt) { this(id, authorId, body, createdAt, null); }
        public Comment {
            if (id <= 0) throw new IllegalStateException("Invalid stored comment identity");
            Objects.requireNonNull(authorId);
            Objects.requireNonNull(body);
            Objects.requireNonNull(createdAt);
        }
    }

    record Page(UUID repositoryId, String reviewId, long after, List<Comment> comments, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(reviewId);
            comments = List.copyOf(comments);
            if (after < 0 || comments.size() > PAGE_SIZE || hasMore && comments.size() != PAGE_SIZE) {
                throw new IllegalStateException("Invalid stored conversation page");
            }
            long last = after;
            for (var comment : comments) {
                if (comment.id() <= last) throw new IllegalStateException("Comments out of insertion order");
                last = comment.id();
            }
        }
    }
}
