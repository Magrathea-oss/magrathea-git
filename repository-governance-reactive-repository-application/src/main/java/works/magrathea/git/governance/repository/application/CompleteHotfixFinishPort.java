package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists hotfix completion only after hosted-Git post-conformance. */
@FunctionalInterface
public interface CompleteHotfixFinishPort {
    Mono<Void> complete(HotfixFinishIntent intent, HotfixFinishCompletion completion);
}
