package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists support finish completion evidence after the hosted-Git transaction. */
@FunctionalInterface
public interface CompleteSupportFinishPort {
    Mono<Void> complete(SupportFinishIntent intent, SupportFinishCompletion completion);
}
