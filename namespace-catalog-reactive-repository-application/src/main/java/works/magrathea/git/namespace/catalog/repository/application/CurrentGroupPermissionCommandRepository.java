package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;

/**
 * Identity and Access command port for current positive Group grants.
 *
 * <p>The Namespace Catalog infrastructure implementation is a co-located ACL adapter; that
 * deployment choice does not transfer grant ownership.</p>
 */
@FunctionalInterface
public interface CurrentGroupPermissionCommandRepository {

    Mono<Void> saveCurrentGroupPermissionGrant(CurrentGroupPermissionGrantRow grant);
}
