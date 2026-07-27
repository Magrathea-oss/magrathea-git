package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LifecycleStartEffectPlan(
        List<LifecycleStartRefCreateEffect> refCreates,
        Optional<LifecycleStartSnapshotPlan> lifecycleSnapshot) {
    public LifecycleStartEffectPlan {
        refCreates = List.copyOf(Objects.requireNonNull(refCreates, "refCreates"));
        refCreates.forEach(refCreate -> Objects.requireNonNull(refCreate, "refCreate"));
        lifecycleSnapshot = Objects.requireNonNull(lifecycleSnapshot, "lifecycleSnapshot");
        if (refCreates.size() > 1) {
            throw new IllegalArgumentException("refCreates must contain at most one ref creation");
        }
        if (refCreates.isEmpty() != lifecycleSnapshot.isEmpty()) {
            throw new IllegalArgumentException(
                    "lifecycleSnapshot must be present exactly when a ref creation is present");
        }
        if (lifecycleSnapshot.isPresent()) {
            LifecycleStartSnapshotPlan snapshotPlan = lifecycleSnapshot.orElseThrow();
            LifecycleStartRefCreateEffect refCreate = refCreates.getFirst();
            if (!refCreate.destinationRef().equals(snapshotPlan.lifecycleRef())
                    || !refCreate.resultingObjectId().equals(snapshotPlan.exactOriginObjectId())) {
                throw new IllegalArgumentException(
                        "ref creation and lifecycle snapshot must identify the same ref and origin object");
            }
        }
    }
}
