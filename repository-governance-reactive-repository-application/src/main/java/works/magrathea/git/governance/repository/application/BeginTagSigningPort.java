package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** Persists an idempotent tag-signing evaluation intent or returns its durable prior completion. */
@FunctionalInterface
public interface BeginTagSigningPort {

    Mono<Result> begin(TagSigningIntent intent);

    sealed interface Result permits Started, Replay { }

    record Started(TagSigningIntent intent) implements Result {
        public Started {
            Objects.requireNonNull(intent, "intent");
        }
    }

    record Replay(TagSigningCompletion completion) implements Result {
        public Replay {
            Objects.requireNonNull(completion, "completion");
        }
    }
}
