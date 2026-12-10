package works.magrathea.git.namespace.catalog.infrastructure;

import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.repository.application.VerifiedGovernedRepositoryAdmission;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.CurrentRepositoryReadAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryWriteAdmission;
import works.magrathea.git.namespace.catalog.application.RepositoryReadAdmission;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryAdmission;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryWriteAdmission;
import java.util.concurrent.Callable;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogSiblingConflictException;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogOperationalException;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjection;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjectionPort;
import works.magrathea.git.namespace.catalog.application.RepositoryIdentityResolutionPort;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogConflictException;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogEntry;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryProvisioningCatalogPort;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPushAuthorityQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPushAuthorityRow;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryAdmissionRepository;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationBlockReason;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationBlocked;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationResolutionRepository;
import works.magrathea.git.namespace.catalog.repository.application.LegacyVanillaAdmissionResult;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogPage;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCurrentStateCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCurrentStateQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjection;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository.After;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** SQLite command/query adapter whose blocking JDBC work is isolated from event-loop threads. */
public final class SqliteNamespaceCatalogAdapter
        implements VerifiedGovernedRepositoryAdmission, NamespaceCatalogCommandRepository,
                NamespaceCatalogQueryRepository,
                NamespaceGroupCatalogCommandRepository,
                NamespaceGroupCatalogQueryRepository,
                CurrentGroupPermissionCommandRepository,
                CurrentGroupPermissionQueryRepository,
                CurrentRepositoryPermissionCommandRepository,
                CurrentRepositoryPermissionQueryRepository,
                CurrentRepositoryPushAuthorityQueryRepository,
                VanillaRepositoryProvisioningCatalogPort,
                LegacyRepositoryMutationResolutionRepository,
                LegacyRepositoryAdmissionRepository,
                RepositoryCurrentStateCommandRepository,
                RepositoryCurrentStateQueryRepository,
                RepositoryRouteProjectionQueryRepository,
                RepositoryIdentityResolutionPort,
                CurrentRepositoryReadAuthorizationPort,
                RepositoryReadAdmission,
                VanillaRepositoryWriteAdmission,
                GovernedRepositoryAdmission,
                GovernedRepositoryWriteAdmission,
                RepositoryDetailProjectionPort,
                AutoCloseable {

    public static final int DEFAULT_BUSY_TIMEOUT_MILLISECONDS = 5_000;

    private static final int SQLITE_BUSY = 5;
    private static final int SQLITE_LOCKED = 6;

    /**
     * The installation data directory is service-owned and must stay owner-only.
     * {@code OwnerOnlySshGitRuntimeLayout.validateTree} walks the whole tree and
     * refuses to start the Git listener on any broader mode, so the boundary that
     * admits the authoritative schema also leaves the database file exactly
     * {@code rw-------} instead of inheriting the process file-creation mask.
     */
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final String jdbcUrl;
    private final Path databaseFile;
    private final Object databaseLayoutLock = new Object();
    private volatile boolean databaseSecured;
    private final int busyTimeoutMilliseconds;
    private final Scheduler blockingScheduler;
    private final SqliteRepositoryDetailAccess repositoryDetailAccess =
            new SqliteRepositoryDetailAccess();
    private final SqliteCurrentGroupPermissionAccess groupPermissionAccess =
            new SqliteCurrentGroupPermissionAccess();

    public SqliteNamespaceCatalogAdapter(String jdbcUrl, int threadCap, int queueCap) {
        this(jdbcUrl, threadCap, queueCap, DEFAULT_BUSY_TIMEOUT_MILLISECONDS);
    }

    /** A filesystem path retains its owner-only layout and is escaped before opening SQLite. */
    public static SqliteNamespaceCatalogAdapter forFile(Path file, int threadCap, int queueCap) {
        return new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + file.toUri().toASCIIString(),
                file.toAbsolutePath().normalize(), threadCap, queueCap, DEFAULT_BUSY_TIMEOUT_MILLISECONDS);
    }

    public SqliteNamespaceCatalogAdapter(
            String jdbcUrl,
            int threadCap,
            int queueCap,
            int busyTimeoutMilliseconds) {
        this(jdbcUrl, databaseFileOf(Objects.requireNonNull(jdbcUrl, "jdbcUrl")), threadCap, queueCap, busyTimeoutMilliseconds);
    }

    private SqliteNamespaceCatalogAdapter(String jdbcUrl, Path databaseFile, int threadCap, int queueCap, int busyTimeoutMilliseconds) {
        this.jdbcUrl = jdbcUrl;
        this.databaseFile = databaseFile;
        if (busyTimeoutMilliseconds <= 0) {
            throw new IllegalArgumentException("busyTimeoutMilliseconds must be positive");
        }
        this.busyTimeoutMilliseconds = busyTimeoutMilliseconds;
        this.blockingScheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "namespace-catalog-sqlite");
    }

    public int busyTimeoutMilliseconds() {
        return busyTimeoutMilliseconds;
    }

    /**
     * Initializes the SQLite schema lazily and idempotently.
     *
     * <p>The DDL is applied through {@link #ensureSchema} which runs only once
     * per adapter (guarded by {@code schemaReady}). Production bootstrap never
     * blocks on this publisher: the schema is created on the first blocking
     * connection {@link #open()} used by a request, so no startup {@code block()}
     * occurs in application/bootstrap chains. Test code may {@code block()} here
     * in the acceptance harness.</p>
     */
    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open()) {
                ensureSchema(connection);
            }
            return null;
        }).then();
    }

    private volatile boolean schemaReady;

    private void ensureSchema(Connection connection) throws SQLException {
        if (schemaReady) {
            return;
        }
        synchronized (this) {
            if (schemaReady) {
                return;
            }
            applySchema(connection);
            schemaReady = true;
        }
    }

    private void applySchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS namespace_group (
                        path TEXT PRIMARY KEY,
                        parent_path TEXT REFERENCES namespace_group(path)
                    )
                    """);
            statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS catalog_repository (
                            repository_id TEXT PRIMARY KEY,
                            group_path TEXT NOT NULL REFERENCES namespace_group(path),
                            name TEXT NOT NULL,
                            canonical_path TEXT NOT NULL UNIQUE,
                            UNIQUE (group_path, name)
                        )
                        """);
            statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS vanilla_repository_provisioning (
                            repository_id TEXT PRIMARY KEY
                                REFERENCES catalog_repository(repository_id),
                            canonical_path TEXT NOT NULL UNIQUE,
                            principal_id TEXT NOT NULL,
                            key_fingerprint TEXT NOT NULL
                        )
                        """);
            statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS repository_governance_metadata (
                            repository_id TEXT PRIMARY KEY
                                REFERENCES catalog_repository(repository_id),
                            lifetime_governance_family TEXT NOT NULL,
                            write_state TEXT NOT NULL
                                CHECK (write_state IN (
                                    'GOVERNANCE_BOOTSTRAP_PENDING',
                                    'GOVERNANCE_WRITABLE'))
                        )
                        """);
            statement.executeUpdate("""
                        CREATE TRIGGER IF NOT EXISTS immutable_repository_governance_family
                        BEFORE UPDATE OF lifetime_governance_family
                        ON repository_governance_metadata
                        BEGIN
                            SELECT RAISE(ABORT, 'lifetime governance family is immutable');
                        END
                        """);
            SqliteNamespaceGroupSchema.ensureGroups(statement);
            SqliteCurrentGroupPermissionGrantSchema.ensure(connection);
            SqliteCurrentRepositoryPermissionGrantSchema.ensure(connection);
            SqliteNamespaceRepositorySchema.ensure(statement);
            SqliteRepositoryCreationDateSchema.ensure(connection);
            SqliteNamespaceGroupSchema.ensureStableReservations(statement);
            SqliteNamespaceGroupSchema.ensureCompatibilityReservations(statement);
            // Legacy migration guard: a pre-upgrade catalog may already hold a
            // cross-type sibling collision (a child-group slug and a repository
            // name sharing the same parent scope). The backfill must fail closed
            // on such a collision instead of silently letting INSERT OR IGNORE
            // keep both source rows while reserving only the first slug. The
            // detection runs before any backfill write so a failing migration
            // leaves the source tables untouched and stays idempotent on retry.
            try (ResultSet results = statement.executeQuery("""
                    SELECT subgroup_sibling.parent_scope, subgroup_sibling.slug
                    FROM (
                        SELECT
                            CASE WHEN scope = 'INSTALLATION_ROOT'
                                 THEN NULL
                                 ELSE substr(canonical_route, 1,
                                     length(canonical_route) - length(slug) - 1)
                            END AS parent_scope,
                            slug
                        FROM namespace_group_catalog
                        WHERE scope != 'INSTALLATION_ROOT'
                    ) AS subgroup_sibling
                    JOIN (
                        SELECT group_path AS parent_scope, name AS slug
                        FROM catalog_repository
                    ) AS repository_sibling
                      ON subgroup_sibling.parent_scope = repository_sibling.parent_scope
                     AND subgroup_sibling.slug = repository_sibling.slug
                    LIMIT 1
                    """)) {
                if (results.next()) {
                    String parentScope = results.getString(1);
                    String slug = results.getString(2);
                    throw new NamespaceCatalogMigrationCollisionException(
                            "Legacy sibling collision: a child group and a repository share "
                                    + "the same parent scope (parentScope='" + parentScope
                                    + "', slug='" + slug + "'); migration fails closed");
                }
            }
            // Idempotent migration/backfill: reserve every sibling slug already
            // present in the pre-upgrade catalog so that, after upgrade, an
            // opposite-kind creation cannot coexist with a pre-upgrade sibling
            // collision. INSERT OR IGNORE keeps the backfill idempotent and safe
            // when no pre-upgrade cross-type collision exists.
            // Root groups key their reservation under the installation-root
            // scope; subgroups key it under their parent's canonical route
            // (route minus the subgroup's own slug).
            statement.executeUpdate("""
                        INSERT OR IGNORE INTO namespace_sibling_reservation(
                            parent_scope, sibling_slug)
                        SELECT 'INSTALLATION_ROOT', slug
                        FROM namespace_group_catalog
                        WHERE scope = 'INSTALLATION_ROOT'
                        """);
            statement.executeUpdate("""
                        INSERT OR IGNORE INTO namespace_sibling_reservation(
                            parent_scope, sibling_slug)
                        SELECT
                            CASE WHEN scope = 'INSTALLATION_ROOT'
                                 THEN NULL
                                 ELSE substr(canonical_route, 1,
                                     length(canonical_route) - length(slug) - 1)
                            END,
                            slug
                        FROM namespace_group_catalog
                        WHERE scope != 'INSTALLATION_ROOT'
                        """);
            // Repositories reserve (group_path, name), matching the sibling key
            // used at repository-creation time under the shared namespace.
            statement.executeUpdate("""
                        INSERT OR IGNORE INTO namespace_sibling_reservation(
                            parent_scope, sibling_slug)
                        SELECT group_path, name
                        FROM catalog_repository
                        """);
        }
    }

    @Override
    public Mono<Void> createGroup(GroupRow group) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "INSERT OR IGNORE INTO namespace_group(path, parent_path) VALUES (?, ?)")) {
                statement.setString(1, group.path().canonicalPath());
                if (group.parentPath() == null) {
                    statement.setNull(2, java.sql.Types.VARCHAR);
                } else {
                    statement.setString(2, group.parentPath().canonicalPath());
                }
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<NamespaceGroupRow> createRootGroup(NamespaceGroupRow group) {
        return insertRootGroup(group, null);
    }

    @Override
    public Mono<NamespaceGroupRow> createRootGroup(NamespaceGroupRow group,
            String creatorPrincipalId) {
        return insertRootGroup(group, requireCreatorPrincipalId(creatorPrincipalId));
    }

    /**
     * Writes the root group row, its installation-root sibling reservation, and,
     * for the authorized path, the creator's current {@code REPOSITORY_CREATE}
     * grant in one transaction, so no committed group exists without its creator
     * grant and no creator grant exists without its group.
     */
    private Mono<NamespaceGroupRow> insertRootGroup(NamespaceGroupRow group,
            String creatorPrincipalId) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """)) {
                        statement.setString(1, group.id().value().toString());
                        statement.setString(2, group.slug().value());
                        statement.setString(3, "INSTALLATION_ROOT");
                        statement.setNull(4, java.sql.Types.VARCHAR);
                        statement.setString(5, group.route().canonicalPath());
                        statement.executeUpdate();
                    }
                    insertSiblingReservation(connection, "INSTALLATION_ROOT",
                            group.slug().value());
                    if (creatorPrincipalId != null) {
                        insertCreatorGrant(connection, creatorPrincipalId, group.id());
                    }
                    connection.commit();
                    return group;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    if (isUniqueConstraintViolation(failure)) {
                        throw new works.magrathea.git.namespace.catalog.application
                                .GroupCatalogSiblingConflictException(
                                "A root group already reserves that slug under the installation-root scope");
                    }
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<NamespaceGroupRow> createSubgroup(NamespaceGroupRow subgroup) {
        return insertSubgroupGroup(subgroup, null);
    }

    @Override
    public Mono<NamespaceGroupRow> createSubgroup(NamespaceGroupRow subgroup,
            String creatorPrincipalId) {
        return insertSubgroupGroup(subgroup, requireCreatorPrincipalId(creatorPrincipalId));
    }

    /**
     * Writes the subgroup row, stable sibling reservation, legacy compatibility
     * reservation, and optional creator grant in one transaction.
     */
    private Mono<NamespaceGroupRow> insertSubgroupGroup(NamespaceGroupRow subgroup,
            String creatorPrincipalId) {
        return blocking(() -> {
            if (!(subgroup.scope() instanceof SubgroupScope scope)) {
                throw new IllegalArgumentException(
                        "createSubgroup requires a SubgroupScope row");
            }
            String parentId = scope.parentId().value().toString();
            // The shared sibling namespace is keyed by the parent group's
            // canonical path (route minus the subgroup's own slug), matching the
            // repository catalog's group_path so a group slug and a repository
            // name collide under the same parent scope.
            List<String> routeSegments = subgroup.route().segments();
            String parentScope = String.join("/",
                    routeSegments.subList(0, routeSegments.size() - 1));
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """)) {
                        statement.setString(1, subgroup.id().value().toString());
                        statement.setString(2, subgroup.slug().value());
                        statement.setString(3, parentId);
                        statement.setString(4, parentId);
                        statement.setString(5, subgroup.route().canonicalPath());
                        statement.executeUpdate();
                    }
                    insertStableSiblingReservation(connection, scope.parentId(), subgroup.slug().value(),
                            "GROUP", subgroup.id().value());
                    insertSiblingReservation(connection, parentScope,
                            subgroup.slug().value());
                    if (creatorPrincipalId != null) {
                        insertCreatorGrant(connection, creatorPrincipalId, subgroup.id());
                    }
                    connection.commit();
                    return subgroup;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    if (isUniqueConstraintViolation(failure)) {
                        throw new works.magrathea.git.namespace.catalog.application
                                .GroupCatalogSiblingConflictException(
                                "A sibling already reserves that slug under the same parent scope");
                    }
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<NamespaceGroupCatalogPage> findRootGroups(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return blocking(() -> {
            List<NamespaceGroupRow> rows = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT group_id, slug, canonical_route
                    FROM namespace_group_catalog
                    WHERE scope = 'INSTALLATION_ROOT'
                    ORDER BY slug
                    LIMIT ?
                    """)) {
                statement.setInt(1, limit + 1);
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        rows.add(rootRowFrom(results));
                    }
                }
            }
            boolean hasMore = rows.size() > limit;
            if (hasMore) {
                rows.remove(rows.size() - 1);
            }
            return new NamespaceGroupCatalogPage(List.copyOf(rows), limit, hasMore);
        });
    }

    @Override
    public Mono<NamespaceGroupRow> findGroupById(GroupId id) {
        Objects.requireNonNull(id, "id");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT group_id, slug, scope, parent_group_id, canonical_route
                    FROM namespace_group_catalog
                    WHERE group_id = ?
                    """)) {
                statement.setString(1, id.value().toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    String scope = result.getString("scope");
                    if ("INSTALLATION_ROOT".equals(scope)) {
                        return rootRowFrom(result);
                    }
                    return subgroupRowFrom(result);
                }
            }
        });
    }

    @Override
    public Mono<NamespaceGroupRow> findGroupByCanonicalPath(NamespacePath path) {
        Objects.requireNonNull(path, "path");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT group_id, slug, scope, parent_group_id, canonical_route
                    FROM namespace_group_catalog
                    WHERE canonical_route = ? COLLATE BINARY
                    ORDER BY group_id
                    LIMIT 2
                    """)) {
                statement.setString(1, path.canonicalPath());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    String scope = result.getString("scope");
                    NamespaceGroupRow row = "INSTALLATION_ROOT".equals(scope)
                            ? rootRowFrom(result)
                            : subgroupRowFrom(result);
                    if (result.next()) {
                        throw new SQLException(
                                "Current Group canonical-route resolution is ambiguous");
                    }
                    return row;
                }
            }
        });
    }

    @Override
    public Mono<NamespaceGroupCatalogPage> findSubgroups(GroupId parentId, int limit) {
        Objects.requireNonNull(parentId, "parentId");
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return blocking(() -> {
            List<NamespaceGroupRow> rows = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT group_id, slug, parent_group_id, canonical_route
                    FROM namespace_group_catalog
                    WHERE parent_group_id = ?
                    ORDER BY slug
                    LIMIT ?
                    """)) {
                statement.setString(1, parentId.value().toString());
                statement.setInt(2, limit + 1);
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        rows.add(subgroupRowFrom(results));
                    }
                }
            }
            boolean hasMore = rows.size() > limit;
            if (hasMore) {
                rows.remove(rows.size() - 1);
            }
            return new NamespaceGroupCatalogPage(List.copyOf(rows), limit, hasMore);
        });
    }

    @Override
    public Mono<RepositoryRow> createRepository(RepositoryRow repository) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO catalog_repository(repository_id, group_path, name, canonical_path)
                            VALUES (?, ?, ?, ?)
                            """)) {
                        statement.setString(1, repository.repositoryId().toString());
                        statement.setString(2, repository.groupPath().canonicalPath());
                        statement.setString(3, repository.name());
                        statement.setString(4, repository.canonicalPath().canonicalPath());
                        try {
                            statement.executeUpdate();
                        } catch (SQLException failure) {
                            // A second repository already reserves the same
                            // (group_path, name); map the same-kind collision to
                            // the shared sibling-conflict so the REST surface
                            // returns HTTP 409 (REQ-WEB-015 / shared sibling
                            // namespace) rather than an opaque 500.
                            if (isUniqueConstraintViolation(failure)) {
                                throw new works.magrathea.git.namespace.catalog.application
                                        .GroupCatalogSiblingConflictException(
                                        "A repository already reserves that name under the same parent scope");
                            }
                            throw failure;
                        }
                    }
                    // Reserve the repository name in the shared sibling
                    // namespace so a group slug cannot later reuse it under the
                    // same parent scope.
                    insertSiblingReservation(connection,
                            repository.groupPath().canonicalPath(), repository.name());
                    connection.commit();
                    return repository;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    if (isSqliteBusyOrLocked(failure)) {
                        throw NamespaceCatalogOperationalException
                                .sqliteBusyOrLockedDuringCreateRepository(
                                        busyTimeoutMilliseconds, failure);
                    }
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<LegacyVanillaAdmissionResult> admitVanilla(RepositoryId repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open()) {
                return SqliteLegacyVanillaAdmissionTransaction.execute(
                        connection, repositoryId);
            }
        });
    }

    @Override
    public Mono<Repository> admit(Repository repository) {
        Objects.requireNonNull(repository, "repository");
        if (repository.state() != RepositoryState.RECOVERY_REQUIRED) {
            throw new IllegalArgumentException(
                    "Current-state admission requires RECOVERY_REQUIRED Repository state");
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    String parentRoute = findParentRoute(connection, repository.parentId());
                    if (parentRoute == null) {
                        throw new RepositoryCatalogIntegrityException(
                                repository.id(),
                                RepositoryCatalogIntegrityException.Reason.PARENT_GROUP_MISSING);
                    }
                    requireNoLegacyRouteReservation(
                            connection, parentRoute, repository.name().value());
                    requireNoLegacyAdmissionOverlap(connection, repository, parentRoute);
                    insertAuthoritativeRepository(connection, repository);
                    insertStableRepositoryReservation(connection, repository);
                    connection.commit();
                    return repository;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<Repository> admitVerifiedGoverned(String actor, RepositoryReadinessVerification verified, String policyFamily) {
        if (verified.kind() != RepositoryKind.GOVERNED) {
            return Mono.error(new IllegalArgumentException("Expected a governed repository"));
        }
        return blocking(() -> {
            try (var db = open(); var tx = db.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                var parent = verified.parentId();
                if (groupPermissionAccess.findNearest(db, actor, parent, RepositoryPermission.REPOSITORY_CREATE) == null) {
                    throw new SecurityException("Missing current parent creation grant");
                }
                String route = findParentRoute(db, parent);
                Repository ready;
                try (var select = db.prepareStatement("""
                        SELECT r.repository_id, r.name
                        FROM catalog_repository r
                        JOIN repository_governance_metadata g ON g.repository_id=r.repository_id
                        JOIN namespace_sibling_reservation s ON s.parent_scope=r.group_path AND s.sibling_slug=r.name
                        WHERE r.repository_id=? AND r.group_path=? AND r.name=?
                          AND r.canonical_path=r.group_path || '/' || r.name
                          AND g.lifetime_governance_family=? AND g.write_state='GOVERNANCE_WRITABLE'
                          AND NOT EXISTS (SELECT 1 FROM vanilla_repository_provisioning v
                                          WHERE v.repository_id=r.repository_id OR v.canonical_path=r.canonical_path)
                        """)) {
                    select.setString(1, verified.repositoryId().value().toString());
                    select.setString(2, route);
                    select.setString(3, verified.name().value());
                    select.setString(4, policyFamily);
                    try (var rows = select.executeQuery()) {
                        if (!rows.next()) throw new IllegalStateException("Verified governed catalog identity unavailable");
                        var pending = Repository.admitRecoveryRequired(new RepositoryId(UUID.fromString(rows.getString(1))),
                                parent, new RepositoryName(rows.getString(2)), RepositoryKind.GOVERNED);
                        ready = pending.transitionToReady(verified);
                        if (rows.next()) throw new IllegalStateException("Ambiguous governed catalog identity");
                    }
                }
                insertAuthoritativeRepository(db, ready);
                insertStableRepositoryReservation(db, ready);
                requireNoMismatchingLegacyOverlap(db, parent, route);
                tx.execute("COMMIT");
                return ready;
            }
        });
    }

    @Override
    public Mono<Repository> reloadRecoveryRequired(RepositoryId repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open();
                    PreparedStatement statement = connection.prepareStatement("""
                            SELECT repository_id, parent_group_id, repository_name,
                                   repository_kind, repository_state
                            FROM namespace_repository_catalog
                            WHERE repository_id = ?
                            """)) {
                statement.setString(1, repositoryId.value().toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    String state = result.getString("repository_state");
                    if (RepositoryState.READY.name().equals(state)) {
                        throw new RepositoryCatalogIntegrityException(
                                repositoryId,
                                RepositoryCatalogIntegrityException.Reason
                                        .READY_RECONSTRUCTION_REQUIRES_VERIFICATION);
                    }
                    try {
                        if (!RepositoryState.RECOVERY_REQUIRED.name().equals(state)) {
                            throw new IllegalArgumentException("Unsupported RepositoryState");
                        }
                        return Repository.admitRecoveryRequired(
                                new RepositoryId(UUID.fromString(
                                        result.getString("repository_id"))),
                                GroupId.of(UUID.fromString(
                                        result.getString("parent_group_id"))),
                                new RepositoryName(result.getString("repository_name")),
                                RepositoryKind.valueOf(result.getString("repository_kind")));
                    } catch (IllegalArgumentException failure) {
                        throw new RepositoryCatalogIntegrityException(
                                repositoryId,
                                RepositoryCatalogIntegrityException.Reason
                                        .INVALID_AUTHORITATIVE_ROW,
                                failure);
                    }
                }
            }
        });
    }

    @Override
    public Flux<RepositoryRouteProjection> findByParent(GroupId parentGroupId, Optional<After> after, int limit) {
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        Objects.requireNonNull(after, "after");
        if (limit <= 0) {
            throw new IllegalArgumentException("projection limit must be positive");
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    String parentRoute = findParentRoute(connection, parentGroupId);
                    if (parentRoute == null) {
                        connection.commit();
                        return List.<RepositoryRouteProjection>of();
                    }
                    requireNoMismatchingLegacyOverlap(
                            connection, parentGroupId, parentRoute);
                    List<RepositoryRouteProjection> projections = new ArrayList<>();
                    projections.addAll(readAuthoritativeProjections(
                            connection, parentGroupId, parentRoute, after, limit));
                    projections.addAll(readLegacyOnlyProjections(
                            connection, parentGroupId, parentRoute, after, limit));
                    projections.sort(Comparator
                            .comparing((RepositoryRouteProjection projection) ->
                                    projection.repositoryName().value())
                            .thenComparing(projection ->
                                    projection.repositoryId().value().toString()));
                    List<RepositoryRouteProjection> bounded = projections.size() > limit
                            ? List.copyOf(projections.subList(0, limit))
                            : List.copyOf(projections);
                    connection.commit();
                    return bounded;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        }).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<Void> saveCurrentGroupPermissionGrant(
            CurrentGroupPermissionGrantRow grant) {
        Objects.requireNonNull(grant, "grant");
        return blocking(() -> {
            try (Connection connection = open();
                    PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO current_group_permission_grant(
                        principal_id, group_id, permission)
                    VALUES (?, ?, ?)
                    ON CONFLICT(principal_id, group_id, permission) DO NOTHING
                    """)) {
                statement.setString(1, grant.principalId());
                statement.setString(2, grant.groupId().value().toString());
                statement.setString(3, grant.permission().name());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<CurrentGroupPermissionGrantRow> findCurrentGroupPermission(
            String principalId,
            GroupId groupId,
            RepositoryPermission permission) {
        return blocking(() -> {
            try (Connection connection = openExistingSchema()) {
                return groupPermissionAccess.findExact(
                        connection, principalId, groupId, permission);
            }
        });
    }

    @Override
    public Mono<GroupId> findNearestCurrentGroupPermission(
            String principalId,
            GroupId targetGroupId,
            RepositoryPermission permission) {
        return blocking(() -> {
            try (Connection connection = open()) {
                return groupPermissionAccess.findNearest(
                        connection, principalId, targetGroupId, permission);
            }
        });
    }

    @Override
    public Mono<Void> saveCurrentRepositoryPermissionGrant(
            CurrentRepositoryPermissionGrantRow grant) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT OR IGNORE INTO current_repository_permission_grant(
                        principal_id, repository_id, permission)
                    VALUES (?, ?, ?)
                    """)) {
                statement.setString(1, grant.principalId());
                statement.setString(2, grant.repositoryId().toString());
                statement.setString(3, grant.permission().name());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Current repository permission grant already exists");
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<CurrentRepositoryPermissionGrantRow> findCurrentRepositoryPermission(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(permission, "permission");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    WHERE principal_id = ?
                      AND repository_id = ?
                      AND permission = ?
                    """)) {
                statement.setString(1, principalId);
                statement.setString(2, repositoryId.toString());
                statement.setString(3, permission.name());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new CurrentRepositoryPermissionGrantRow(
                            result.getString("principal_id"),
                            UUID.fromString(result.getString("repository_id")),
                            RepositoryPermission.valueOf(result.getString("permission")));
                }
            }
        });
    }

    @Override
    public Mono<VanillaRepositoryProvisioningCatalogEntry> findByCanonicalPath(
            String canonicalPath) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        return blocking(() -> {
            try (Connection connection = open()) {
                return findVanillaProvisioning(connection, canonicalPath);
            }
        });
    }

    @Override
    public Mono<VanillaRepositoryProvisioningCatalogEntry> claim(
            VanillaRepositoryProvisioningCatalogEntry requested) {
        Objects.requireNonNull(requested, "requested");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    VanillaRepositoryProvisioningCatalogEntry existing =
                            findVanillaProvisioning(connection, requested.canonicalPath());
                    if (existing != null) {
                        connection.rollback();
                        return existing;
                    }
                    requireUnclaimedCatalogIdentity(connection, requested);
                    createGroupHierarchy(connection, requested.canonicalPath());
                    insertVanillaCatalogState(connection, requested);
                    connection.commit();
                    return requested;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
            RepositoryRow repository,
            GovernedRepositoryMetadataRow governanceMetadata) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement repositoryInsert = connection.prepareStatement("""
                                INSERT INTO catalog_repository(repository_id, group_path, name, canonical_path)
                                VALUES (?, ?, ?, ?)
                                """);
                            PreparedStatement metadataInsert = connection.prepareStatement("""
                                INSERT INTO repository_governance_metadata(
                                    repository_id, lifetime_governance_family, write_state)
                                VALUES (?, ?, ?)
                                """)) {
                        repositoryInsert.setString(1, repository.repositoryId().toString());
                        repositoryInsert.setString(2, repository.groupPath().canonicalPath());
                        repositoryInsert.setString(3, repository.name());
                        repositoryInsert.setString(4, repository.canonicalPath().canonicalPath());
                        repositoryInsert.executeUpdate();

                        metadataInsert.setString(1, governanceMetadata.repositoryId().toString());
                        metadataInsert.setString(2, governanceMetadata.lifetimeGovernanceFamily());
                        metadataInsert.setString(3, governanceMetadata.writeState());
                        metadataInsert.executeUpdate();
                    }
                    insertSiblingReservation(connection,
                            repository.groupPath().canonicalPath(), repository.name());
                    connection.commit();
                    return governanceMetadata;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                } catch (RuntimeException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath) {
        // Unbounded sibling query used by repository-placement (REQ-NS-001) and
        // CQRS read-model callers that genuinely need the full immediate set;
        // the group REST bounded page uses the (limit) overload below.
        return blocking(() -> {
            List<RepositoryRow> repositories = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, name, canonical_path
                    FROM catalog_repository
                    WHERE group_path = ?
                    ORDER BY name
                    """)) {
                statement.setString(1, groupPath.canonicalPath());
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        repositories.add(new RepositoryRow(
                                UUID.fromString(results.getString("repository_id")),
                                groupPath,
                                results.getString("name"),
                                parsePath(results.getString("canonical_path"))));
                    }
                }
            }
            return List.copyOf(repositories);
        }).flatMapMany(Flux::fromIterable);
    }

    /**
     * Lists the immediate repositories of a group as a bounded one-level page.
     *
     * <p>The {@code LIMIT} is applied at the SQL query level as {@code limit + 1}
     * so a downstream page can detect truncation while never materializing the
     * full repository set. The returned {@code Flux} carries at most
     * {@code limit + 1} rows; the caller keeps one bounded page.</p>
     */
    @Override
    public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath, int limit) {
        Objects.requireNonNull(groupPath, "groupPath");
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return blocking(() -> {
            List<RepositoryRow> repositories = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, name, canonical_path
                    FROM catalog_repository
                    WHERE group_path = ?
                    ORDER BY name
                    LIMIT ?
                    """)) {
                statement.setString(1, groupPath.canonicalPath());
                statement.setInt(2, limit + 1);
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        repositories.add(new RepositoryRow(
                                UUID.fromString(results.getString("repository_id")),
                                groupPath,
                                results.getString("name"),
                                parsePath(results.getString("canonical_path"))));
                    }
                }
            }
            // At most limit+1 rows were read from the result set; the page is
            // bounded at the storage level and never eagerly materializes the
            // full repository set.
            return List.copyOf(repositories);
        }).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository
                    WHERE canonical_path = ?
                    """)) {
                statement.setString(1, canonicalPath.canonicalPath());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new RepositoryRow(
                            UUID.fromString(result.getString("repository_id")),
                            parsePath(result.getString("group_path")),
                            result.getString("name"),
                            parsePath(result.getString("canonical_path")));
                }
            }
        });
    }

    @Override
    public Mono<RepositoryRow> findRepositoryById(java.util.UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository
                    WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new RepositoryRow(
                            UUID.fromString(result.getString("repository_id")),
                            parsePath(result.getString("group_path")),
                            result.getString("name"),
                            parsePath(result.getString("canonical_path")));
                }
            }
        });
    }

    @Override
    public Mono<RepositoryId> resolveRepositoryId(UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open()) {
                return repositoryDetailAccess.resolveRepositoryId(
                        connection, repositoryId);
            }
        });
    }

    @Override
    public <T> Mono<T> whileReadable(String principalId, UUID repositoryId, Callable<T> admittedWrite) {
        return whileAdmitted(principalId, repositoryId, false, admittedWrite);
    }

    @Override
    public <T> Mono<T> whileGovernedAndReadable(String principalId, UUID repositoryId, Callable<T> effect) {
        return whileAdmitted(principalId, repositoryId, true, effect);
    }

    private <T> Mono<T> whileAdmitted(String principalId, UUID repositoryId, boolean requireGoverned, Callable<T> admittedWrite) {
        return withRepositoryReaders(principalId, repositoryId, requireGoverned, readers -> admittedWrite.call());
    }

    @FunctionalInterface
    public interface RepositoryReaders { boolean includes(String principal) throws SQLException; }
    @FunctionalInterface
    public interface AdmittedWork<T> { T apply(RepositoryReaders readers) throws Exception; }

    public <T> Mono<T> withRepositoryReaders(String principalId, UUID repositoryId, boolean requireGoverned, AdmittedWork<T> work) {
        return Mono.fromCallable(() -> {
            try (var connection = open(); var reservation = connection.createStatement()) {
                reservation.execute("BEGIN IMMEDIATE");
                var resolved = requireReadable(connection, principalId, repositoryId, requireGoverned);
                // Both the requesting operator and any candidate use this same catalog snapshot.
                return Objects.requireNonNull(work.apply(candidate ->
                        repositoryDetailAccess.authorizeRepositoryRead(connection, candidate, resolved) instanceof RepositoryReadDecision.Allowed));
            }
        }).subscribeOn(blockingScheduler);
    }

    private RepositoryId requireReadable(Connection connection, String principalId, UUID repositoryId, boolean requireGoverned) throws SQLException {
        var resolved = repositoryDetailAccess.resolveRepositoryId(connection, repositoryId);
        if (resolved == null || !(repositoryDetailAccess.authorizeRepositoryRead(connection, principalId, resolved)
                instanceof RepositoryReadDecision.Allowed)) {
            throw new GroupCatalogResourceNotFoundException("Repository is absent or unreadable");
        }
        if (requireGoverned && !repositoryDetailAccess.readyGovernedRepository(connection, resolved)) {
            throw new GroupCatalogResourceNotFoundException("Ready governed repository is unavailable");
        }
        return resolved;
    }

    @Override
    public Mono<Boolean> mayWriteReadyVanilla(String principal, UUID repository) {
        return blocking(() -> {
            try (var connection = open()) {
                connection.setAutoCommit(false);
                requireWritableVanilla(connection, principal, repository);
                return true;
            } catch (GroupCatalogResourceNotFoundException | GroupCatalogAuthorizationDeniedException denied) {
                return false;
            }
        });
    }

    @Override
    public <T> Mono<T> whileWritableVanilla(String principal, UUID repository, Callable<T> effect) {
        return Mono.fromCallable(() -> {
            try (var connection = open(); var reservation = connection.createStatement()) {
                reservation.execute("BEGIN IMMEDIATE");
                requireWritableVanilla(connection, principal, repository);
                return Objects.requireNonNull(effect.call());
            }
        }).subscribeOn(blockingScheduler);
    }

    @Override
    public <T> Mono<T> whileWritableGoverned(String principal, UUID repository, Callable<T> effect) {
        return Mono.fromCallable(() -> {
            try (var connection = open(); var reservation = connection.createStatement()) {
                reservation.execute("BEGIN IMMEDIATE");
                var id = requireReadable(connection, principal, repository, true);
                if (!SqliteRepositoryDetailAccess.hasDirectRepositoryGrant(connection, principal, id, RepositoryPermission.REPOSITORY_PUSH)) {
                    throw new GroupCatalogAuthorizationDeniedException("Ready GOVERNED repository push is unavailable");
                }
                return Objects.requireNonNull(effect.call());
            }
        }).subscribeOn(blockingScheduler);
    }

    private void requireWritableVanilla(Connection connection, String principal, UUID repository) throws SQLException {
        var id = requireReadable(connection, principal, repository, false);
        if (!repositoryDetailAccess.readyVanillaRepository(connection, id)
                || !SqliteRepositoryDetailAccess.hasDirectRepositoryGrant(connection, principal, id, RepositoryPermission.REPOSITORY_PUSH)) {
            throw new GroupCatalogAuthorizationDeniedException("Ready VANILLA repository push is unavailable");
        }
    }

    /** Changes only the direct READ permission named by the installation owner. */
    public Mono<Boolean> changeDirectReviewerRead(UUID owner, UUID reviewer, UUID repository, boolean enable) {
        return blocking(() -> {
            try (var connection = open(); var tx = connection.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                if (enable) requireReadable(connection, owner.toString(), repository, true);
                String sql = enable ? """
                        INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission)
                        VALUES(?,?,'REPOSITORY_READ') ON CONFLICT(principal_id,repository_id,permission) DO NOTHING
                        """ : """
                        DELETE FROM current_repository_permission_grant
                        WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'
                        """;
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setString(1, reviewer.toString());
                    statement.setString(2, repository.toString());
                    boolean changed = statement.executeUpdate() == 1;
                    tx.execute("COMMIT");
                    return changed;
                }
            }
        });
    }

    @Override
    public Mono<RepositoryReadDecision> authorizeRepositoryRead(
            String principalId, RepositoryId repositoryId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    RepositoryReadDecision decision =
                            repositoryDetailAccess.authorizeRepositoryRead(
                                    connection, principalId, repositoryId);
                    connection.commit();
                    return decision;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<RepositoryDetailProjection> projectRepositoryDetail(
            RepositoryId repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    RepositoryDetailProjection projection =
                            repositoryDetailAccess.projectRepositoryDetail(
                                    connection, repositoryId);
                    connection.commit();
                    return projection;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<LegacyRepositoryMutationBlocked> resolveLegacyMutation(
            RepositoryId repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open();
                    PreparedStatement statement = connection.prepareStatement("""
                            SELECT legacy.repository_id
                            FROM catalog_repository legacy
                            WHERE legacy.repository_id = ?
                              AND length(legacy.name) BETWEEN 1 AND 100
                              AND substr(legacy.name, 1, 1) GLOB '[A-Za-z0-9]'
                              AND legacy.name NOT GLOB '*[^A-Za-z0-9._-]*'
                              AND legacy.canonical_path =
                                  legacy.group_path || '/' || legacy.name
                              AND (
                                  SELECT COUNT(*)
                                  FROM namespace_group_catalog parent_group
                                  WHERE parent_group.canonical_route = legacy.group_path
                                    AND parent_group.group_id IS NOT NULL
                              ) = 1
                              AND (
                                  SELECT COUNT(*)
                                  FROM namespace_sibling_reservation reservation
                                  WHERE reservation.parent_scope = legacy.group_path
                                    AND reservation.sibling_slug = legacy.name
                              ) = 1
                              AND NOT EXISTS (
                                  SELECT 1
                                  FROM namespace_repository_catalog authoritative
                                  WHERE authoritative.repository_id = legacy.repository_id
                              )
                              AND NOT EXISTS (
                                  SELECT 1
                                  FROM vanilla_repository_provisioning vanilla_evidence
                                  WHERE vanilla_evidence.repository_id = legacy.repository_id
                              )
                              AND NOT EXISTS (
                                  SELECT 1
                                  FROM repository_governance_metadata governed_evidence
                                  WHERE governed_evidence.repository_id = legacy.repository_id
                              )
                            """)) {
                statement.setString(1, repositoryId.value().toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new LegacyRepositoryMutationBlocked(
                            repositoryId,
                            LegacyRepositoryMutationBlockReason.KIND_EVIDENCE_MISSING);
                }
            }
        });
    }

    private static String findParentRoute(Connection connection, GroupId parentGroupId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT canonical_route
                FROM namespace_group_catalog
                WHERE group_id = ?
                """)) {
            statement.setString(1, parentGroupId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString("canonical_route") : null;
            }
        }
    }

    private static void requireNoLegacyRouteReservation(
            Connection connection, String parentRoute, String repositoryName)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM namespace_sibling_reservation
                WHERE parent_scope = ? AND sibling_slug = ?
                LIMIT 1
                """)) {
            statement.setString(1, parentRoute);
            statement.setString(2, repositoryName);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new works.magrathea.git.namespace.catalog.application
                            .GroupCatalogSiblingConflictException(
                            "A legacy sibling reservation already owns that exact parent/name key");
                }
            }
        }
    }

    private static void requireNoLegacyAdmissionOverlap(
            Connection connection, Repository repository, String parentRoute)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM catalog_repository
                WHERE lower(repository_id) = ?
                   OR (group_path = ? AND name = ?)
                   OR canonical_path = ?
                LIMIT 1
                """)) {
            String name = repository.name().value();
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, parentRoute);
            statement.setString(3, name);
            statement.setString(4, parentRoute + "/" + name);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new RepositoryCatalogIntegrityException(
                            repository.id(),
                            RepositoryCatalogIntegrityException.Reason
                                    .LEGACY_ADMISSION_REQUIRED);
                }
            }
        }
    }

    private static void insertAuthoritativeRepository(
            Connection connection, Repository repository) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_repository_catalog(
                    repository_id, parent_group_id, repository_name,
                    repository_kind, repository_state)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, repository.id().value().toString());
            statement.setString(2, repository.parentId().value().toString());
            statement.setString(3, repository.name().value());
            statement.setString(4, repository.kind().name());
            statement.setString(5, repository.state().name());
            statement.executeUpdate();
        }
    }

    private static void insertStableRepositoryReservation(
            Connection connection, Repository repository) throws SQLException {
        insertStableSiblingReservation(connection, repository.parentId(), repository.name().value(),
                "REPOSITORY", repository.id().value());
    }

    private static void insertStableSiblingReservation(
            Connection connection, GroupId parentId, String name, String ownerType, UUID ownerId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_stable_sibling_reservation(
                    parent_group_id, admitted_name, owner_type, owner_id)
                VALUES (?, ?, ?, ?)
                """)) {
            statement.setString(1, parentId.value().toString());
            statement.setString(2, name);
            statement.setString(3, ownerType);
            statement.setString(4, ownerId.toString());
            try {
                statement.executeUpdate();
            } catch (SQLException failure) {
                if (isUniqueConstraintViolation(failure)) {
                    throw new GroupCatalogSiblingConflictException(
                            "A stable sibling reservation already owns that exact parent/name key");
                }
                throw failure;
            }
        }
    }

    private static void requireNoMismatchingLegacyOverlap(
            Connection connection, GroupId parentGroupId, String parentRoute)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                WITH authoritative AS (
                    SELECT repository.repository_id,
                           repository.parent_group_id,
                           repository.repository_name,
                           parent.canonical_route AS parent_route,
                           parent.canonical_route || '/' || repository.repository_name
                               AS canonical_route
                    FROM namespace_repository_catalog repository
                    JOIN namespace_group_catalog parent
                      ON parent.group_id = repository.parent_group_id
                )
                SELECT authoritative.repository_id,
                       legacy.repository_id AS legacy_repository_id
                FROM authoritative
                JOIN catalog_repository legacy
                  ON lower(legacy.repository_id) = authoritative.repository_id
                  OR (legacy.group_path = authoritative.parent_route
                      AND legacy.name = authoritative.repository_name)
                  OR legacy.canonical_path = authoritative.canonical_route
                WHERE (authoritative.parent_group_id = ? OR legacy.group_path = ?)
                  AND NOT (
                      legacy.repository_id = authoritative.repository_id
                      AND legacy.group_path = authoritative.parent_route
                      AND legacy.name = authoritative.repository_name
                      AND legacy.canonical_path = authoritative.canonical_route
                  )
                LIMIT 1
                """)) {
            statement.setString(1, parentGroupId.value().toString());
            statement.setString(2, parentRoute);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    RepositoryId authoritativeId = new RepositoryId(UUID.fromString(
                            result.getString("repository_id")));
                    String legacyId = result.getString("legacy_repository_id");
                    if (authoritativeId.value().toString().equals(
                            legacyId.toLowerCase(java.util.Locale.ROOT))) {
                        SqliteRepositoryDetailAccess.requireExactCanonicalLegacyId(
                                authoritativeId, legacyId);
                    }
                    throw new RepositoryCatalogIntegrityException(
                            authoritativeId,
                            RepositoryCatalogIntegrityException.Reason
                                    .LEGACY_OVERLAP_MISMATCH);
                }
            }
        }
    }

    private static List<RepositoryRouteProjection> readAuthoritativeProjections(
            Connection connection,
            GroupId parentGroupId,
            String parentRoute,
            Optional<After> after,
            int limit) throws SQLException {
        List<RepositoryRouteProjection> projections = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, repository_name
                FROM namespace_repository_catalog
                WHERE parent_group_id = ? %s
                ORDER BY repository_name, repository_id
                LIMIT ?
                """.formatted(after.isPresent() ? "AND (repository_name, repository_id) > (?, ?)" : ""))) {
            statement.setString(1, parentGroupId.value().toString());
            bindProjectionWindow(statement, after, limit);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    RepositoryId repositoryId = new RepositoryId(UUID.fromString(
                            results.getString("repository_id")));
                    RepositoryName repositoryName = new RepositoryName(
                            results.getString("repository_name"));
                    projections.add(new RepositoryRouteProjection(
                            repositoryId,
                            parentGroupId,
                            repositoryName,
                            parentRoute,
                            parentRoute + "/" + repositoryName.value()));
                }
            }
        }
        return List.copyOf(projections);
    }

    private static List<RepositoryRouteProjection> readLegacyOnlyProjections(
            Connection connection,
            GroupId parentGroupId,
            String parentRoute,
            Optional<After> after,
            int limit) throws SQLException {
        List<RepositoryRouteProjection> projections = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT legacy.repository_id, legacy.name, legacy.canonical_path
                FROM catalog_repository legacy
                WHERE legacy.group_path = ?
                  AND NOT EXISTS (
                      SELECT 1
                      FROM namespace_repository_catalog authoritative
                      WHERE authoritative.repository_id = lower(legacy.repository_id)
                  ) %s
                ORDER BY legacy.name, legacy.repository_id
                LIMIT ?
                """.formatted(after.isPresent() ? "AND (legacy.name, legacy.repository_id) > (?, ?)" : ""))) {
            statement.setString(1, parentRoute);
            bindProjectionWindow(statement, after, limit);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    String legacyId = results.getString("repository_id");
                    RepositoryId repositoryId = new RepositoryId(UUID.fromString(
                            legacyId));
                    SqliteRepositoryDetailAccess.requireExactCanonicalLegacyId(
                            repositoryId, legacyId);
                    RepositoryName repositoryName = new RepositoryName(
                            results.getString("name"));
                    String canonicalRoute = parentRoute + "/" + repositoryName.value();
                    if (!canonicalRoute.equals(results.getString("canonical_path"))) {
                        throw new RepositoryCatalogIntegrityException(
                                repositoryId,
                                RepositoryCatalogIntegrityException.Reason
                                        .LEGACY_PROJECTION_INVALID);
                    }
                    projections.add(new RepositoryRouteProjection(
                            repositoryId,
                            parentGroupId,
                            repositoryName,
                            parentRoute,
                            canonicalRoute));
                }
            }
        }
        return List.copyOf(projections);
    }

    private static void bindProjectionWindow(PreparedStatement statement, Optional<After> after, int limit)
            throws SQLException {
        if (after.isPresent()) {
            var position = after.orElseThrow();
            statement.setString(2, position.name().value());
            statement.setString(3, position.repositoryId().value().toString());
            statement.setInt(4, limit);
        } else {
            statement.setInt(2, limit);
        }
    }

    @Override
    public Mono<GroupId> findCurrentPermissionGroup(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(permission, "permission");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    GroupId parentGroupId = repositoryDetailAccess
                            .resolveAuthorizationParent(
                                    connection, new RepositoryId(repositoryId));
                    GroupId grantedGroupId = parentGroupId == null ? null : groupPermissionAccess.findNearest(
                            connection, principalId, parentGroupId, permission);
                    connection.commit();
                    return grantedGroupId;
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                } catch (RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<CurrentRepositoryPushAuthorityRow> findCurrentPushAuthority(
            String principalId,
            UUID repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT permission.principal_id, permission.repository_id,
                           permission.permission, governance.write_state
                    FROM current_repository_permission_grant permission
                    JOIN repository_governance_metadata governance
                      ON governance.repository_id = permission.repository_id
                    WHERE permission.principal_id = ?
                      AND permission.repository_id = ?
                      AND permission.permission = 'REPOSITORY_PUSH'
                    """)) {
                statement.setString(1, principalId);
                statement.setString(2, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new CurrentRepositoryPushAuthorityRow(
                            result.getString("principal_id"),
                            UUID.fromString(result.getString("repository_id")),
                            RepositoryPermission.valueOf(result.getString("permission")),
                            result.getString("write_state"));
                }
            }
        });
    }

    @Override
    public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT r.repository_id, r.canonical_path,
                           g.lifetime_governance_family, g.write_state
                    FROM catalog_repository r
                    JOIN repository_governance_metadata g
                      ON g.repository_id = r.repository_id
                    WHERE r.canonical_path = ?
                    """)) {
                statement.setString(1, canonicalPath);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new GovernedRepositoryMetadataRow(
                            UUID.fromString(result.getString("repository_id")),
                            result.getString("canonical_path"),
                            result.getString("lifetime_governance_family"),
                            result.getString("write_state"));
                }
            }
        });
    }

    @Override
    public void close() {
        blockingScheduler.dispose();
    }

    private static VanillaRepositoryProvisioningCatalogEntry findVanillaProvisioning(
            Connection connection,
            String canonicalPath) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository_id, canonical_path, principal_id, key_fingerprint
                FROM vanilla_repository_provisioning
                WHERE canonical_path = ?
                """)) {
            statement.setString(1, canonicalPath);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new VanillaRepositoryProvisioningCatalogEntry(
                        UUID.fromString(result.getString("repository_id")),
                        result.getString("canonical_path"),
                        result.getString("principal_id"),
                        result.getString("key_fingerprint"));
            }
        }
    }

    private static void requireUnclaimedCatalogIdentity(
            Connection connection,
            VanillaRepositoryProvisioningCatalogEntry requested) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM catalog_repository
                WHERE canonical_path = ? OR repository_id = ?
                UNION ALL
                SELECT 1
                FROM namespace_repository_catalog
                WHERE repository_id = ?
                LIMIT 1
                """)) {
            statement.setString(1, requested.canonicalPath());
            statement.setString(2, requested.repositoryId().toString());
            statement.setString(3, requested.repositoryId().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new VanillaRepositoryProvisioningCatalogConflictException();
                }
            }
        }
    }

    private static void createGroupHierarchy(
            Connection connection,
            String canonicalRepositoryPath) throws SQLException {
        String[] segments = canonicalRepositoryPath.split("/", -1);
        if (segments.length < 2) {
            throw new VanillaRepositoryProvisioningCatalogConflictException();
        }
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT OR IGNORE INTO namespace_group(path, parent_path)
                VALUES (?, ?)
                """)) {
            String parent = null;
            for (int length = 1; length < segments.length; length++) {
                String path = String.join("/", Arrays.copyOfRange(segments, 0, length));
                insert.setString(1, path);
                if (parent == null) {
                    insert.setNull(2, java.sql.Types.VARCHAR);
                } else {
                    insert.setString(2, parent);
                }
                insert.executeUpdate();
                parent = path;
            }
        }
    }

    private static void insertVanillaCatalogState(
            Connection connection,
            VanillaRepositoryProvisioningCatalogEntry requested) throws SQLException {
        int nameSeparator = requested.canonicalPath().lastIndexOf('/');
        String groupPath = requested.canonicalPath().substring(0, nameSeparator);
        String repositoryName = requested.canonicalPath().substring(nameSeparator + 1);
        requireNoStableReservationForLegacyPath(connection, groupPath, repositoryName);
        try {
            insertSiblingReservation(connection, groupPath, repositoryName);
        } catch (GroupCatalogSiblingConflictException conflict) {
            throw new VanillaRepositoryProvisioningCatalogConflictException();
        }
        try (PreparedStatement repository = connection.prepareStatement("""
                    INSERT INTO catalog_repository(
                        repository_id, group_path, name, canonical_path)
                    VALUES (?, ?, ?, ?)
                    """);
                PreparedStatement intent = connection.prepareStatement("""
                    INSERT INTO vanilla_repository_provisioning(
                        repository_id, canonical_path, principal_id, key_fingerprint)
                    VALUES (?, ?, ?, ?)
                    """);
                PreparedStatement grant = connection.prepareStatement("""
                    INSERT INTO current_repository_permission_grant(
                        principal_id, repository_id, permission)
                    VALUES (?, ?, ?)
                    """)) {
            repository.setString(1, requested.repositoryId().toString());
            repository.setString(2, groupPath);
            repository.setString(3, repositoryName);
            repository.setString(4, requested.canonicalPath());
            repository.executeUpdate();

            intent.setString(1, requested.repositoryId().toString());
            intent.setString(2, requested.canonicalPath());
            intent.setString(3, requested.principalId());
            intent.setString(4, requested.keyFingerprint());
            intent.executeUpdate();

            for (RepositoryPermission permission : List.of(
                    RepositoryPermission.REPOSITORY_READ,
                    RepositoryPermission.REPOSITORY_PUSH)) {
                grant.setString(1, requested.principalId());
                grant.setString(2, requested.repositoryId().toString());
                grant.setString(3, permission.name());
                grant.executeUpdate();
            }
        }
    }

    private static void requireNoStableReservationForLegacyPath(
            Connection connection, String groupPath, String repositoryName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1
                FROM namespace_group_catalog parent
                JOIN namespace_stable_sibling_reservation sibling
                    ON sibling.parent_group_id = parent.group_id
                WHERE parent.canonical_route = ? AND sibling.admitted_name = ?
                LIMIT 1
                """)) {
            statement.setString(1, groupPath);
            statement.setString(2, repositoryName);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new VanillaRepositoryProvisioningCatalogConflictException();
                }
            }
        }
    }

    private Connection open() throws SQLException {
        return open(true);
    }

    /**
     * Opens an already admitted catalog without replaying general Namespace schema work.
     *
     * <p>Exact current-creation authorization can run only for a retained stable parent and a
     * pre-existing grant table. Skipping general schema application keeps this read-only point query
     * from backfilling compatibility reservations or performing unrelated DDL during authorization.
     * Missing or malformed admitted storage remains an infrastructure error rather than becoming an
     * empty grant or guessed repair.</p>
     */
    private Connection openExistingSchema() throws SQLException {
        return open(false);
    }

    /**
     * Derives the authoritative database file from a {@code jdbc:sqlite:} URL.
     *
     * <p>Only an absolute file URL has a layout to secure. A URL that denotes
     * transient or in-memory state has no installation file and is reported as
     * such by returning {@code null}, so the permission boundary is skipped
     * rather than guessed.</p>
     */
    private static Path databaseFileOf(String jdbcUrl) {
        String prefix = "jdbc:sqlite:";
        if (!jdbcUrl.startsWith(prefix)) {
            return null;
        }
        String target = jdbcUrl.substring(prefix.length());
        if (target.isBlank() || target.startsWith(":") || !target.startsWith("/")) {
            return null;
        }
        return Path.of(target);
    }

    /**
     * Creates the authoritative database owner-only, or converges an existing
     * file to owner-only, and then requires the exact mode. Runs once per adapter
     * instance, which is the boundary a service restart crosses.
     *
     * <p>The read-only {@link #openExistingSchema()} seam stays passive: it
     * admits no schema and touches no permissions, so exact current authorization
     * never performs storage repair.</p>
     */
    private void secureDatabaseFile() {
        Path file = databaseFile;
        if (file == null || databaseSecured) {
            return;
        }
        synchronized (databaseLayoutLock) {
            if (databaseSecured) {
                return;
            }
            try {
                if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                    Files.createFile(file,
                            PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS));
                } else {
                    Files.setPosixFilePermissions(file, OWNER_FILE_PERMISSIONS);
                }
                PosixFileAttributes attributes = Files.readAttributes(
                        file, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (!attributes.isRegularFile()) {
                    throw new IllegalStateException(
                            "Namespace catalog database is not a regular file");
                }
                if (!attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                    throw new IllegalStateException(
                            "Namespace catalog database is not owner-only");
                }
                databaseSecured = true;
            } catch (java.io.IOException | UnsupportedOperationException failure) {
                throw new IllegalStateException(
                        "Namespace catalog database could not be made owner-only", failure);
            }
        }
    }

    private Connection open(boolean initializeSchema) throws SQLException {
        if (initializeSchema) {
            secureDatabaseFile();
        }
        Connection connection = DriverManager.getConnection(jdbcUrl);
        boolean handedOff = false;
        Throwable pendingFailure = null;
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = " + busyTimeoutMilliseconds);
                statement.execute("PRAGMA foreign_keys = ON");
            }
            // Apply the schema lazily and idempotently on ordinary adapter work so
            // production bootstrap never blocks on initialize(). The exact current
            // authorization query deliberately consumes only an already admitted schema.
            if (initializeSchema) {
                ensureSchema(connection);
            }
            handedOff = true;
            return connection;
        } catch (SQLException | RuntimeException failure) {
            // A typed migration-collision (a RuntimeException) is raised while
            // schemaReady stays false, so a retry re-opens and re-runs the DDL.
            // Both the SQLite failure and the runtime collision must release the
            // connection deterministically; the finally below closes it when the
            // connection was never handed off, and any close failure is attached
            // to the in-flight exception instead of masking it.
            pendingFailure = failure;
            throw failure;
        } finally {
            if (!handedOff) {
                try {
                    connection.close();
                } catch (SQLException closeFailure) {
                    if (pendingFailure != null) {
                        pendingFailure.addSuppressed(closeFailure);
                    }
                }
            }
        }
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

    private static boolean isSqliteBusyOrLocked(SQLException failure) {
        for (SQLException current = failure; current != null; current = current.getNextException()) {
            int primaryResultCode = current.getErrorCode() & 0xff;
            if (primaryResultCode == SQLITE_BUSY || primaryResultCode == SQLITE_LOCKED) {
                return true;
            }
            String sqlState = current.getSQLState();
            if ("SQLITE_BUSY".equals(sqlState) || "SQLITE_LOCKED".equals(sqlState)) {
                return true;
            }
        }
        return false;
    }

    /** True when the failure is a SQLite unique-constraint violation (code 2067). */
    private static boolean isUniqueConstraintViolation(SQLException failure) {
        return failure.getErrorCode() == 2067
                || (failure.getErrorCode() & 0xff) == 19
                        && failure.getMessage() != null
                        && failure.getMessage().contains("UNIQUE");
    }

    /**
     * Inserts one reservation in the shared sibling namespace keyed by
     * {@code (parentScope, siblingSlug)}. A duplicate reservation (already held
     * by a child group or a repository under the same parent scope) fails with a
     * typed {@link GroupCatalogSiblingConflictException} that the REST surface
     * maps to HTTP 409.
     */
    /**
     * Writes the creator's current {@code REPOSITORY_CREATE} group permission
     * grant on an open transaction. The tuple is the only authority the
     * stable-identity creation ACL recognizes, so it is written exactly once for
     * the creator of the group and never for another principal.
     */
    private static void insertCreatorGrant(Connection connection,
            String creatorPrincipalId, GroupId groupId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO current_group_permission_grant(
                    principal_id, group_id, permission)
                VALUES (?, ?, ?)
                ON CONFLICT(principal_id, group_id, permission) DO NOTHING
                """)) {
            statement.setString(1, creatorPrincipalId);
            statement.setString(2, groupId.value().toString());
            statement.setString(3,
                    works.magrathea.git.namespace.catalog.repository.application
                            .RepositoryPermission.REPOSITORY_CREATE.name());
            statement.executeUpdate();
        }
    }

    private static String requireCreatorPrincipalId(String creatorPrincipalId) {
        if (creatorPrincipalId == null || creatorPrincipalId.isBlank()) {
            throw new IllegalArgumentException(
                    "creatorPrincipalId must be a non-blank immutable principal identifier");
        }
        return creatorPrincipalId;
    }

    private static void insertSiblingReservation(
            Connection connection,
            String parentScope,
            String siblingSlug) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO namespace_sibling_reservation(parent_scope, sibling_slug)
                VALUES (?, ?)
                """)) {
            statement.setString(1, parentScope);
            statement.setString(2, siblingSlug);
            try {
                statement.executeUpdate();
            } catch (SQLException failure) {
                if (isUniqueConstraintViolation(failure)) {
                    throw new works.magrathea.git.namespace.catalog.application
                            .GroupCatalogSiblingConflictException(
                            "A sibling already reserves that slug under the same parent scope");
                }
                throw failure;
            }
        }
    }

    /**
     * Counts shared-sibling reservations for {@code (parentScope, siblingSlug)}.
     * Used by acceptance steps to verify that a rejected cross-type collision
     * created no extra reservation. This is a read-only infrastructure query;
     * production chains never call it.
     */
    public Mono<Long> countSiblingReservations(String parentScope, String siblingSlug) {
        Objects.requireNonNull(parentScope, "parentScope");
        Objects.requireNonNull(siblingSlug, "siblingSlug");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT COUNT(*) FROM namespace_sibling_reservation
                    WHERE parent_scope = ? AND sibling_slug = ?
                    """)) {
                statement.setString(1, parentScope);
                statement.setString(2, siblingSlug);
                try (ResultSet results = statement.executeQuery()) {
                    if (!results.next()) {
                        return 0L;
                    }
                    return results.getLong(1);
                }
            }
        });
    }

    /** Reconstructs a root {@link NamespaceGroupRow} from a result-set row. */
    private static NamespaceGroupRow rootRowFrom(ResultSet results) throws SQLException {
        GroupId id = GroupId.of(UUID.fromString(results.getString("group_id")));
        GroupSlug slug = GroupSlug.of(results.getString("slug"));
        GroupRoute route = new GroupRoute(List.copyOf(
                Arrays.asList(results.getString("canonical_route").split("/"))));
        return new NamespaceGroupRow(id, slug, InstallationRootScope.INSTANCE, route);
    }

    /** Reconstructs a subgroup {@link NamespaceGroupRow} from a result-set row. */
    private static NamespaceGroupRow subgroupRowFrom(ResultSet results) throws SQLException {
        GroupId id = GroupId.of(UUID.fromString(results.getString("group_id")));
        GroupSlug slug = GroupSlug.of(results.getString("slug"));
        GroupId parentId = GroupId.of(UUID.fromString(results.getString("parent_group_id")));
        SubgroupScope scope = SubgroupScope.of(parentId);
        GroupRoute route = new GroupRoute(List.copyOf(
                Arrays.asList(results.getString("canonical_route").split("/"))));
        return new NamespaceGroupRow(id, slug, scope, route);
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(blockingScheduler);
    }

    private static NamespacePath parsePath(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T call() throws SQLException;
    }
}
