package works.magrathea.git.namespace.catalog.infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.LegacyGroupMigration;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;

/** One stopped-service writer transaction over Group identity and current grants. */
public final class SqliteLegacyGroupMigration implements LegacyGroupMigration, AutoCloseable {
    private static final String ROOT_SCOPE = "INSTALLATION_ROOT";
    private final String jdbcUrl;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "legacy-group-migration");

    public SqliteLegacyGroupMigration(Path database) {
        jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw";
    }

    @Override
    public Mono<Result> migrate() {
        return Mono.fromCallable(this::execute).subscribeOn(worker);
    }

    private Result execute() throws SQLException {
        var options = new Properties();
        options.setProperty("transaction_mode", "IMMEDIATE");
        try (var db = DriverManager.getConnection(jdbcUrl, options); var sql = db.createStatement()) {
            sql.execute("PRAGMA busy_timeout = 1000");
            sql.execute("PRAGMA foreign_keys = ON");
            db.setAutoCommit(false);
            try {
                require(tableExists(db, "namespace_group"), "Missing legacy Group catalog");
                SqliteNamespaceGroupSchema.ensureGroups(sql);
                SqliteNamespaceGroupSchema.ensureStableReservations(sql);
                SqliteNamespaceGroupSchema.ensureCompatibilityReservations(sql);
                sql.executeUpdate("CREATE INDEX IF NOT EXISTS namespace_group_catalog_route_lookup ON namespace_group_catalog(canonical_route)");
                validateGroupHierarchy(sql);
                requireNoRows(sql, """
                        SELECT 1 FROM namespace_group GROUP BY path COLLATE BINARY HAVING COUNT(*) > 1 LIMIT 1
                        """, "Ambiguous legacy Group path");
                int groups = assignLegacyGroups(db, sql);
                boolean hasLegacyRepositories = tableExists(db, "catalog_repository");
                checkRepositoryClaims(db, sql, hasLegacyRepositories);
                reserveGroupNames(sql);
                if (hasLegacyRepositories) reserveLegacyRepositoryNames(sql);
                boolean grants = SqliteCurrentGroupPermissionGrantSchema.migrateWithGroupMappings(db);
                db.commit();
                return new Result(groups, grants);
            } catch (SQLException | RuntimeException failure) {
                try {
                    db.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private static void validateGroupHierarchy(Statement sql) throws SQLException {
        requireNoRows(sql, """
                SELECT 1 FROM namespace_group_catalog
                GROUP BY canonical_route COLLATE BINARY HAVING COUNT(*) > 1 LIMIT 1
                """, "Ambiguous current Group route");
        try (var rows = sql.executeQuery("""
                SELECT child.group_id, child.slug, child.scope, child.parent_group_id,
                       child.canonical_route, parent.canonical_route
                FROM namespace_group_catalog child
                LEFT JOIN namespace_group_catalog parent ON child.parent_group_id = parent.group_id COLLATE BINARY
                """)) {
            while (rows.next()) {
                canonicalId(rows.getString(1));
                var slug = GroupSlug.of(rows.getString(2));
                String parent = rows.getString(4);
                String scope = rows.getString(3);
                String route = rows.getString(5);
                if (parent == null) {
                    require(ROOT_SCOPE.equals(scope) && slug.value().equals(route), "Invalid current root Group");
                } else {
                    String parentRoute = rows.getString(6);
                    require(parentRoute != null && parent.equals(scope) && (parentRoute + "/" + slug.value()).equals(route),
                            "Invalid current Group parent");
                }
            }
        }
    }

    private static int assignLegacyGroups(Connection db, Statement sql) throws SQLException {
        int count = 0;
        // A valid parent path is shorter than its child. This reads source rows without retaining the hierarchy in memory.
        try (var rows = sql.executeQuery("SELECT path, parent_path FROM namespace_group ORDER BY length(path), path COLLATE BINARY");
                var insert = db.prepareStatement("""
                        INSERT INTO namespace_group_catalog(group_id, slug, scope, parent_group_id, canonical_route)
                        VALUES (?, ?, ?, ?, ?)
                        """)) {
            while (rows.next()) {
                String path = rows.getString(1);
                require(path != null, "Missing legacy Group path");
                int split = path.lastIndexOf('/');
                String expectedParent = split < 0 ? null : path.substring(0, split);
                require(Objects.equals(expectedParent, rows.getString(2)), "Legacy parent does not match its exact child path");
                var slug = GroupSlug.of(path.substring(split + 1));
                var existing = groupAtRoute(db, path);
                if (existing != null) continue;
                GroupId id = GroupId.of(UUID.randomUUID());
                GroupId parent = expectedParent == null ? null : groupAtRoute(db, expectedParent);
                require(expectedParent == null || parent != null, "Missing exact parent Group");
                Group group = parent == null ? Group.admitRoot(id, slug)
                        : Group.admitSubgroup(id, slug, new SubgroupScope(parent), List.of(expectedParent.split("/", -1)));
                String parentIdentity = parent == null ? null : parent.value().toString();
                insert.setString(1, group.id().value().toString());
                insert.setString(2, group.slug().value());
                insert.setString(3, parentIdentity == null ? ROOT_SCOPE : parentIdentity);
                insert.setString(4, parentIdentity);
                insert.setString(5, group.route().canonicalPath());
                require(insert.executeUpdate() == 1, "Expected one Group identity assignment");
                count++;
            }
        }
        return count;
    }

    private static GroupId groupAtRoute(Connection db, String route) throws SQLException {
        try (var query = db.prepareStatement("SELECT group_id FROM namespace_group_catalog WHERE canonical_route = ? COLLATE BINARY LIMIT 2")) {
            query.setString(1, route);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return null;
                var id = canonicalId(rows.getString(1));
                require(!rows.next(), "Ambiguous stable Group identity");
                return id;
            }
        }
    }

    private static GroupId canonicalId(String value) throws SQLException {
        require(value != null, "Current Group has no identity");
        UUID parsed = UUID.fromString(value);
        require(parsed.toString().equals(value), "Noncanonical stable Group identity");
        return GroupId.of(parsed);
    }

    private static void checkRepositoryClaims(Connection db, Statement sql, boolean hasLegacyRepositories) throws SQLException {
        if (hasLegacyRepositories) {
            requireNoRows(sql, """
                    SELECT 1 FROM namespace_group_catalog child
                    JOIN catalog_repository repository ON repository.canonical_path = child.canonical_route COLLATE BINARY
                    LIMIT 1
                    """, "A legacy Repository occupies a Group route");
            requireNoRows(sql, """
                    SELECT 1 FROM namespace_group_catalog child
                    JOIN namespace_group_catalog parent ON parent.group_id = child.parent_group_id
                    JOIN catalog_repository repository ON repository.group_path = parent.canonical_route COLLATE BINARY
                                                       AND repository.name = child.slug COLLATE BINARY
                    LIMIT 1
                    """, "A legacy Repository occupies a Group sibling name");
        }
        if (tableExists(db, "namespace_repository_catalog")) {
            requireNoRows(sql, """
                    SELECT 1 FROM namespace_group_catalog child
                    JOIN namespace_repository_catalog repository ON repository.parent_group_id = child.parent_group_id
                        AND repository.repository_name = child.slug COLLATE BINARY
                    LIMIT 1
                    """, "An admitted Repository occupies a Group sibling name");
        }
    }

    private static void reserveGroupNames(Statement sql) throws SQLException {
        sql.executeUpdate("""
                INSERT INTO namespace_stable_sibling_reservation(parent_group_id, admitted_name, owner_type, owner_id)
                SELECT child.parent_group_id, child.slug, 'GROUP', child.group_id
                FROM namespace_group_catalog child JOIN namespace_group legacy ON legacy.path = child.canonical_route COLLATE BINARY
                WHERE child.parent_group_id IS NOT NULL
                ON CONFLICT(parent_group_id, admitted_name) DO NOTHING
                """);
        requireNoRows(sql, """
                SELECT 1 FROM namespace_group_catalog child
                JOIN namespace_group legacy ON legacy.path = child.canonical_route COLLATE BINARY
                LEFT JOIN namespace_stable_sibling_reservation claim
                  ON claim.parent_group_id = child.parent_group_id AND claim.admitted_name = child.slug COLLATE BINARY
                WHERE child.parent_group_id IS NOT NULL AND (claim.owner_type IS NOT 'GROUP' OR claim.owner_id IS NOT child.group_id)
                LIMIT 1
                """, "An incompatible stable reservation occupies the Group sibling name");
        sql.executeUpdate("""
                INSERT INTO namespace_sibling_reservation(parent_scope, sibling_slug)
                SELECT COALESCE(parent.canonical_route, 'INSTALLATION_ROOT'), child.slug
                FROM namespace_group_catalog child JOIN namespace_group legacy ON legacy.path = child.canonical_route COLLATE BINARY
                LEFT JOIN namespace_group_catalog parent ON parent.group_id = child.parent_group_id
                WHERE 1
                ON CONFLICT(parent_scope, sibling_slug) DO NOTHING
                """);
    }

    private static void reserveLegacyRepositoryNames(Statement sql) throws SQLException {
        // Repository admission retains ownership of kind, readiness and stable Repository reservations.
        sql.executeUpdate("""
                INSERT INTO namespace_sibling_reservation(parent_scope, sibling_slug)
                SELECT group_path, name FROM catalog_repository WHERE 1
                ON CONFLICT(parent_scope, sibling_slug) DO NOTHING
                """);
    }

    private static boolean tableExists(Connection db, String name) throws SQLException {
        try (var query = db.prepareStatement("SELECT type FROM sqlite_schema WHERE name = ? COLLATE BINARY")) {
            query.setString(1, name);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return false;
                require("table".equals(rows.getString(1)) && !rows.next(), "Unexpected catalog schema object");
                return true;
            }
        }
    }

    private static void requireNoRows(Statement sql, String query, String failure) throws SQLException {
        try (var rows = sql.executeQuery(query)) {
            require(!rows.next(), failure);
        }
    }

    private static void require(boolean allowed, String failure) throws SQLException {
        if (!allowed) throw new SQLException(failure);
    }

    @Override
    public void close() {
        worker.dispose();
    }
}
