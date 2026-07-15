package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Persists intent before Git or returns the exact durable completion. */
@FunctionalInterface
public interface BeginHotfixFinishPort {
    Mono<Result> begin(HotfixFinishIntent intent);

    sealed interface Result permits Started, Replay { }
    record Started(HotfixFinishIntent intent) implements Result {
        public Started { Objects.requireNonNull(intent, "intent"); }
    }
    record Replay(HotfixFinishCompletion completion) implements Result {
        public Replay { Objects.requireNonNull(completion, "completion"); }
    }
}
