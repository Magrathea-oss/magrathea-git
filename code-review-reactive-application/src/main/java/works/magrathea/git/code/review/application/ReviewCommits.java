package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;

/** Reads the source-only commits of the recorded comparison under current review admission. */
@FunctionalInterface
public interface ReviewCommits {
    Mono<Page> read(UUID repository, String review, String actor, Position position);

    record Position(int number) {
        public static final int SIZE = 32;
        public static final int MAX_NUMBER = 64;
        public static final Position FIRST = new Position(1);

        public Position {
            if (number < 1 || number > MAX_NUMBER) throw new IllegalArgumentException("Review commit page is outside the supported range");
        }

        public static Position parse(String value) {
            if (value == null || !value.matches("[1-9][0-9]?")) throw new IllegalArgumentException("Expected a canonical review commit page");
            return new Position(Integer.parseInt(value));
        }

        int offset() { return (number - 1) * SIZE; }
    }

    @FunctionalInterface
    interface Source {
        Window read(UUID repository, String target, String head, Position position);

        default Page forReview(PullRequest review, Position position) {
            if (!PullRequest.isRecordedCommit(review.targetTip()) || !PullRequest.isRecordedCommit(review.sourceTip())) {
                throw new PullRequestReadService.NotFound();
            }
            var repository = UUID.fromString(review.repositoryId());
            var window = read(repository, review.targetTip(), review.sourceTip(), position);
            if (!repository.equals(window.repository()) || !review.targetTip().equals(window.target())
                    || !review.sourceTip().equals(window.head()) || !position.equals(window.position())) {
                throw new IllegalStateException("Unexpected recorded commit window");
            }
            return new Page(review.id().toString(), window);
        }
    }

    record Commit(String objectId, String title, String author, String authoredAt) {}

    record Window(UUID repository, String target, String head, Position position, Optional<Integer> total, List<Commit> commits) {
        public Window {
            commits = List.copyOf(commits);
            int offset = position.offset();
            if (total.isEmpty() ? position.number() != 1 || !commits.isEmpty()
                    : total.get() < offset || commits.size() != Math.min(Position.SIZE, total.get() - offset)
                    || (position.number() > 1 && commits.isEmpty())) {
                throw new IllegalStateException("Unexpected recorded commit count");
            }
        }

        public boolean hasNext() {
            return position.number() < Position.MAX_NUMBER && total.orElse(0) > position.offset() + commits.size();
        }
    }

    record Page(String reviewId, Window window) {}

    final class WindowUnavailable extends RuntimeException {}
    final class RecordedObjectsUnavailable extends RuntimeException {}
    final class StorageUnavailable extends RuntimeException {
        public StorageUnavailable(Throwable cause) { super(cause); }
    }
}
