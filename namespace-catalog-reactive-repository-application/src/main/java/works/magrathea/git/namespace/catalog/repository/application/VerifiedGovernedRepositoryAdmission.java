package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

/** Admits an existing successfully bootstrapped governed repository under its current stable parent. */
public interface VerifiedGovernedRepositoryAdmission {
    Mono<Repository> admitVerifiedGoverned(String actor, RepositoryReadinessVerification verified, String policyFamily);
}
