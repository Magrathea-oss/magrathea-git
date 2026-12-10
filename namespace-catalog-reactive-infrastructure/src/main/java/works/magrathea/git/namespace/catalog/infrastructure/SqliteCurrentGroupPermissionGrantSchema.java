package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import works.magrathea.git.namespace.catalog.application.CurrentGroupPermissionGrantMigration.Outcome;
import works.magrathea.git.namespace.catalog.application.CurrentGroupPermissionGrantMigrationException;

/**
 * Maintains the Identity and Access current Group-grant repository in stable-GroupId form.
 *
 * <p>The table is current state. This helper is not an event store, write-ahead log, audit store,
 * outbox, immutable document store, projection worker, or authorization policy. Namespace Catalog
 * rows provide an exact one-time route-to-ID ACL mapping only for the admitted legacy rebuild.</p>
 */
final class SqliteCurrentGroupPermissionGrantSchema {

    private static final String TABLE = "current_group_permission_grant";
    private static final String MIGRATION_TABLE =
            "current_group_permission_grant_migration";
    private static final String LEGACY_INDEX =
            "current_group_permission_scope_lookup";
    private static final String STABLE_INDEX =
            "current_group_permission_group_lookup";

    private static final String CREATE_LEGACY_TABLE = """
            CREATE TABLE current_group_permission_grant (
                principal_id TEXT NOT NULL,
                permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_CREATE',
                        'REPOSITORY_READ')),
                PRIMARY KEY (principal_id, permission_scope, permission)
            )
            """;

    private static final String CREATE_CURRENT_TABLE = """
            CREATE TABLE current_group_permission_grant (
                principal_id TEXT NOT NULL,
                group_id TEXT NOT NULL,
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_CREATE',
                        'REPOSITORY_READ')),
                PRIMARY KEY (principal_id, group_id, permission)
            )
            """;

    private static final String CREATE_MIGRATION_TABLE = """
            CREATE TABLE current_group_permission_grant_migration (
                principal_id TEXT NOT NULL,
                group_id TEXT NOT NULL,
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_CREATE',
                        'REPOSITORY_READ')),
                PRIMARY KEY (principal_id, group_id, permission)
            )
            """;

    private static final String CREATE_STABLE_INDEX = """
            CREATE INDEX current_group_permission_group_lookup
            ON current_group_permission_grant(
                group_id, permission, principal_id)
            """;

    private static final List<ColumnShape> LEGACY_COLUMNS = List.of(
            new ColumnShape(0, "principal_id", "TEXT", 1, null, 1, 0),
            new ColumnShape(1, "permission_scope", "TEXT", 1, null, 2, 0),
            new ColumnShape(2, "permission", "TEXT", 1, null, 3, 0));

    private static final List<ColumnShape> STABLE_COLUMNS = List.of(
            new ColumnShape(0, "principal_id", "TEXT", 1, null, 1, 0),
            new ColumnShape(1, "group_id", "TEXT", 1, null, 2, 0),
            new ColumnShape(2, "permission", "TEXT", 1, null, 3, 0));

    private SqliteCurrentGroupPermissionGrantSchema() {
    }

    static void ensure(Connection connection) {
        admit(connection, true);
    }

    static Outcome migrateExisting(Connection connection) {
        return admit(connection, false);
    }

    private static Outcome admit(Connection connection, boolean initializeAbsentTable) {
        Objects.requireNonNull(connection, "connection");
        try {
            requireMigrationAdmission(connection);
            requireNoMigrationResidue(connection);
            return switch (classifyTable(connection)) {
                case ABSENT -> {
                    if (!initializeAbsentTable) throw new SQLException("Expected existing Group grant authority");
                    transactionally(connection, () -> createFreshStableTable(connection));
                    yield Outcome.ALREADY_CURRENT;
                }
                case LEGACY -> {
                    transactionally(connection, () -> migrateLegacyTable(connection));
                    yield Outcome.MIGRATED;
                }
                case STABLE -> {
                    requireStableShape(connection);
                    requireDatabaseIntegrity(connection);
                    yield Outcome.ALREADY_CURRENT;
                }
            };
        } catch (SQLException | RuntimeException failure) {
            // The public boundary deliberately carries no data-bearing cause or suppressed detail.
            throw new CurrentGroupPermissionGrantMigrationException();
        }
    }

