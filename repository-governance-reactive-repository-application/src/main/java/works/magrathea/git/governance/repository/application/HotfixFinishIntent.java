package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable hotfix intent written before any hosted-Git effect. */
public record HotfixFinishIntent(
        String repositoryId, String idempotencyKey, String operationFingerprint,
        String principalId, String instance, long bindingRevision, String profileFamily,
        String profileVersion, String semanticHash, String lifecycleSnapshotId,
        String sourceRef, String expectedSourceObjectId, String recordedOriginRef,
        String recordedOriginObjectId, int approvals, List<String> successfulChecks,
        String selectedReintegrationRef, String expectedMainObjectId,
        String expectedReintegrationObjectId, String tagRef) {

    public HotfixFinishIntent {
        repositoryId = text(repositoryId, "repositoryId");
        idempotencyKey = text(idempotencyKey, "idempotencyKey");
        operationFingerprint = text(operationFingerprint, "operationFingerprint");
        principalId = text(principalId, "principalId");
        instance = text(instance, "instance");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = text(profileFamily, "profileFamily");
        profileVersion = text(profileVersion, "profileVersion");
        semanticHash = text(semanticHash, "semanticHash");
        lifecycleSnapshotId = text(lifecycleSnapshotId, "lifecycleSnapshotId");
        sourceRef = text(sourceRef, "sourceRef");
        expectedSourceObjectId = text(expectedSourceObjectId, "expectedSourceObjectId");
        recordedOriginRef = text(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = text(recordedOriginObjectId, "recordedOriginObjectId");
        if (approvals < 0) throw new IllegalArgumentException("approvals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> text(check, "successfulCheck")).sorted().distinct().toList();
        selectedReintegrationRef = text(selectedReintegrationRef, "selectedReintegrationRef");
        expectedMainObjectId = text(expectedMainObjectId, "expectedMainObjectId");
        expectedReintegrationObjectId = text(expectedReintegrationObjectId, "expectedReintegrationObjectId");
        tagRef = text(tagRef, "tagRef");
    }

    private static String text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
