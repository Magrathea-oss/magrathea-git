package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;

/** Stable-ID admission for one bounded write in a ready VANILLA repository. */
public interface VanillaRepositoryWriteAdmission {
    Mono<Boolean> mayWriteReadyVanilla(String principal, UUID repository);

    /** The admitted effect runs on a bounded worker while the read and direct push grants are reserved. */
    <T> Mono<T> whileWritableVanilla(String principal, UUID repository, Callable<T> effect);
}
