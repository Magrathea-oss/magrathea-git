package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Reads the complete private durable authority needed to rebuild disposable projections. */
@FunctionalInterface
public interface LoadGovernanceAuthorityForProjectionRebuildPort {
    Mono<GovernanceAuthoritySnapshot> loadForProjectionRebuild();
}
