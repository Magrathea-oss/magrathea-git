package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Atomically replaces non-authoritative governance projections from a verified snapshot. */
@FunctionalInterface
public interface ReplaceDisposableGovernanceProjectionsPort {
    Mono<ProjectionRebuildReceipt> replaceWith(GovernanceAuthoritySnapshot verifiedAuthority);
}
