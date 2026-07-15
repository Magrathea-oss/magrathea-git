package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves a same-request durable completion before mutable release facts are revisited. */
@FunctionalInterface
public interface LoadReleaseFinishCompletionPort {
    Mono<ReleaseFinishCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);
}
