package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads the current durable hotfix lifecycle snapshot. */
@FunctionalInterface
public interface LoadCurrentHotfixFinishStatePort {
    Mono<HotfixFinishState> load(String repositoryId, String instance);
}
