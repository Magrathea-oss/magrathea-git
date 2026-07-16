package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.repository.application.LocalBearerPrincipalRepository;

/** REQ-AUTH-003 orchestration for resolving one durable active local administrator. */
public final class LocalBearerPrincipalResolutionService
        implements ResolveLocalBearerPrincipalUseCase {

    private final LocalBearerPrincipalRepository repository;

    public LocalBearerPrincipalResolutionService(LocalBearerPrincipalRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Override
    public Mono<UUID> resolve(UUID claimedPrincipalId) {
        Objects.requireNonNull(claimedPrincipalId, "claimedPrincipalId");
        return repository.findActiveImmutableAdministrator(claimedPrincipalId)
                .flatMap(Mono::justOrEmpty);
    }
}
