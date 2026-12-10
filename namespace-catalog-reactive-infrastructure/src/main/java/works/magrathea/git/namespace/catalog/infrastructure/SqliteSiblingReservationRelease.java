package works.magrathea.git.namespace.catalog.infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationInspection.Key;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationRelease;

/** Re-reads ownership and removes at most one compatibility row under a SQLite writer transaction. */
public final class SqliteSiblingReservationRelease implements SiblingReservationRelease, AutoCloseable {
    private static final String EXACT_KEY = "parent_scope = ? COLLATE BINARY AND sibling_slug = ? COLLATE BINARY";

    private static final String CLAIMED = """
            WITH target(parent_scope, sibling_slug) AS (VALUES (?, ?)),
            candidate_route(route) AS (
                SELECT parent_scope || '/' || sibling_slug FROM target
                UNION ALL SELECT sibling_slug FROM target WHERE parent_scope = 'INSTALLATION_ROOT'
            ),
            current_parent(group_id) AS (
                SELECT group_id FROM namespace_group_catalog, target
                WHERE canonical_route = target.parent_scope COLLATE BINARY
            ),
            recorded_route(route) AS (
                SELECT path FROM namespace_group
                UNION ALL SELECT parent_path FROM namespace_group
                UNION ALL SELECT canonical_route FROM namespace_group_catalog
                UNION ALL SELECT canonical_path FROM catalog_repository
                UNION ALL SELECT group_path FROM catalog_repository
                UNION ALL SELECT canonical_path FROM vanilla_repository_provisioning
                UNION ALL SELECT canonical_route FROM vanilla_repository_creation_wal
            )
            SELECT EXISTS (
                SELECT 1 FROM recorded_route AS record, candidate_route AS candidate
                WHERE record.route = candidate.route COLLATE BINARY
                   OR substr(record.route, 1, length(candidate.route) + 1) = candidate.route || '/' COLLATE BINARY
                UNION ALL
                SELECT 1 FROM namespace_group_catalog AS child, target
                WHERE child.slug = target.sibling_slug COLLATE BINARY
                  AND ((target.parent_scope = 'INSTALLATION_ROOT' AND child.scope = 'INSTALLATION_ROOT')
                       OR child.parent_group_id IN (SELECT group_id FROM current_parent)
                       OR child.scope IN (SELECT group_id FROM current_parent))
                UNION ALL
                SELECT 1 FROM catalog_repository AS legacy, target
                WHERE legacy.group_path = target.parent_scope COLLATE BINARY
                  AND legacy.name = target.sibling_slug COLLATE BINARY
                UNION ALL
                SELECT 1 FROM namespace_repository_catalog AS repository, target
                WHERE repository.parent_group_id IN (SELECT group_id FROM current_parent)
                  AND repository.repository_name = target.sibling_slug COLLATE BINARY
                UNION ALL
                SELECT 1 FROM namespace_stable_sibling_reservation AS reservation, target
                WHERE reservation.parent_group_id IN (SELECT group_id FROM current_parent)
                  AND reservation.admitted_name = target.sibling_slug COLLATE BINARY
                UNION ALL
                SELECT 1 FROM vanilla_repository_creation_wal AS creation, target
                WHERE creation.parent_group_id IN (SELECT group_id FROM current_parent)
                  AND creation.repository_name = target.sibling_slug COLLATE BINARY
                UNION ALL
                SELECT count(*) FROM current_parent HAVING count(*) > 1
            )
            """;

    private final String jdbcUrl;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "catalog-reservation-release");

    public SqliteSiblingReservationRelease(Path database) {
        jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw";
    }

    @Override
    public Mono<Outcome> release(Key key) {
        Objects.requireNonNull(key, "key");
        return Mono.fromCallable(() -> releaseInTransaction(key)).subscribeOn(worker);
    }

    private Outcome releaseInTransaction(Key key) throws SQLException {
        try (var connection = DriverManager.getConnection(jdbcUrl); var transaction = connection.createStatement()) {
            transaction.execute("PRAGMA busy_timeout = 1000");
            transaction.execute("PRAGMA foreign_keys = ON");
            transaction.execute("BEGIN IMMEDIATE");
            try {
                Outcome outcome = release(connection, key);
                transaction.execute(outcome == Outcome.RELEASED ? "COMMIT" : "ROLLBACK");
                return outcome;
            } catch (SQLException | RuntimeException failure) {
                try {
                    transaction.execute("ROLLBACK");
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private static Outcome release(Connection connection, Key key) throws SQLException {
        try (var sql = connection.createStatement(); var problems = sql.executeQuery("PRAGMA foreign_key_check")) {
            if (problems.next()) throw new SQLException("Catalog ownership links could not be verified");
        }
        boolean claimed = matches(connection, CLAIMED, key);
        if (!matches(connection, "SELECT EXISTS (SELECT 1 FROM namespace_sibling_reservation WHERE " + EXACT_KEY + ")", key)) {
            return Outcome.ABSENT;
        }
        if (claimed) return Outcome.CLAIMED;

        try (var delete = connection.prepareStatement("DELETE FROM namespace_sibling_reservation WHERE " + EXACT_KEY)) {
            delete.setString(1, key.parentScope());
            delete.setString(2, key.siblingSlug());
            if (delete.executeUpdate() != 1) throw new SQLException("Expected one exact reservation deletion");
        }
        try (var sql = connection.createStatement(); var effects = sql.executeQuery("SELECT total_changes()")) {
            if (!effects.next() || effects.getLong(1) != 1L) throw new SQLException("Unexpected reservation deletion effects");
        }
        return Outcome.RELEASED;
    }

    private static boolean matches(Connection connection, String sql, Key key) throws SQLException {
        try (var query = connection.prepareStatement(sql)) {
            query.setString(1, key.parentScope());
            query.setString(2, key.siblingSlug());
            try (var result = query.executeQuery()) {
                if (!result.next()) throw new SQLException("Missing reservation evidence");
                return result.getBoolean(1);
            }
        }
    }

    @Override
    public void close() {
        worker.dispose();
    }
}
