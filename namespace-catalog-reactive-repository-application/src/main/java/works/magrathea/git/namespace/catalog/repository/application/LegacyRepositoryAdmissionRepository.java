package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Purpose-specific command port for exact legacy Repository admission. */
public interface LegacyRepositoryAdmissionRepository {

    /**
     * Validates one legacy Repository and its classification evidence in one durable snapshot.
     *
     * <p>The first exact admission atomically creates authoritative current state and emits
     * {@link LegacyVanillaAdmissionResult.Effect#ADMITTED} after commit. An exact replay
     * revalidates source and admitted facts, performs no DML, and emits
     * {@link LegacyVanillaAdmissionResult.Effect#REPLAYED}.</p>
     *
     * @param repositoryId stable identity of the legacy Repository to admit
     * @return exactly one post-commit admission result, or a typed integrity failure
     */
    Mono<LegacyVanillaAdmissionResult> admitVanilla(RepositoryId repositoryId);
}
