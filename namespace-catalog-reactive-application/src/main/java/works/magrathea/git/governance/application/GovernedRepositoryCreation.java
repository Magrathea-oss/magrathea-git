package works.magrathea.git.governance.application;

import java.util.Objects;
import java.util.UUID;

/** Receipt returned only after binding revision one exists in the governance authority. */
public record GovernedRepositoryCreation(
        UUID repositoryId,
        String canonicalPath,
        String writeState) {

    public GovernedRepositoryCreation {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(writeState, "writeState");
    }
}
