package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Inputs extracted for the authorized repository query in REQ-CQRS-001. */
public record AuthorizedRepositoryQuery(
        String principalId,
        NamespacePath groupPath,
        CommittedRepositoryCreation precedingCommit) {

    public AuthorizedRepositoryQuery {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupPath, "groupPath");
        Objects.requireNonNull(precedingCommit, "precedingCommit");
    }
}
