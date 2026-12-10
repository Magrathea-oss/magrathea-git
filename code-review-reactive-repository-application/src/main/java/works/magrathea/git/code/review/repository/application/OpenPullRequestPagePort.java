package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** One ordered page after a repository-local review ID. An unknown anchor yields an empty publisher. */
@FunctionalInterface
public interface OpenPullRequestPagePort {
    int MAX_PAGE_SIZE = 50;
    Mono<Page> listPage(UUID repositoryId, Optional<String> after, int limit);

    record Page(UUID repositoryId, List<String> ids, boolean hasMore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            ids = List.copyOf(ids);
            if (hasMore && ids.isEmpty()) throw new IllegalArgumentException("A continuation needs a last review");
        }
    }
}
