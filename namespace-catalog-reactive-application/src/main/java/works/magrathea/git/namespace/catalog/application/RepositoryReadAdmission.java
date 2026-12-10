package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;

/** Holds the current repository-read grant through one bounded, synchronous local storage operation. */
public interface RepositoryReadAdmission {
    <T> Mono<T> whileReadable(String principalId, UUID repositoryId, Callable<T> admittedWrite);
}
