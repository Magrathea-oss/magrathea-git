package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;

/** Command boundary to the private immutable repository-binding authority. */
@FunctionalInterface
public interface CreateRepositoryGovernanceBindingAuthority {

    Mono<ExactRepositoryBinding> create(ExactRepositoryBinding binding);
}
