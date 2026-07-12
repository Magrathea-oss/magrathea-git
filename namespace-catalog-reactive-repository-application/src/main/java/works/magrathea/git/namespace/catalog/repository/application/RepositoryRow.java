package works.magrathea.git.namespace.catalog.repository.application;

import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public record RepositoryRow(
        UUID repositoryId,
        NamespacePath groupPath,
        String name,
        NamespacePath canonicalPath) {
}
