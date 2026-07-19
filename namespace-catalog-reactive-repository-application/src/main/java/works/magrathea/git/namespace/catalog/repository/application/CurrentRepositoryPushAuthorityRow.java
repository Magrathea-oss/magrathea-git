package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Current durable direct push grant joined with repository governance writability. */
public record CurrentRepositoryPushAuthorityRow(
        String principalId,
        UUID repositoryId,
        RepositoryPermission permission,
        String writeState) {

    public CurrentRepositoryPushAuthorityRow {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(permission, "permission");
        Objects.requireNonNull(writeState, "writeState");
        if (principalId.isBlank() || writeState.isBlank()) {
            throw new IllegalArgumentException("Current push authority fields must not be blank");
        }
        if (permission != RepositoryPermission.REPOSITORY_PUSH) {
            throw new IllegalArgumentException("Push authority must carry REPOSITORY_PUSH");
        }
    }
}
