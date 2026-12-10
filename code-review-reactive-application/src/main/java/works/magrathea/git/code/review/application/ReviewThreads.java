package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.DiscussionProgress;
import works.magrathea.git.code.review.domain.PullRequest;

/** Individual discussions rooted in existing line comments of one admitted review. */
public interface ReviewThreads {
    Mono<Page> read(Scope scope, long after);
    Mono<Result> change(Scope scope, UUID key, Command command);

    record Scope(UUID repository, String review, long root, String actor) {
        public Scope {
            Objects.requireNonNull(repository);
            if (root <= 0 || review == null || review.isBlank() || actor == null || actor.isBlank()) {
                throw new IllegalArgumentException("Incomplete discussion identity");
            }
        }
    }

    enum Operation { REPLY, RESOLVE, REOPEN }

    record Command(Operation operation, long expectedVersion, String body) {
        public Command {
            Objects.requireNonNull(operation);
            if (expectedVersion < 0 || (operation == Operation.REPLY
                    ? body == null || body.isBlank() || body.length() > 4096 : body != null)) {
                throw new IllegalArgumentException("Invalid discussion operation");
            }
        }

        public DiscussionProgress apply(PullRequest review, DiscussionProgress current) {
            if (!review.acceptsComments()) throw new SubmitReviewComment.ReviewNotOpen();
            try {
                return switch (operation) {
                    case REPLY -> current.afterReply(expectedVersion);
                    case RESOLVE -> current.resolve(expectedVersion);
                    case REOPEN -> current.reopen(expectedVersion);
                };
            } catch (DiscussionProgress.Conflict conflict) {
                throw new Conflict();
            }
        }
    }

    record Page(Scope scope, String status, long version, boolean writable, long after, ReviewConversationPort.Comment opening,
                List<ReviewConversationPort.Comment> comments, boolean hasMore) {
        public Page { comments = List.copyOf(comments); }
    }

    record Result(Scope scope, Command command, String status, long version, Long replyId, long previousReply) {}

    static String status(DiscussionProgress current) { return current.resolved() ? "RESOLVED" : "OPEN"; }

    final class Conflict extends RuntimeException {}
}
