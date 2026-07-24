package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Persists an idempotent disposable-rebuild intent or returns its durable prior completion. */
@FunctionalInterface
public interface BeginDisposableRebuildPort {

    Mono<Result> begin(DisposableRebuildIntent intent);

    sealed interface Result permits Started, Replay { }

    record Started(DisposableRebuildIntent intent) implements Result {
        public Started {
            Objects.requireNonNull(intent, "intent");
        }
    }

    record Replay(DisposableRebuildCompletion completion) implements Result {
        public Replay {
            Objects.requireNonNull(completion, "completion");
        }
    }
}
