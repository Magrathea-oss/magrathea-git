package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Maintains the direct Repository-grant current-state table independently of the
 * retained legacy path projection.
 *
 * <p>This is a versioned infrastructure schema rebuild, not an aggregate event
 * store, write-ahead log, audit store, outbox, or event-sourcing mechanism.</p>
 */
final class SqliteCurrentRepositoryPermissionGrantSchema {

    private static final String TABLE = "current_repository_permission_grant";
    private static final String MIGRATION_TABLE =
            "current_repository_permission_grant_stable_id_migration";
    private static final String LOOKUP_INDEX = "current_repository_permission_lookup";

    private static final String CREATE_CURRENT_TABLE = """
            CREATE TABLE current_repository_permission_grant (
                principal_id TEXT NOT NULL,
                repository_id TEXT NOT NULL,
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_READ',
                        'REPOSITORY_PUSH')),
                PRIMARY KEY (principal_id, repository_id, permission)
            )
            """;

    private static final String CREATE_MIGRATION_TABLE = """
            CREATE TABLE current_repository_permission_grant_stable_id_migration (
                principal_id TEXT NOT NULL,
                repository_id TEXT NOT NULL,
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_READ',
                        'REPOSITORY_PUSH')),
                PRIMARY KEY (principal_id, repository_id, permission)
            )
            """;

    private static final String CREATE_LOOKUP_INDEX = """
            CREATE INDEX IF NOT EXISTS current_repository_permission_lookup
            ON current_repository_permission_grant(
                repository_id, permission, principal_id)
            """;

    private SqliteCurrentRepositoryPermissionGrantSchema() {
    }

    static void ensure(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        requireMigrationAdmission(connection);

        if (!tableExists(connection)) {
            transactionally(connection, () -> {
                executeUpdate(connection, CREATE_CURRENT_TABLE);
                executeUpdate(connection, CREATE_LOOKUP_INDEX);
                requireCurrentShape(connection);
                requireDatabaseIntegrity(connection);
            });
            return;
        }

        List<ForeignKeyShape> foreignKeys = readForeignKeys(connection);
        if (foreignKeys.isEmpty()) {
            transactionally(connection, () -> {
                executeUpdate(connection, CREATE_LOOKUP_INDEX);
                requireCurrentShape(connection);
                requireDatabaseIntegrity(connection);
            });
            return;
        }

        requireExpectedLegacyForeignKey(foreignKeys);
        requireColumnAndPermissionShape(connection);
        requireForeignKeyIntegrity(connection);
        rebuildLegacyTable(connection);
    }

    private static void rebuildLegacyTable(Connection connection) throws SQLException {
        transactionally(connection, () -> {
            executeUpdate(connection, "DROP TABLE IF EXISTS " + MIGRATION_TABLE);
            executeUpdate(connection, CREATE_MIGRATION_TABLE);
            executeUpdate(connection, """
                    INSERT INTO current_repository_permission_grant_stable_id_migration(
                        principal_id, repository_id, permission)
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    """);
            requireExactCopy(connection);
            executeUpdate(connection, "DROP TABLE " + TABLE);
            executeUpdate(connection, "ALTER TABLE " + MIGRATION_TABLE
                    + " RENAME TO " + TABLE);
            executeUpdate(connection, CREATE_LOOKUP_INDEX);
            requireCurrentShape(connection);
            requireDatabaseIntegrity(connection);
        });
    }

    private static void requireMigrationAdmission(Connection connection)
            throws SQLException {
        if (!connection.getAutoCommit()) {
            throw new SQLException(
                    "Direct-grant schema migration requires an autocommit connection boundary");
        }
        requireForeignKeysEnabled(connection);
    }

    private static void requireExpectedLegacyForeignKey(
            List<ForeignKeyShape> foreignKeys) throws SQLException {
        if (foreignKeys.size() != 1) {
            throw new SQLException(
                    "Unexpected direct-grant foreign-key shape; migration fails closed");
        }
        ForeignKeyShape foreignKey = foreignKeys.getFirst();
        if (foreignKey.sequence() != 0
                || !"catalog_repository".equals(foreignKey.referencedTable())
                || !"repository_id".equals(foreignKey.sourceColumn())
                || !"repository_id".equals(foreignKey.targetColumn())) {
            throw new SQLException(
                    "Unexpected direct-grant foreign-key target; migration fails closed");
        }
    }

