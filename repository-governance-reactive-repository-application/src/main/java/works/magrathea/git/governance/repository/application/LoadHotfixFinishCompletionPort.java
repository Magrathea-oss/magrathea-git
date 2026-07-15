package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads a durable completion or fails closed for a conflicting/open intent. */
@FunctionalInterface
public interface LoadHotfixFinishCompletionPort {
    Mono<HotfixFinishCompletion> find(
            String repositoryId, String idempotencyKey, String operationFingerprint);
}
