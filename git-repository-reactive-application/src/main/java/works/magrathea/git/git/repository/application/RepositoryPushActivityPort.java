package works.magrathea.git.git.repository.application;

import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** UUID-scoped read port for recorded push activity. */
@FunctionalInterface
public interface RepositoryPushActivityPort {
    Mono<RepositoryPushActivity.Page> page(UUID repositoryId, Optional<UUID> before);
}
