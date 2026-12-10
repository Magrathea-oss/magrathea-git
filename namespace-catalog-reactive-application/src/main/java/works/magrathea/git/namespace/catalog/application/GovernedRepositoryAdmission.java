package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;

/** Runs one bounded local effect while the authoritative GOVERNED repository is READY and readable. */
public interface GovernedRepositoryAdmission {
    <T> Mono<T> whileGovernedAndReadable(String principalId, UUID repositoryId, Callable<T> effect);
}
