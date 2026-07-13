package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

/** Completed immutable binding append and durable audit receipt for {@code @REQ-GOV-007}. */
public record ConfirmedProfileUpgrade(
        RepositoryProfileBinding binding,
        String decisionCode,
        String auditId) {

    public ConfirmedProfileUpgrade {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(decisionCode, "decisionCode");
        Objects.requireNonNull(auditId, "auditId");
    }
}