    private static void requireExactCopy(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM current_repository_permission_grant),
                            (SELECT COUNT(*)
                             FROM current_repository_permission_grant_stable_id_migration),
                            EXISTS (
                                SELECT principal_id, repository_id, permission
                                FROM current_repository_permission_grant
                                EXCEPT
                                SELECT principal_id, repository_id, permission
                                FROM current_repository_permission_grant_stable_id_migration
                            ),
                            EXISTS (
                                SELECT principal_id, repository_id, permission
                                FROM current_repository_permission_grant_stable_id_migration
                                EXCEPT
                                SELECT principal_id, repository_id, permission
                                FROM current_repository_permission_grant
                            )
                        """)) {
            if (!result.next()
                    || result.getLong(1) != result.getLong(2)
                    || result.getInt(3) != 0
                    || result.getInt(4) != 0
                    || result.next()) {
                throw new SQLException(
                        "Direct-grant rebuild did not preserve every tuple exactly");
            }
        }
    }

    private static void requireCurrentShape(Connection connection) throws SQLException {
        requireColumnAndPermissionShape(connection);
        if (!readForeignKeys(connection).isEmpty()) {
            throw new SQLException(
                    "Current direct Repository grants must not reference a legacy catalog row");
        }
        requireLookupIndex(connection);
    }

    private static void requireColumnAndPermissionShape(Connection connection)
            throws SQLException {
        List<ColumnShape> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA table_info('current_repository_permission_grant')")) {
            while (results.next()) {
                columns.add(new ColumnShape(
                        results.getInt("cid"),
                        results.getString("name"),
                        results.getString("type"),
                        results.getInt("notnull"),
                        results.getInt("pk")));
            }
        }
        List<ColumnShape> expected = List.of(
                new ColumnShape(0, "principal_id", "TEXT", 1, 1),
                new ColumnShape(1, "repository_id", "TEXT", 1, 2),
                new ColumnShape(2, "permission", "TEXT", 1, 3));
        if (!expected.equals(columns)) {
            throw new SQLException(
                    "Unexpected direct-grant columns or constraints; migration fails closed");
        }

        String normalizedSql = tableSql(connection)
                .toUpperCase(Locale.ROOT)
                .replaceAll("\\s+", "");
        String exactCheck =
                "CHECK(PERMISSIONIN('REPOSITORY_READ','REPOSITORY_PUSH'))";
        if (!normalizedSql.contains(exactCheck)
                || countOccurrences(normalizedSql, "'REPOSITORY_READ'") != 1
                || countOccurrences(normalizedSql, "'REPOSITORY_PUSH'") != 1) {
            throw new SQLException(
                    "Unexpected direct-grant permission CHECK; migration fails closed");
        }
    }

    private static void requireLookupIndex(Connection connection) throws SQLException {
        boolean found = false;
        try (Statement statement = connection.createStatement();
                ResultSet indexes = statement.executeQuery(
                        "PRAGMA index_list('current_repository_permission_grant')")) {
            while (indexes.next()) {
                if (LOOKUP_INDEX.equals(indexes.getString("name"))) {
                    if (indexes.getInt("unique") != 0) {
                        throw new SQLException(
                                "The direct-grant lookup index must remain non-unique");
                    }
                    found = true;
                }
            }
        }
        if (!found) {
            throw new SQLException("The direct-grant lookup index is absent");
        }

        List<String> indexedColumns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet columns = statement.executeQuery(
                        "PRAGMA index_info('current_repository_permission_lookup')")) {
            while (columns.next()) {
                indexedColumns.add(columns.getString("name"));
            }
        }
        if (!indexedColumns.equals(
                List.of("repository_id", "permission", "principal_id"))) {
            throw new SQLException(
                    "The direct-grant lookup index has an unexpected column order");
        }
    }

    private static List<ForeignKeyShape> readForeignKeys(Connection connection)
            throws SQLException {
        List<ForeignKeyShape> foreignKeys = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA foreign_key_list('current_repository_permission_grant')")) {
            while (results.next()) {
                foreignKeys.add(new ForeignKeyShape(
                        results.getInt("id"),
                        results.getInt("seq"),
                        results.getString("table"),
                        results.getString("from"),
                        results.getString("to")));
            }
        }
        return List.copyOf(foreignKeys);
    }

    private static String tableSql(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT sql
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND name = 'current_repository_permission_grant'
                        """)) {
            if (!result.next()) {
                throw new SQLException("The direct-grant table is absent");
            }
            String sql = result.getString(1);
            if (sql == null || result.next()) {
                throw new SQLException("The direct-grant table definition is ambiguous");
            }
            return sql;
        }
    }

    private static boolean tableExists(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND name = 'current_repository_permission_grant'
                        """)) {
            return result.next() && result.getInt(1) == 1 && !result.next();
        }
    }

    private static void requireForeignKeyIntegrity(Connection connection)
            throws SQLException {
        requireForeignKeysEnabled(connection);
        try (Statement statement = connection.createStatement();
                ResultSet violations = statement.executeQuery(
                        "PRAGMA foreign_key_check")) {
            if (violations.next()) {
                throw new SQLException(
                        "SQLite foreign_key_check failed during direct-grant migration");
            }
        }
    }

    private static void requireDatabaseIntegrity(Connection connection)
            throws SQLException {
        requireForeignKeyIntegrity(connection);
        try (Statement statement = connection.createStatement();
                ResultSet integrity = statement.executeQuery("PRAGMA integrity_check")) {
            if (!integrity.next()
                    || !"ok".equalsIgnoreCase(integrity.getString(1))
                    || integrity.next()) {
                throw new SQLException(
                        "SQLite integrity_check failed during direct-grant migration");
            }
        }
    }

    private static void requireForeignKeysEnabled(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            if (!result.next() || result.getInt(1) != 1 || result.next()) {
                throw new SQLException(
                        "SQLite foreign_keys policy must remain enabled during migration");
            }
        }
    }

    private static void executeUpdate(Connection connection, String sql)
            throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static void transactionally(Connection connection, SqlWork work)
            throws SQLException {
        requireMigrationAdmission(connection);
        Throwable pendingFailure = null;
        try {
            connection.setAutoCommit(false);
            work.execute();
            requireForeignKeysEnabled(connection);
            connection.commit();
        } catch (SQLException failure) {
            pendingFailure = failure;
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        } catch (RuntimeException failure) {
            pendingFailure = failure;
            rollbackPreservingOriginalFailure(connection, failure);
            throw failure;
        } finally {
            restoreConnectionPolicy(connection, pendingFailure);
        }
    }

    private static void restoreConnectionPolicy(
            Connection connection, Throwable pendingFailure) throws SQLException {
        SQLException restorationFailure = null;
        try {
            if (!connection.getAutoCommit()) {
                connection.setAutoCommit(true);
            }
        } catch (SQLException failure) {
            restorationFailure = failure;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException failure) {
            restorationFailure = combine(restorationFailure, failure);
        }
        try {
            requireForeignKeysEnabled(connection);
        } catch (SQLException failure) {
            restorationFailure = combine(restorationFailure, failure);
        }
        if (restorationFailure != null) {
            if (pendingFailure != null) {
                pendingFailure.addSuppressed(restorationFailure);
            } else {
                throw restorationFailure;
            }
        }
    }

    private static SQLException combine(
            SQLException current, SQLException additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, Throwable originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int offset = 0;
        while ((offset = text.indexOf(token, offset)) >= 0) {
            count++;
            offset += token.length();
        }
        return count;
    }

    @FunctionalInterface
    private interface SqlWork {
        void execute() throws SQLException;
    }

    private record ColumnShape(
            int ordinal,
            String name,
            String type,
            int notNull,
            int primaryKeyPosition) {
    }

    private record ForeignKeyShape(
            int id,
            int sequence,
            String referencedTable,
            String sourceColumn,
            String targetColumn) {
    }
}
