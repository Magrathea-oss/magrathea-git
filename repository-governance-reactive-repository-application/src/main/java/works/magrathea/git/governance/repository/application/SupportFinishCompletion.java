package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable completion evidence written after the hosted-Git support-finish transaction. */
public record SupportFinishCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String supportRef,
        String supportOldObjectId,
        String supportNewObjectId,
        List<String> supportParents,
        String tagRef,
        String tagObjectId,
        String tagTargetObjectId,
        String maintenanceRef,
        String maintenanceDeletionObjectId,
        boolean sourceDeleted,
        boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile,
        List<String> explanationFacts) {

    public SupportFinishCompletion {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        supportRef = requireText(supportRef, "supportRef");
        supportOldObjectId = requireText(supportOldObjectId, "supportOldObjectId");
        supportNewObjectId = requireText(supportNewObjectId, "supportNewObjectId");
        supportParents = List.copyOf(Objects.requireNonNull(supportParents, "supportParents"));
        supportParents.forEach(parent -> requireText(parent, "supportParent"));
        tagRef = requireText(tagRef, "tagRef");
        tagObjectId = requireText(tagObjectId, "tagObjectId");
        tagTargetObjectId = requireText(tagTargetObjectId, "tagTargetObjectId");
        maintenanceRef = requireText(maintenanceRef, "maintenanceRef");
        maintenanceDeletionObjectId = requireText(maintenanceDeletionObjectId, "maintenanceDeletionObjectId");
        explanationFacts = Objects.requireNonNull(explanationFacts, "explanationFacts").stream()
                .map(fact -> requireText(fact, "explanationFact"))
                .sorted().distinct().toList();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
