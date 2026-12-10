package works.magrathea.git.identity.access.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Current-state identity repository port; returns only the initialized singleton identity. */
@FunctionalInterface
public interface LocalAdministratorPrincipalRepository {
    Mono<UUID> findActiveSingletonAdministrator();
}
