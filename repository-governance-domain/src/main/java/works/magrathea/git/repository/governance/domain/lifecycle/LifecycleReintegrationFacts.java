package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleReintegrationFacts(
        LifecycleReintegrationSelector selector,
        String expectedLifecycleSnapshotId,
        String currentLifecycleSnapshotId,
        Optional<String> declaredActiveRef,
        List<String> currentActiveRefs) {
    public LifecycleReintegrationFacts {
        Objects.requireNonNull(selector, "selector");
        CompiledPolicyValidators.requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
        CompiledPolicyValidators.requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
        declaredActiveRef = Objects.requireNonNull(declaredActiveRef, "declaredActiveRef");
        declaredActiveRef.ifPresent(ref -> CompiledPolicyValidators.requireExactRef(ref, "declaredActiveRef"));
        List<String> suppliedCurrentActiveRefs = Objects.requireNonNull(
                        currentActiveRefs, "currentActiveRefs").stream()
                .map(ref -> CompiledPolicyValidators.requireExactRef(ref, "currentActiveRef"))
                .toList();
        if (suppliedCurrentActiveRefs.size() > 4) {
            throw new IllegalArgumentException("currentActiveRefs must contain at most four refs");
        }
        currentActiveRefs = suppliedCurrentActiveRefs.stream().sorted().distinct().toList();
    }
}
