package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** Real-file SQLite harness for complete, immutable, forward-only Repository current state. */
final class SqliteRepositoryAggregateRowHarness implements AutoCloseable {
    private static final String EXPECTED_PARENT_GROUP_ID =
            "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d";
    private static final String EXPECTED_OTHER_GROUP_ID =
            "b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d";
    private static final String ROOT_GROUP_ID =
            "10000000-0000-4000-8000-000000000001";
    private static final String TARGET_REPOSITORY_ID =
            "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c";
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;

    private static final List<CompleteRowInput> COMPLETE_ROW_MATRIX = List.of(
            new CompleteRowInput(
                    TARGET_REPOSITORY_ID,
                    "road-runner",
                    "VANILLA",
                    "RECOVERY_REQUIRED"),
            new CompleteRowInput(
                    "8b0f1464-c642-4d4f-b110-68d6ec729c0a",
                    "policy-engine",
                    "GOVERNED",
                    "READY"));

    private static final List<InvalidInsertInput> INVALID_INSERT_MATRIX = List.of(
            new InvalidInsertInput("repository_id", "SQL NULL"),
            new InvalidInsertInput("repository_id", "not-a-uuid"),
            new InvalidInsertInput(
                    "repository_id", "6F73A6DD-9F4E-4B47-8615-E38B68D01A4D"),
            new InvalidInsertInput("parent_group_id", "SQL NULL"),
            new InvalidInsertInput(
                    "parent_group_id", "ffffffff-ffff-4fff-8fff-ffffffffffff"),
            new InvalidInsertInput("repository_name", "SQL NULL"),
            new InvalidInsertInput("repository_name", "road/runner"),
            new InvalidInsertInput("repository_kind", "SQL NULL"),
            new InvalidInsertInput("repository_kind", "MIRRORED"),
            new InvalidInsertInput("repository_state", "SQL NULL"),
            new InvalidInsertInput("repository_state", "ARCHIVED"));

    private static final List<StateUpdateInput> STATE_UPDATE_MATRIX = List.of(
            new StateUpdateInput(
                    "RECOVERY_REQUIRED",
                    "RECOVERY_REQUIRED",
                    "accepted same-state replay"),
            new StateUpdateInput(
                    "RECOVERY_REQUIRED",
                    "READY",
                    "accepted forward transition"),
            new StateUpdateInput(
                    "READY",
                    "READY",
                    "accepted same-state replay"));

    private static final List<ForbiddenOperationInput> FORBIDDEN_OPERATION_MATRIX = List.of(
            new ForbiddenOperationInput(
                    "change RepositoryId",
                    "9c1a2575-d753-4e50-a221-79e7fd83ad1b"),
            new ForbiddenOperationInput(
                    "change parent GroupId",
                    EXPECTED_OTHER_GROUP_ID),
            new ForbiddenOperationInput(
                    "change RepositoryName",
                    "road-runner-renamed"),
            new ForbiddenOperationInput(
                    "change RepositoryKind",
                    "GOVERNED"),
            new ForbiddenOperationInput(
                    "change RepositoryState",
                    "RECOVERY_REQUIRED"),
            new ForbiddenOperationInput(
                    "delete the authoritative row",
                    "not applicable"));

    private final List<String> semanticViolations = new ArrayList<>();
    private final List<RejectedAttempt> invalidInsertAttempts = new ArrayList<>();
    private final List<StateUpdateAttempt> stateUpdateAttempts = new ArrayList<>();
    private final List<RejectedAttempt> forbiddenOperationAttempts = new ArrayList<>();

    private Path temporaryDirectory;
    private Path databaseFile;
    private String jdbcUrl;
    private String parentGroupId;
    private String otherGroupId;
    private SqliteNamespaceCatalogAdapter adapter;
    private CatalogSnapshot completeRowsSnapshot;
    private CatalogSnapshot readySnapshot;

