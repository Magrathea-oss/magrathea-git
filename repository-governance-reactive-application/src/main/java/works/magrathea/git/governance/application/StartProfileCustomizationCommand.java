package works.magrathea.git.governance.application;

import java.util.Objects;

/** Exact request to derive a non-enforcing draft from an immutable bound profile. */
public record StartProfileCustomizationCommand(
        String authorId,
        String repositoryId,
        String sourceFamily,
        String sourceVersion,
        String idempotencyKey) {

    public StartProfileCustomizationCommand {
        Objects.requireNonNull(authorId, "authorId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(sourceFamily, "sourceFamily");
        Objects.requireNonNull(sourceVersion, "sourceVersion");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
    }
}
