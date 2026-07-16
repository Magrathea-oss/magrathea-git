package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorInitializationRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;

/** Application orchestration for one-shot local-administrator initialization. */
public final class LocalAdministratorInitializationService
        implements InitializeLocalAdministratorUseCase {

    private final LocalCredentialHashingPort credentialHashing;
    private final LocalAdministratorInitializationRepository repository;

    public LocalAdministratorInitializationService(
            LocalCredentialHashingPort credentialHashing,
            LocalAdministratorInitializationRepository repository) {
        this.credentialHashing = Objects.requireNonNull(credentialHashing, "credentialHashing");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    /** Executes REQ-AUTH-001 without retaining the mutable credential command. */
    @Override
    public Mono<LocalAdministratorInitializationResult> initialize(
            InitializeLocalAdministratorCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> {
                    UUID principalId = UUID.randomUUID();
                    return credentialHashing.hash(command.secret())
                            .flatMap(credentialPhc -> repository.initialize(
                                    new LocalAdministratorRecord(
                                            principalId,
                                            command.username(),
                                            credentialPhc)))
                            .map(stored -> new LocalAdministratorInitializationResult(
                                    stored.principalId(), stored.username()));
                })
                .doFinally(ignored -> command.close());
    }
}