    void createMigratedCatalog(String suppliedParentGroupId) throws Exception {
        require(temporaryDirectory == null, "The SQLite fixture was already created");
        require(EXPECTED_PARENT_GROUP_ID.equals(suppliedParentGroupId),
                "The scenario changed the fixed stable parent GroupId");
        UUID.fromString(suppliedParentGroupId);
        parentGroupId = suppliedParentGroupId;

        temporaryDirectory = Files.createTempDirectory("req-sqlite-006-");
        databaseFile = temporaryDirectory.resolve("repository-catalog.sqlite");
        jdbcUrl = "jdbc:sqlite:" + databaseFile;
        adapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        adapter.initialize().block();
        require(Files.isRegularFile(databaseFile),
                "The production migration did not create a real SQLite database file");

        try (Connection connection = openDirect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insertGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement insertReservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                bindGroup(
                        insertGroup,
                        ROOT_GROUP_ID,
                        "engineering",
                        "INSTALLATION_ROOT",
                        null,
                        "engineering");
                require(insertGroup.executeUpdate() == 1,
                        "The coherent fixture root Group was not inserted");
                bindGroup(
                        insertGroup,
                        parentGroupId,
                        "platform",
                        ROOT_GROUP_ID,
                        ROOT_GROUP_ID,
                        "engineering/platform");
                require(insertGroup.executeUpdate() == 1,
                        "The stable parent Group was not inserted");

                bindReservation(insertReservation, "INSTALLATION_ROOT", "engineering");
                require(insertReservation.executeUpdate() == 1,
                        "The root Group reservation was not inserted");
                bindReservation(insertReservation, "engineering", "platform");
                require(insertReservation.executeUpdate() == 1,
                        "The stable parent Group reservation was not inserted");
            }
            connection.commit();
        }
        requireGroup(parentGroupId, "engineering/platform");
    }

    void addOtherGroup(String suppliedOtherGroupId) throws Exception {
        require(jdbcUrl != null, "The migrated catalog does not exist");
        require(EXPECTED_OTHER_GROUP_ID.equals(suppliedOtherGroupId),
                "The scenario changed the fixed alternate GroupId");
        UUID.fromString(suppliedOtherGroupId);
        otherGroupId = suppliedOtherGroupId;

        try (Connection connection = openDirect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insertGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement insertReservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                bindGroup(
                        insertGroup,
                        otherGroupId,
                        "research",
                        ROOT_GROUP_ID,
                        ROOT_GROUP_ID,
                        "engineering/research");
                require(insertGroup.executeUpdate() == 1,
                        "The alternate Group was not inserted");
                bindReservation(insertReservation, "engineering", "research");
                require(insertReservation.executeUpdate() == 1,
                        "The alternate Group reservation was not inserted");
            }
            connection.commit();
        }
        requireGroup(otherGroupId, "engineering/research");
    }

    void insertCompleteRows(DataTable table) throws Exception {
        require(parentGroupId != null && otherGroupId != null,
                "Both stable Groups must exist before Repository rows are inserted");
        List<CompleteRowInput> suppliedRows = table.asMaps(String.class, String.class).stream()
                .map(CompleteRowInput::from)
                .toList();
        require(COMPLETE_ROW_MATRIX.equals(suppliedRows),
                "The complete Repository row matrix differs from REQ-SQLITE-006");

        try (Connection connection = openDirect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO namespace_repository_catalog(
                        repository_id,
                        parent_group_id,
                        repository_name,
                        repository_kind,
                        repository_state)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                for (CompleteRowInput row : suppliedRows) {
                    insert.setString(1, row.repositoryId());
                    insert.setString(2, parentGroupId);
                    insert.setString(3, row.repositoryName());
                    insert.setString(4, row.repositoryKind());
                    insert.setString(5, row.repositoryState());
                    require(insert.executeUpdate() == 1,
                            "A complete authoritative Repository row was not inserted");
                }
            }
            connection.commit();
        }
        completeRowsSnapshot = expectedCompleteRowsSnapshot();
    }

    void evaluateCompleteRowsPreserved() throws Exception {
        require(completeRowsSnapshot != null,
                "The complete Repository row expectation was not captured");
        semanticCheck(
                completeRowsSnapshot.equals(readCatalogSnapshot()),
                "Complete authoritative Repository values were not preserved exactly");
    }

    void attemptInvalidInserts(DataTable table) throws Exception {
        require(completeRowsSnapshot != null,
                "Complete rows must be present before invalid inserts are attempted");
        List<InvalidInsertInput> suppliedAttempts =
                table.asMaps(String.class, String.class).stream()
                        .map(InvalidInsertInput::from)
                        .toList();
        require(INVALID_INSERT_MATRIX.equals(suppliedAttempts),
                "The invalid-insert matrix differs from REQ-SQLITE-006");
        invalidInsertAttempts.clear();

        for (int index = 0; index < suppliedAttempts.size(); index++) {
            InvalidInsertInput attempt = suppliedAttempts.get(index);
            String freshRepositoryId = String.format(
                    "d0000000-0000-4000-8000-%012x", index + 1);
            String freshRepositoryName = String.format("candidate-%02d", index + 1);
            UUID.fromString(freshRepositoryId);

            String repositoryId = freshRepositoryId;
            String attemptedParentGroupId = parentGroupId;
            String repositoryName = freshRepositoryName;
            String repositoryKind = "VANILLA";
            String repositoryState = "RECOVERY_REQUIRED";
            switch (attempt.catalogColumn()) {
                case "repository_id" -> repositoryId = attempt.attemptedValue();
                case "parent_group_id" -> attemptedParentGroupId = attempt.attemptedValue();
                case "repository_name" -> repositoryName = attempt.attemptedValue();
                case "repository_kind" -> repositoryKind = attempt.attemptedValue();
                case "repository_state" -> repositoryState = attempt.attemptedValue();
                default -> throw new AssertionError(
                        "Unsupported invalid-insert catalog column: "
                                + attempt.catalogColumn());
            }

            try (Connection connection = openDirect()) {
                connection.setAutoCommit(false);
                CatalogSnapshot before = readCatalogSnapshot(connection);
                SQLException rejection = null;
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO namespace_repository_catalog(
                            repository_id,
                            parent_group_id,
                            repository_name,
                            repository_kind,
                            repository_state)
                        VALUES (?, ?, ?, ?, ?)
                        """)) {
                    bindNullable(insert, 1, repositoryId);
                    bindNullable(insert, 2, attemptedParentGroupId);
                    bindNullable(insert, 3, repositoryName);
                    bindNullable(insert, 4, repositoryKind);
                    bindNullable(insert, 5, repositoryState);
                    try {
                        insert.executeUpdate();
                    } catch (SQLException failure) {
                        rejection = failure;
                    }
                }
                connection.rollback();
                CatalogSnapshot after = readCatalogSnapshot(connection);
                invalidInsertAttempts.add(new RejectedAttempt(
                        attempt.catalogColumn() + "=" + attempt.attemptedValue(),
                        rejection,
                        before,
                        after));
            }
        }
    }

    void evaluateInvalidInsertsRejected() {
        require(invalidInsertAttempts.size() == INVALID_INSERT_MATRIX.size(),
                "Not every invalid insert was attempted independently");
        for (RejectedAttempt attempt : invalidInsertAttempts) {
            semanticCheck(
                    attempt.rejection() != null,
                    "Invalid insert was accepted: " + attempt.description());
        }
    }

    void evaluateInvalidInsertSnapshotsUnchanged() {
        require(invalidInsertAttempts.size() == INVALID_INSERT_MATRIX.size(),
                "Invalid insert evidence is incomplete");
        for (RejectedAttempt attempt : invalidInsertAttempts) {
            semanticCheck(
                    attempt.before().equals(attempt.after()),
                    "Invalid insert changed authoritative rows after rollback: "
                            + attempt.description());
        }
    }

    void attemptStateUpdates(String suppliedRepositoryId, DataTable table) throws Exception {
        require(TARGET_REPOSITORY_ID.equals(suppliedRepositoryId),
                "The state-transition matrix targets a different RepositoryId");
        List<StateUpdateInput> suppliedUpdates =
                table.asMaps(String.class, String.class).stream()
                        .map(StateUpdateInput::from)
                        .toList();
        require(STATE_UPDATE_MATRIX.equals(suppliedUpdates),
                "The RepositoryState update matrix differs from REQ-SQLITE-006");
        stateUpdateAttempts.clear();

        for (StateUpdateInput update : suppliedUpdates) {
            try (Connection connection = openDirect()) {
                connection.setAutoCommit(false);
                CatalogSnapshot before = readCatalogSnapshot(connection);
                String observedCurrentState = findRow(connection, suppliedRepositoryId)
                        .repositoryState();
                SQLException rejection = null;
                int affectedRows = 0;
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE namespace_repository_catalog
                        SET repository_state = ?
                        WHERE repository_id = ?
                        """)) {
                    statement.setString(1, update.requestedRepositoryState());
                    statement.setString(2, suppliedRepositoryId);
                    try {
                        affectedRows = statement.executeUpdate();
                    } catch (SQLException failure) {
                        rejection = failure;
                    }
                }
                if (rejection == null) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                CatalogSnapshot after = readCatalogSnapshot(connection);
                String observedResultState = findRow(connection, suppliedRepositoryId)
                        .repositoryState();
                stateUpdateAttempts.add(new StateUpdateAttempt(
                        update,
                        rejection,
                        affectedRows,
                        observedCurrentState,
                        observedResultState,
                        before,
                        after));
            }
        }
    }

    void evaluateReadyRowWithImmutableFacts() throws Exception {
        require(stateUpdateAttempts.size() == STATE_UPDATE_MATRIX.size(),
                "Not every RepositoryState update was attempted in order");
        for (StateUpdateAttempt attempt : stateUpdateAttempts) {
            StateUpdateInput update = attempt.input();
            semanticCheck(
                    attempt.rejection() == null,
                    "Permitted RepositoryState update was rejected: "
                            + update.currentRepositoryState()
                            + " -> "
                            + update.requestedRepositoryState());
            semanticCheck(
                    attempt.affectedRows() == 1,
                    "Permitted RepositoryState update did not affect exactly one row: "
                            + update.expectedResult());
            semanticCheck(
                    update.currentRepositoryState().equals(attempt.observedCurrentState()),
                    "RepositoryState update order did not observe the declared current state: "
                            + update.expectedResult());
            semanticCheck(
                    update.requestedRepositoryState().equals(attempt.observedResultState()),
                    "RepositoryState update did not preserve the requested accepted result: "
                            + update.expectedResult());
            CatalogSnapshot expectedAfter = attempt.before().withState(
                    TARGET_REPOSITORY_ID, update.requestedRepositoryState());
            semanticCheck(
                    expectedAfter.equals(attempt.after()),
                    "Permitted RepositoryState update changed facts beyond its state: "
                            + update.expectedResult());
        }

        CatalogRow readyRow = findRow(readCatalogSnapshot(), TARGET_REPOSITORY_ID);
        CatalogRow admittedRow = findRow(completeRowsSnapshot, TARGET_REPOSITORY_ID);
        semanticCheck(
                readyRow != null && "READY".equals(readyRow.repositoryState()),
                "The target Repository aggregate row is not READY");
        if (readyRow != null && admittedRow != null) {
            semanticCheck(
                    readyRow.sameImmutableFactsAs(admittedRow),
                    "The READY transition changed Repository identity, parent, name, or kind");
        }
        readySnapshot = readCatalogSnapshot();
    }

    void attemptForbiddenOperations(DataTable table) throws Exception {
        require(readySnapshot != null,
                "The READY snapshot must exist before forbidden operations are attempted");
        List<ForbiddenOperationInput> suppliedOperations =
                table.asMaps(String.class, String.class).stream()
                        .map(ForbiddenOperationInput::from)
                        .toList();
        require(FORBIDDEN_OPERATION_MATRIX.equals(suppliedOperations),
                "The forbidden-operation matrix differs from REQ-SQLITE-006");
        forbiddenOperationAttempts.clear();

        for (ForbiddenOperationInput operation : suppliedOperations) {
            try (Connection connection = openDirect()) {
                connection.setAutoCommit(false);
                CatalogSnapshot before = readCatalogSnapshot(connection);
                SQLException rejection = executeForbiddenOperation(connection, operation);
                connection.rollback();
                CatalogSnapshot after = readCatalogSnapshot(connection);
                forbiddenOperationAttempts.add(new RejectedAttempt(
                        operation.forbiddenOperation() + "=" + operation.attemptedValue(),
                        rejection,
                        before,
                        after));
            }
        }
    }

    void evaluateForbiddenOperationsRejected() {
        require(forbiddenOperationAttempts.size() == FORBIDDEN_OPERATION_MATRIX.size(),
                "Not every forbidden operation was attempted independently");
        for (RejectedAttempt attempt : forbiddenOperationAttempts) {
            semanticCheck(
                    attempt.rejection() != null,
                    "Forbidden operation was accepted: " + attempt.description());
        }
    }

    void evaluateForbiddenOperationSnapshotsUnchanged() {
        require(forbiddenOperationAttempts.size() == FORBIDDEN_OPERATION_MATRIX.size(),
                "Forbidden-operation evidence is incomplete");
        for (RejectedAttempt attempt : forbiddenOperationAttempts) {
            semanticCheck(
                    readySnapshot.equals(attempt.before()),
                    "A forbidden operation did not begin from the preceding READY snapshot: "
                            + attempt.description());
            semanticCheck(
                    attempt.before().equals(attempt.after()),
                    "A forbidden operation changed authoritative rows after rollback: "
                            + attempt.description());
        }
    }

    void requireAllSemanticExpectations() {
        if (!semanticViolations.isEmpty()) {
            throw new AssertionError(
                    "REQ-SQLITE-006 semantic violations:\n - "
                            + String.join("\n - ", semanticViolations));
        }
    }

    private SQLException executeForbiddenOperation(
            Connection connection,
            ForbiddenOperationInput operation) throws SQLException {
        String sql;
        boolean hasAttemptedValue;
        switch (operation.forbiddenOperation()) {
            case "change RepositoryId" -> {
                sql = """
                        UPDATE namespace_repository_catalog
                        SET repository_id = ?
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = true;
            }
            case "change parent GroupId" -> {
                sql = """
                        UPDATE namespace_repository_catalog
                        SET parent_group_id = ?
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = true;
            }
            case "change RepositoryName" -> {
                sql = """
                        UPDATE namespace_repository_catalog
                        SET repository_name = ?
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = true;
            }
            case "change RepositoryKind" -> {
                sql = """
                        UPDATE namespace_repository_catalog
                        SET repository_kind = ?
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = true;
            }
            case "change RepositoryState" -> {
                sql = """
                        UPDATE namespace_repository_catalog
                        SET repository_state = ?
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = true;
            }
            case "delete the authoritative row" -> {
                sql = """
                        DELETE FROM namespace_repository_catalog
                        WHERE repository_id = ?
                        """;
                hasAttemptedValue = false;
            }
            default -> throw new AssertionError(
                    "Unsupported forbidden operation: " + operation.forbiddenOperation());
        }

        SQLException rejection = null;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (hasAttemptedValue) {
                statement.setString(1, operation.attemptedValue());
                statement.setString(2, TARGET_REPOSITORY_ID);
            } else {
                statement.setString(1, TARGET_REPOSITORY_ID);
            }
            try {
                statement.executeUpdate();
            } catch (SQLException failure) {
                rejection = failure;
            }
        }
        return rejection;
    }

    private CatalogSnapshot expectedCompleteRowsSnapshot() {
        List<CatalogRow> rows = COMPLETE_ROW_MATRIX.stream()
                .map(row -> new CatalogRow(
                        row.repositoryId(),
                        parentGroupId,
                        row.repositoryName(),
                        row.repositoryKind(),
                        row.repositoryState()))
                .sorted(Comparator.comparing(CatalogRow::repositoryId))
                .toList();
        return new CatalogSnapshot(rows);
    }

    private CatalogSnapshot readCatalogSnapshot() throws SQLException {
        try (Connection connection = openDirect()) {
            return readCatalogSnapshot(connection);
        }
    }

    private static CatalogSnapshot readCatalogSnapshot(Connection connection)
            throws SQLException {
        List<CatalogRow> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT
                            repository_id,
                            parent_group_id,
                            repository_name,
                            repository_kind,
                            repository_state
                        FROM namespace_repository_catalog
                        ORDER BY repository_id
                        """)) {
            while (results.next()) {
                rows.add(new CatalogRow(
                        results.getString("repository_id"),
                        results.getString("parent_group_id"),
                        results.getString("repository_name"),
                        results.getString("repository_kind"),
                        results.getString("repository_state")));
            }
        }
        return new CatalogSnapshot(List.copyOf(rows));
    }

    private static CatalogRow findRow(Connection connection, String repositoryId)
            throws SQLException {
        return findRow(readCatalogSnapshot(connection), repositoryId);
    }

    private static CatalogRow findRow(CatalogSnapshot snapshot, String repositoryId) {
        if (snapshot == null) {
            return null;
        }
        return snapshot.rows().stream()
                .filter(row -> repositoryId.equals(row.repositoryId()))
                .findFirst()
                .orElse(null);
    }

    private void requireGroup(String groupId, String canonicalRoute) throws SQLException {
        try (Connection connection = openDirect();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM namespace_group_catalog
                        WHERE group_id = ? AND canonical_route = ?
                        """)) {
            statement.setString(1, groupId);
            statement.setString(2, canonicalRoute);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1,
                        "The stable Group fixture was not preserved exactly");
            }
        }
    }

    private Connection openDirect() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        boolean ready = false;
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }
            ready = true;
            return connection;
        } finally {
            if (!ready) {
                connection.close();
            }
        }
    }

    private static void bindGroup(
            PreparedStatement statement,
            String groupId,
            String slug,
            String scope,
            String parentGroupId,
            String canonicalRoute) throws SQLException {
        statement.setString(1, groupId);
        statement.setString(2, slug);
        statement.setString(3, scope);
        if (parentGroupId == null) {
            statement.setNull(4, Types.VARCHAR);
        } else {
            statement.setString(4, parentGroupId);
        }
        statement.setString(5, canonicalRoute);
    }

    private static void bindReservation(
            PreparedStatement statement,
            String parentScope,
            String siblingSlug) throws SQLException {
        statement.setString(1, parentScope);
        statement.setString(2, siblingSlug);
    }

    private static void bindNullable(
            PreparedStatement statement,
            int parameter,
            String value) throws SQLException {
        if ("SQL NULL".equals(value)) {
            statement.setNull(parameter, Types.VARCHAR);
        } else {
            statement.setString(parameter, value);
        }
    }

    private void semanticCheck(boolean condition, String message) {
        if (!condition) {
            semanticViolations.add(message);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws Exception {
        if (adapter != null) {
            adapter.close();
            adapter = null;
        }
        if (temporaryDirectory == null || !Files.exists(temporaryDirectory)) {
            return;
        }
        IOException cleanupFailure = null;
        try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException failure) {
                    if (cleanupFailure == null) {
                        cleanupFailure = failure;
                    } else {
                        cleanupFailure.addSuppressed(failure);
                    }
                }
            }
        }
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }

    private record CompleteRowInput(
            String repositoryId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
        private static CompleteRowInput from(Map<String, String> row) {
            return new CompleteRowInput(
                    row.get("RepositoryId"),
                    row.get("exact RepositoryName"),
                    row.get("RepositoryKind"),
                    row.get("RepositoryState"));
        }
    }

    private record InvalidInsertInput(String catalogColumn, String attemptedValue) {
        private static InvalidInsertInput from(Map<String, String> row) {
            return new InvalidInsertInput(
                    row.get("catalog column"),
                    row.get("attempted value"));
        }
    }

    private record StateUpdateInput(
            String currentRepositoryState,
            String requestedRepositoryState,
            String expectedResult) {
        private static StateUpdateInput from(Map<String, String> row) {
            return new StateUpdateInput(
                    row.get("current RepositoryState"),
                    row.get("requested RepositoryState"),
                    row.get("expected result"));
        }
    }

    private record ForbiddenOperationInput(
            String forbiddenOperation,
            String attemptedValue) {
        private static ForbiddenOperationInput from(Map<String, String> row) {
            return new ForbiddenOperationInput(
                    row.get("forbidden operation"),
                    row.get("attempted value"));
        }
    }

    private record CatalogRow(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
        private CatalogRow withState(String state) {
            return new CatalogRow(
                    repositoryId,
                    parentGroupId,
                    repositoryName,
                    repositoryKind,
                    state);
        }

        private boolean sameImmutableFactsAs(CatalogRow other) {
            return repositoryId.equals(other.repositoryId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind);
        }
    }

    private record CatalogSnapshot(List<CatalogRow> rows) {
        private CatalogSnapshot withState(String repositoryId, String state) {
            return new CatalogSnapshot(rows.stream()
                    .map(row -> repositoryId.equals(row.repositoryId())
                            ? row.withState(state)
                            : row)
                    .toList());
        }
    }

    private record RejectedAttempt(
            String description,
            SQLException rejection,
            CatalogSnapshot before,
            CatalogSnapshot after) {
    }

    private record StateUpdateAttempt(
            StateUpdateInput input,
            SQLException rejection,
            int affectedRows,
            String observedCurrentState,
            String observedResultState,
            CatalogSnapshot before,
            CatalogSnapshot after) {
    }
}
