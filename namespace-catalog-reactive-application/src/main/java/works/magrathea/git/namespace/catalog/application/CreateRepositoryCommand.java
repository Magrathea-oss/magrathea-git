package works.magrathea.git.namespace.catalog.application;

import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public record CreateRepositoryCommand(NamespacePath groupPath, String repositoryName) {
}
