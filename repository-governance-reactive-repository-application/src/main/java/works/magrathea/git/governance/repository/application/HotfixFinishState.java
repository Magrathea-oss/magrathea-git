package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Current durable hotfix lifecycle, selector, origin, and precondition snapshot. */
public record HotfixFinishState(
        String repositoryId,
        String instance,
        String sourceRef,
        String recordedSourceObjectId,
        String recordedOriginRef,
        String recordedOriginObjectId,
        String lifecycleSnapshotId,
        Optional<String> declaredActiveReleaseRef,
        List<String> currentActiveReleaseRefs,
        Optional<String> expectedActiveReleaseObjectId,
        int currentApprovals,
        List<String> successfulChecks,
        Status status) {

    public HotfixFinishState {
        repositoryId = text(repositoryId, "repositoryId");
        instance = text(instance, "instance");
        sourceRef = text(sourceRef, "sourceRef");
        recordedSourceObjectId = text(recordedSourceObjectId, "recordedSourceObjectId");
        recordedOriginRef = text(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = text(recordedOriginObjectId, "recordedOriginObjectId");
        lifecycleSnapshotId = text(lifecycleSnapshotId, "lifecycleSnapshotId");
        declaredActiveReleaseRef = Objects.requireNonNull(declaredActiveReleaseRef, "declaredActiveReleaseRef");
        declaredActiveReleaseRef.ifPresent(ref -> text(ref, "declaredActiveReleaseRef"));
        currentActiveReleaseRefs = Objects.requireNonNull(currentActiveReleaseRefs, "currentActiveReleaseRefs")
                .stream().map(ref -> text(ref, "currentActiveReleaseRef")).sorted().distinct().toList();
        if (currentActiveReleaseRefs.size() > 4) {
            throw new IllegalArgumentException("currentActiveReleaseRefs must contain at most four refs");
        }
        expectedActiveReleaseObjectId = Objects.requireNonNull(
                expectedActiveReleaseObjectId, "expectedActiveReleaseObjectId");
        expectedActiveReleaseObjectId.ifPresent(id -> text(id, "expectedActiveReleaseObjectId"));
        if (currentApprovals < 0) throw new IllegalArgumentException("currentApprovals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> text(check, "successfulCheck")).sorted().distinct().toList();
        Objects.requireNonNull(status, "status");
    }

    public enum Status { ACTIVE, FINISHED }

    private static String text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
