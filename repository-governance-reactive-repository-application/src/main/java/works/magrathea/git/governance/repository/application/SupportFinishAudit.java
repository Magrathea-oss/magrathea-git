package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Durable exact evidence for an accepted finish-support transition. */
public record SupportFinishAudit(
        String repositoryId,
        String instance,
        String principalId,
        String operation,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String supportRef,
        String supportTip,
        String maintenanceRef,
        String maintenanceTip,
        String recordedOriginRef,
        String recordedOriginObjectId,
        String supportResultObjectId,
        String tagRef,
        String tagObjectId,
        String tagTargetObjectId,
        String maintenanceDeletionObjectId,
        int currentApprovals,
        List<String> successfulChecks) {

    public SupportFinishAudit {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        principalId = requireText(principalId, "principalId");
        operation = requireText(operation, "operation");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        supportRef = requireText(supportRef, "supportRef");
        supportTip = requireText(supportTip, "supportTip");
        maintenanceRef = requireText(maintenanceRef, "maintenanceRef");
        maintenanceTip = requireText(maintenanceTip, "maintenanceTip");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = requireText(recordedOriginObjectId, "recordedOriginObjectId");
        supportResultObjectId = requireText(supportResultObjectId, "supportResultObjectId");
        tagRef = requireText(tagRef, "tagRef");
        tagObjectId = requireText(tagObjectId, "tagObjectId");
        tagTargetObjectId = requireText(tagTargetObjectId, "tagTargetObjectId");
        maintenanceDeletionObjectId = requireText(maintenanceDeletionObjectId, "maintenanceDeletionObjectId");
        if (currentApprovals < 0) throw new IllegalArgumentException("currentApprovals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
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
