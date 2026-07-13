package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Reauthorizes the actor against durable application authority at request execution time. */
@FunctionalInterface
public interface ReauthorizeRequestProfileBindingPort {

    Mono<Boolean> mayRequestProfileBinding(String actorId, String repositoryId);
}
