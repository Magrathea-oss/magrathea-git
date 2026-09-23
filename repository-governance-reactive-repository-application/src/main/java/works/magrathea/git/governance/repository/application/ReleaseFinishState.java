package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Current durable release origin, precondition, and lifecycle facts. */
public record ReleaseFinishState(
        String repositoryId,
        String instance,
        String sourceRef,
        String recordedSourceObjectId,
        String recordedOriginRef,
        String recordedOriginObjectId,
        int currentApprovals,
        List<String> successfulChecks,
        Status status) {

    public ReleaseFinishState {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        sourceRef = requireText(sourceRef, "sourceRef");
        recordedSourceObjectId = requireText(recordedSourceObjectId, "recordedSourceObjectId");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = requireText(recordedOriginObjectId, "recordedOriginObjectId");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(status, "status");
    }

    public enum Status { ACTIVE, FINISHED }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
