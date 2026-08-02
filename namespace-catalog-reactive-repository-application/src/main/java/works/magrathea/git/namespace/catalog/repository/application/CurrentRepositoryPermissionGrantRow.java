package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;

/** One current positive permission grant scoped directly to a stable repository identity. */
public record CurrentRepositoryPermissionGrantRow(
        String principalId,
        UUID repositoryId,
        RepositoryPermission permission) {

    public CurrentRepositoryPermissionGrantRow {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(permission, "permission");
        if (principalId.isBlank()) {
            throw new IllegalArgumentException("principalId must not be blank");
        }
        if (permission != RepositoryPermission.REPOSITORY_READ
                && permission != RepositoryPermission.REPOSITORY_PUSH) {
            throw new IllegalArgumentException(
                    "Only direct REPOSITORY_READ and REPOSITORY_PUSH grants are supported");
        }
    }
}
