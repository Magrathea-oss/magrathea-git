package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCurrentStateCommandRepository;

/**
 * Admits one RECOVERY_REQUIRED Repository through the atomic current-state command port.
 *
 * <p>REQ-SQLITE-007 deliberately excludes READY persistence: readiness remains a separately
 * verified aggregate transition and cannot be introduced through hydration or a storage default.</p>
 */
public final class AdmitRepositoryCurrentStateUseCase {

    private final RepositoryCurrentStateCommandRepository commands;

    public AdmitRepositoryCurrentStateUseCase(RepositoryCurrentStateCommandRepository commands) {
        this.commands = Objects.requireNonNull(commands, "commands");
    }

    /**
     * @param repository one complete domain-admitted Repository
     * @return exactly one committed result after row and reservation commit
     */
    public Mono<Repository> execute(Repository repository) {
        Objects.requireNonNull(repository, "repository");
        if (repository.state() != RepositoryState.RECOVERY_REQUIRED) {
            throw new IllegalArgumentException(
                    "Current-state admission requires RECOVERY_REQUIRED Repository state");
        }
        return commands.admit(repository);
    }
}
