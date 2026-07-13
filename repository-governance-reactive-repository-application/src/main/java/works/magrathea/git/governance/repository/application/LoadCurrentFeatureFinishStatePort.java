package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads all mutable feature-completion facts from durable application storage. */
@FunctionalInterface
public interface LoadCurrentFeatureFinishStatePort {
    Mono<FeatureFinishState> load(String repositoryId, String sourceRef);
}
