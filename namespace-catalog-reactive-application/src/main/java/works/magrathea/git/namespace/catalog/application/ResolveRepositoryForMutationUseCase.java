package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationBlocked;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationResolutionRepository;

/**
 * Resolves the bounded legacy-block arm of command-side Repository aggregate mutation.
 *
 * <p>REQ-SQLITE-005 keeps compatibility reads available while preventing a legacy-only row from
 * being represented as mutable aggregate state when its immutable kind cannot be established.
 * Valid aggregate resolution and admission are separate later slices.</p>
 */
public final class ResolveRepositoryForMutationUseCase {

    private final LegacyRepositoryMutationResolutionRepository resolutions;

    public ResolveRepositoryForMutationUseCase(
            LegacyRepositoryMutationResolutionRepository resolutions) {
        this.resolutions = Objects.requireNonNull(resolutions, "resolutions");
    }

    /**
     * Returns one typed legacy mutation block, or an empty publisher when this bounded arm does not
     * apply.
     *
     * @param repositoryId stable Repository aggregate identity requested by the command side
     * @return zero or one legacy mutation-block outcome
     */
    public Mono<LegacyRepositoryMutationBlocked> resolve(RepositoryId repositoryId) {
        return resolutions.resolveLegacyMutation(
                Objects.requireNonNull(repositoryId, "repositoryId"));
    }
}
