package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Query port for singular Repository aggregate current-state reconstruction. */
public interface RepositoryCurrentStateQueryRepository {

    /**
     * Reloads zero or one RECOVERY_REQUIRED Repository through approved domain reconstruction.
     *
     * <p>A persisted READY row cannot be reconstructed by fabricating readiness verification and
     * therefore fails through the typed catalog-integrity boundary.</p>
     *
     * @param repositoryId the stable Repository identity
     * @return zero or one reconstructed Repository
     */
    Mono<Repository> reloadRecoveryRequired(RepositoryId repositoryId);
}
