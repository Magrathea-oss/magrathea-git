package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves an external repository locator to its stable application identity. */
@FunctionalInterface
public interface ResolveStableHotfixRepositoryIdentityPort {
    Mono<String> resolveStableId(String repositoryLocator);
}
