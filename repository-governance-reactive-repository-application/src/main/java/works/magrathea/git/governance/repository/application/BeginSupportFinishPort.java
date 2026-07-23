package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Persists an idempotent support-finish intent or returns its durable prior completion. */
@FunctionalInterface
public interface BeginSupportFinishPort {

    Mono<Result> begin(SupportFinishIntent intent);

    sealed interface Result permits Started, Replay { }

    record Started(SupportFinishIntent intent) implements Result {
        public Started {
            Objects.requireNonNull(intent, "intent");
        }
    }

    record Replay(SupportFinishCompletion completion) implements Result {
        public Replay {
            Objects.requireNonNull(completion, "completion");
        }
    }
}
