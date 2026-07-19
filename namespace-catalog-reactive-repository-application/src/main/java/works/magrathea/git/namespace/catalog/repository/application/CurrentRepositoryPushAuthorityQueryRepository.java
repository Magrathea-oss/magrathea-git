package works.magrathea.git.namespace.catalog.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Resolves current direct push authority and writability by stable repository identity. */
@FunctionalInterface
public interface CurrentRepositoryPushAuthorityQueryRepository {

    Mono<CurrentRepositoryPushAuthorityRow> findCurrentPushAuthority(
            String principalId,
            UUID repositoryId);
}
