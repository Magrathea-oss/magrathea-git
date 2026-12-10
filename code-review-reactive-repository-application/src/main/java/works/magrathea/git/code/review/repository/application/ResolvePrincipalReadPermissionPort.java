package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Resolves a principal's current repository-level Code Review listing grant. */
@FunctionalInterface
public interface ResolvePrincipalReadPermissionPort {

    Mono<Boolean> mayRead(String repositoryId, String principalId);
}
