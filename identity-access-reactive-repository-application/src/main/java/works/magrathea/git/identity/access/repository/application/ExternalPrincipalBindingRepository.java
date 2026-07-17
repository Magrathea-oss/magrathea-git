package works.magrathea.git.identity.access.repository.application;

import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

/** Durable exact external-subject binding lookup port for REQ-AUTH-004. */
@FunctionalInterface
public interface ExternalPrincipalBindingRepository {

    Mono<Optional<UUID>> findActivePrincipal(ExternalSubjectKey externalSubjectKey);
}
