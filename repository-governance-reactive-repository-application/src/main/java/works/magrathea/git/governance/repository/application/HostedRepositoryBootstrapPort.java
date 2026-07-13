package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;

/** Task port for capability-checked, exact compare-and-set initialization of a hosted Git repository. */
public interface HostedRepositoryBootstrapPort {

    /** Inspects guarantees of the concrete repository before any bootstrap ref mutation. */
    Mono<Capabilities> capabilities(String repositoryId);

    Mono<CandidateBootstrapRefSnapshot> initialize(
            String repositoryId,
            BootstrapDeclaration declaration,
            String exactSeedCommitId);

    record Capabilities(boolean atomicRefTransactions) { }
}
