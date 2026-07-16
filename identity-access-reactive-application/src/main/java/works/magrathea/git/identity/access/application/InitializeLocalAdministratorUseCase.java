package works.magrathea.git.identity.access.application;

import reactor.core.publisher.Mono;

/**
 * Initializes the sole local administrator through the offline boundary.
 *
 * <p>Traceability: REQ-AUTH-001.
 */
@FunctionalInterface
public interface InitializeLocalAdministratorUseCase {

    Mono<LocalAdministratorInitializationResult> initialize(
            InitializeLocalAdministratorCommand command);
}
