package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves a same-request durable tag signing completion before mutable facts are revisited. */
@FunctionalInterface
public interface LoadTagSigningCompletionPort {
    Mono<TagSigningCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);
}
