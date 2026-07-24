package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/**
 * Durable completion evidence written after the hosted-Git disposable-rebuild transaction.
 */
public record DisposableRebuildCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String disposableRef,
        String oldObjectId,
        String newObjectId,
        String baseRef,
        String replacementTip,
        boolean atomicRefUpdate,
        boolean conformsToSameCompiledProfile,
        List<String> explanationFacts) {

    public DisposableRebuildCompletion {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        disposableRef = requireText(disposableRef, "disposableRef");
        oldObjectId = requireText(oldObjectId, "oldObjectId");
        newObjectId = requireText(newObjectId, "newObjectId");
        baseRef = requireText(baseRef, "baseRef");
        replacementTip = requireText(replacementTip, "replacementTip");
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
