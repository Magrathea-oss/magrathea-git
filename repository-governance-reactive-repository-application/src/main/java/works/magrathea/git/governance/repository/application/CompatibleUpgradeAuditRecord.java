package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Acceptance-readable durable audit state; production decisions do not consume this view. */
public record CompatibleUpgradeAuditRecord(
        CompatibleUpgradeAuditIntent intent,
        String status,
        Long resultingRevision,
        String resultingFamily,
        String resultingVersion,
        String resultingSemanticHash,
        String decisionCode) {

    public CompatibleUpgradeAuditRecord {
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(status, "status");
    }
}
