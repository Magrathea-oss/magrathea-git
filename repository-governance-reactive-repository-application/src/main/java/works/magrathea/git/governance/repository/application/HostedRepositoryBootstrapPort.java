package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;

/** Task port for exact, compare-and-set initialization of a local hosted Git repository. */
public interface HostedRepositoryBootstrapPort {
    Mono<CandidateBootstrapRefSnapshot> initialize(
            String repositoryId,
            BootstrapDeclaration declaration,
            String exactSeedCommitId);
}
