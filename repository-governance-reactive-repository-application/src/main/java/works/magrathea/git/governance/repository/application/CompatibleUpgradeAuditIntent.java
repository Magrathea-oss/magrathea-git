package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Durable pre-mutation compatible-upgrade audit intent. */
public record CompatibleUpgradeAuditIntent(
        String auditId,
        String repositoryId,
        String canonicalPath,
        String actorId,
        long expectedBindingRevision,
        String currentSemanticHash,
        String candidateFamily,
        String candidateVersion,
        String candidateSemanticHash) {

    public CompatibleUpgradeAuditIntent {
        Objects.requireNonNull(auditId, "auditId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(actorId, "actorId");
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        Objects.requireNonNull(currentSemanticHash, "currentSemanticHash");
        Objects.requireNonNull(candidateFamily, "candidateFamily");
        Objects.requireNonNull(candidateVersion, "candidateVersion");
        Objects.requireNonNull(candidateSemanticHash, "candidateSemanticHash");
    }
}
