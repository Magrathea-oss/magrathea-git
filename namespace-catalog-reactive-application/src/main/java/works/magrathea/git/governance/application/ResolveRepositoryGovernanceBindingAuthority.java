package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;

/** Query boundary to the private immutable repository-binding authority. */
@FunctionalInterface
public interface ResolveRepositoryGovernanceBindingAuthority {

    Mono<ExactRepositoryBinding> resolve(String repositoryId);
}
