package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves the current exact authoritative binding for a profile-binding request. */
@FunctionalInterface
public interface ResolveCurrentRequestProfileBindingPort {

    Mono<RepositoryProfileBinding> resolveCurrentRequestBinding(String repositoryId);
}
