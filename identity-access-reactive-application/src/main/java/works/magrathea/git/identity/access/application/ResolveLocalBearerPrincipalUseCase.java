package works.magrathea.git.identity.access.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Application boundary that resolves a validated REQ-AUTH-003 bearer subject. */
@FunctionalInterface
public interface ResolveLocalBearerPrincipalUseCase {

    Mono<UUID> resolve(UUID claimedPrincipalId);
}
