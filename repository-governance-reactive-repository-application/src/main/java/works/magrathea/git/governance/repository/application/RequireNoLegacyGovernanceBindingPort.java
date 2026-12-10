package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Proves absence of contradictory binding authority for an explicitly ungoverned legacy claim. */
@FunctionalInterface
public interface RequireNoLegacyGovernanceBindingPort {
    Mono<Void> requireUnbound(String repositoryId);
}
