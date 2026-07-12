package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;

public record RepositoryListItem(UUID repositoryId, String name, String canonicalPath) {
}
