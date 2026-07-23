package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Current durable support lifecycle facts for execution-time validation.
 * Support lifecycle remains ACTIVE after finish — no state transition to FINISHED.
 */
public record SupportFinishState(
        String repositoryId,
        String instance,
        String supportRef,
        String supportTip,
        String recordedOriginRef,
        String recordedOriginObjectId,
        String maintenanceRef,
        String maintenanceTip,
        String recordedTagRef,
        String recordedTagObjectId,
        int currentApprovals,
        List<String> successfulChecks,
        Status status,
        Optional<String> lifecycleJournalEntry) {

    public SupportFinishState {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        supportRef = requireText(supportRef, "supportRef");
        supportTip = requireText(supportTip, "supportTip");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginObjectId = requireText(recordedOriginObjectId, "recordedOriginObjectId");
        maintenanceRef = requireText(maintenanceRef, "maintenanceRef");
        maintenanceTip = requireText(maintenanceTip, "maintenanceTip");
        recordedTagRef = requireText(recordedTagRef, "recordedTagRef");
        recordedTagObjectId = requireText(recordedTagObjectId, "recordedTagObjectId");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(status, "status");
        lifecycleJournalEntry = Objects.requireNonNull(lifecycleJournalEntry, "lifecycleJournalEntry");
        lifecycleJournalEntry.ifPresent(entry -> requireText(entry, "lifecycleJournalEntry"));
    }

    public enum Status { ACTIVE }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
