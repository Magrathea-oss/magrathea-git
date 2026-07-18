package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;

/** Catalog-facing repository summary; its canonical path is a namespace route, not a storage path. */
public record RepositorySummary(
        UUID repositoryId,
        String name,
        String canonicalNamespacePath) {

    public RepositorySummary {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(canonicalNamespacePath, "canonicalNamespacePath");
    }
}
