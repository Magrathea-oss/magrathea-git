package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.LegacyVanillaAdmissionResult;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException.Reason;

/** One short SQLite validation-and-admission transaction for REQ-SQLITE-009. */
final class SqliteLegacyVanillaAdmissionTransaction {

    private SqliteLegacyVanillaAdmissionTransaction() {
    }

    static LegacyVanillaAdmissionResult execute(
            Connection connection, RepositoryId requestedId) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(requestedId, "requestedId");
        connection.setAutoCommit(false);
        try {
            Repository repository = validateEvidence(connection, requestedId);
            AdmissionState state = readAdmissionState(connection, repository);
            LegacyVanillaAdmissionResult.Effect effect;
            if (state == AdmissionState.ABSENT) {
                insertAdmissionState(connection, repository);
                effect = LegacyVanillaAdmissionResult.Effect.ADMITTED;
            } else {
                effect = LegacyVanillaAdmissionResult.Effect.REPLAYED;
            }
            connection.commit();
            return new LegacyVanillaAdmissionResult(repository, effect);
        } catch (SQLException failure) {
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        } catch (RuntimeException failure) {
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        }
    }

    static Repository validateEvidence(
            Connection connection, RepositoryId requestedId) throws SQLException {
        LegacyIdentity identity = validateLegacyIdentity(connection, requestedId);
        requireExactProvisioningEvidence(connection, requestedId, identity.canonicalRoute());
        requireNoGovernedEvidence(connection, requestedId);
        return Repository.admitRecoveryRequired(requestedId, identity.parentId(), identity.name(), RepositoryKind.VANILLA);
    }

    static LegacyIdentity validateLegacyIdentity(Connection connection, RepositoryId requestedId) throws SQLException {
        LegacyRow legacy = readExactLegacyRow(connection, requestedId);
        RepositoryName name = exactRepositoryName(requestedId, legacy.name());
        String expectedCanonicalRoute = legacy.groupPath() + "/" + name.value();
        if (!requestedId.value().toString().equals(legacy.repositoryId())
                || legacy.groupPath() == null
                || legacy.groupPath().isBlank()
                || !expectedCanonicalRoute.equals(legacy.canonicalPath())) {
            throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
        }

        GroupId parentId = readUniqueStableParent(
                connection, requestedId, legacy.groupPath());
        requireOneRouteReservation(
                connection, requestedId, legacy.groupPath(), name.value());
        requireNoCompetingRouteClaim(
                connection, requestedId, parentId, legacy, name.value());
        return new LegacyIdentity(parentId, name, legacy.canonicalPath());
    }

    record LegacyIdentity(GroupId parentId, RepositoryName name, String canonicalRoute) {}

    private static LegacyRow readExactLegacyRow(
            Connection connection, RepositoryId requestedId) throws SQLException {
        List<LegacyRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, group_path, name, canonical_path
                FROM catalog_repository
                WHERE lower(repository_id) = ? LIMIT 2
                """)) {
            statement.setString(1, requestedId.value().toString());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    rows.add(new LegacyRow(
                            results.getString("repository_id"),
                            results.getString("group_path"),
                            results.getString("name"),
                            results.getString("canonical_path")));
                }
            }
        }
        if (rows.size() != 1) {
            throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
        }
        return rows.getFirst();
    }

    private static RepositoryName exactRepositoryName(
            RepositoryId requestedId, String rawName) {
        try {
            return new RepositoryName(rawName);
        } catch (IllegalArgumentException failure) {
            throw integrity(
                    requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID, failure);
        }
    }

    private static GroupId readUniqueStableParent(
            Connection connection,
            RepositoryId requestedId,
            String parentRoute) throws SQLException {
        String rawParentId;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT candidate.group_id, EXISTS (
                    SELECT 1 FROM namespace_group_catalog other
                    WHERE other.group_id = candidate.group_id COLLATE NOCASE
                      AND other.group_id <> candidate.group_id
                ) AS has_id_alias
                FROM namespace_group_catalog candidate
                WHERE candidate.canonical_route = ?
                LIMIT 2
                """)) {
            statement.setString(1, parentRoute);
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next() || results.getBoolean("has_id_alias")) {
                    throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
                }
                rawParentId = results.getString("group_id");
                if (rawParentId == null || results.next()) {
                    throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
                }
            }
        }
        try {
            UUID parsed = UUID.fromString(rawParentId);
            if (!parsed.toString().equals(rawParentId)) {
                throw new IllegalArgumentException("Non-canonical GroupId");
            }
            return GroupId.of(parsed);
        } catch (IllegalArgumentException failure) {
            throw integrity(
                    requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID, failure);
        }
    }

    private static void requireOneRouteReservation(
            Connection connection,
            RepositoryId requestedId,
            String parentRoute,
            String repositoryName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM namespace_sibling_reservation
                WHERE parent_scope = ? AND sibling_slug = ?
                """)) {
            statement.setString(1, parentRoute);
            statement.setString(2, repositoryName);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || result.getInt(1) != 1) {
                    throw integrity(requestedId, Reason.LEGACY_VANILLA_ROUTE_CONFLICT);
                }
            }
        }
    }

    private static void requireNoCompetingRouteClaim(
            Connection connection,
            RepositoryId requestedId,
            GroupId parentId,
            LegacyRow legacy,
            String repositoryName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT
                    (SELECT COUNT(*)
                     FROM namespace_group
                     WHERE path = ?),
                    (SELECT COUNT(*)
                     FROM namespace_group_catalog
                     WHERE canonical_route = ?
                        OR (parent_group_id = ? AND slug = ?)),
                    (SELECT COUNT(*)
                     FROM catalog_repository
                     WHERE repository_id <> ?
                       AND ((group_path = ? AND name = ?)
                            OR canonical_path = ?))
                """)) {
            statement.setString(1, legacy.canonicalPath());
            statement.setString(2, legacy.canonicalPath());
            statement.setString(3, parentId.value().toString());
            statement.setString(4, repositoryName);
            statement.setString(5, requestedId.value().toString());
            statement.setString(6, legacy.groupPath());
            statement.setString(7, repositoryName);
            statement.setString(8, legacy.canonicalPath());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()
                        || result.getInt(1) != 0
                        || result.getInt(2) != 0
                        || result.getInt(3) != 0) {
                    throw integrity(requestedId, Reason.LEGACY_VANILLA_ROUTE_CONFLICT);
                }
            }
        }
    }

    static void requireExactProvisioningEvidence(
            Connection connection,
            RepositoryId requestedId,
            String canonicalRoute) throws SQLException {
        List<ProvisioningRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, canonical_path, principal_id, key_fingerprint
                FROM vanilla_repository_provisioning
                WHERE lower(repository_id) = ? OR canonical_path = ? LIMIT 2
                """)) {
            statement.setString(1, requestedId.value().toString());
            statement.setString(2, canonicalRoute);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    rows.add(new ProvisioningRow(
                            results.getString("repository_id"),
                            results.getString("canonical_path"),
                            results.getString("principal_id"),
                            results.getString("key_fingerprint")));
                }
            }
        }
        if (rows.size() != 1) {
            throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
        }
        ProvisioningRow evidence = rows.getFirst();
        if (!requestedId.value().toString().equals(evidence.repositoryId())
                || !canonicalRoute.equals(evidence.canonicalPath())
                || evidence.principalId() == null
                || evidence.principalId().isBlank()
                || evidence.keyFingerprint() == null
                || !evidence.keyFingerprint().matches("[0-9a-f]{64}")) {
            throw integrity(requestedId, Reason.LEGACY_VANILLA_EVIDENCE_INVALID);
        }
    }

    private static void requireNoGovernedEvidence(
            Connection connection, RepositoryId requestedId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM repository_governance_metadata
                WHERE lower(repository_id) = ?
                """)) {
            statement.setString(1, requestedId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || result.getInt(1) != 0) {
                    throw integrity(
                            requestedId,
                            Reason.LEGACY_VANILLA_GOVERNED_EVIDENCE_PRESENT);
                }
            }
        }
    }

    private static AdmissionState readAdmissionState(
            Connection connection, Repository repository) throws SQLException {
        List<AuthoritativeRow> repositories = readAuthoritativeClaims(connection, repository);
        List<ReservationRow> reservations = readStableReservationClaims(connection, repository);
        if (repositories.isEmpty() && reservations.isEmpty()) {
            return AdmissionState.ABSENT;
        }
        if (isExactAuthoritativeReplay(repositories, repository)
                && isExactReservationReplay(reservations, repository)) {
            return AdmissionState.EXACT;
        }
        if (repositories.isEmpty() || reservations.isEmpty()) {
            throw integrity(repository.id(), Reason.LEGACY_ADMISSION_PARTIAL_STATE);
        }
        throw integrity(repository.id(), Reason.LEGACY_ADMISSION_REPLAY_MISMATCH);
    }

    private static List<AuthoritativeRow> readAuthoritativeClaims(
            Connection connection, Repository repository) throws SQLException {
        List<AuthoritativeRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, parent_group_id, repository_name,
                       repository_kind, repository_state
                FROM namespace_repository_catalog
                WHERE repository_id = ?
                   OR (parent_group_id = ? AND repository_name = ?)
                """)) {
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, repository.parentId().value().toString());
            statement.setString(3, repository.name().value());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    rows.add(new AuthoritativeRow(
                            results.getString("repository_id"),
                            results.getString("parent_group_id"),
                            results.getString("repository_name"),
                            results.getString("repository_kind"),
                            results.getString("repository_state")));
                }
            }
        }
        return List.copyOf(rows);
    }

    private static List<ReservationRow> readStableReservationClaims(
            Connection connection, Repository repository) throws SQLException {
        List<ReservationRow> rows = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT parent_group_id, admitted_name, owner_type, owner_id
                FROM namespace_stable_sibling_reservation
                WHERE owner_id = ?
                   OR (parent_group_id = ? AND admitted_name = ?)
                """)) {
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, repository.parentId().value().toString());
            statement.setString(3, repository.name().value());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    rows.add(new ReservationRow(
                            results.getString("parent_group_id"),
                            results.getString("admitted_name"),
                            results.getString("owner_type"),
                            results.getString("owner_id")));
                }
            }
        }
        return List.copyOf(rows);
    }

    private static boolean isExactAuthoritativeReplay(
            List<AuthoritativeRow> rows, Repository repository) {
        if (rows.size() != 1) {
            return false;
        }
        AuthoritativeRow row = rows.getFirst();
        return repository.id().value().toString().equals(row.repositoryId())
                && repository.parentId().value().toString().equals(row.parentGroupId())
                && repository.name().value().equals(row.repositoryName())
                && RepositoryKind.VANILLA.name().equals(row.repositoryKind())
                && RepositoryState.RECOVERY_REQUIRED.name().equals(row.repositoryState());
    }

    private static boolean isExactReservationReplay(
            List<ReservationRow> rows, Repository repository) {
        if (rows.size() != 1) {
            return false;
        }
        ReservationRow row = rows.getFirst();
        return repository.parentId().value().toString().equals(row.parentGroupId())
                && repository.name().value().equals(row.admittedName())
                && "REPOSITORY".equals(row.ownerType())
                && repository.id().value().toString().equals(row.ownerId());
    }

    private static void insertAdmissionState(
            Connection connection, Repository repository) throws SQLException {
        try {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO namespace_repository_catalog(
                        repository_id, parent_group_id, repository_name,
                        repository_kind, repository_state)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, repository.id().value().toString());
                statement.setString(2, repository.parentId().value().toString());
                statement.setString(3, repository.name().value());
                statement.setString(4, RepositoryKind.VANILLA.name());
                statement.setString(5, RepositoryState.RECOVERY_REQUIRED.name());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Authoritative Repository admission affected no row");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO namespace_stable_sibling_reservation(
                        parent_group_id, admitted_name, owner_type, owner_id)
                    VALUES (?, ?, 'REPOSITORY', ?)
                    """)) {
                statement.setString(1, repository.parentId().value().toString());
                statement.setString(2, repository.name().value());
                statement.setString(3, repository.id().value().toString());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Stable Repository reservation affected no row");
                }
            }
        } catch (SQLException failure) {
            if (isConstraintViolation(failure)) {
                throw integrity(
                        repository.id(), Reason.LEGACY_ADMISSION_REPLAY_MISMATCH, failure);
            }
            throw failure;
        }
    }

    private static boolean isConstraintViolation(SQLException failure) {
        return (failure.getErrorCode() & 0xff) == 19
                || "23000".equals(failure.getSQLState());
    }

    private static RepositoryCatalogIntegrityException integrity(
            RepositoryId repositoryId, Reason reason) {
        return new RepositoryCatalogIntegrityException(repositoryId, reason);
    }

    private static RepositoryCatalogIntegrityException integrity(
            RepositoryId repositoryId, Reason reason, Throwable cause) {
        return new RepositoryCatalogIntegrityException(repositoryId, reason, cause);
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, SQLException originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, RuntimeException originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    private enum AdmissionState {
        ABSENT,
        EXACT
    }

    private record LegacyRow(
            String repositoryId,
            String groupPath,
            String name,
            String canonicalPath) {
    }

    private record ProvisioningRow(
            String repositoryId,
            String canonicalPath,
            String principalId,
            String keyFingerprint) {
    }

    private record AuthoritativeRow(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
    }

    private record ReservationRow(
            String parentGroupId,
            String admittedName,
            String ownerType,
            String ownerId) {
    }
}
