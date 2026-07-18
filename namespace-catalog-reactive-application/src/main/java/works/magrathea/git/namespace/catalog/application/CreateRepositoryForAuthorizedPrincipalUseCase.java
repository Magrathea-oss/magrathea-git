package works.magrathea.git.namespace.catalog.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorizeRepositoryCreationPort;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** Authorized, task-named Create Repository command responsibility for {@code REQ-CQRS-001}. */
public final class CreateRepositoryForAuthorizedPrincipalUseCase {

    private final AuthorizeRepositoryCreationPort authorization;
    private final NamespaceCatalogCommandRepository commands;

    public CreateRepositoryForAuthorizedPrincipalUseCase(
            AuthorizeRepositoryCreationPort authorization,
            NamespaceCatalogCommandRepository commands) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.commands = Objects.requireNonNull(commands, "commands");
    }

    /** Emits success only after the command repository has durably committed its transaction. */
    public Mono<CommittedRepositoryCreation> execute(AuthorizedCreateRepositoryCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> authorization.mayCreate(
                        command.principalId(), command.groupPath(), command.repositoryName()))
                .flatMap(authorized -> {
                    if (!Boolean.TRUE.equals(authorized)) {
                        return Mono.error(new SecurityException(
                                "Repository creation is not authorized"));
                    }

                    RepositoryRow repository = repositoryFor(command);
                    return commands.createRepository(repository)
                            .map(created -> new CommittedRepositoryCreation(
                                    created.repositoryId(),
                                    created.canonicalPath().canonicalPath()));
                });
    }

    private static RepositoryRow repositoryFor(AuthorizedCreateRepositoryCommand command) {
        List<String> canonicalSegments = new ArrayList<>(command.groupPath().segments());
        canonicalSegments.add(command.repositoryName());
        return new RepositoryRow(
                UUID.randomUUID(),
                command.groupPath(),
                command.repositoryName(),
                new NamespacePath(List.copyOf(canonicalSegments)));
    }
}
