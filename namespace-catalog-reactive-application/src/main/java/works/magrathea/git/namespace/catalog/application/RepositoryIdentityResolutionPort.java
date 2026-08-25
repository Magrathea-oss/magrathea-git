package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Purpose-specific dual-read port that resolves zero or one stable Repository identity. */
@FunctionalInterface
public interface RepositoryIdentityResolutionPort {

    /**
     * Resolves an inbound stable UUID against authoritative and legacy catalog identity sources.
     * Exact overlap emits one identity; absence emits empty. No route, parent, or storage fact is
     * resolved by this operation.
     *
     * @param repositoryId inbound stable UUID
     * @return zero or one stable RepositoryId
     */
    Mono<RepositoryId> resolveRepositoryId(UUID repositoryId);
}
