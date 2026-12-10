package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Purpose-specific post-authorization dual-read Repository detail projection port. */
@FunctionalInterface
public interface RepositoryDetailProjectionPort {

    /**
     * Projects zero or one detail by stable RepositoryId after an allowed decision.
     *
     * <p>Authoritative-only, legacy-only, and exact authoritative/legacy overlap are supported;
     * an exact overlap emits once. Conflicting overlap fails through the typed catalog-integrity
     * boundary and never falls back to the legacy row.</p>
     * <p>An offline-provisioned legacy repository awaiting its exact stable parent has no
     * web detail to project.</p>
     *
     * @param repositoryId stable Repository identity
     * @return zero or one immutable detail projection
     */
    Mono<RepositoryDetailProjection> projectRepositoryDetail(
            RepositoryId repositoryId);
}
