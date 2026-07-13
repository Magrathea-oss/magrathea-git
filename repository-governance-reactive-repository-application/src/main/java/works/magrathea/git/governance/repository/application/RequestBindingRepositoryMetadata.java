package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Immutable repository identity and lifetime governance family resolved for a binding request. */
public record RequestBindingRepositoryMetadata(
        String repositoryId,
        String canonicalPath,
        String lifetimeFamily) {

    public RequestBindingRepositoryMetadata {
        requireText(repositoryId, "repositoryId");
        requireText(canonicalPath, "canonicalPath");
        requireText(lifetimeFamily, "lifetimeFamily");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
