package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists release completion evidence after the hosted-Git transaction. */
@FunctionalInterface
public interface CompleteReleaseFinishPort {
    Mono<Void> complete(ReleaseFinishIntent intent, ReleaseFinishCompletion completion);
}
