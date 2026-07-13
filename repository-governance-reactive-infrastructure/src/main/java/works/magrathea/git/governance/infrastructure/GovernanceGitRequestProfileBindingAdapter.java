package works.magrathea.git.governance.infrastructure;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRequestProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedRequestProfileCandidatePort;

/** Task-named query adapter over the real private Governance Git authority. */
public final class GovernanceGitRequestProfileBindingAdapter
        implements ResolveCurrentRequestProfileBindingPort,
        ResolvePublishedRequestProfileCandidatePort {

    private final LocalBareGovernanceGitStore governanceGit;

    public GovernanceGitRequestProfileBindingAdapter(LocalBareGovernanceGitStore governanceGit) {
        this.governanceGit = Objects.requireNonNull(governanceGit, "governanceGit");
    }

    @Override
    public Mono<RepositoryProfileBinding> resolveCurrentRequestBinding(String repositoryId) {
        return governanceGit.resolve(repositoryId);
    }

    @Override
    public Mono<PublishedProfileVersion> resolvePublishedRequestCandidate(
            String family,
            String version) {
        return governanceGit.resolve(family, version);
    }
}
