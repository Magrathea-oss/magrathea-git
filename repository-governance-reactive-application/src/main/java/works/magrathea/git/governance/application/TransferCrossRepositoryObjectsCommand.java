package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

public record TransferCrossRepositoryObjectsCommand(
        String repositoryId,
        String principalId,
        String idempotencyKey,
        String requestFingerprint,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String sourceRepositoryId,
        String sourceTip,
        String targetRef,
        String expectedTargetObjectId,
        String currentTargetObjectId,
        String chosenStrategy,
        List<String> successfulSourceChecks,
        List<String> successfulTargetChecks) {
    public TransferCrossRepositoryObjectsCommand {
        requireText(repositoryId, "repositoryId");
        requireText(principalId, "principalId");
        requireText(idempotencyKey, "idempotencyKey");
        requireText(requestFingerprint, "requestFingerprint");
        requirePositiveRevision(acceptedBindingRevision, "acceptedBindingRevision");
        requireText(acceptedSemanticHash, "acceptedSemanticHash");
        requireText(sourceRepositoryId, "sourceRepositoryId");
        requireText(sourceTip, "sourceTip");
        requireText(targetRef, "targetRef");
        requireText(expectedTargetObjectId, "expectedTargetObjectId");
        requireText(currentTargetObjectId, "currentTargetObjectId");
        Objects.requireNonNull(chosenStrategy, "chosenStrategy");
        successfulSourceChecks = List.copyOf(
                Objects.requireNonNull(successfulSourceChecks, "successfulSourceChecks"));
        successfulTargetChecks = List.copyOf(
                Objects.requireNonNull(successfulTargetChecks, "successfulTargetChecks"));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }

    private static void requirePositiveRevision(long revision, String name) {
        if (revision < 1) throw new IllegalArgumentException(name + " must be positive");
    }
}
