package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorPrincipalRepository;

/** Stateless application service for explicitly enabled single-operator principal resolution. */
public final class LocalAdministratorPrincipalResolutionService {
    private final LocalAdministratorPrincipalRepository repository;

    public LocalAdministratorPrincipalResolutionService(LocalAdministratorPrincipalRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Mono<UUID> resolve() {
        return repository.findActiveSingletonAdministrator();
    }
}
