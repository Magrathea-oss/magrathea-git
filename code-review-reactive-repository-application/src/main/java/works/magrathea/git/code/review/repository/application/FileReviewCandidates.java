package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads currently viewable open reviews for one exact target branch under repository admission. */
@FunctionalInterface
public interface FileReviewCandidates {
    Window readFileCandidates(UUID repository, String actor, String targetRef, Optional<String> after, int limit) throws Exception;

    record Review(String id, String title, String target, String source) {}

    record Window(List<Review> reviews, boolean more) {
        public Window { reviews = List.copyOf(reviews); }
    }
}
