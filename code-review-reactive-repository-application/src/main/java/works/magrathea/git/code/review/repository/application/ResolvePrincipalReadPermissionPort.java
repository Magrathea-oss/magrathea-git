package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Resolves whether a principal may read a given branch in a repository. */
@FunctionalInterface
public interface ResolvePrincipalReadPermissionPort {

    Mono<Boolean> mayRead(String repositoryId, String principalId);
}
