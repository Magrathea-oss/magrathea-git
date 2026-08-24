package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/**
 * Resolves the legacy-block arm of command-side Repository aggregate mutation admission.
 *
 * <p>The publisher contains one typed block when the stable identity still denotes a coherent
 * legacy-only row that cannot establish an immutable repository kind. It is empty when this
 * bounded legacy-block arm does not apply. Authoritative aggregate round-trip is deliberately a
 * separate capability.</p>
 */
public interface LegacyRepositoryMutationResolutionRepository {

    Mono<LegacyRepositoryMutationBlocked> resolveLegacyMutation(RepositoryId repositoryId);
}
