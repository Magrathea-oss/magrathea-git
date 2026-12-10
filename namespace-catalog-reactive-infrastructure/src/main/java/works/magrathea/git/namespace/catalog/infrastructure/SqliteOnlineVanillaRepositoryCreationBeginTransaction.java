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
import java.util.function.Supplier;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryRoute;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException.Reason;

/**
 * One purpose-specific SQLite transaction for REQ-SQLITE-011 begin/INTENT replay and
 * REQ-REPO-007 completed-result replay.
 *
 * <p>This adapter persists current aggregate, reservation, and grant state together with a
 * WAL/idempotency/exact-result INTENT. Completed replay validates the retained READY aggregate and
 * stable reservation read-only; mutable current grants remain outside that historical result. It
 * is not an event store, outbox, audit store, provisioning store, or governance store. Blocking
 * JDBC work is lazy and isolated on a bounded scheduler.</p>
 */
public final class SqliteOnlineVanillaRepositoryCreationBeginTransaction
        implements OnlineVanillaRepositoryCreationBeginPort, AutoCloseable {

    private static final int BUSY_TIMEOUT_MILLISECONDS = 5_000;
    private static final long INITIAL_REVISION = 1L;
    private static final long COMPLETED_REVISION = 2L;

    private final String jdbcUrl;
    private final Scheduler blockingScheduler;
    private final Supplier<UUID> repositoryIdSupplier;
    private volatile boolean schemaReady;

    public SqliteOnlineVanillaRepositoryCreationBeginTransaction(
            String jdbcUrl, int threadCap, int queueCap) {
        this(jdbcUrl, threadCap, queueCap, UUID::randomUUID);
    }

    /** Constructor supporting an explicit infrastructure identity source. */
    public SqliteOnlineVanillaRepositoryCreationBeginTransaction(
            String jdbcUrl,
            int threadCap,
            int queueCap,
            Supplier<UUID> repositoryIdSupplier) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        if (threadCap < 1 || queueCap < 1) {
            throw new IllegalArgumentException("SQLite scheduler bounds must be positive");
        }
        this.repositoryIdSupplier = Objects.requireNonNull(
                repositoryIdSupplier, "repositoryIdSupplier");
        this.blockingScheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "online-vanilla-creation-sqlite");
    }

    /** Idempotently admits the versioned WAL schema on the bounded JDBC scheduler. */
    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open()) {
                // Opening validates or admits the schema.
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Result> begin(Request request) {
        Objects.requireNonNull(request, "request");
        return blocking(() -> {
            try (Connection connection = open()) {
                return execute(connection, request);
            }
        });
    }

    private Result execute(Connection connection, Request request) throws SQLException {
        try (Statement transaction = connection.createStatement()) {
            // Reserve the writer before reading the WAL and shared sibling ownership.
            transaction.execute("BEGIN IMMEDIATE");
            try {
                WalRow retained = readWal(connection, request.idempotencyKey());
                Result result = retained == null
                        ? beginFresh(connection, request)
                        : replayExact(connection, request, retained);
                transaction.execute("COMMIT");
                return result;
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingOriginalFailure(transaction, failure);
                throw failure;
            }
        }
    }

    private Result beginFresh(Connection connection, Request request) throws SQLException {
        UUID allocatedValue = Objects.requireNonNull(
                repositoryIdSupplier.get(), "repositoryIdSupplier returned null");
        RepositoryId repositoryId = new RepositoryId(allocatedValue);
        Repository repository = Repository.admitRecoveryRequired(
                repositoryId,
                request.parentGroupId(),
                request.repositoryName(),
                request.repositoryKind());
        String parentRoute = readCurrentParentRoute(connection, request);
        String canonicalRoute = deriveCanonicalRoute(parentRoute, request);
        requireNoFreshConflicts(connection, request, repositoryId, parentRoute, canonicalRoute);

        try {
            insertRepository(connection, repository);
            insertStableReservation(connection, repository);
            insertCreatorGrant(connection, request, repositoryId, "REPOSITORY_READ");
            insertCreatorGrant(connection, request, repositoryId, "REPOSITORY_PUSH");
            insertWal(connection, request, repositoryId, canonicalRoute);
        } catch (SQLException failure) {
            if (isConstraintViolation(failure)) {
                throw integrity(request, Reason.PARTIAL_OR_MISMATCHING_STATE, failure);
            }
            throw failure;
        }
        return new Result(repository, canonicalRoute, INITIAL_REVISION, Effect.STARTED);
    }

    private Result replayExact(Connection connection, Request request, WalRow wal)
            throws SQLException {
        requireExactRequest(request, wal);
        RepositoryId repositoryId = parseRepositoryId(request, wal.repositoryId());
        if ("INTENT".equals(wal.status())) {
            return replayRecoveryResult(connection, request, wal, repositoryId);
        }
        if ("COMPLETED".equals(wal.status())) {
            return replayCompletedResult(connection, request, wal, repositoryId);
        }
        throw integrity(request, Reason.INVALID_PERSISTED_RESULT);
    }

    private Result replayRecoveryResult(
            Connection connection, Request request, WalRow wal, RepositoryId repositoryId)
            throws SQLException {
        if (!RepositoryState.RECOVERY_REQUIRED.name().equals(
                        wal.resultRepositoryState())
                || wal.revision() != INITIAL_REVISION
                || wal.blockedReason() != null) {
            throw integrity(request, Reason.INVALID_PERSISTED_RESULT);
        }
        Repository recoveryRepository = Repository.admitRecoveryRequired(
                repositoryId,
                request.parentGroupId(),
                request.repositoryName(),
                request.repositoryKind());
        String canonicalRoute = requireExactCanonicalRoute(connection, request, wal);
        requireExactAggregate(connection, request, recoveryRepository);
        requireExactReservation(connection, request, recoveryRepository);
        requireExactCreatorGrants(connection, request, repositoryId);
        return new Result(
                recoveryRepository, canonicalRoute, wal.revision(), Effect.REPLAYED);
    }

    private Result replayCompletedResult(
            Connection connection, Request request, WalRow wal, RepositoryId repositoryId)
            throws SQLException {
        if (!RepositoryState.READY.name().equals(wal.resultRepositoryState())
                || wal.revision() != COMPLETED_REVISION
                || wal.blockedReason() != null) {
            throw integrity(request, Reason.INVALID_PERSISTED_RESULT);
        }
        Repository recoveryRepository = Repository.admitRecoveryRequired(
                repositoryId,
                request.parentGroupId(),
                request.repositoryName(),
                request.repositoryKind());
        RepositoryReadinessVerification readinessVerification =
                new RepositoryReadinessVerification(
                        recoveryRepository.id(),
                        recoveryRepository.parentId(),
                        recoveryRepository.name(),
                        recoveryRepository.kind());
        Repository readyRepository =
                recoveryRepository.transitionToReady(readinessVerification);
        String canonicalRoute = requireExactCanonicalRoute(connection, request, wal);
        requireExactAggregate(connection, request, readyRepository);
        requireExactReservation(connection, request, readyRepository);
        return new Result(
                readyRepository, canonicalRoute, wal.revision(), Effect.REPLAYED);
    }

    private static String requireExactCanonicalRoute(
            Connection connection, Request request, WalRow wal) throws SQLException {
        String parentRoute = readCurrentParentRoute(connection, request);
        String canonicalRoute = deriveCanonicalRoute(parentRoute, request);
        if (!canonicalRoute.equals(wal.canonicalRoute())) {
            throw integrity(request, Reason.PARTIAL_OR_MISMATCHING_STATE);
        }
        return canonicalRoute;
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
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    return null;
                }
                WalRow row = new WalRow(
                        results.getString("idempotency_key"),
                        results.getInt("contract_version"),
                        results.getString("request_fingerprint"),
                        results.getString("principal_id"),
                        results.getString("parent_group_id"),
                        results.getString("repository_name"),
                        results.getString("repository_kind"),
                        results.getString("repository_id"),
                        results.getString("canonical_route"),
                        results.getString("status"),
                        results.getString("result_repository_state"),
                        results.getLong("revision"),
                        results.getString("blocked_reason"));
                if (results.next()) {
                    throw new SQLException("Ambiguous idempotency-key result");
                }
                return row;
            }
        }
    }

    private static void requireExactRequest(Request request, WalRow wal) {
        boolean exact = request.idempotencyKey().toString().equals(wal.idempotencyKey())
                && request.contractVersion() == wal.contractVersion()
                && request.requestFingerprint().equals(wal.requestFingerprint())
                && request.principalId().toString().equals(wal.principalId())
                && request.parentGroupId().value().toString().equals(wal.parentGroupId())
                && request.repositoryName().value().equals(wal.repositoryName())
                && request.repositoryKind().name().equals(wal.repositoryKind());
        if (!exact) {
            throw integrity(request, Reason.REQUEST_FINGERPRINT_CONFLICT);
        }
    }

    private static RepositoryId parseRepositoryId(Request request, String rawRepositoryId) {
        try {
            UUID parsed = UUID.fromString(rawRepositoryId);
            if (!parsed.toString().equals(rawRepositoryId)) {
                throw new IllegalArgumentException("Non-canonical RepositoryId");
            }
            return new RepositoryId(parsed);
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw integrity(request, Reason.INVALID_PERSISTED_RESULT, failure);
        }
    }

    private static String readCurrentParentRoute(Connection connection, Request request)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT canonical_route
                FROM namespace_group_catalog
                WHERE group_id = ?
                """)) {
            statement.setString(1, request.parentGroupId().value().toString());
            try (ResultSet results = statement.executeQuery()) {
                if (!results.next()) {
                    throw integrity(request, Reason.PARENT_GROUP_MISSING);
                }
                String route = results.getString("canonical_route");
                if (results.next() || route == null || route.isBlank()) {
                    throw integrity(request, Reason.PARENT_GROUP_MISSING);
                }
                List<String> segments = List.of(route.split("/", -1));
                if (segments.stream().anyMatch(String::isBlank)
                        || !new NamespacePath(segments).canonicalPath().equals(route)) {
                    throw integrity(request, Reason.PARENT_GROUP_MISSING);
                }
                return route;
            }
        }
    }

    private static String deriveCanonicalRoute(String parentRoute, Request request) {
        return RepositoryRoute
                .forRepositoryName(
                        new GroupRoute(List.of(parentRoute.split("/", -1))),
                        request.repositoryName())
                .canonicalPath();
    }

    private static void requireNoFreshConflicts(
            Connection connection,
            Request request,
            RepositoryId repositoryId,
            String parentRoute,
            String canonicalRoute) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT
                    (SELECT COUNT(*)
                     FROM namespace_repository_catalog
                     WHERE repository_id = ?
                        OR (parent_group_id = ? AND repository_name = ?)),
                    (SELECT COUNT(*)
                     FROM namespace_stable_sibling_reservation
                     WHERE owner_id = ?
                        OR (parent_group_id = ? AND admitted_name = ?)),
                    (SELECT COUNT(*)
                     FROM catalog_repository
                     WHERE lower(repository_id) = ?
                        OR (group_path = ? AND name = ?)
                        OR canonical_path = ?),
                    (SELECT COUNT(*)
                     FROM namespace_sibling_reservation
                     WHERE parent_scope = ? AND sibling_slug = ?),
                    (SELECT COUNT(*)
                     FROM namespace_group_catalog
                     WHERE canonical_route = ?
                        OR (parent_group_id = ? AND slug = ?)),
                    (SELECT COUNT(*)
                     FROM namespace_group
                     WHERE path = ?),
                    (SELECT COUNT(*)
                     FROM vanilla_repository_creation_wal
                     WHERE repository_id = ?)
                """)) {
            String repositoryIdText = repositoryId.value().toString();
            String parentIdText = request.parentGroupId().value().toString();
            String repositoryName = request.repositoryName().value();
            int parameter = 1;
            statement.setString(parameter++, repositoryIdText);
            statement.setString(parameter++, parentIdText);
            statement.setString(parameter++, repositoryName);
            statement.setString(parameter++, repositoryIdText);
            statement.setString(parameter++, parentIdText);
            statement.setString(parameter++, repositoryName);
            statement.setString(parameter++, repositoryIdText);
            statement.setString(parameter++, parentRoute);
            statement.setString(parameter++, repositoryName);
            statement.setString(parameter++, canonicalRoute);
            statement.setString(parameter++, parentRoute);
            statement.setString(parameter++, repositoryName);
            statement.setString(parameter++, canonicalRoute);
            statement.setString(parameter++, parentIdText);
            statement.setString(parameter++, repositoryName);
            statement.setString(parameter++, canonicalRoute);
            statement.setString(parameter, repositoryIdText);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw integrity(request, Reason.SIBLING_CONFLICT);
                }
                for (int column = 1; column <= 7; column++) {
                    if (result.getLong(column) != 0L) {
                        throw integrity(request, Reason.SIBLING_CONFLICT);
                    }
                }
                if (result.next()) {
                    throw integrity(request, Reason.SIBLING_CONFLICT);
                }
            }
        }
    }

    private static void insertRepository(Connection connection, Repository repository)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_repository_catalog(
                    repository_id, parent_group_id, repository_name,
                    repository_kind, repository_state, created_at_epoch_ms)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, repository.parentId().value().toString());
            statement.setString(3, repository.name().value());
            statement.setString(4, repository.kind().name());
            statement.setString(5, repository.state().name());
            statement.setLong(6, System.currentTimeMillis());
            requireOneWrite(statement, "Repository aggregate");
        }
    }

    private static void insertStableReservation(Connection connection, Repository repository)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_stable_sibling_reservation(
                    parent_group_id, admitted_name, owner_type, owner_id)
                VALUES (?, ?, 'REPOSITORY', ?)
                """)) {
            statement.setString(1, repository.parentId().value().toString());
            statement.setString(2, repository.name().value());
            statement.setString(3, repository.id().value().toString());
            requireOneWrite(statement, "Stable sibling reservation");
        }
    }

    private static void insertCreatorGrant(
            Connection connection,
            Request request,
            RepositoryId repositoryId,
            String permission) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO current_repository_permission_grant(
                    principal_id, repository_id, permission)
                VALUES (?, ?, ?)
                """)) {
            statement.setString(1, request.principalId().toString());
            statement.setString(2, repositoryId.value().toString());
            statement.setString(3, permission);
            requireOneWrite(statement, "Creator direct Repository grant");
        }
    }

    private static void insertWal(
            Connection connection,
            Request request,
            RepositoryId repositoryId,
            String canonicalRoute) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO vanilla_repository_creation_wal(
                    idempotency_key, contract_version, request_fingerprint,
                    principal_id, parent_group_id, repository_name,
                    repository_kind, repository_id, canonical_route,
                    status, result_repository_state, revision, blocked_reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?,
                        'INTENT', 'RECOVERY_REQUIRED', 1, NULL)
                """)) {
            statement.setString(1, request.idempotencyKey().toString());
            statement.setInt(2, request.contractVersion());
            statement.setString(3, request.requestFingerprint());
            statement.setString(4, request.principalId().toString());
            statement.setString(5, request.parentGroupId().value().toString());
            statement.setString(6, request.repositoryName().value());
            statement.setString(7, request.repositoryKind().name());
            statement.setString(8, repositoryId.value().toString());
            statement.setString(9, canonicalRoute);
            requireOneWrite(statement, "VANILLA creation WAL INTENT");
        }
    }

    private static void requireOneWrite(PreparedStatement statement, String subject)
            throws SQLException {
        if (statement.executeUpdate() != 1) {
            throw new SQLException(subject + " write did not affect exactly one row");
        }
    }

    private static void requireExactAggregate(
            Connection connection, Request request, Repository repository) throws SQLException {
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
            int count = 0;
            boolean exact = false;
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    count++;
                    exact = repository.id().value().toString().equals(
                                    results.getString("repository_id"))
                            && repository.parentId().value().toString().equals(
                                    results.getString("parent_group_id"))
                            && repository.name().value().equals(
                                    results.getString("repository_name"))
                            && repository.kind().name().equals(
                                    results.getString("repository_kind"))
                            && repository.state().name().equals(
                                    results.getString("repository_state"));
                }
            }
            if (count != 1 || !exact) {
                throw integrity(request, Reason.PARTIAL_OR_MISMATCHING_STATE);
            }
        }
    }

    private static void requireExactReservation(
            Connection connection, Request request, Repository repository) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT parent_group_id, admitted_name, owner_type, owner_id
                FROM namespace_stable_sibling_reservation
                WHERE owner_id = ?
                   OR (parent_group_id = ? AND admitted_name = ?)
                """)) {
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, repository.parentId().value().toString());
            statement.setString(3, repository.name().value());
            int count = 0;
            boolean exact = false;
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    count++;
                    exact = repository.parentId().value().toString().equals(
                                    results.getString("parent_group_id"))
                            && repository.name().value().equals(
                                    results.getString("admitted_name"))
                            && "REPOSITORY".equals(results.getString("owner_type"))
                            && repository.id().value().toString().equals(
                                    results.getString("owner_id"));
                }
            }
            if (count != 1 || !exact) {
                throw integrity(request, Reason.PARTIAL_OR_MISMATCHING_STATE);
            }
        }
    }

    private static void requireExactCreatorGrants(
            Connection connection, Request request, RepositoryId repositoryId)
            throws SQLException {
        List<GrantRow> grants = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT principal_id, permission
                FROM current_repository_permission_grant
                WHERE repository_id = ?
                ORDER BY principal_id, permission
                """)) {
            statement.setString(1, repositoryId.value().toString());
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    grants.add(new GrantRow(
                            results.getString("principal_id"),
                            results.getString("permission")));
                }
            }
        }
        List<GrantRow> expected = new ArrayList<>(List.of(
                new GrantRow(request.principalId().toString(), "REPOSITORY_READ"),
                new GrantRow(request.principalId().toString(), "REPOSITORY_PUSH")));
        expected.sort(Comparator.comparing(GrantRow::principalId)
                .thenComparing(GrantRow::permission));
        if (!expected.equals(grants)) {
            throw integrity(request, Reason.PARTIAL_OR_MISMATCHING_STATE);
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

    private static boolean isConstraintViolation(SQLException failure) {
        return (failure.getErrorCode() & 0xff) == 19
                || "23000".equals(failure.getSQLState());
    }

    private static OnlineVanillaRepositoryCreationIntegrityException integrity(
            Request request, Reason reason) {
        return new OnlineVanillaRepositoryCreationIntegrityException(
                request.idempotencyKey(), reason);
    }

    private static OnlineVanillaRepositoryCreationIntegrityException integrity(
            Request request, Reason reason, Throwable cause) {
        return new OnlineVanillaRepositoryCreationIntegrityException(
                request.idempotencyKey(), reason, cause);
    }

    private static void rollbackPreservingOriginalFailure(
            Statement transaction, Throwable originalFailure) {
        try {
            transaction.execute("ROLLBACK");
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
