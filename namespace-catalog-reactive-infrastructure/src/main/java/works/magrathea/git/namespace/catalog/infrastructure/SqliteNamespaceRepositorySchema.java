package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.SQLException;
import java.sql.Statement;

/** Shared current-state schema for admitted Repository aggregates. */
final class SqliteNamespaceRepositorySchema {
    private SqliteNamespaceRepositorySchema() {}

    static void ensure(Statement statement) throws SQLException {
        // Complete-only Repository aggregate current state. Kind and state
        // deliberately have no defaults, and no legacy row is backfilled by
        // schema application: presence of this complete row is admission.
        statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS namespace_repository_catalog (
                        repository_id TEXT NOT NULL PRIMARY KEY
                            CHECK (
                                length(repository_id) = 36
                                AND repository_id = lower(repository_id)
                                AND substr(repository_id, 9, 1) = '-'
                                AND substr(repository_id, 14, 1) = '-'
                                AND substr(repository_id, 19, 1) = '-'
                                AND substr(repository_id, 24, 1) = '-'
                                AND length(replace(repository_id, '-', '')) = 32
                                AND replace(repository_id, '-', '')
                                    NOT GLOB '*[^0-9a-f]*'
                            ),
                        parent_group_id TEXT NOT NULL
                            REFERENCES namespace_group_catalog(group_id)
                            ON UPDATE RESTRICT ON DELETE RESTRICT,
                        repository_name TEXT COLLATE BINARY NOT NULL
                            CHECK (
                                length(repository_name) BETWEEN 1 AND 100
                                AND substr(repository_name, 1, 1)
                                    GLOB '[A-Za-z0-9]'
                                AND repository_name
                                    NOT GLOB '*[^A-Za-z0-9._-]*'
                            ),
                        repository_kind TEXT NOT NULL
                            CHECK (repository_kind IN ('VANILLA', 'GOVERNED')),
                        repository_state TEXT NOT NULL
                            CHECK (repository_state IN (
                                'RECOVERY_REQUIRED',
                                'READY')),
                        UNIQUE (parent_group_id, repository_name)
                    )
                    """);
        statement.executeUpdate("""
                    CREATE TRIGGER IF NOT EXISTS
                        immutable_namespace_repository_catalog_facts
                    BEFORE UPDATE OF
                        repository_id,
                        parent_group_id,
                        repository_name,
                        repository_kind
                    ON namespace_repository_catalog
                    BEGIN
                        SELECT RAISE(ABORT,
                            'Repository identity, parent, name, and kind are immutable');
                    END
                    """);
        statement.executeUpdate("""
                    CREATE TRIGGER IF NOT EXISTS
                        forward_only_namespace_repository_catalog_state
                    BEFORE UPDATE OF repository_state
                    ON namespace_repository_catalog
                    WHEN NOT (
                        NEW.repository_state = OLD.repository_state
                        OR (
                            OLD.repository_state = 'RECOVERY_REQUIRED'
                            AND NEW.repository_state = 'READY'
                        )
                    )
                    BEGIN
                        SELECT RAISE(ABORT,
                            'Repository state may only replay or advance to READY');
                    END
                    """);
        statement.executeUpdate("""
                    CREATE TRIGGER IF NOT EXISTS
                        no_delete_namespace_repository_catalog
                    BEFORE DELETE ON namespace_repository_catalog
                    BEGIN
                        SELECT RAISE(ABORT,
                            'Repository aggregate deletion is absent in v0.1');
                    END
                    """);
    }
}
