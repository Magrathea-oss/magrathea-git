package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Exact result of one validated finish-feature transition. */
public record FinishFeatureReceipt(
        String repositoryId,
        String sourceRef,
        String sourceObjectId,
        String targetRef,
        String oldTargetObjectId,
        String newTargetObjectId,
        List<String> parentObjectIds,
        long bindingRevision,
        String semanticHash,
        MergeStrategy strategy,
        SourceDisposition sourceDisposition,
        boolean sourceRetained,
        boolean sourceDeleted,
        boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile) {

    public FinishFeatureReceipt {
        repositoryId = requireText(repositoryId, "repositoryId");
        sourceRef = requireText(sourceRef, "sourceRef");
        sourceObjectId = requireText(sourceObjectId, "sourceObjectId");
        targetRef = requireText(targetRef, "targetRef");
        oldTargetObjectId = requireText(oldTargetObjectId, "oldTargetObjectId");
        newTargetObjectId = requireText(newTargetObjectId, "newTargetObjectId");
        parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        semanticHash = requireText(semanticHash, "semanticHash");
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
