package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;

/** Create-command result emitted only after the durable metadata transaction commits. */
public record CommittedRepositoryCreation(UUID repositoryId, String canonicalPath) {

    public CommittedRepositoryCreation {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
    }
}
