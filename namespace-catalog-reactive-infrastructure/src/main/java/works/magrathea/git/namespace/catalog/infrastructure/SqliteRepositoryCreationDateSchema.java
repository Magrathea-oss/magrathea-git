package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Adds nullable creation provenance to the existing repository current-state row. */
final class SqliteRepositoryCreationDateSchema {
    private SqliteRepositoryCreationDateSchema() {}

    static void ensure(Connection connection) throws SQLException {
        try (Statement sql = connection.createStatement()) {
            if (hasColumn(sql) && hasTrigger(sql)) return;
            sql.execute("BEGIN IMMEDIATE");
            try {
                // Another catalog opener may have completed the migration while this one waited.
                if (!hasColumn(sql)) {
                    sql.executeUpdate("""
                            ALTER TABLE namespace_repository_catalog ADD COLUMN created_at_epoch_ms INTEGER
                            CHECK (created_at_epoch_ms IS NULL OR (typeof(created_at_epoch_ms) = 'integer'
                                AND created_at_epoch_ms BETWEEN -62135596800000 AND 253402300799999))
                            """);
                }
                if (!hasTrigger(sql)) {
                    sql.executeUpdate("""
                            CREATE TRIGGER immutable_namespace_repository_creation_date
                            BEFORE UPDATE OF created_at_epoch_ms ON namespace_repository_catalog
                            WHEN NEW.created_at_epoch_ms IS NOT OLD.created_at_epoch_ms
                            BEGIN
                                SELECT RAISE(ABORT, 'Repository creation date is immutable');
                            END
                            """);
                }
                sql.execute("COMMIT");
            } catch (SQLException failure) {
                try { sql.execute("ROLLBACK"); }
                catch (SQLException rollbackFailure) { failure.addSuppressed(rollbackFailure); }
                throw failure;
            }
        }
    }

    private static boolean hasColumn(Statement sql) throws SQLException {
        try (var row = sql.executeQuery("""
                SELECT 1 FROM pragma_table_info('namespace_repository_catalog') WHERE name='created_at_epoch_ms'
                """)) {
            return row.next();
        }
    }

    private static boolean hasTrigger(Statement sql) throws SQLException {
        try (var row = sql.executeQuery("""
                SELECT 1 FROM sqlite_schema WHERE type='trigger' AND tbl_name='namespace_repository_catalog'
                AND name='immutable_namespace_repository_creation_date'
                """)) {
            return row.next();
        }
    }
}
