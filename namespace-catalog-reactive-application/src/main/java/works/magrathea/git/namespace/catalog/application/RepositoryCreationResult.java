package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;

public record RepositoryCreationResult(UUID repositoryId, String canonicalPath) {
}
