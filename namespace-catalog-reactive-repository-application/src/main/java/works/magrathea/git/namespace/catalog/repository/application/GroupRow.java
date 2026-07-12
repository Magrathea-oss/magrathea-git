package works.magrathea.git.namespace.catalog.repository.application;

import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public record GroupRow(NamespacePath path, NamespacePath parentPath) {
}
