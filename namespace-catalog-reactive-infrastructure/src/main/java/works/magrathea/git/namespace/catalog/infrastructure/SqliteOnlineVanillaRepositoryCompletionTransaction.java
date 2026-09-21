package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryRoute;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.PathSafety;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.RepositoryShape;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.StorageAddress;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.TenantContent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.Verification;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntegrityException.Reason;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Status;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;

/**
 * Purpose-specific SQLite INTENT loader and conditional completion transaction for
 * {@code REQ-REPO-005}.
 *
 * <p>The WAL remains a WAL/idempotency/exact-result store and the Repository row remains current
 * aggregate state. This adapter is not an event store, audit store, outbox, provisioning store,
 * or projection. Blocking JDBC work is lazy and isolated on a bounded scheduler.</p>
 */
public final class SqliteOnlineVanillaRepositoryCompletionTransaction
        implements OnlineVanillaRepositoryCompletionIntentPort,
                OnlineVanillaRepositoryCompletionPort,
                AutoCloseable {

    private static final int BUSY_TIMEOUT_MILLISECONDS = 5_000;
    private static final long INTENT_REVISION = 1L;
    private static final long COMPLETED_REVISION = 2L;

    private final String jdbcUrl;
    private final Scheduler blockingScheduler;
    private volatile boolean schemaReady;

    public SqliteOnlineVanillaRepositoryCompletionTransaction(
            String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        if (threadCap < 1 || queueCap < 1) {
            throw new IllegalArgumentException("SQLite scheduler bounds must be positive");
        }
        blockingScheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "online-vanilla-completion-sqlite");
    }

    /** Idempotently admits the existing versioned creation-WAL schema. */
    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open()) {
                // Opening validates or admits the schema.
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Intent> loadExactIntent(UUID idempotencyKey) {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        return blocking(() -> {
            try (Connection connection = open()) {
                WalRow row = readWal(connection, idempotencyKey);
                if (row == null) {
                    throw integrity(idempotencyKey, Reason.INTENT_NOT_AVAILABLE);
                }
                return toExactIntent(idempotencyKey, row);
            }
        });
    }

    @Override
    public Mono<Result> complete(Request request) {
        Objects.requireNonNull(request, "request");
        return blocking(() -> {
            try (Connection connection = open()) {
                return executeCompletion(connection, request);
            }
        });
    }

    private Result executeCompletion(Connection connection, Request request)
            throws SQLException {
        connection.setAutoCommit(false);
        try {
            Intent supplied = request.intent();
            WalRow row = readWal(connection, supplied.idempotencyKey());
            if (row == null) {
                throw integrity(supplied.idempotencyKey(), Reason.INTENT_NOT_AVAILABLE);
            }
            Intent retained = toExactIntent(supplied.idempotencyKey(), row);
            if (!supplied.equals(retained)) {
                throw integrity(
                        supplied.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
            }

            Repository recoveryAggregate = requireExactRecoveryAggregate(connection, supplied);
            requireExactReservation(connection, supplied);
            requireExactCreatorGrants(connection, supplied);
            requireTrustedStorageVerification(supplied, request.storageVerification());
            requireCanonicalRouteMatchesCurrentParent(connection, supplied);

            RepositoryReadinessVerification readinessVerification =
                    new RepositoryReadinessVerification(
                            recoveryAggregate.id(),
                            recoveryAggregate.parentId(),
                            recoveryAggregate.name(),
                            recoveryAggregate.kind());
            Repository readyAggregate =
                    recoveryAggregate.transitionToReady(readinessVerification);

            conditionallyUpdateAggregate(connection, supplied);
            conditionallyCompleteWal(connection, supplied);
            connection.commit();
            return new Result(
                    readyAggregate,
                    readinessVerification,
                    supplied.canonicalRoute(),
                    COMPLETED_REVISION);
        } catch (SQLException failure) {
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        } catch (RuntimeException failure) {
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        }
    }

    private static WalRow readWal(Connection connection, UUID idempotencyKey)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT idempotency_key, contract_version, request_fingerprint,
                       principal_id, parent_group_id, repository_name,
                       repository_kind, repository_id, canonical_route,
                       status, result_repository_state, revision, blocked_reason
                FROM vanilla_repository_creation_wal
                WHERE idempotency_key = ?
                """)) {
            statement.setString(1, idempotencyKey.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                WalRow row = new WalRow(
                        result.getString("idempotency_key"),
                        result.getInt("contract_version"),
                        result.getString("request_fingerprint"),
                        result.getString("principal_id"),
                        result.getString("parent_group_id"),
                        result.getString("repository_name"),
                        result.getString("repository_kind"),
                        result.getString("repository_id"),
                        result.getString("canonical_route"),
                        result.getString("status"),
                        result.getString("result_repository_state"),
                        result.getLong("revision"),
                        result.getString("blocked_reason"));
                if (result.next()) {
                    throw new SQLException("Ambiguous online creation INTENT");
                }
                return row;
            }
        }
    }

    private static Intent toExactIntent(UUID requestedKey, WalRow row) {
        try {
            UUID retainedKey = canonicalUuid(row.idempotencyKey());
            if (!requestedKey.equals(retainedKey)
                    || row.blockedReason() != null
                    || !"INTENT".equals(row.status())
                    || !"RECOVERY_REQUIRED".equals(row.resultRepositoryState())
                    || row.revision() != INTENT_REVISION) {
                throw integrity(requestedKey, Reason.INTENT_NOT_AVAILABLE);
            }
            return new Intent(
                    retainedKey,
                    row.contractVersion(),
                    row.requestFingerprint(),
                    canonicalUuid(row.principalId()),
                    GroupId.of(canonicalUuid(row.parentGroupId())),
                    new RepositoryName(row.repositoryName()),
                    RepositoryKind.valueOf(row.repositoryKind()),
                    new RepositoryId(canonicalUuid(row.repositoryId())),
                    row.canonicalRoute(),
                    Status.INTENT,
                    RepositoryState.RECOVERY_REQUIRED,
                    row.revision());
        } catch (OnlineVanillaRepositoryCompletionIntegrityException failure) {
            throw failure;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw integrity(requestedKey, Reason.INVALID_FROZEN_RESULT, failure);
        }
    }

    private static Repository requireExactRecoveryAggregate(
            Connection connection, Intent intent) throws SQLException {
        Repository expected = Repository.admitRecoveryRequired(
                intent.repositoryId(),
                intent.parentGroupId(),
                intent.repositoryName(),
                intent.repositoryKind());
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, parent_group_id, repository_name,
                       repository_kind, repository_state
                FROM namespace_repository_catalog
                WHERE repository_id = ?
                   OR (parent_group_id = ? AND repository_name = ?)
                LIMIT 2
                """)) {
            statement.setString(1, intent.repositoryId().value().toString());
            statement.setString(2, intent.parentGroupId().value().toString());
            statement.setString(3, intent.repositoryName().value());
            int count = 0;
            boolean exact = false;
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    count++;
                    exact = intent.repositoryId().value().toString().equals(
                                    result.getString("repository_id"))
                            && intent.parentGroupId().value().toString().equals(
                                    result.getString("parent_group_id"))
                            && intent.repositoryName().value().equals(
                                    result.getString("repository_name"))
                            && intent.repositoryKind().name().equals(
                                    result.getString("repository_kind"))
                            && RepositoryState.RECOVERY_REQUIRED.name().equals(
                                    result.getString("repository_state"));
                }
            }
            if (count != 1 || !exact) {
                throw integrity(
                        intent.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
            }
        }
        return expected;
    }

    private static void requireExactReservation(Connection connection, Intent intent)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT parent_group_id, admitted_name, owner_type, owner_id
                FROM namespace_stable_sibling_reservation
                WHERE owner_id = ?
                   OR (parent_group_id = ? AND admitted_name = ?)
                LIMIT 2
                """)) {
            statement.setString(1, intent.repositoryId().value().toString());
            statement.setString(2, intent.parentGroupId().value().toString());
            statement.setString(3, intent.repositoryName().value());
            int count = 0;
            boolean exact = false;
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    count++;
                    exact = intent.parentGroupId().value().toString().equals(
                                    result.getString("parent_group_id"))
                            && intent.repositoryName().value().equals(
                                    result.getString("admitted_name"))
                            && "REPOSITORY".equals(result.getString("owner_type"))
                            && intent.repositoryId().value().toString().equals(
                                    result.getString("owner_id"));
                }
            }
            if (count != 1 || !exact) {
                throw integrity(
                        intent.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
            }
        }
    }

    private static void requireExactCreatorGrants(Connection connection, Intent intent)
            throws SQLException {
        List<GrantRow> actual = new ArrayList<>(3);
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT principal_id, permission
                FROM current_repository_permission_grant
                WHERE repository_id = ?
                ORDER BY principal_id, permission
                LIMIT 3
                """)) {
            statement.setString(1, intent.repositoryId().value().toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    actual.add(new GrantRow(
                            result.getString("principal_id"),
                            result.getString("permission")));
                }
            }
        }
        List<GrantRow> expected = new ArrayList<>(List.of(
                new GrantRow(intent.principalId().toString(), "REPOSITORY_READ"),
                new GrantRow(intent.principalId().toString(), "REPOSITORY_PUSH")));
        expected.sort(Comparator.comparing(GrantRow::principalId)
                .thenComparing(GrantRow::permission));
        if (!expected.equals(actual)) {
            throw integrity(
                    intent.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
        }
    }

    private static void requireTrustedStorageVerification(
            Intent intent, Verification verification) {
        boolean exact = intent.repositoryId().equals(verification.repositoryId())
                && verification.storageAddress()
                        == StorageAddress
                                .URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY
                && verification.pathSafety() == PathSafety.NON_SYMBOLIC_LINK
                && verification.repositoryShape()
                        == RepositoryShape.BARE_FORMAT_1_REFTABLE
                && "refs/heads/main".equals(verification.symbolicHeadTarget())
                && verification.tenantRefs() == TenantContent.EMPTY
                && verification.tenantObjects() == TenantContent.EMPTY;
        if (!exact) {
            throw integrity(
                    intent.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
        }
    }

    private static void requireCanonicalRouteMatchesCurrentParent(
            Connection connection, Intent intent) throws SQLException {
        String parentRoute = readCurrentParentRoute(
                connection, intent.parentGroupId(), intent.idempotencyKey());
        String authoritative = RepositoryRoute
                .forRepositoryName(
                        new GroupRoute(List.of(parentRoute.split("/", -1))),
                        intent.repositoryName())
                .canonicalPath();
        if (!authoritative.equals(intent.canonicalRoute())) {
            throw integrity(
                    intent.idempotencyKey(), Reason.COMPLETION_EVIDENCE_MISMATCH);
        }
    }

    private static String readCurrentParentRoute(
            Connection connection, GroupId parentGroupId, UUID idempotencyKey)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT canonical_route
                FROM namespace_group_catalog
                WHERE group_id = ?
                """)) {
            statement.setString(1, parentGroupId.value().toString());
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw integrity(
                            idempotencyKey, Reason.COMPLETION_EVIDENCE_MISMATCH);
                }
                String route = results.getString("canonical_route");
                if (results.next()
                        || route == null
                        || route.isBlank()
                        || List.of(route.split("/", -1)).stream().anyMatch(String::isBlank)
                        || !route.equals(String.join("/", route.split("/", -1)))) {
                    throw integrity(
                            idempotencyKey, Reason.COMPLETION_EVIDENCE_MISMATCH);
                }
                return route;
            }
        }
    }

    private static void conditionallyUpdateAggregate(
            Connection connection, Intent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE namespace_repository_catalog
                SET repository_state = 'READY'
                WHERE repository_id = ?
                  AND parent_group_id = ?
                  AND repository_name = ?
                  AND repository_kind = 'VANILLA'
                  AND repository_state = 'RECOVERY_REQUIRED'
                """)) {
            statement.setString(1, intent.repositoryId().value().toString());
            statement.setString(2, intent.parentGroupId().value().toString());
            statement.setString(3, intent.repositoryName().value());
            requireConditionalWrite(statement, intent);
        }
    }

    private static void conditionallyCompleteWal(Connection connection, Intent intent)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE vanilla_repository_creation_wal
                SET status = 'COMPLETED',
                    result_repository_state = 'READY',
                    revision = 2
                WHERE idempotency_key = ?
                  AND contract_version = ?
                  AND request_fingerprint = ?
                  AND principal_id = ?
                  AND parent_group_id = ?
                  AND repository_name = ?
                  AND repository_kind = 'VANILLA'
                  AND repository_id = ?
                  AND canonical_route = ?
                  AND status = 'INTENT'
                  AND result_repository_state = 'RECOVERY_REQUIRED'
                  AND revision = 1
                  AND blocked_reason IS NULL
                """)) {
            int parameter = 1;
            statement.setString(parameter++, intent.idempotencyKey().toString());
            statement.setInt(parameter++, intent.contractVersion());
            statement.setString(parameter++, intent.requestFingerprint());
            statement.setString(parameter++, intent.principalId().toString());
            statement.setString(parameter++, intent.parentGroupId().value().toString());
            statement.setString(parameter++, intent.repositoryName().value());
            statement.setString(parameter++, intent.repositoryId().value().toString());
            statement.setString(parameter, intent.canonicalRoute());
            requireConditionalWrite(statement, intent);
        }
    }

    private static void requireConditionalWrite(
            PreparedStatement statement, Intent intent) throws SQLException {
        if (statement.executeUpdate() != 1) {
            throw integrity(
                    intent.idempotencyKey(), Reason.CONDITIONAL_COMPLETION_CONFLICT);
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MILLISECONDS);
            }
            ensureSchema(connection);
            return connection;
        } catch (SQLException | RuntimeException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private void ensureSchema(Connection connection) throws SQLException {
        if (schemaReady) {
            return;
        }
        synchronized (this) {
            if (!schemaReady) {
                SqliteOnlineVanillaRepositoryCreationWalSchema.ensure(connection);
                schemaReady = true;
            }
        }
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::execute).subscribeOn(blockingScheduler);
    }

    private static UUID canonicalUuid(String raw) {
        UUID parsed = UUID.fromString(raw);
        if (!parsed.toString().equals(raw)) {
            throw new IllegalArgumentException("Non-canonical UUID");
        }
        return parsed;
    }

    private static OnlineVanillaRepositoryCompletionIntegrityException integrity(
            UUID key, Reason reason) {
        return new OnlineVanillaRepositoryCompletionIntegrityException(key, reason);
    }

    private static OnlineVanillaRepositoryCompletionIntegrityException integrity(
            UUID key, Reason reason, Throwable cause) {
        return new OnlineVanillaRepositoryCompletionIntegrityException(key, reason, cause);
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, Throwable originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    @Override
    public void close() {
        blockingScheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T execute() throws Exception;
    }

    private record WalRow(
            String idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            String principalId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryId,
            String canonicalRoute,
            String status,
            String resultRepositoryState,
            long revision,
            String blockedReason) {
    }

    private record GrantRow(String principalId, String permission) {
    }
}
