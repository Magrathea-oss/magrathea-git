package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Reauthorizes an exact profile upgrade at execution time. */
@FunctionalInterface
public interface ReauthorizeConfirmProfileUpgradePort {

    Mono<Boolean> mayConfirmProfileUpgrade(String actorId, String repositoryId);
}
