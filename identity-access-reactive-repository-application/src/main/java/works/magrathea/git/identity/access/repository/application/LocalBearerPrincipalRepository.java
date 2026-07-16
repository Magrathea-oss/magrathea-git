package works.magrathea.git.identity.access.repository.application;

import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Durable principal-resolution port for REQ-AUTH-003 local bearer admission. */
@FunctionalInterface
public interface LocalBearerPrincipalRepository {

    Mono<Optional<UUID>> findActiveImmutableAdministrator(UUID claimedPrincipalId);
}
