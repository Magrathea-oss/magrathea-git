package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** One immutable repository binding revision stored outside hosted repository state. */
public record RepositoryProfileBinding(
        String repositoryId,
        long revision,
        String family,
        String version,
        String semanticHash) {

    public RepositoryProfileBinding {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(semanticHash, "semanticHash");
        if (revision < 1) {
            throw new IllegalArgumentException("revision must be positive");
        }
    }
}
