package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Durable evidence for an R1 profile-family binding-request denial. */
public record RequestProfileBindingDenialAudit(
        String repositoryId,
        String canonicalPath,
        String actorId,
        String lifetimeFamily,
        long activeBindingRevision,
        String activeFamily,
        String activeVersion,
        String activeSemanticHash,
        String candidateFamily,
        String candidateVersion,
        String candidateSemanticHash,
        String decisionCode,
        String explanation) {

    public RequestProfileBindingDenialAudit {
        requireText(repositoryId, "repositoryId");
        requireText(canonicalPath, "canonicalPath");
        requireText(actorId, "actorId");
        requireText(lifetimeFamily, "lifetimeFamily");
        if (activeBindingRevision < 1) {
            throw new IllegalArgumentException("activeBindingRevision must be positive");
        }
        requireText(activeFamily, "activeFamily");
        requireText(activeVersion, "activeVersion");
        requireText(activeSemanticHash, "activeSemanticHash");
        requireText(candidateFamily, "candidateFamily");
        requireText(candidateVersion, "candidateVersion");
        requireText(candidateSemanticHash, "candidateSemanticHash");
        requireText(decisionCode, "decisionCode");
        requireText(explanation, "explanation");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
