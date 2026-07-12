package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Activates an already-published immutable profile version for a repository. */
@FunctionalInterface
public interface ActiveProfileBindingPort {

    Mono<Void> activate(String repositoryId, String immutableVersionId);
}
