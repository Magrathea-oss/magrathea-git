package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** JDBC reads for Identity and Access current Group grants inside a supplied SQLite snapshot. */
final class SqliteCurrentGroupPermissionAccess {

    CurrentGroupPermissionGrantRow findExact(
            Connection connection,
            String principalId,
            GroupId groupId,
            RepositoryPermission permission) throws SQLException {
        requireQuery(principalId, groupId, permission);
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT principal_id, group_id, permission
                FROM current_group_permission_grant
                WHERE principal_id = ?
                  AND group_id = ?
                  AND permission = ?
                """)) {
            statement.setString(1, principalId);
            statement.setString(2, groupId.value().toString());
            statement.setString(3, permission.name());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                CurrentGroupPermissionGrantRow row = new CurrentGroupPermissionGrantRow(
                        result.getString("principal_id"),
                        GroupId.of(UUID.fromString(result.getString("group_id"))),
                        RepositoryPermission.valueOf(result.getString("permission")));
                if (result.next()) {
                    throw new SQLException("Current Group grant point query is not singular");
                }
                return row;
            }
        }
    }

    GroupId findNearest(
            Connection connection,
            String principalId,
            GroupId targetGroupId,
            RepositoryPermission permission) throws SQLException {
        requireQuery(principalId, targetGroupId, permission);
        try (PreparedStatement statement = connection.prepareStatement("""
                WITH RECURSIVE group_ancestor(
                        group_id,
                        parent_group_id,
                        distance,
                        visited,
                        cycle) AS (
                    SELECT group_id,
                           parent_group_id,
                           0,
                           ',' || group_id || ',',
                           0
                    FROM namespace_group_catalog
                    WHERE group_id = ?
                    UNION ALL
                    SELECT parent.group_id,
                           parent.parent_group_id,
                           group_ancestor.distance + 1,
                           group_ancestor.visited || parent.group_id || ',',
                           CASE
                               WHEN instr(
                                   group_ancestor.visited,
                                   ',' || parent.group_id || ',') > 0
                               THEN 1
                               ELSE 0
                           END
                    FROM group_ancestor
                    JOIN namespace_group_catalog parent
                      ON parent.group_id = group_ancestor.parent_group_id
                    WHERE group_ancestor.parent_group_id IS NOT NULL
                      AND group_ancestor.cycle = 0
                ),
                valid_chain(valid) AS (
                    SELECT CASE
                        WHEN EXISTS (SELECT 1 FROM group_ancestor)
                         AND NOT EXISTS (
                             SELECT 1 FROM group_ancestor WHERE cycle = 1)
                         AND NOT EXISTS (
                             SELECT 1
                             FROM group_ancestor child
                             WHERE child.parent_group_id IS NOT NULL
                               AND NOT EXISTS (
                                   SELECT 1
                                   FROM namespace_group_catalog parent
                                   WHERE parent.group_id = child.parent_group_id
                               )
                         )
                         AND EXISTS (
                             SELECT 1
                             FROM group_ancestor
                             WHERE parent_group_id IS NULL
                         )
                        THEN 1
                        ELSE 0
                    END
                )
                SELECT group_ancestor.group_id
                FROM group_ancestor
                JOIN current_group_permission_grant permission_grant
                  ON permission_grant.group_id = group_ancestor.group_id
                CROSS JOIN valid_chain
                WHERE valid_chain.valid = 1
                  AND group_ancestor.cycle = 0
                  AND permission_grant.principal_id = ?
                  AND permission_grant.permission = ?
                ORDER BY group_ancestor.distance ASC,
                         group_ancestor.group_id ASC
                LIMIT 1
                """)) {
            statement.setString(1, targetGroupId.value().toString());
            statement.setString(2, principalId);
            statement.setString(3, permission.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? GroupId.of(UUID.fromString(result.getString("group_id")))
                        : null;
            }
        }
    }

    private static void requireQuery(
            String principalId,
            GroupId groupId,
            RepositoryPermission permission) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        Objects.requireNonNull(permission, "permission");
        if (principalId.isBlank()) {
            throw new IllegalArgumentException("principalId must not be blank");
        }
        if (permission != RepositoryPermission.REPOSITORY_CREATE
                && permission != RepositoryPermission.REPOSITORY_READ) {
            throw new IllegalArgumentException(
                    "Current Group queries admit only REPOSITORY_CREATE or REPOSITORY_READ");
        }
    }
}
