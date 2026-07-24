package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists tag signing evaluation completion evidence after the capability check. */
@FunctionalInterface
public interface CompleteTagSigningPort {
    Mono<Void> complete(TagSigningIntent intent, TagSigningCompletion completion);
}
