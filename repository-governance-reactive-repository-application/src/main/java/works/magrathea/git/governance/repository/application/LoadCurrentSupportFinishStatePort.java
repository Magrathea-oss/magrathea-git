package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads current durable support lifecycle state for execution-time validation. */
@FunctionalInterface
public interface LoadCurrentSupportFinishStatePort {
    Mono<SupportFinishState> load(String repositoryId, String instance);
}
