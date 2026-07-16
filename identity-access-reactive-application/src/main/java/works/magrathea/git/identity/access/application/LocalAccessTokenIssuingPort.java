package works.magrathea.git.identity.access.application;

import java.time.Instant;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Issues a signed, installation-scoped local access token without authorization grants. */
@FunctionalInterface
public interface LocalAccessTokenIssuingPort {

    Mono<String> issue(UUID principalId, Instant issuedAt);
}
