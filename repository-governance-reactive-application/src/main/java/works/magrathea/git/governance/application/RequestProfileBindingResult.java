package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

/** Stable REQ-GOV-006 response; activation is deliberately outside this use case. */
public record RequestProfileBindingResult(
        Status status,
        String decisionCode,
        String explanation,
        RepositoryProfileBinding activeBinding,
        PublishedProfileVersion candidate,
        boolean activationPerformed) {

    public enum Status {
        REJECTED,
        AUTHORIZED_FOR_REQ007
    }

    public RequestProfileBindingResult {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(decisionCode, "decisionCode");
        Objects.requireNonNull(explanation, "explanation");
        Objects.requireNonNull(activeBinding, "activeBinding");
        Objects.requireNonNull(candidate, "candidate");
        if (activationPerformed) {
            throw new IllegalArgumentException("REQ-GOV-006 must not activate a binding");
        }
    }
}
