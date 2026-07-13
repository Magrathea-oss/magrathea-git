package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Durable post-mutation audit completion tied to the exact appended binding. */
public record CompatibleUpgradeAuditCompletion(
        String auditId,
        RepositoryProfileBinding binding,
        String decisionCode) {

    public CompatibleUpgradeAuditCompletion {
        Objects.requireNonNull(auditId, "auditId");
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(decisionCode, "decisionCode");
    }
}
