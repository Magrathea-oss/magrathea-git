package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;

/** Exact hosted-repository inspection request bound to the upgrade decision inputs. */
public record CompatibleUpgradeConformanceRequest(
        String repositoryId,
        long expectedBindingRevision,
        String currentSemanticHash,
        String candidateSemanticHash,
        List<RequiredRef> candidateRequiredRefs) {

    public CompatibleUpgradeConformanceRequest {
        Objects.requireNonNull(repositoryId, "repositoryId");
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        Objects.requireNonNull(currentSemanticHash, "currentSemanticHash");
        Objects.requireNonNull(candidateSemanticHash, "candidateSemanticHash");
        candidateRequiredRefs = List.copyOf(Objects.requireNonNull(
                candidateRequiredRefs, "candidateRequiredRefs"));
    }
}
