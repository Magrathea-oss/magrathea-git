package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.SQLException;
import java.sql.Statement;

/** Shared definitions for Group identity and the two existing sibling indexes. */
final class SqliteNamespaceGroupSchema {
    private SqliteNamespaceGroupSchema() {}

    static void ensureGroups(Statement statement) throws SQLException {
        statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS namespace_group_catalog (
                        group_id TEXT PRIMARY KEY,
                        slug TEXT NOT NULL,
                        scope TEXT NOT NULL,
                        parent_group_id TEXT,
                        canonical_route TEXT NOT NULL,
                        UNIQUE (scope, slug)
                    )
                    """);
        statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS namespace_group_catalog_root_lookup
                    ON namespace_group_catalog(scope, slug)
                    """);
        statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS namespace_group_catalog_parent_lookup
                    ON namespace_group_catalog(parent_group_id, slug)
                    """);
    }

    static void ensureStableReservations(Statement statement) throws SQLException {
        // Stable-ID sibling reservation authority for new aggregate writes.
        // It is deliberately separate from the retained route-keyed
        // namespace_sibling_reservation compatibility table below.
        statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS namespace_stable_sibling_reservation (
                        parent_group_id TEXT NOT NULL
                            REFERENCES namespace_group_catalog(group_id)
                            ON UPDATE RESTRICT ON DELETE RESTRICT,
                        admitted_name TEXT COLLATE BINARY NOT NULL
                            CHECK (
                                length(admitted_name) BETWEEN 1 AND 100
                                AND substr(admitted_name, 1, 1)
                                    GLOB '[A-Za-z0-9]'
                                AND admitted_name
                                    NOT GLOB '*[^A-Za-z0-9._-]*'
                            ),
                        owner_type TEXT NOT NULL
                            CHECK (owner_type IN ('GROUP', 'REPOSITORY')),
                        owner_id TEXT NOT NULL
                            CHECK (
                                length(owner_id) = 36
                                AND owner_id = lower(owner_id)
                                AND substr(owner_id, 9, 1) = '-'
                                AND substr(owner_id, 14, 1) = '-'
                                AND substr(owner_id, 19, 1) = '-'
                                AND substr(owner_id, 24, 1) = '-'
                                AND length(replace(owner_id, '-', '')) = 32
                                AND replace(owner_id, '-', '')
                                    NOT GLOB '*[^0-9a-f]*'
                            ),
                        PRIMARY KEY (parent_group_id, admitted_name),
                        UNIQUE (owner_type, owner_id)
                    )
                    """);
    }

    static void ensureCompatibilityReservations(Statement statement) throws SQLException {
        // Shared sibling slug namespace: one reservation per parent scope
        // so a child-group slug and a repository name cannot both exist
        // under the same parent scope. Both group creation and repository
        // creation insert here; UNIQUE(parent_scope, sibling_slug) is the
        // cross-type collision guard that maps to HTTP 409.
        statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS namespace_sibling_reservation (
                        parent_scope TEXT NOT NULL,
                        sibling_slug TEXT NOT NULL,
                        UNIQUE (parent_scope, sibling_slug)
                    )
                    """);
        statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS namespace_sibling_reservation_lookup
                    ON namespace_sibling_reservation(parent_scope, sibling_slug)
                    """);
    }
}
