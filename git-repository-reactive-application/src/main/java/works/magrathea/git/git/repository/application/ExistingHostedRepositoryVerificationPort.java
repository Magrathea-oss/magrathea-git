package works.magrathea.git.git.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Verifies existing read-only hosted storage by UUID while the installation is stopped. */
@FunctionalInterface
public interface ExistingHostedRepositoryVerificationPort {
    Mono<UUID> verifyExisting(UUID repositoryId);
}
