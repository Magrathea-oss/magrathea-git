package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Durable semantic-diff acknowledgement bound to all mutable upgrade inputs. */
public record SemanticDiffAcknowledgement(
        String actorId,
        String repositoryId,
        long expectedBindingRevision,
        String currentSemanticHash,
        String candidateSemanticHash) {

    public SemanticDiffAcknowledgement {
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        Objects.requireNonNull(currentSemanticHash, "currentSemanticHash");
        Objects.requireNonNull(candidateSemanticHash, "candidateSemanticHash");
    }
}
