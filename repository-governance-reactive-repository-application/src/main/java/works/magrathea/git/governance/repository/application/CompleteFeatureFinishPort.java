package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Atomically marks the feature finished in application storage and appends its audit evidence. */
@FunctionalInterface
public interface CompleteFeatureFinishPort {
    Mono<Void> complete(FeatureFinishAudit audit);
}
