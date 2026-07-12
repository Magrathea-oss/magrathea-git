package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;

public interface RepositoryCommands {
    Mono<RepositoryCreationResult> createForAuthorizedCollaborator(CreateRepositoryCommand command);
}
