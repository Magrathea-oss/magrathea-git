package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Query port resolving the current immutable binding revision for one repository. */
@FunctionalInterface
public interface ResolveCurrentRepositoryProfileBindingPort {

    Mono<RepositoryProfileBinding> resolve(String repositoryId);
}
