package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves a same-request durable completion before mutable support facts are revisited. */
@FunctionalInterface
public interface LoadSupportFinishCompletionPort {
    Mono<SupportFinishCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);
}
