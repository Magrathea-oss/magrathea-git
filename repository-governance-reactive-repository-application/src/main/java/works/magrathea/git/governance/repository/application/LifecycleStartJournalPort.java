package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable lifecycle-start intent, immutable ACTIVE snapshot, and completion boundary. */
public interface LifecycleStartJournalPort {

    Mono<LifecycleStartCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint);

    Mono<LifecycleStartSnapshot> loadSnapshot(
            String repositoryId, String operation, String instance);

    Mono<BeginResult> begin(LifecycleStartIntent intent);

    Mono<Void> complete(
            LifecycleStartIntent intent,
            LifecycleStartSnapshot snapshot,
            LifecycleStartCompletion completion);

    sealed interface BeginResult permits Started, Replay { }

    record Started(LifecycleStartIntent intent) implements BeginResult { }

    record Replay(LifecycleStartCompletion completion) implements BeginResult { }
}
