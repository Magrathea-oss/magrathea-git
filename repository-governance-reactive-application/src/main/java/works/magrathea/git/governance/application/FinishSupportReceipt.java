package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

/** Exact result of one validated finish-support transition. */
public record FinishSupportReceipt(
        String repositoryId,
        String instance,
        String supportRef,
        String supportOldObjectId,
        String supportNewObjectId,
        List<String> supportParentObjectIds,
        String tagRef,
        String tagObjectId,
        String tagTargetObjectId,
        String maintenanceRef,
        String maintenanceDeletionObjectId,
        long bindingRevision,
        String semanticHash,
        boolean sourceDeleted,
        boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile) {

    public FinishSupportReceipt {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        supportRef = requireText(supportRef, "supportRef");
        supportOldObjectId = requireText(supportOldObjectId, "supportOldObjectId");
        supportNewObjectId = requireText(supportNewObjectId, "supportNewObjectId");
        supportParentObjectIds = List.copyOf(
                Objects.requireNonNull(supportParentObjectIds, "supportParentObjectIds"));
        supportParentObjectIds.forEach(parent -> requireText(parent, "supportParent"));
        tagRef = requireText(tagRef, "tagRef");
        tagObjectId = requireText(tagObjectId, "tagObjectId");
        tagTargetObjectId = requireText(tagTargetObjectId, "tagTargetObjectId");
        maintenanceRef = requireText(maintenanceRef, "maintenanceRef");
        maintenanceDeletionObjectId = requireText(maintenanceDeletionObjectId, "maintenanceDeletionObjectId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        semanticHash = requireText(semanticHash, "semanticHash");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
