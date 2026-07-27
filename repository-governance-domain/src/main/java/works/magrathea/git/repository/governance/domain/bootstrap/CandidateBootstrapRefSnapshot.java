package works.magrathea.git.repository.governance.domain.bootstrap;

import java.util.Map;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record CandidateBootstrapRefSnapshot(
        BootstrapOperation operation,
        String seedObjectId,
        Map<String, BootstrapRefTransition> refs,
        boolean executedAtomically) {
    public CandidateBootstrapRefSnapshot {
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireText(seedObjectId, "seedObjectId");
        refs = Map.copyOf(Objects.requireNonNull(refs, "refs"));
        refs.forEach((ref, transition) -> {
            CompiledPolicyValidators.requireText(ref, "ref");
            Objects.requireNonNull(transition, "transition");
        });
    }
}
