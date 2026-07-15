package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable intent written before the hosted-Git release transaction. */
public record ReleaseFinishIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        String instance,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String sourceRef,
        String expectedSourceObjectId,
        String recordedOriginRef,
        String recordedOriginObjectId,
        int approvals,
        List<String> successfulChecks,
        String expectedMainObjectId,
        String expectedDevelopObjectId,
        String tagRef) {

    public ReleaseFinishIntent {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        principalId = requireText(principalId, "principalId");
        instance = requireText(instance, "instance");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        sourceRef = requireText(sourceRef, "sourceRef");
        expectedSourceObjectId = requireText(expectedSourceObjectId, "expectedSourceObjectId");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = requireText(recordedOriginObjectId, "recordedOriginObjectId");
        if (approvals < 0) throw new IllegalArgumentException("approvals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted().distinct().toList();
        expectedMainObjectId = requireText(expectedMainObjectId, "expectedMainObjectId");
        expectedDevelopObjectId = requireText(expectedDevelopObjectId, "expectedDevelopObjectId");
        tagRef = requireText(tagRef, "tagRef");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
