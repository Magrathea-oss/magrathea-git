package works.magrathea.git.identity.access.application;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

/** Application boundary that resolves one completely validated external subject binding. */
@FunctionalInterface
public interface ResolveExternalBearerPrincipalUseCase {

    Mono<UUID> resolve(ExternalSubjectKey externalSubjectKey);
}
