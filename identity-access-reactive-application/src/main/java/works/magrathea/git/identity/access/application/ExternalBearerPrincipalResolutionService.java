package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;
import works.magrathea.git.identity.access.repository.application.ExternalPrincipalBindingRepository;

/** REQ-AUTH-004 orchestration for current exact external-principal bindings. */
public final class ExternalBearerPrincipalResolutionService
        implements ResolveExternalBearerPrincipalUseCase {

    private final ExternalPrincipalBindingRepository repository;

    public ExternalBearerPrincipalResolutionService(
            ExternalPrincipalBindingRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Override
    public Mono<UUID> resolve(ExternalSubjectKey externalSubjectKey) {
        Objects.requireNonNull(externalSubjectKey, "externalSubjectKey");
        return repository.findActivePrincipal(externalSubjectKey)
                .flatMap(Mono::justOrEmpty);
    }
}