    static boolean migrateWithGroupMappings(Connection connection) throws SQLException {
        if (connection.getAutoCommit()) throw new SQLException("Expected the catalog migration transaction");
        requireForeignKeysEnabled(connection);
        requireNoMigrationResidue(connection);
        switch (classifyTable(connection)) {
            case ABSENT -> createFreshStableTable(connection);
            case LEGACY -> {
                migrateLegacyTable(connection);
                return true;
            }
            case STABLE -> {
                requireStableShape(connection);
                requireDatabaseIntegrity(connection);
            }
        }
        return false;
    }

    private static TableState classifyTable(Connection connection)
            throws SQLException {
        List<String> objectTypes = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT type
                        FROM sqlite_schema
                        WHERE name = 'current_group_permission_grant'
                        ORDER BY type
                        """)) {
            while (results.next()) {
                objectTypes.add(results.getString(1));
            }
        }
        if (objectTypes.isEmpty()) {
            requireLookupIndexesAbsent(connection);
            return TableState.ABSENT;
        }
        if (!objectTypes.equals(List.of("table"))) {
            throw new SQLException("Unexpected current Group-grant schema object");
        }

        List<ColumnShape> columns = readColumns(connection, TABLE);
        if (columns.equals(LEGACY_COLUMNS)) {
            return TableState.LEGACY;
        }
        if (columns.equals(STABLE_COLUMNS)) {
            return TableState.STABLE;
        }
        throw new SQLException("Unexpected current Group-grant table shape");
    }

    private static void createFreshStableTable(Connection connection)
            throws SQLException {
        requireNoMigrationResidue(connection);
        requireLookupIndexesAbsent(connection);
        executeUpdate(connection, CREATE_CURRENT_TABLE);
        executeUpdate(connection, CREATE_STABLE_INDEX);
        requireStableShape(connection);
        requireDatabaseIntegrity(connection);
    }

    private static void migrateLegacyTable(Connection connection)
            throws SQLException {
        requireNoMigrationResidue(connection);
        requireLegacyShape(connection);
        requireDatabaseIntegrity(connection);
        requireEveryScopeMapsExactlyOnce(connection);

        executeUpdate(connection, CREATE_MIGRATION_TABLE);
        executeUpdate(connection, """
                INSERT INTO current_group_permission_grant_migration(
                    principal_id, group_id, permission)
                SELECT source.principal_id,
                       catalog.group_id,
                       source.permission
                FROM current_group_permission_grant source
                JOIN namespace_group_catalog catalog
                  ON catalog.canonical_route COLLATE BINARY =
                     source.permission_scope COLLATE BINARY
                """);
        requireExactMappedCopy(connection);

        executeUpdate(connection, "DROP TABLE " + TABLE);
        executeUpdate(connection, "ALTER TABLE " + MIGRATION_TABLE
                + " RENAME TO " + TABLE);
        executeUpdate(connection, CREATE_STABLE_INDEX);
        requireStableShape(connection);
        requireNoMigrationResidue(connection);
        requireDatabaseIntegrity(connection);
    }

    private static void requireLegacyShape(Connection connection)
            throws SQLException {
        requireColumns(connection, TABLE, LEGACY_COLUMNS);
        requireTablePolicy(connection, TABLE);
        requireExactTableDefinition(connection, TABLE, CREATE_LEGACY_TABLE);
        List<ForeignKeyShape> foreignKeys = readForeignKeys(connection, TABLE);
        List<ForeignKeyShape> expected = List.of(new ForeignKeyShape(
                0,
                0,
                "namespace_group",
                "permission_scope",
                "path",
                "NO ACTION",
                "NO ACTION",
                "NONE"));
        if (!foreignKeys.equals(expected)) {
            throw new SQLException("Unexpected legacy Group-grant foreign-key shape");
        }
        requireExactIndexes(
                connection,
                TABLE,
                LEGACY_INDEX,
                List.of("permission_scope", "permission", "principal_id"),
                List.of("principal_id", "permission_scope", "permission"));
        requireNoTableTriggers(connection, TABLE);
    }

    private static void requireStableShape(Connection connection)
            throws SQLException {
        requireColumns(connection, TABLE, STABLE_COLUMNS);
        requireTablePolicy(connection, TABLE);
        requireExactTableDefinition(connection, TABLE, CREATE_CURRENT_TABLE);
        if (!readForeignKeys(connection, TABLE).isEmpty()) {
            throw new SQLException(
                    "Current Group grants must not have a cross-context foreign key");
        }
        requireExactIndexes(
                connection,
                TABLE,
                STABLE_INDEX,
                List.of("group_id", "permission", "principal_id"),
                List.of("principal_id", "group_id", "permission"));
        requireNoTableTriggers(connection, TABLE);
        if (schemaObjectExists(connection, LEGACY_INDEX)) {
            throw new SQLException("The legacy Group-grant lookup index remains");
        }
    }

    private static void requireEveryScopeMapsExactlyOnce(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM (
                            SELECT source.permission_scope
                            FROM (
                                SELECT DISTINCT permission_scope COLLATE BINARY
                                    AS permission_scope
                                FROM current_group_permission_grant
                            ) source
                            LEFT JOIN namespace_group_catalog catalog
                              ON catalog.canonical_route COLLATE BINARY =
                                 source.permission_scope COLLATE BINARY
                            GROUP BY source.permission_scope COLLATE BINARY
                            HAVING COUNT(catalog.group_id) <> 1
                        ) invalid_mapping
                        """)) {
            if (!result.next() || result.getLong(1) != 0 || result.next()) {
                throw new SQLException(
                        "A legacy Group-grant route is unmapped or ambiguous");
            }
        }
    }

    private static void requireExactMappedCopy(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM current_group_permission_grant),
                            (SELECT COUNT(*)
                             FROM current_group_permission_grant_migration),
                            EXISTS (
                                SELECT source.principal_id,
                                       catalog.group_id,
                                       source.permission
                                FROM current_group_permission_grant source
                                JOIN namespace_group_catalog catalog
                                  ON catalog.canonical_route COLLATE BINARY =
                                     source.permission_scope COLLATE BINARY
                                EXCEPT
                                SELECT principal_id, group_id, permission
                                FROM current_group_permission_grant_migration
                            ),
                            EXISTS (
                                SELECT principal_id, group_id, permission
                                FROM current_group_permission_grant_migration
                                EXCEPT
                                SELECT source.principal_id,
                                       catalog.group_id,
                                       source.permission
                                FROM current_group_permission_grant source
                                JOIN namespace_group_catalog catalog
                                  ON catalog.canonical_route COLLATE BINARY =
                                     source.permission_scope COLLATE BINARY
                            )
                        """)) {
            if (!result.next()
                    || result.getLong(1) != result.getLong(2)
                    || result.getInt(3) != 0
                    || result.getInt(4) != 0
                    || result.next()) {
                throw new SQLException(
                        "The stable Group-grant rebuild did not preserve every tuple");
            }
        }
    }

    private static void requireColumns(
            Connection connection,
            String table,
            List<ColumnShape> expected) throws SQLException {
        if (!readColumns(connection, table).equals(expected)) {
            throw new SQLException("Unexpected current Group-grant columns");
        }
    }

    private static List<ColumnShape> readColumns(
            Connection connection, String table) throws SQLException {
        List<ColumnShape> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA table_xinfo('" + escapedLiteral(table) + "')")) {
            while (results.next()) {
                columns.add(new ColumnShape(
                        results.getInt("cid"),
                        results.getString("name"),
                        results.getString("type"),
                        results.getInt("notnull"),
                        results.getString("dflt_value"),
                        results.getInt("pk"),
                        results.getInt("hidden")));
            }
        }
        return List.copyOf(columns);
    }

    private static void requireTablePolicy(Connection connection, String table)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT ncol, wr, strict
                        FROM pragma_table_list
                        WHERE schema = 'main' AND name = 'current_group_permission_grant'
                        """)) {
            if (!result.next()
                    || result.getInt("ncol") != 3
                    || result.getInt("wr") != 0
                    || result.getInt("strict") != 0
                    || result.next()) {
                throw new SQLException("Unexpected current Group-grant table policy");
            }
        }
        String normalized = normalizedSql(tableSql(connection, table));
        if (normalized.contains("WITHOUTROWID") || normalized.endsWith("STRICT")) {
            throw new SQLException("Unexpected current Group-grant table mode");
        }
    }

    private static void requireExactTableDefinition(
            Connection connection, String table, String admittedDefinition)
            throws SQLException {
        String actual = normalizedSql(tableSql(connection, table));
        String admitted = normalizedSql(admittedDefinition);
        if (!actual.equals(admitted)) {
            throw new SQLException(
                    "Unexpected current Group-grant table definition");
        }
    }

    private static void requireExactIndexes(
            Connection connection,
            String table,
            String expectedLookupName,
            List<String> expectedLookupColumns,
            List<String> expectedPrimaryKeyColumns) throws SQLException {
        List<IndexShape> indexes = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_list('" + escapedLiteral(table) + "')")) {
            while (results.next()) {
                String name = results.getString("name");
                indexes.add(new IndexShape(
                        name,
                        results.getInt("unique"),
                        results.getString("origin"),
                        results.getInt("partial"),
                        readIndexColumns(connection, name),
                        readIndexTerms(connection, name),
                        indexSql(connection, name)));
            }
        }
        List<IndexShape> primary = indexes.stream()
                .filter(index -> "pk".equals(index.origin()))
                .toList();
        List<IndexShape> explicit = indexes.stream()
                .filter(index -> "c".equals(index.origin()))
                .toList();
        if (indexes.size() != 2
                || primary.size() != 1
                || explicit.size() != 1
                || primary.getFirst().unique() != 1
                || primary.getFirst().partial() != 0
                || !primary.getFirst().columns().equals(expectedPrimaryKeyColumns)
                || !hasExactBinaryAscendingKeyTerms(
                        primary.getFirst(), expectedPrimaryKeyColumns)) {
            throw new SQLException("Unexpected current Group-grant primary-key index");
        }
        IndexShape lookup = explicit.getFirst();
        String expectedNormalizedSql = normalizedSql(
                "CREATE INDEX " + expectedLookupName + " ON " + table
                        + "(" + String.join(",", expectedLookupColumns) + ")");
        if (!expectedLookupName.equals(lookup.name())
                || lookup.unique() != 0
                || lookup.partial() != 0
                || !lookup.columns().equals(expectedLookupColumns)
                || !hasExactBinaryAscendingKeyTerms(
                        lookup, expectedLookupColumns)
                || !expectedNormalizedSql.equals(normalizedSql(lookup.sql()))) {
            throw new SQLException("Unexpected current Group-grant lookup index");
        }
    }

    private static boolean hasExactBinaryAscendingKeyTerms(
            IndexShape index, List<String> expectedColumns) {
        List<IndexTermShape> terms = index.terms();
        if (terms.size() != expectedColumns.size() + 1) {
            return false;
        }
        for (int sequence = 0; sequence < expectedColumns.size(); sequence++) {
            String expectedColumn = expectedColumns.get(sequence);
            IndexTermShape term = terms.get(sequence);
            if (term.sequence() != sequence
                    || term.columnId() != columnOrdinal(expectedColumn)
                    || !expectedColumn.equals(term.columnName())
                    || term.descending() != 0
                    || !"BINARY".equals(term.collation())
                    || term.key() != 1) {
                return false;
            }
        }
        IndexTermShape auxiliaryRowId = terms.getLast();
        return auxiliaryRowId.sequence() == expectedColumns.size()
                && auxiliaryRowId.columnId() == -1
                && auxiliaryRowId.columnName() == null
                && auxiliaryRowId.descending() == 0
                && "BINARY".equals(auxiliaryRowId.collation())
                && auxiliaryRowId.key() == 0;
    }

    private static int columnOrdinal(String column) {
        return switch (column) {
            case "principal_id" -> 0;
            case "permission_scope", "group_id" -> 1;
            case "permission" -> 2;
            default -> throw new IllegalArgumentException(
                    "Unknown current Group-grant index column");
        };
    }

    private static List<String> readIndexColumns(
            Connection connection, String indexName) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_info('" + escapedLiteral(indexName) + "')")) {
            while (results.next()) {
                columns.add(results.getString("name"));
            }
        }
        return List.copyOf(columns);
    }

    private static List<IndexTermShape> readIndexTerms(
            Connection connection, String indexName) throws SQLException {
        List<IndexTermShape> terms = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_xinfo('"
                                + escapedLiteral(indexName) + "')")) {
            while (results.next()) {
                terms.add(new IndexTermShape(
                        results.getInt("seqno"),
                        results.getInt("cid"),
                        results.getString("name"),
                        results.getInt("desc"),
                        results.getString("coll"),
                        results.getInt("key")));
            }
        }
        return List.copyOf(terms);
    }

    private static List<ForeignKeyShape> readForeignKeys(
            Connection connection, String table) throws SQLException {
        List<ForeignKeyShape> foreignKeys = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA foreign_key_list('" + escapedLiteral(table) + "')")) {
            while (results.next()) {
                foreignKeys.add(new ForeignKeyShape(
                        results.getInt("id"),
                        results.getInt("seq"),
                        results.getString("table"),
                        results.getString("from"),
                        results.getString("to"),
                        results.getString("on_update"),
                        results.getString("on_delete"),
                        results.getString("match")));
            }
        }
        foreignKeys.sort(java.util.Comparator.comparingInt(ForeignKeyShape::id)
                .thenComparingInt(ForeignKeyShape::sequence));
        return List.copyOf(foreignKeys);
    }

    private static String tableSql(Connection connection, String table)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT sql
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND name = 'current_group_permission_grant'
                        """)) {
            if (!result.next()) {
                throw new SQLException("The current Group-grant table is absent");
            }
            String sql = result.getString(1);
            if (sql == null || result.next()) {
                throw new SQLException(
                        "The current Group-grant table definition is ambiguous");
            }
            return sql;
        }
    }

    private static String indexSql(Connection connection, String indexName)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT sql
                        FROM sqlite_schema
                        WHERE type = 'index'
                          AND name = '%s'
                        """.formatted(escapedLiteral(indexName)))) {
            if (!result.next()) {
                throw new SQLException("The current Group-grant index is absent");
            }
            String sql = result.getString(1);
            if (result.next()) {
                throw new SQLException("The current Group-grant index is ambiguous");
            }
            return sql;
        }
    }

    private static void requireNoTableTriggers(
            Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM sqlite_schema
                        WHERE type = 'trigger'
                          AND tbl_name = 'current_group_permission_grant'
                        """)) {
            if (!result.next() || result.getLong(1) != 0 || result.next()) {
                throw new SQLException("Unexpected current Group-grant trigger");
            }
        }
    }

    private static void requireNoMigrationResidue(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM sqlite_schema
                        WHERE name LIKE 'current_group_permission_grant%'
                          AND name <> 'current_group_permission_grant'
                        """)) {
            if (!result.next() || result.getLong(1) != 0 || result.next()) {
                throw new SQLException(
                        "A current Group-grant migration object remains");
            }
        }
    }

    private static void requireLookupIndexesAbsent(Connection connection)
            throws SQLException {
        if (schemaObjectExists(connection, LEGACY_INDEX)
                || schemaObjectExists(connection, STABLE_INDEX)) {
            throw new SQLException("A Group-grant lookup index exists without its table");
        }
    }

    private static boolean schemaObjectExists(
            Connection connection, String name) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM sqlite_schema
                        WHERE name = '%s'
                        """.formatted(escapedLiteral(name)))) {
            return result.next() && result.getLong(1) != 0 && !result.next();
        }
    }

    private static void requireMigrationAdmission(Connection connection)
            throws SQLException {
        if (!connection.getAutoCommit()) {
            throw new SQLException(
                    "Current Group-grant migration requires an autocommit boundary");
        }
        requireForeignKeysEnabled(connection);
    }

    private static void requireDatabaseIntegrity(Connection connection)
            throws SQLException {
        requireForeignKeysEnabled(connection);
        try (Statement statement = connection.createStatement();
                ResultSet violations = statement.executeQuery(
                        "PRAGMA foreign_key_check")) {
            if (violations.next()) {
                throw new SQLException(
                        "SQLite foreign_key_check failed during Group-grant migration");
            }
        }
        try (Statement statement = connection.createStatement();
                ResultSet integrity = statement.executeQuery("PRAGMA integrity_check")) {
            if (!integrity.next()
                    || !"ok".equalsIgnoreCase(integrity.getString(1))
                    || integrity.next()) {
                throw new SQLException(
                        "SQLite integrity_check failed during Group-grant migration");
            }
        }
    }

    private static void requireForeignKeysEnabled(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            if (!result.next() || result.getInt(1) != 1 || result.next()) {
                throw new SQLException(
                        "SQLite foreign_keys must remain enabled during Group-grant migration");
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
        Throwable pending = null;
        try {
            connection.setAutoCommit(false);
            work.execute();
            requireForeignKeysEnabled(connection);
            connection.commit();
        } catch (SQLException | RuntimeException failure) {
            pending = failure;
            rollback(connection, failure);
            throw failure;
        } finally {
            restoreConnectionPolicy(connection, pending);
        }
    }

    private static void restoreConnectionPolicy(
            Connection connection, Throwable pending) throws SQLException {
        SQLException restoration = null;
        try {
            if (!connection.getAutoCommit()) {
                connection.setAutoCommit(true);
            }
        } catch (SQLException failure) {
            restoration = failure;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException failure) {
            restoration = combine(restoration, failure);
        }
        try {
            requireForeignKeysEnabled(connection);
        } catch (SQLException failure) {
            restoration = combine(restoration, failure);
        }
        if (restoration != null) {
            if (pending != null) {
                pending.addSuppressed(restoration);
            } else {
                throw restoration;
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

    private static void rollback(Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }

    private static String normalizedSql(String sql) {
        if (sql == null) {
            return "";
        }
        return sql.toUpperCase(Locale.ROOT)
                .replace("\"", "")
                .replace("`", "")
                .replace("[", "")
                .replace("]", "")
                .replaceAll("\\s+", "");
    }

    private static String escapedLiteral(String value) {
        return value.replace("'", "''");
    }

    private enum TableState {
        ABSENT,
        LEGACY,
        STABLE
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
            String defaultValue,
            int primaryKeyPosition,
            int hidden) {
    }

    private record ForeignKeyShape(
            int id,
            int sequence,
            String referencedTable,
            String sourceColumn,
            String targetColumn,
            String onUpdate,
            String onDelete,
            String match) {
    }

    private record IndexShape(
            String name,
            int unique,
            String origin,
            int partial,
            List<String> columns,
            List<IndexTermShape> terms,
            String sql) {
    }

    private record IndexTermShape(
            int sequence,
            int columnId,
            String columnName,
            int descending,
            String collation,
            int key) {
    }
}
