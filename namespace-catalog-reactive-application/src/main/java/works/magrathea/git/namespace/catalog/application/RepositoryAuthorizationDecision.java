package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Authorization evidence expressed only in principal, stable identity, and permission facts. */
public record RepositoryAuthorizationDecision(
        String principalId,
        UUID repositoryId,
        RepositoryPermission permission,
        RepositoryAuthorizationOutcome outcome,
        Optional<String> inheritedPermissionScope) {

    public RepositoryAuthorizationDecision {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(permission, "permission");
        Objects.requireNonNull(outcome, "outcome");
        inheritedPermissionScope = Objects.requireNonNull(
                inheritedPermissionScope, "inheritedPermissionScope");
    }

    static RepositoryAuthorizationDecision allowed(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission,
            String inheritedPermissionScope) {
        return new RepositoryAuthorizationDecision(
                principalId,
                repositoryId,
                permission,
                RepositoryAuthorizationOutcome.ALLOWED,
                Optional.of(inheritedPermissionScope));
    }

    static RepositoryAuthorizationDecision denied(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission) {
        return new RepositoryAuthorizationDecision(
                principalId,
                repositoryId,
                permission,
                RepositoryAuthorizationOutcome.DENIED,
                Optional.empty());
    }
}
