package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjection;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/**
 * Coherent SQLite reads for stable Repository identity, current read authorization,
 * and authoritative/legacy detail projection.
 *
 * <p>The adapter owns connection, transaction, and scheduling boundaries. This
 * package-private collaborator performs only JDBC reads against the supplied
 * connection and never commits, rolls back, blocks, or subscribes.</p>
 */
final class SqliteRepositoryDetailAccess {

    private final SqliteCurrentGroupPermissionAccess groupPermissions =
            new SqliteCurrentGroupPermissionAccess();

    RepositoryId resolveRepositoryId(Connection connection, UUID repositoryId)
            throws SQLException {
        RepositoryId expectedId = new RepositoryId(repositoryId);
        String canonicalId = repositoryId.toString();
        boolean found = false;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT source, repository_id
                FROM (
                    SELECT 0 AS source, repository_id
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                    UNION ALL
                    SELECT 1 AS source, repository_id
                    FROM catalog_repository
                    WHERE lower(repository_id) = ?
                )
                ORDER BY source, repository_id COLLATE BINARY
                """)) {
            statement.setString(1, canonicalId);
            statement.setString(2, canonicalId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    if (results.getInt("source") == 1) {
                        requireExactCanonicalLegacyId(
                                expectedId, results.getString("repository_id"));
                    }
                    found = true;
                }
            }
        }
        return found ? expectedId : null;
    }

    RepositoryReadDecision authorizeRepositoryRead(
            Connection connection,
            String principalId,
            RepositoryId repositoryId) throws SQLException {
        if (hasDirectRepositoryGrant(connection, principalId, repositoryId, RepositoryPermission.REPOSITORY_READ)) {
            return new RepositoryReadDecision.Allowed(
                    new RepositoryReadDecision.DirectRepositoryGrant());
        }
        GroupId parentGroupId = resolveAuthorizationParent(connection, repositoryId);
        if (parentGroupId == null) return new RepositoryReadDecision.Denied();
        GroupId inheritedGroupId = groupPermissions.findNearest(
                connection,
                principalId,
                parentGroupId,
                works.magrathea.git.namespace.catalog.repository.application
                        .RepositoryPermission.REPOSITORY_READ);
        return inheritedGroupId == null
                ? new RepositoryReadDecision.Denied()
                : new RepositoryReadDecision.Allowed(
                        new RepositoryReadDecision.InheritedGroupGrant(
                                inheritedGroupId));
    }

    boolean readyGovernedRepository(Connection connection, RepositoryId id) throws SQLException {
        return readyRepository(connection, id, RepositoryKind.GOVERNED);
    }

    boolean readyVanillaRepository(Connection connection, RepositoryId id) throws SQLException {
        return readyRepository(connection, id, RepositoryKind.VANILLA);
    }

    private static boolean readyRepository(Connection connection, RepositoryId id, RepositoryKind kind) throws SQLException {
        var row = readAuthoritativeDetail(connection, id);
        if (row == null) return false;
        requireNoMismatchingLegacyOverlap(connection, row);
        return row.repositoryKind() == kind && row.repositoryState() == RepositoryState.READY;
    }

    RepositoryDetailProjection projectRepositoryDetail(
            Connection connection, RepositoryId repositoryId) throws SQLException {
        AuthoritativeDetailRow authoritative = readAuthoritativeDetail(
                connection, repositoryId);
        if (authoritative != null) {
            requireNoMismatchingLegacyOverlap(connection, authoritative);
            return authoritative.toProjection();
        }

        LegacyDetailRow legacy = readLegacyDetail(connection, repositoryId);
        if (legacy == null) {
            return null;
        }
        requireNoAuthoritativeOverlap(connection, legacy);
        GroupId parentGroupId = resolveLegacyParentGroupId(connection, legacy);
        return parentGroupId == null ? null : legacy.toProjection(parentGroupId);
    }

    static boolean hasDirectRepositoryGrant(
            Connection connection,
            String principalId,
            RepositoryId repositoryId,
            RepositoryPermission permission) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM current_repository_permission_grant
                WHERE principal_id = ?
                  AND repository_id = ?
                  AND permission = ?
                LIMIT 1
                """)) {
            statement.setString(1, principalId);
            statement.setString(2, repositoryId.value().toString());
            statement.setString(3, permission.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    /** An exact stopped-service provisioning may be awaiting its stable web Group. */
    GroupId resolveAuthorizationParent(
            Connection connection, RepositoryId repositoryId) throws SQLException {
        AuthorizationParentRow authoritative = readAuthoritativeParent(
                connection, repositoryId);
        if (authoritative != null) {
            if (authoritative.parentRoute() == null) {
                throw integrity(
                        repositoryId,
                        RepositoryCatalogIntegrityException.Reason.PARENT_GROUP_MISSING);
            }
            requireNoMismatchingLegacyOverlap(connection, authoritative);
            return authoritative.parentGroupId();
        }
        LegacyDetailRow legacy = readLegacyDetail(connection, repositoryId);
        if (legacy == null) {
            throw integrity(
                    repositoryId,
                    RepositoryCatalogIntegrityException.Reason.PARENT_GROUP_MISSING);
        }
        requireNoAuthoritativeOverlap(connection, legacy);
        return resolveLegacyParentGroupId(connection, legacy);
    }

    private static AuthorizationParentRow readAuthoritativeParent(
            Connection connection, RepositoryId repositoryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository.parent_group_id,
                       repository.repository_name,
                       parent.canonical_route
                FROM namespace_repository_catalog repository
                LEFT JOIN namespace_group_catalog parent
                  ON parent.group_id = repository.parent_group_id
                WHERE repository.repository_id = ?
                """)) {
            statement.setString(1, repositoryId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new AuthorizationParentRow(
                        repositoryId,
                        GroupId.of(UUID.fromString(
                                result.getString("parent_group_id"))),
                        result.getString("repository_name"),
                        result.getString("canonical_route"));
            }
        }
    }

    private static AuthoritativeDetailRow readAuthoritativeDetail(
            Connection connection, RepositoryId repositoryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository.parent_group_id,
                       repository.repository_name,
                       repository.repository_kind,
                       repository.repository_state,
                       repository.created_at_epoch_ms,
                       parent.canonical_route
                FROM namespace_repository_catalog repository
                LEFT JOIN namespace_group_catalog parent
                  ON parent.group_id = repository.parent_group_id
                WHERE repository.repository_id = ?
                """)) {
            statement.setString(1, repositoryId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                String parentRoute = result.getString("canonical_route");
                if (parentRoute == null) {
                    throw integrity(
                            repositoryId,
                            RepositoryCatalogIntegrityException.Reason
                                    .PARENT_GROUP_MISSING);
                }
                try {
                    long millis = result.getLong("created_at_epoch_ms");
                    Optional<Instant> createdAt = result.wasNull() ? Optional.empty() : Optional.of(Instant.ofEpochMilli(millis));
                    return new AuthoritativeDetailRow(
                            repositoryId,
                            GroupId.of(UUID.fromString(
                                    result.getString("parent_group_id"))),
                            new RepositoryName(result.getString("repository_name")),
                            RepositoryKind.valueOf(
                                    result.getString("repository_kind")),
                            RepositoryState.valueOf(
                                    result.getString("repository_state")),
                            parentRoute, createdAt);
                } catch (IllegalArgumentException failure) {
                    throw integrity(
                            repositoryId,
                            RepositoryCatalogIntegrityException.Reason
                                    .INVALID_AUTHORITATIVE_ROW,
                            failure);
                }
            }
        }
    }

    private static LegacyDetailRow readLegacyDetail(
            Connection connection, RepositoryId repositoryId) throws SQLException {
        LegacyDetailRow exact = null;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, group_path, name, canonical_path
                FROM catalog_repository
                WHERE lower(repository_id) = ?
                ORDER BY repository_id COLLATE BINARY
                """)) {
            statement.setString(1, repositoryId.value().toString());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    requireExactCanonicalLegacyId(
                            repositoryId, results.getString("repository_id"));
                    if (exact != null) {
                        throw integrity(
                                repositoryId,
                                RepositoryCatalogIntegrityException.Reason
                                        .LEGACY_PROJECTION_INVALID);
                    }
                    exact = new LegacyDetailRow(
                            repositoryId,
                            results.getString("group_path"),
                            results.getString("name"),
                            results.getString("canonical_path"));
                }
            }
        }
        return exact;
    }

    private static void requireNoMismatchingLegacyOverlap(
            Connection connection, AuthoritativeDetailRow authoritative)
            throws SQLException {
        requireNoMismatchingLegacyOverlap(
                connection,
                new AuthorizationParentRow(
                        authoritative.repositoryId(),
                        authoritative.parentGroupId(),
                        authoritative.repositoryName().value(),
                        authoritative.parentRoute()));
    }

    private static void requireNoMismatchingLegacyOverlap(
            Connection connection, AuthorizationParentRow authoritative)
            throws SQLException {
        String repositoryId = authoritative.repositoryId().value().toString();
        String canonicalPath = authoritative.parentRoute()
                + "/" + authoritative.repositoryName();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT legacy.repository_id,
                       legacy.group_path,
                       legacy.name,
                       legacy.canonical_path
                FROM catalog_repository legacy
                WHERE lower(legacy.repository_id) = ?
                   OR (legacy.group_path = ? AND legacy.name = ?)
                   OR legacy.canonical_path = ?
                ORDER BY legacy.repository_id COLLATE BINARY
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, authoritative.parentRoute());
            statement.setString(3, authoritative.repositoryName());
            statement.setString(4, canonicalPath);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    String persistedId = results.getString("repository_id");
                    if (repositoryId.equals(
                            persistedId.toLowerCase(Locale.ROOT))) {
                        requireExactCanonicalLegacyId(
                                authoritative.repositoryId(), persistedId);
                    }
                    boolean exactOverlap = repositoryId.equals(persistedId)
                            && authoritative.parentRoute().equals(
                                    results.getString("group_path"))
                            && authoritative.repositoryName().equals(
                                    results.getString("name"))
                            && canonicalPath.equals(
                                    results.getString("canonical_path"));
                    if (!exactOverlap) {
                        throw integrity(
                                authoritative.repositoryId(),
                                RepositoryCatalogIntegrityException.Reason
                                        .LEGACY_OVERLAP_MISMATCH);
                    }
                }
            }
        }
    }

    private static void requireNoAuthoritativeOverlap(
            Connection connection, LegacyDetailRow legacy) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT authoritative.repository_id
                FROM namespace_repository_catalog authoritative
                JOIN namespace_group_catalog parent
                  ON parent.group_id = authoritative.parent_group_id
                WHERE authoritative.repository_id = ?
                   OR (parent.canonical_route = ?
                       AND authoritative.repository_name = ?)
                   OR parent.canonical_route || '/' ||
                      authoritative.repository_name = ?
                LIMIT 1
                """)) {
            statement.setString(1, legacy.repositoryId().value().toString());
            statement.setString(2, legacy.groupPath());
            statement.setString(3, legacy.repositoryName());
            statement.setString(4, legacy.canonicalPath());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw integrity(
                            new RepositoryId(UUID.fromString(
                                    result.getString("repository_id"))),
                            RepositoryCatalogIntegrityException.Reason
                                    .LEGACY_OVERLAP_MISMATCH);
                }
            }
        }
    }

    private static GroupId resolveLegacyParentGroupId(Connection connection, LegacyDetailRow legacy) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT group_id
                FROM namespace_group_catalog
                WHERE canonical_route = ?
                ORDER BY group_id
                LIMIT 2
                """)) {
            statement.setString(1, legacy.groupPath());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    if (hasExactVanillaProvisioning(connection, legacy)) {
                        legacy.projectionName();
                        return null;
                    }
                    throw integrity(
                            legacy.repositoryId(),
                            RepositoryCatalogIntegrityException.Reason
                                    .PARENT_GROUP_MISSING);
                }
                GroupId parentGroupId = GroupId.of(UUID.fromString(
                        result.getString("group_id")));
                if (result.next()) {
                    throw integrity(
                            legacy.repositoryId(),
                            RepositoryCatalogIntegrityException.Reason
                                    .PARENT_GROUP_MISSING);
                }
                return parentGroupId;
            }
        }
    }

    private static boolean hasExactVanillaProvisioning(Connection connection, LegacyDetailRow legacy) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1 FROM vanilla_repository_provisioning
                WHERE repository_id = ? AND canonical_path = ?
                """)) {
            statement.setString(1, legacy.repositoryId().value().toString());
            statement.setString(2, legacy.canonicalPath());
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    static void requireExactCanonicalLegacyId(
            RepositoryId expectedId, String persistedId) {
        if (!expectedId.value().toString().equals(persistedId)) {
            throw integrity(
                    expectedId,
                    RepositoryCatalogIntegrityException.Reason
                            .LEGACY_PROJECTION_INVALID);
        }
    }

    private static RepositoryCatalogIntegrityException integrity(
            RepositoryId repositoryId,
            RepositoryCatalogIntegrityException.Reason reason) {
        return new RepositoryCatalogIntegrityException(repositoryId, reason);
    }

    private static RepositoryCatalogIntegrityException integrity(
            RepositoryId repositoryId,
            RepositoryCatalogIntegrityException.Reason reason,
            Throwable cause) {
        return new RepositoryCatalogIntegrityException(repositoryId, reason, cause);
    }

    private record AuthorizationParentRow(
            RepositoryId repositoryId,
            GroupId parentGroupId,
            String repositoryName,
            String parentRoute) {
    }

    private record AuthoritativeDetailRow(
            RepositoryId repositoryId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind,
            RepositoryState repositoryState,
            String parentRoute,
            Optional<Instant> createdAt) {

        RepositoryDetailProjection toProjection() {
            return new RepositoryDetailProjection(
                    repositoryId,
                    parentGroupId,
                    repositoryName,
                    parentRoute + "/" + repositoryName.value(),
                    Optional.of(repositoryKind),
                    Optional.of(repositoryState), createdAt);
        }
    }

    private record LegacyDetailRow(
            RepositoryId repositoryId,
            String groupPath,
            String repositoryName,
            String canonicalPath) {

        RepositoryDetailProjection toProjection(GroupId parentGroupId) {
            return new RepositoryDetailProjection(repositoryId, parentGroupId, projectionName(), canonicalPath,
                    Optional.empty(), Optional.empty());
        }

        RepositoryName projectionName() {
            try {
                RepositoryName name = new RepositoryName(repositoryName);
                if (!(groupPath + "/" + name.value()).equals(canonicalPath)) {
                    throw new IllegalArgumentException(
                            "Legacy canonical path does not match exact parent/name");
                }
                return name;
            } catch (IllegalArgumentException failure) {
                throw integrity(
                        repositoryId,
                        RepositoryCatalogIntegrityException.Reason
                                .LEGACY_PROJECTION_INVALID,
                        failure);
            }
        }
    }
}
