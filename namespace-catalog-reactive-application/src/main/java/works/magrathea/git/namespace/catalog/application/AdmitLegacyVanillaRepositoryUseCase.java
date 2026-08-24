package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryAdmissionRepository;
import works.magrathea.git.namespace.catalog.repository.application.LegacyVanillaAdmissionResult;

/**
 * Admits one exactly evidenced legacy VANILLA Repository in recovery state for REQ-SQLITE-009.
 *
 * <p>The purpose-specific repository port owns the single SQLite validation/commit snapshot. This
 * orchestration neither requests readiness verification nor collaborates with grants, keys, Git,
 * governance, online creation, or creation-WAL services.</p>
 */
public final class AdmitLegacyVanillaRepositoryUseCase {

    private final LegacyRepositoryAdmissionRepository admissions;

    public AdmitLegacyVanillaRepositoryUseCase(
            LegacyRepositoryAdmissionRepository admissions) {
        this.admissions = Objects.requireNonNull(admissions, "admissions");
    }

    /**
     * @param repositoryId stable identity requested for exact legacy admission
     * @return one ADMITTED or REPLAYED result after the validating transaction commits
     */
    public Mono<LegacyVanillaAdmissionResult> execute(RepositoryId repositoryId) {
        return admissions.admitVanilla(Objects.requireNonNull(repositoryId, "repositoryId"));
    }
}
