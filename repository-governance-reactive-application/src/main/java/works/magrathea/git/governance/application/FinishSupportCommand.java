package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

/** Accepted typed command facts that must still match execution-time authorities and Git tips for support finish. */
public record FinishSupportCommand(
        String repositoryId,
        String instance,
        String principalId,
        String idempotencyKey,
        String requestFingerprint,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String acceptedSourceRef,
        String acceptedSourceObjectId,
        String acceptedMaintenanceRef,
        String acceptedMaintenanceObjectId,
        String acceptedRecordedOriginRef,
        String acceptedRecordedOriginObjectId,
        String acceptedTagRef,
        int acceptedApprovals,
        List<String> acceptedSuccessfulChecks,
        boolean acceptedTagAbsent) {

    public FinishSupportCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        principalId = requireText(principalId, "principalId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        acceptedSemanticHash = requireText(acceptedSemanticHash, "acceptedSemanticHash");
        acceptedSourceRef = requireText(acceptedSourceRef, "acceptedSourceRef");
        acceptedSourceObjectId = requireText(acceptedSourceObjectId, "acceptedSourceObjectId");
        acceptedMaintenanceRef = requireText(acceptedMaintenanceRef, "acceptedMaintenanceRef");
        acceptedMaintenanceObjectId = requireText(acceptedMaintenanceObjectId, "acceptedMaintenanceObjectId");
        acceptedRecordedOriginRef = requireText(acceptedRecordedOriginRef, "acceptedRecordedOriginRef");
        acceptedRecordedOriginObjectId = requireText(acceptedRecordedOriginObjectId, "acceptedRecordedOriginObjectId");
        acceptedTagRef = requireText(acceptedTagRef, "acceptedTagRef");
        if (acceptedApprovals < 0) {
            throw new IllegalArgumentException("acceptedApprovals must not be negative");
        }
        acceptedSuccessfulChecks = Objects.requireNonNull(acceptedSuccessfulChecks, "acceptedSuccessfulChecks").stream()
                .map(check -> requireText(check, "acceptedSuccessfulCheck"))
                .sorted()
                .distinct()
                .toList();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
