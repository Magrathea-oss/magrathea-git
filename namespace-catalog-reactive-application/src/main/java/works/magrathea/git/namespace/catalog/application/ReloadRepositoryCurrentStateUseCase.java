package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCurrentStateQueryRepository;

/**
 * Reloads zero or one RECOVERY_REQUIRED Repository from current state for REQ-SQLITE-007.
 *
 * <p>The repository port reconstructs through {@code Repository.admitRecoveryRequired}; this use
 * case never fabricates the readiness verification required for READY state.</p>
 */
public final class ReloadRepositoryCurrentStateUseCase {

    private final RepositoryCurrentStateQueryRepository queries;

    public ReloadRepositoryCurrentStateUseCase(RepositoryCurrentStateQueryRepository queries) {
        this.queries = Objects.requireNonNull(queries, "queries");
    }

    /**
     * @param repositoryId stable Repository aggregate identity
     * @return zero or one reconstructed RECOVERY_REQUIRED Repository
     */
    public Mono<Repository> execute(RepositoryId repositoryId) {
        return queries.reloadRecoveryRequired(
                Objects.requireNonNull(repositoryId, "repositoryId"));
    }
}
