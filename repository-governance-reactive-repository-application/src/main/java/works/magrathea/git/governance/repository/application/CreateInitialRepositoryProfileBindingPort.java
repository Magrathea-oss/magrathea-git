package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Command port creating binding revision one and rejecting repository rebinding. */
@FunctionalInterface
public interface CreateInitialRepositoryProfileBindingPort {

    Mono<RepositoryProfileBinding> create(RepositoryProfileBinding binding);
}
