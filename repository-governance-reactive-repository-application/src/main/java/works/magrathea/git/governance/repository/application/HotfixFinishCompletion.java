package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable post-conformance evidence for a completed hotfix. */
public record HotfixFinishCompletion(
        String repositoryId, String idempotencyKey, String operationFingerprint,
        String sourceRef, String sourceObjectId,
        String mainOldObjectId, String mainNewObjectId, List<String> mainParents,
        String reintegrationRef, String reintegrationOldObjectId,
        String reintegrationNewObjectId, List<String> reintegrationParents,
        String tagRef, String tagObjectId, String tagTargetObjectId,
        boolean sourceDeleted, boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile, List<String> explanationFacts) {

    public HotfixFinishCompletion {
        repositoryId = text(repositoryId, "repositoryId");
        idempotencyKey = text(idempotencyKey, "idempotencyKey");
        operationFingerprint = text(operationFingerprint, "operationFingerprint");
        sourceRef = text(sourceRef, "sourceRef");
        sourceObjectId = text(sourceObjectId, "sourceObjectId");
        mainOldObjectId = text(mainOldObjectId, "mainOldObjectId");
        mainNewObjectId = text(mainNewObjectId, "mainNewObjectId");
        mainParents = parents(mainParents, "mainParents");
        reintegrationRef = text(reintegrationRef, "reintegrationRef");
        reintegrationOldObjectId = text(reintegrationOldObjectId, "reintegrationOldObjectId");
        reintegrationNewObjectId = text(reintegrationNewObjectId, "reintegrationNewObjectId");
        reintegrationParents = parents(reintegrationParents, "reintegrationParents");
        tagRef = text(tagRef, "tagRef");
        tagObjectId = text(tagObjectId, "tagObjectId");
        tagTargetObjectId = text(tagTargetObjectId, "tagTargetObjectId");
        explanationFacts = Objects.requireNonNull(explanationFacts, "explanationFacts").stream()
                .map(fact -> text(fact, "explanationFact")).sorted().distinct().toList();
    }

    private static List<String> parents(List<String> values, String name) {
        List<String> copy = List.copyOf(Objects.requireNonNull(values, name));
        if (copy.size() != 2) throw new IllegalArgumentException(name + " must contain two parents");
        copy.forEach(value -> text(value, "parent"));
        return copy;
    }

    private static String text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
