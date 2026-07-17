package works.magrathea.git.identity.access.application;

import reactor.core.publisher.Mono;

/**
 * Recovers the sole local administrator through the stopped-service OS-local boundary.
 *
 * <p>Traceability: REQ-AUTH-005.
 */
@FunctionalInterface
public interface RecoverLocalAdministratorUseCase {

    Mono<LocalAdministratorRecoveryResult> recover(
            RecoverLocalAdministratorCommand command);
}
