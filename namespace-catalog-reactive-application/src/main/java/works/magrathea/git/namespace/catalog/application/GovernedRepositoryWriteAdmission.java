package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;

/** Reserves current governed repository READ and direct PUSH for a bounded repository ref operation. */
@FunctionalInterface
public interface GovernedRepositoryWriteAdmission {
    <T> Mono<T> whileWritableGoverned(String principal, UUID repository, Callable<T> effect);
}
