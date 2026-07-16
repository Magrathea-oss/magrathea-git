package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Inputs extracted for the authorized Create Repository task in REQ-CQRS-001. */
public record AuthorizedCreateRepositoryCommand(
        String principalId,
        NamespacePath groupPath,
        String repositoryName) {

    public AuthorizedCreateRepositoryCommand {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupPath, "groupPath");
        Objects.requireNonNull(repositoryName, "repositoryName");
    }
}
