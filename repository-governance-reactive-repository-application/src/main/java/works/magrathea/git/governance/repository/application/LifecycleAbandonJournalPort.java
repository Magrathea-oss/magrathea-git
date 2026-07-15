package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable abandonment intent, ACTIVE-to-ABANDONED transition, audit, and completion boundary. */
public interface LifecycleAbandonJournalPort {

    Mono<LifecycleAbandonCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);

    Mono<LifecycleAbandonSnapshot> loadSnapshot(
            String repositoryId, String instance);

    Mono<BeginResult> begin(LifecycleAbandonIntent intent);

    Mono<Void> complete(
            LifecycleAbandonIntent intent,
            LifecycleAbandonSnapshot abandonedSnapshot,
            LifecycleAbandonCompletion completion);

    sealed interface BeginResult permits Started, Replay { }

    record Started(LifecycleAbandonIntent intent) implements BeginResult { }

    record Replay(LifecycleAbandonCompletion completion) implements BeginResult { }
}
