package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Re-reads current repository-scoped push permission and writability at execution time. */
@FunctionalInterface
public interface ResolveCurrentPushRepositoryAuthorityPort {

    Mono<CurrentPushRepositoryAuthority> resolveCurrentPushAuthority(
            String principalId,
            String repositoryId);
}
