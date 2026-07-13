package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists family-continuity denial evidence before the rejected response is returned. */
@FunctionalInterface
public interface PersistRequestProfileBindingDenialAuditPort {

    Mono<Void> persistRequestProfileBindingDenial(RequestProfileBindingDenialAudit denial);
}
