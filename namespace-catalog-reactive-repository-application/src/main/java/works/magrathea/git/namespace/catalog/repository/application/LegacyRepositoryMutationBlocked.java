package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/**
 * Command-side migration outcome for a legacy row that is readable as a route projection but is
 * not a complete Repository aggregate and therefore cannot be mutated.
 */
public record LegacyRepositoryMutationBlocked(
        RepositoryId repositoryId,
        LegacyRepositoryMutationBlockReason reason) {

    public LegacyRepositoryMutationBlocked {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(reason, "reason");
    }
}
