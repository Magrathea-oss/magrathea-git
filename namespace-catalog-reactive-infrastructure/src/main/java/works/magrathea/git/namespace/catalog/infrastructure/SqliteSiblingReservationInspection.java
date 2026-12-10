package works.magrathea.git.namespace.catalog.infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationInspection;

/** Inspects one existing SQLite catalog snapshot without running schema initialization. */
public final class SqliteSiblingReservationInspection implements SiblingReservationInspection, AutoCloseable {
    private static final String LEGACY_SOURCES = """
            SELECT CASE WHEN scope = 'INSTALLATION_ROOT' THEN 'INSTALLATION_ROOT'
                        ELSE substr(canonical_route, 1, length(canonical_route) - length(slug) - 1)
                   END, slug
            FROM namespace_group_catalog
            UNION ALL
            SELECT parent.canonical_route, child.slug
            FROM namespace_group_catalog child
            JOIN namespace_group_catalog parent ON parent.group_id = child.parent_group_id
            UNION ALL
            SELECT group_path, name FROM catalog_repository
            """;
    private static final String CURRENT_REPOSITORIES = """
            UNION ALL
            SELECT parent.canonical_route, repo.repository_name
            FROM namespace_repository_catalog repo
            JOIN namespace_group_catalog parent ON parent.group_id = repo.parent_group_id
            """;
    private static final String STABLE_RESERVATIONS = """
            UNION ALL
            SELECT parent.canonical_route, sibling.admitted_name
            FROM namespace_stable_sibling_reservation sibling
            JOIN namespace_group_catalog parent ON parent.group_id = sibling.parent_group_id
            """;

    private final String jdbcUrl;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "catalog-reservation-inspection");

    public SqliteSiblingReservationInspection(Path database) {
        this.jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=ro";
    }

    @Override
    public Mono<Report> inspect() {
        return Mono.fromCallable(this::readSnapshot).subscribeOn(worker);
    }

    private Report readSnapshot() throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            connection.setAutoCommit(false);
            Set<String> optionalTables = currentTables(connection);
            String query = """
                    WITH recorded(parent_scope, sibling_slug) AS (
                    %s
                    %s
                    %s
                    )
                    SELECT parent_scope, sibling_slug FROM namespace_sibling_reservation
                    EXCEPT SELECT parent_scope, sibling_slug FROM recorded
                    ORDER BY parent_scope, sibling_slug
                    LIMIT ?
                    """.formatted(LEGACY_SOURCES,
                    optionalTables.contains("namespace_repository_catalog") ? CURRENT_REPOSITORIES : "",
                    optionalTables.contains("namespace_stable_sibling_reservation") ? STABLE_RESERVATIONS : "");
            var unmatched = new ArrayList<Key>(REPORT_LIMIT);
            try (var statement = connection.prepareStatement(query)) {
                statement.setInt(1, REPORT_LIMIT + 1);
                try (var rows = statement.executeQuery()) {
                    while (rows.next()) {
                        if (unmatched.size() == REPORT_LIMIT) return new Report(unmatched, true);
                        unmatched.add(new Key(rows.getString("parent_scope"), rows.getString("sibling_slug")));
                    }
                }
            }
            return new Report(unmatched, false);
        }
    }

    private static Set<String> currentTables(Connection connection) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("""
                SELECT name FROM main.sqlite_schema
                WHERE type = 'table' AND name IN ('namespace_repository_catalog', 'namespace_stable_sibling_reservation')
                """)) {
            var result = new HashSet<String>();
            while (rows.next()) result.add(rows.getString(1));
            return result;
        }
    }

    @Override
    public void close() {
        worker.dispose();
    }
}
