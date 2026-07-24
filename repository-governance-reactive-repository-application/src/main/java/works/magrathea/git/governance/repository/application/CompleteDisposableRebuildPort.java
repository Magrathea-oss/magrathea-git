package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists disposable rebuild completion evidence after the hosted-Git transaction. */
@FunctionalInterface
public interface CompleteDisposableRebuildPort {
    Mono<Void> complete(DisposableRebuildIntent intent, DisposableRebuildCompletion completion);
}
