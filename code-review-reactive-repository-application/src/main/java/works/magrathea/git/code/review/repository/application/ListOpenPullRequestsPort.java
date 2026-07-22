package works.magrathea.git.code.review.repository.application;

import java.util.List;
import reactor.core.publisher.Mono;

/** Lists open pull request IDs for a given target repository. */
@FunctionalInterface
public interface ListOpenPullRequestsPort {

    Mono<List<String>> listOpen(String repositoryId);
}
