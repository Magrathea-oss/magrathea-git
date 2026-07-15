package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable completion evidence written after the hosted-Git transaction. */
public record ReleaseFinishCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String sourceRef,
        String sourceObjectId,
        String mainOldObjectId,
        String mainNewObjectId,
        List<String> mainParents,
        String developOldObjectId,
        String developNewObjectId,
        List<String> developParents,
        String tagRef,
        String tagObjectId,
        String tagTargetObjectId,
        boolean sourceDeleted,
        boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile,
        List<String> explanationFacts) {

    public ReleaseFinishCompletion {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        sourceRef = requireText(sourceRef, "sourceRef");
        sourceObjectId = requireText(sourceObjectId, "sourceObjectId");
        mainOldObjectId = requireText(mainOldObjectId, "mainOldObjectId");
        mainNewObjectId = requireText(mainNewObjectId, "mainNewObjectId");
        mainParents = exactParents(mainParents, "mainParents");
        developOldObjectId = requireText(developOldObjectId, "developOldObjectId");
        developNewObjectId = requireText(developNewObjectId, "developNewObjectId");
        developParents = exactParents(developParents, "developParents");
        tagRef = requireText(tagRef, "tagRef");
        tagObjectId = requireText(tagObjectId, "tagObjectId");
        tagTargetObjectId = requireText(tagTargetObjectId, "tagTargetObjectId");
        explanationFacts = Objects.requireNonNull(explanationFacts, "explanationFacts").stream()
                .map(fact -> requireText(fact, "explanationFact"))
                .sorted().distinct().toList();
    }

    private static List<String> exactParents(List<String> parents, String name) {
        List<String> copy = List.copyOf(Objects.requireNonNull(parents, name));
        if (copy.size() != 2) throw new IllegalArgumentException(name + " must contain two parents");
        copy.forEach(parent -> requireText(parent, "parent"));
        return copy;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
