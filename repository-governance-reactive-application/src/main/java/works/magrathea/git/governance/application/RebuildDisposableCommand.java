package works.magrathea.git.governance.application;

import java.util.Objects;

/**
 * Accepted typed command facts that must still match execution-time authorities
 * and Git tips for a disposable ref rebuild. Single-ref CAS reset — no commit synthesis.
 */
public record RebuildDisposableCommand(
        String repositoryId,
        String principalId,
        String disposableRef,
        String expectedDisposableObjectId,
        String exactBaseRef,
        String expectedBaseObjectId,
        String replacementTip,
        String reviewEvidence,
        long bindingRevision,
        String bindingSemanticHash,
        String idempotencyKey,
        String fingerprint) {

    public RebuildDisposableCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        principalId = requireText(principalId, "principalId");
        disposableRef = requireText(disposableRef, "disposableRef");
        expectedDisposableObjectId = requireText(expectedDisposableObjectId, "expectedDisposableObjectId");
        exactBaseRef = requireText(exactBaseRef, "exactBaseRef");
        expectedBaseObjectId = requireText(expectedBaseObjectId, "expectedBaseObjectId");
        replacementTip = requireText(replacementTip, "replacementTip");
        reviewEvidence = requireText(reviewEvidence, "reviewEvidence");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        bindingSemanticHash = requireText(bindingSemanticHash, "bindingSemanticHash");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        fingerprint = requireText(fingerprint, "fingerprint");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
