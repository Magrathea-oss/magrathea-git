package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Catalog and Governance Git identity returned after authoritative binding revision one exists. */
public record GovernedCatalogCreation(
        UUID repositoryId,
        String canonicalPath,
        String writeState) {

    public GovernedCatalogCreation {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(writeState, "writeState");
    }
}
