package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.Optional;

/** Durable mutable authoring state; it is never an active or enforcing profile binding. */
public record ProfileCustomizationDraft(
        String draftId,
        String authorId,
        String repositoryId,
        String lineageFamily,
        String lineageVersion,
        String lineageSemanticHash,
        String lineageSourceRevision,
        String sourceYaml,
        String editedYaml,
        String startIdempotencyKey,
        Status status,
        Optional<ProfileCustomizationPublication> publication,
        boolean enforcing) {

    public enum Status {
        DRAFT,
        PUBLISHED
    }

    public ProfileCustomizationDraft {
        Objects.requireNonNull(draftId, "draftId");
        Objects.requireNonNull(authorId, "authorId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(lineageFamily, "lineageFamily");
        Objects.requireNonNull(lineageVersion, "lineageVersion");
        Objects.requireNonNull(lineageSemanticHash, "lineageSemanticHash");
        Objects.requireNonNull(lineageSourceRevision, "lineageSourceRevision");
        Objects.requireNonNull(sourceYaml, "sourceYaml");
        Objects.requireNonNull(editedYaml, "editedYaml");
        Objects.requireNonNull(startIdempotencyKey, "startIdempotencyKey");
        Objects.requireNonNull(status, "status");
        publication = Objects.requireNonNull(publication, "publication");
        if (enforcing) {
            throw new IllegalArgumentException("A profile customization draft cannot enforce policy");
        }
        if (status == Status.PUBLISHED
                && publication.flatMap(ProfileCustomizationPublication::semanticHash).isEmpty()) {
            throw new IllegalArgumentException("A published draft requires an immutable semantic hash");
        }
    }
}
