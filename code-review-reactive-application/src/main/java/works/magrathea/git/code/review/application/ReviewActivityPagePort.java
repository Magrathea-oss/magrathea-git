package works.magrathea.git.code.review.application;

import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Reads recorded review activity visible under current collection and review grants. */
@FunctionalInterface
public interface ReviewActivityPagePort {
    Mono<ReviewActivity.Page> page(UUID repositoryId, String principal, Optional<ReviewActivity.Key> before);
}
