package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable intent written before the hosted-Git support-finish transaction. */
public record SupportFinishIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        String instance,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String supportRef,
        String expectedSupportTip,
        String maintenanceRef,
        String expectedMaintenanceTip,
        String recordedOriginRef,
        String recordedOriginObjectId,
        String expectedTagRef,
        int approvals,
        List<String> successfulChecks) {

    public SupportFinishIntent {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        principalId = requireText(principalId, "principalId");
        instance = requireText(instance, "instance");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        supportRef = requireText(supportRef, "supportRef");
        expectedSupportTip = requireText(expectedSupportTip, "expectedSupportTip");
        maintenanceRef = requireText(maintenanceRef, "maintenanceRef");
        expectedMaintenanceTip = requireText(expectedMaintenanceTip, "expectedMaintenanceTip");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = requireText(recordedOriginObjectId, "recordedOriginObjectId");
        expectedTagRef = requireText(expectedTagRef, "expectedTagRef");
        if (approvals < 0) throw new IllegalArgumentException("approvals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted().distinct().toList();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
