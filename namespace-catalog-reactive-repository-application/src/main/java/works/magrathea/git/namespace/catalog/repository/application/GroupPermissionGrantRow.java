package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** A current positive permission grant scoped to one catalog group. */
public record GroupPermissionGrantRow(
        String principalId,
        NamespacePath permissionScope,
        RepositoryPermission permission) {

    public GroupPermissionGrantRow {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(permissionScope, "permissionScope");
        Objects.requireNonNull(permission, "permission");
    }
}
