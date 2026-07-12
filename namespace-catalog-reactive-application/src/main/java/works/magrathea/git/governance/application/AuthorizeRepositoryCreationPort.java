package works.magrathea.git.governance.application;

import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Narrow inbound authorization precondition for the governed repository creation behavior. */
@FunctionalInterface
public interface AuthorizeRepositoryCreationPort {

    boolean mayCreate(String principalId, NamespacePath groupPath, String repositoryName);
}
