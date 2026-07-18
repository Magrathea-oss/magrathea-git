package works.magrathea.git.git.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Provisions hosted Git storage only from the catalog's stable repository UUID. */
@FunctionalInterface
public interface HostedRepositoryProvisioningPort {

    Mono<ProvisionedHostedRepository> provision(UUID repositoryId);
}
