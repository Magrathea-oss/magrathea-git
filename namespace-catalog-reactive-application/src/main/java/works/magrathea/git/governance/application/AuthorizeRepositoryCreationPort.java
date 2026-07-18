package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Narrow inbound authorization precondition for the governed repository creation behavior. */
@FunctionalInterface
public interface AuthorizeRepositoryCreationPort {

    Mono<Boolean> mayCreate(String principalId, NamespacePath groupPath, String repositoryName);
}
