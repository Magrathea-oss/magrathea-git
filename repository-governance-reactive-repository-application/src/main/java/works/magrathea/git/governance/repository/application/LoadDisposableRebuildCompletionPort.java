package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves a same-request durable completion before mutable disposable facts are revisited. */
@FunctionalInterface
public interface LoadDisposableRebuildCompletionPort {
    Mono<DisposableRebuildCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);
}
