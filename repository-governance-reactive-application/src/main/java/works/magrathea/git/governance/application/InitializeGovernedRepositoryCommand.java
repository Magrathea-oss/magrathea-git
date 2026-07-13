package works.magrathea.git.governance.application;

import java.util.Objects;

/** Exact request for a selected policy's typed initialization declaration. */
public record InitializeGovernedRepositoryCommand(
        String repositoryId,
        String actorId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String exactSeedCommitId,
        String idempotencyKey) {

    public InitializeGovernedRepositoryCommand {
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        requireText(profileFamily, "profileFamily");
        requireText(profileVersion, "profileVersion");
        requireText(semanticHash, "semanticHash");
        requireText(exactSeedCommitId, "exactSeedCommitId");
        requireText(idempotencyKey, "idempotencyKey");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
