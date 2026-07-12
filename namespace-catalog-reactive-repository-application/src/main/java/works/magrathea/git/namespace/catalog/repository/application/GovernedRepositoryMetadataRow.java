package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Repository catalog metadata that is safe to persist before governance bootstrap. */
public record GovernedRepositoryMetadataRow(
        UUID repositoryId,
        String canonicalPath,
        String lifetimeGovernanceFamily,
        String writeState) {

    public GovernedRepositoryMetadataRow {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(lifetimeGovernanceFamily, "lifetimeGovernanceFamily");
        Objects.requireNonNull(writeState, "writeState");
    }
}
