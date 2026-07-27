package works.magrathea.git.repository.governance.domain.bootstrap;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record BootstrapDeclaration(
        BootstrapOperation operation,
        List<String> exactRefs,
        AtomicityRequirement atomicity) {
    public BootstrapDeclaration {
        Objects.requireNonNull(operation, "operation");
        exactRefs = Objects.requireNonNull(exactRefs, "exactRefs").stream()
                .map(ref -> CompiledPolicyValidators.requireText(ref, "exactRef"))
                .sorted()
                .distinct()
                .toList();
        if (exactRefs.isEmpty()) {
            throw new IllegalArgumentException("exactRefs must not be empty");
        }
        Objects.requireNonNull(atomicity, "atomicity");
    }

    public CandidateBootstrapRefSnapshot candidate(String seedObjectId, boolean executedAtomically) {
        CompiledPolicyValidators.requireText(seedObjectId, "seedObjectId");
        Map<String, BootstrapRefTransition> refs = new LinkedHashMap<>();
        exactRefs.forEach(ref -> refs.put(
                ref,
                new BootstrapRefTransition(Optional.empty(), seedObjectId)));
        return new CandidateBootstrapRefSnapshot(operation, seedObjectId, refs, executedAtomically);
    }
}
