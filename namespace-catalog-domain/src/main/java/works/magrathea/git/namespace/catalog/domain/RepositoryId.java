package works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

public record RepositoryId(UUID value) {
    public RepositoryId {
        if (value == null) {
            throw new IllegalArgumentException("Repository UUID must not be null");
        }
    }
}
