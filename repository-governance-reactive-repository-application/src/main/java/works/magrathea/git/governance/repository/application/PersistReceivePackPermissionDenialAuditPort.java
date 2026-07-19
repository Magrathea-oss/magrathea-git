package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists sanitized permission-denial evidence before receive-pack is denied. */
@FunctionalInterface
public interface PersistReceivePackPermissionDenialAuditPort {

    Mono<Void> recordDeniedPermission(ReceivePackPermissionDenialAudit audit);
}
