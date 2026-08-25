package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Downstream ACL for one current Repository-read decision by stable identity. */
@FunctionalInterface
public interface CurrentRepositoryReadAuthorizationPort {

    /**
     * Evaluates current read grants from one coherent authorization snapshot.
     *
     * <p>The input is deliberately limited to principal plus RepositoryId. Permission, route,
     * parent, storage path, administrator designation, capability tokens, and prior links are not
     * accepted. The publisher emits exactly one Allowed or Denied decision; infrastructure
     * failures remain errors.</p>
     *
     * @param principalId authenticated principal identity
     * @param repositoryId stable Repository aggregate identity
     * @return exactly one current authorization decision
     */
    Mono<RepositoryReadDecision> authorizeRepositoryRead(
            String principalId, RepositoryId repositoryId);
}
