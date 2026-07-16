package works.magrathea.git.identity.access.repository.application;

import reactor.core.publisher.Mono;

/** Atomic persistence port for the one-shot local-administrator initialization. */
@FunctionalInterface
public interface LocalAdministratorInitializationRepository {

    Mono<LocalAdministratorRecord> initialize(LocalAdministratorRecord administrator);
}
