package works.magrathea.git.namespace.catalog.application;

import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Authorization boundary used only by the REQ-CQRS-001 repository query. */
@FunctionalInterface
public interface AuthorizeRepositoryQueryPort {
    boolean mayQuery(String principalId, NamespacePath groupPath);
}
