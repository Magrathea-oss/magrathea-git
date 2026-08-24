package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;

/** Command port for the Namespace Catalog Repository aggregate current-state repository. */
public interface RepositoryCurrentStateCommandRepository {

    /**
     * Atomically admits one complete Repository row and its stable-parent sibling reservation.
     *
     * <p>The returned singular publisher emits only after the transaction commits.</p>
     *
     * @param repository the already admitted Repository aggregate
     * @return the committed Repository result
     */
    Mono<Repository> admit(Repository repository);
}
