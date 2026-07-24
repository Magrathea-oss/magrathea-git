package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/**
 * Durable intent written before the hosted-Git disposable-rebuild transaction.
 * Records the pinned facts that must remain stable through the CAS ref update.
 */
public record DisposableRebuildIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String disposableRef,
        String expectedDisposableObjectId,
        String exactBaseRef,
        String expectedBaseObjectId,
        String replacementTip,
        String reviewEvidence) {

    public DisposableRebuildIntent {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        principalId = requireText(principalId, "principalId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        disposableRef = requireText(disposableRef, "disposableRef");
        expectedDisposableObjectId = requireText(expectedDisposableObjectId, "expectedDisposableObjectId");
        exactBaseRef = requireText(exactBaseRef, "exactBaseRef");
        expectedBaseObjectId = requireText(expectedBaseObjectId, "expectedBaseObjectId");
        replacementTip = requireText(replacementTip, "replacementTip");
        reviewEvidence = requireText(reviewEvidence, "reviewEvidence");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
