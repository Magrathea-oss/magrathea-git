package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Persists an idempotent release intent or returns its durable prior completion. */
@FunctionalInterface
public interface BeginReleaseFinishPort {

    Mono<Result> begin(ReleaseFinishIntent intent);

    sealed interface Result permits Started, Replay { }

    record Started(ReleaseFinishIntent intent) implements Result {
        public Started {
            Objects.requireNonNull(intent, "intent");
        }
    }

    record Replay(ReleaseFinishCompletion completion) implements Result {
        public Replay {
            Objects.requireNonNull(completion, "completion");
        }
    }
}
