package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Accepted hotfix request facts carried to execution-time revalidation. */
public record FinishHotfixCommand(
        String repositoryLocator, String expectedRepositoryId, String instance,
        String principalId, String idempotencyKey, String operationFingerprint,
        long acceptedBindingRevision, String acceptedProfileFamily,
        String acceptedProfileVersion, String acceptedSemanticHash,
        String acceptedLifecycleSnapshotId, String acceptedSourceRef,
        String acceptedSourceObjectId, String acceptedOriginRef,
        String acceptedOriginObjectId, int acceptedApprovals,
        List<String> acceptedSuccessfulChecks, Optional<String> acceptedDeclaredActiveReleaseRef,
        List<String> acceptedCurrentActiveReleaseRefs,
        Optional<String> acceptedActiveReleaseObjectId,
        String acceptedMainObjectId, String acceptedDevelopObjectId,
        String acceptedTagRef, boolean acceptedTagAbsent) {

    public FinishHotfixCommand {
        repositoryLocator = text(repositoryLocator, "repositoryLocator");
        expectedRepositoryId = text(expectedRepositoryId, "expectedRepositoryId");
        instance = text(instance, "instance");
        principalId = text(principalId, "principalId");
        idempotencyKey = text(idempotencyKey, "idempotencyKey");
        operationFingerprint = text(operationFingerprint, "operationFingerprint");
        if (acceptedBindingRevision < 1) throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        acceptedProfileFamily = text(acceptedProfileFamily, "acceptedProfileFamily");
        acceptedProfileVersion = text(acceptedProfileVersion, "acceptedProfileVersion");
        acceptedSemanticHash = text(acceptedSemanticHash, "acceptedSemanticHash");
        acceptedLifecycleSnapshotId = text(acceptedLifecycleSnapshotId, "acceptedLifecycleSnapshotId");
        acceptedSourceRef = text(acceptedSourceRef, "acceptedSourceRef");
        acceptedSourceObjectId = text(acceptedSourceObjectId, "acceptedSourceObjectId");
        acceptedOriginRef = text(acceptedOriginRef, "acceptedOriginRef");
        acceptedOriginObjectId = text(acceptedOriginObjectId, "acceptedOriginObjectId");
        if (acceptedApprovals < 0) throw new IllegalArgumentException("acceptedApprovals must not be negative");
        acceptedSuccessfulChecks = Objects.requireNonNull(acceptedSuccessfulChecks, "acceptedSuccessfulChecks")
                .stream().map(check -> text(check, "acceptedSuccessfulCheck")).sorted().distinct().toList();
        acceptedDeclaredActiveReleaseRef = Objects.requireNonNull(
                acceptedDeclaredActiveReleaseRef, "acceptedDeclaredActiveReleaseRef");
        acceptedDeclaredActiveReleaseRef.ifPresent(ref -> text(ref, "acceptedDeclaredActiveReleaseRef"));
        acceptedCurrentActiveReleaseRefs = Objects.requireNonNull(
                acceptedCurrentActiveReleaseRefs, "acceptedCurrentActiveReleaseRefs")
                .stream().map(ref -> text(ref, "acceptedCurrentActiveReleaseRef")).sorted().distinct().toList();
        acceptedActiveReleaseObjectId = Objects.requireNonNull(
                acceptedActiveReleaseObjectId, "acceptedActiveReleaseObjectId");
        acceptedActiveReleaseObjectId.ifPresent(id -> text(id, "acceptedActiveReleaseObjectId"));
        acceptedMainObjectId = text(acceptedMainObjectId, "acceptedMainObjectId");
        acceptedDevelopObjectId = text(acceptedDevelopObjectId, "acceptedDevelopObjectId");
        acceptedTagRef = text(acceptedTagRef, "acceptedTagRef");
    }

    private static String text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
