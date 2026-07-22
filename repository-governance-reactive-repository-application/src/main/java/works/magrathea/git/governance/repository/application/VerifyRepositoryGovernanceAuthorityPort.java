package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Loads and structurally verifies one repository's authority from one pinned existing commit. */
@FunctionalInterface
public interface VerifyRepositoryGovernanceAuthorityPort {

    Mono<VerifiedGovernanceAuthority> verify(String repositoryId);
}
