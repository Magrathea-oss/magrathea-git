package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads current release facts from durable application storage. */
@FunctionalInterface
public interface LoadCurrentReleaseFinishStatePort {
    Mono<ReleaseFinishState> load(String repositoryId, String instance);
}
