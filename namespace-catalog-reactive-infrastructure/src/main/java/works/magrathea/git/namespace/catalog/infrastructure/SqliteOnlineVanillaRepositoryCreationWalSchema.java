package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Versioned SQLite WAL/idempotency/exact-result schema for online VANILLA creation. */
final class SqliteOnlineVanillaRepositoryCreationWalSchema {

    static final String TABLE = "vanilla_repository_creation_wal";
    static final String RECONCILIATION_INDEX =
            "vanilla_repository_creation_reconciliation";

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS vanilla_repository_creation_wal (
                idempotency_key TEXT NOT NULL PRIMARY KEY
                    CHECK (
                        length(idempotency_key) = 36
                        AND idempotency_key = lower(idempotency_key)
                        AND substr(idempotency_key, 9, 1) = '-'
                        AND substr(idempotency_key, 14, 1) = '-'
                        AND substr(idempotency_key, 19, 1) = '-'
                        AND substr(idempotency_key, 24, 1) = '-'
                        AND length(replace(idempotency_key, '-', '')) = 32
                        AND replace(idempotency_key, '-', '')
                            NOT GLOB '*[^0-9a-f]*'
                    ),
                contract_version INTEGER NOT NULL
                    CHECK (contract_version = 1),
                request_fingerprint TEXT NOT NULL
                    CHECK (
                        length(request_fingerprint) = 71
                        AND substr(request_fingerprint, 1, 7) = 'sha256:'
                        AND substr(request_fingerprint, 8)
                            = lower(substr(request_fingerprint, 8))
                        AND substr(request_fingerprint, 8)
                            NOT GLOB '*[^0-9a-f]*'
                    ),
                principal_id TEXT NOT NULL
                    CHECK (
                        length(principal_id) = 36
                        AND principal_id = lower(principal_id)
                        AND substr(principal_id, 9, 1) = '-'
                        AND substr(principal_id, 14, 1) = '-'
                        AND substr(principal_id, 19, 1) = '-'
                        AND substr(principal_id, 24, 1) = '-'
                        AND length(replace(principal_id, '-', '')) = 32
                        AND replace(principal_id, '-', '')
                            NOT GLOB '*[^0-9a-f]*'
                    ),
                parent_group_id TEXT NOT NULL
                    REFERENCES namespace_group_catalog(group_id)
                    ON UPDATE RESTRICT ON DELETE RESTRICT
                    CHECK (
                        length(parent_group_id) = 36
                        AND parent_group_id = lower(parent_group_id)
                        AND substr(parent_group_id, 9, 1) = '-'
                        AND substr(parent_group_id, 14, 1) = '-'
                        AND substr(parent_group_id, 19, 1) = '-'
                        AND substr(parent_group_id, 24, 1) = '-'
                        AND length(replace(parent_group_id, '-', '')) = 32
                        AND replace(parent_group_id, '-', '')
                            NOT GLOB '*[^0-9a-f]*'
                    ),
                repository_name TEXT COLLATE BINARY NOT NULL
                    CHECK (
                        length(repository_name) BETWEEN 1 AND 100
                        AND substr(repository_name, 1, 1) GLOB '[A-Za-z0-9]'
                        AND repository_name NOT GLOB '*[^A-Za-z0-9._-]*'
                    ),
                repository_kind TEXT NOT NULL
                    CHECK (repository_kind = 'VANILLA'),
                repository_id TEXT NOT NULL UNIQUE
                    REFERENCES namespace_repository_catalog(repository_id)
                    ON UPDATE RESTRICT ON DELETE RESTRICT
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
                canonical_route TEXT COLLATE BINARY NOT NULL
                    CHECK (length(canonical_route) > 0),
                status TEXT NOT NULL
                    CHECK (status IN ('INTENT', 'COMPLETED', 'BLOCKED')),
                result_repository_state TEXT NOT NULL
                    CHECK (result_repository_state IN ('RECOVERY_REQUIRED', 'READY')),
                revision INTEGER NOT NULL
                    CHECK (revision >= 1),
                blocked_reason TEXT,
                CHECK (
                    (status = 'COMPLETED' AND result_repository_state = 'READY')
                    OR (
                        status IN ('INTENT', 'BLOCKED')
                        AND result_repository_state = 'RECOVERY_REQUIRED'
                    )
                ),
                CHECK (
                    (status = 'INTENT' AND revision = 1)
                    OR (status IN ('COMPLETED', 'BLOCKED') AND revision >= 2)
                ),
                CHECK (
                    (status = 'BLOCKED'
                        AND blocked_reason IS NOT NULL
                        AND length(blocked_reason) BETWEEN 1 AND 100)
                    OR (status <> 'BLOCKED' AND blocked_reason IS NULL)
                )
            )
            """;

    private static final String CREATE_RECONCILIATION_INDEX = """
            CREATE INDEX IF NOT EXISTS vanilla_repository_creation_reconciliation
            ON vanilla_repository_creation_wal(status, repository_id)
            """;

    private static final String CREATE_IMMUTABLE_TRIGGER = """
            CREATE TRIGGER IF NOT EXISTS immutable_vanilla_creation_wal_facts
            BEFORE UPDATE OF
                idempotency_key,
                contract_version,
                request_fingerprint,
                principal_id,
                parent_group_id,
                repository_name,
                repository_kind,
                repository_id,
                canonical_route
            ON vanilla_repository_creation_wal
            BEGIN
                SELECT RAISE(ABORT,
                    'VANILLA creation request and exact-result facts are immutable');
            END
            """;

    private static final String CREATE_REVISION_TRIGGER = """
            CREATE TRIGGER IF NOT EXISTS monotonic_vanilla_creation_wal_revision
            BEFORE UPDATE ON vanilla_repository_creation_wal
            WHEN NEW.revision <> OLD.revision + 1
            BEGIN
                SELECT RAISE(ABORT,
                    'VANILLA creation WAL revision must advance by exactly one');
            END
            """;

    private static final String CREATE_STATUS_TRIGGER = """
            CREATE TRIGGER IF NOT EXISTS forward_only_vanilla_creation_wal_status
            BEFORE UPDATE OF status ON vanilla_repository_creation_wal
            WHEN NOT (
                NEW.status = OLD.status
                OR (
                    OLD.status = 'INTENT'
                    AND NEW.status IN ('COMPLETED', 'BLOCKED')
                )
            )
            BEGIN
                SELECT RAISE(ABORT,
                    'VANILLA creation WAL status may only advance from INTENT');
            END
            """;

    private static final String CREATE_NO_DELETE_TRIGGER = """
            CREATE TRIGGER IF NOT EXISTS no_delete_vanilla_creation_wal
            BEFORE DELETE ON vanilla_repository_creation_wal
            BEGIN
                SELECT RAISE(ABORT,
                    'VANILLA creation WAL rows are retained for Repository lifetime');
            END
            """;

    private static final List<String> REQUIRED_TABLES = List.of(
            "namespace_group",
            "catalog_repository",
            "namespace_group_catalog",
            "namespace_sibling_reservation",
            "namespace_repository_catalog",
            "namespace_stable_sibling_reservation",
            "current_repository_permission_grant");

    private static final List<ColumnShape> EXPECTED_COLUMNS = List.of(
            new ColumnShape(0, "idempotency_key", "TEXT", 1, 1),
            new ColumnShape(1, "contract_version", "INTEGER", 1, 0),
            new ColumnShape(2, "request_fingerprint", "TEXT", 1, 0),
            new ColumnShape(3, "principal_id", "TEXT", 1, 0),
            new ColumnShape(4, "parent_group_id", "TEXT", 1, 0),
            new ColumnShape(5, "repository_name", "TEXT", 1, 0),
            new ColumnShape(6, "repository_kind", "TEXT", 1, 0),
            new ColumnShape(7, "repository_id", "TEXT", 1, 0),
            new ColumnShape(8, "canonical_route", "TEXT", 1, 0),
            new ColumnShape(9, "status", "TEXT", 1, 0),
            new ColumnShape(10, "result_repository_state", "TEXT", 1, 0),
            new ColumnShape(11, "revision", "INTEGER", 1, 0),
            new ColumnShape(12, "blocked_reason", "TEXT", 0, 0));

    private SqliteOnlineVanillaRepositoryCreationWalSchema() {
    }

    static void ensure(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        if (!connection.getAutoCommit()) {
            throw new SQLException("WAL schema admission requires an autocommit connection");
        }
        requireForeignKeysEnabled(connection);
        requireSupportingTables(connection);
        SqliteCurrentRepositoryPermissionGrantSchema.ensure(connection);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(CREATE_TABLE);
            statement.executeUpdate(CREATE_RECONCILIATION_INDEX);
            statement.executeUpdate(CREATE_IMMUTABLE_TRIGGER);
            statement.executeUpdate(CREATE_REVISION_TRIGGER);
            statement.executeUpdate(CREATE_STATUS_TRIGGER);
            statement.executeUpdate(CREATE_NO_DELETE_TRIGGER);
        }
        requireExactColumns(connection);
        requireExactReconciliationIndex(connection);
        requireTriggers(connection);
        requireForeignKeysEnabled(connection);
    }

    private static void requireSupportingTables(Connection connection) throws SQLException {
        List<String> found = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table'
                        ORDER BY name
                        """)) {
            while (results.next()) {
                found.add(results.getString(1));
            }
        }
        if (!found.containsAll(REQUIRED_TABLES)) {
            throw new SQLException("Online VANILLA creation supporting schema is incomplete");
        }
    }

    private static void requireExactColumns(Connection connection) throws SQLException {
        List<ColumnShape> actual = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet columns = statement.executeQuery(
                        "PRAGMA table_info('vanilla_repository_creation_wal')")) {
            while (columns.next()) {
                actual.add(new ColumnShape(
                        columns.getInt("cid"),
                        columns.getString("name"),
                        columns.getString("type"),
                        columns.getInt("notnull"),
                        columns.getInt("pk")));
            }
        }
        if (!EXPECTED_COLUMNS.equals(actual)) {
            throw new SQLException("Unexpected online VANILLA creation WAL columns");
        }
    }

    private static void requireExactReconciliationIndex(Connection connection)
            throws SQLException {
        boolean found = false;
        try (Statement statement = connection.createStatement();
                ResultSet indexes = statement.executeQuery(
                        "PRAGMA index_list('vanilla_repository_creation_wal')")) {
            while (indexes.next()) {
                if (RECONCILIATION_INDEX.equals(indexes.getString("name"))) {
                    if (indexes.getInt("unique") != 0) {
                        throw new SQLException("The reconciliation index must be non-unique");
                    }
                    found = true;
                }
            }
        }
        if (!found) {
            throw new SQLException("The bounded reconciliation index is absent");
        }
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet indexColumns = statement.executeQuery(
                        "PRAGMA index_info('vanilla_repository_creation_reconciliation')")) {
            while (indexColumns.next()) {
                columns.add(indexColumns.getString("name"));
            }
        }
        if (!columns.equals(List.of("status", "repository_id"))) {
            throw new SQLException("Unexpected bounded reconciliation index shape");
        }
    }

    private static void requireTriggers(Connection connection) throws SQLException {
        List<String> required = List.of(
                "immutable_vanilla_creation_wal_facts",
                "monotonic_vanilla_creation_wal_revision",
                "forward_only_vanilla_creation_wal_status",
                "no_delete_vanilla_creation_wal");
        List<String> found = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet triggers = statement.executeQuery("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'trigger'
                          AND tbl_name = 'vanilla_repository_creation_wal'
                        """)) {
            while (triggers.next()) {
                found.add(triggers.getString(1));
            }
        }
        if (!found.containsAll(required)) {
            throw new SQLException("Online VANILLA creation WAL guards are incomplete");
        }
    }

    private static void requireForeignKeysEnabled(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            if (!result.next() || result.getInt(1) != 1 || result.next()) {
                throw new SQLException("SQLite foreign keys must remain enabled");
            }
        }
    }

    private record ColumnShape(int ordinal, String name, String type, int notNull, int primaryKey) {
    }
}
