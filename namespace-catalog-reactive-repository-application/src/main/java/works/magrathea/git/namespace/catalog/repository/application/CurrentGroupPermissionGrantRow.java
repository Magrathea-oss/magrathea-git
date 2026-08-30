package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Immutable current positive Group grant owned by Identity and Access.
 *
 * <p>The co-located Namespace Catalog SQLite adapter receives {@link GroupId} through the
 * bounded-context ACL. Canonical routes are projections and never grant identity.</p>
 */
public record CurrentGroupPermissionGrantRow(
        String principalId,
        GroupId groupId,
        RepositoryPermission permission) {

    public CurrentGroupPermissionGrantRow {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        Objects.requireNonNull(permission, "permission");
        if (principalId.isBlank()) {
            throw new IllegalArgumentException("principalId must not be blank");
        }
        if (permission != RepositoryPermission.REPOSITORY_CREATE
                && permission != RepositoryPermission.REPOSITORY_READ) {
            throw new IllegalArgumentException(
                    "Current Group grants admit only REPOSITORY_CREATE or REPOSITORY_READ");
        }
    }
}
