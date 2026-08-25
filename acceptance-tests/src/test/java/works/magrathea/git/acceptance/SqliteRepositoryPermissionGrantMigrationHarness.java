package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import works.magrathea.git.namespace.catalog.application.AdmitRepositoryCurrentStateUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Real file-backed SQLite harness for REQ-SQLITE-010. */
final class SqliteRepositoryPermissionGrantMigrationHarness implements AutoCloseable {

    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000010");
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final String GRANT_TABLE = "current_repository_permission_grant";
    private static final String GRANT_INDEX = "current_repository_permission_lookup";

    private Path temporaryDirectory;
    private Path databaseFile;
    private Path failedMigrationDatabaseFile;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter adapter;
    private LegacyRepositoryTuple preMigrationRepository;
    private List<GrantTuple> preMigrationGrants;
    private GroupId stableParentId;
    private String stableParentRoute;
    private Repository authoritativeRepository;
    private String creatorPrincipalId;
    private List<RepositoryPermission> creatorPermissions;
    private List<GrantTuple> queriedGrants;

    void createPreMigrationCatalog(DataTable table) throws Exception {
        require(temporaryDirectory == null, "The pre-migration catalog already exists");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1,
                "REQ-SQLITE-010 requires exactly one legacy catalog_repository row");
        Map<String, String> row = rows.getFirst();
        preMigrationRepository = new LegacyRepositoryTuple(
                requireFact(row, "repository_id"),
                requireFact(row, "group_path"),
                requireFact(row, "name"),
                requireFact(row, "canonical_path"));
        require(UUID.fromString(preMigrationRepository.repositoryId()).toString()
                        .equals(preMigrationRepository.repositoryId()),
                "The legacy RepositoryId is not a canonical UUID");
        require((preMigrationRepository.groupPath() + "/" + preMigrationRepository.name())
                        .equals(preMigrationRepository.canonicalPath()),
                "The legacy canonical_path is not exactly group_path/name");

        temporaryDirectory = Files.createTempDirectory("req-sqlite-010-");
        databaseFile = temporaryDirectory.resolve("pre-migration-catalog.sqlite");
        jdbcUrl = jdbcUrl(databaseFile);

        try (Connection connection = open(jdbcUrl)) {
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("""
                            CREATE TABLE namespace_group (
                                path TEXT PRIMARY KEY,
                                parent_path TEXT REFERENCES namespace_group(path)
                            )
                            """);
                    statement.executeUpdate("""
                            CREATE TABLE catalog_repository (
                                repository_id TEXT PRIMARY KEY,
                                group_path TEXT NOT NULL REFERENCES namespace_group(path),
                                name TEXT NOT NULL,
                                canonical_path TEXT NOT NULL UNIQUE,
                                UNIQUE (group_path, name)
                            )
                            """);
                }
                createLegacyGroupHierarchy(connection, preMigrationRepository.groupPath());
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO catalog_repository(
                            repository_id, group_path, name, canonical_path)
                        VALUES (?, ?, ?, ?)
                        """)) {
                    insert.setString(1, preMigrationRepository.repositoryId());
                    insert.setString(2, preMigrationRepository.groupPath());
                    insert.setString(3, preMigrationRepository.name());
                    insert.setString(4, preMigrationRepository.canonicalPath());
                    require(insert.executeUpdate() == 1,
                            "The legacy catalog_repository fixture was not inserted");
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingFailure(connection, failure);
                throw failure;
            }
        }
        require(readLegacyRepositories(jdbcUrl).equals(List.of(preMigrationRepository)),
                "The pre-migration catalog does not contain exactly the declared legacy row");
    }

    void createLegacyGrantTable(DataTable table) throws Exception {
        require(preMigrationRepository != null, "The legacy catalog row is absent");
        require(preMigrationGrants == null, "The legacy grant table already exists");
        preMigrationGrants = grantTuples(table);
        require(preMigrationGrants.size() == 2,
                "REQ-SQLITE-010 requires exactly two pre-migration direct grants");

        try (Connection connection = open(jdbcUrl)) {
            connection.setAutoCommit(false);
            try {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("""
                            CREATE TABLE current_repository_permission_grant (
                                principal_id TEXT NOT NULL,
                                repository_id TEXT NOT NULL
                                    REFERENCES catalog_repository(repository_id),
                                permission TEXT NOT NULL
                                    CHECK (permission IN (
                                        'REPOSITORY_READ',
                                        'REPOSITORY_PUSH')),
                                PRIMARY KEY (principal_id, repository_id, permission)
                            )
                            """);
                    statement.executeUpdate("""
                            CREATE INDEX current_repository_permission_lookup
                            ON current_repository_permission_grant(
                                repository_id, permission, principal_id)
                            """);
                }
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(
                            principal_id, repository_id, permission)
                        VALUES (?, ?, ?)
                        """)) {
                    for (GrantTuple grant : preMigrationGrants) {
                        require(preMigrationRepository.repositoryId()
                                        .equals(grant.repositoryId()),
                                "A pre-migration grant targets a different RepositoryId");
                        insert.setString(1, grant.principalId());
                        insert.setString(2, grant.repositoryId());
                        insert.setString(3, grant.permission());
                        require(insert.executeUpdate() == 1,
                                "A pre-migration direct grant was not inserted");
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingFailure(connection, failure);
                throw failure;
            }
        }

        require(readGrantTuples(jdbcUrl).equals(preMigrationGrants),
                "The legacy grant table does not contain exactly the declared tuples");
        requireLegacyForeignKey(jdbcUrl);
        requireLookupIndex(jdbcUrl);
        prepareFailedMigrationProbe();
    }

    void applyProductionMigration() {
        require(preMigrationGrants != null, "The pre-migration grant fixture is absent");
        require(adapter == null, "The production migration was already requested");
        adapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        adapter.initialize().block();
    }

    void requirePreMigrationGrantsPreservedExactly() throws Exception {
        require(adapter != null, "The production migration was not applied");
        require(readGrantTuples(jdbcUrl).equals(preMigrationGrants),
                "The migration changed, duplicated, removed, or added a direct-grant tuple");
    }

    void requireNoLegacyForeignKeyAndTransactionalMigrationEvidence() throws Exception {
        requireNoGrantForeignKeys(jdbcUrl);
        requireLookupIndex(jdbcUrl);
        requireDatabasePolicyAndIntegrity(jdbcUrl);

        List<GrantTuple> grantsBeforeReplay = readGrantTuples(jdbcUrl);
        List<LegacyRepositoryTuple> catalogBeforeReplay = readLegacyRepositories(jdbcUrl);
        try (SqliteNamespaceCatalogAdapter replayAdapter =
                new SqliteNamespaceCatalogAdapter(
                        jdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP)) {
            replayAdapter.initialize().block();
        }
        require(readGrantTuples(jdbcUrl).equals(grantsBeforeReplay),
                "An idempotent migration replay changed the direct grants");
        require(readLegacyRepositories(jdbcUrl).equals(catalogBeforeReplay),
                "An idempotent migration replay changed the legacy catalog projection");
        requireNoGrantForeignKeys(jdbcUrl);
        requireLookupIndex(jdbcUrl);

        requireFreshSchemaUsesStableRepositoryIds();
        requireFailedRebuildRollsBackCompletely();
    }

    void requireGrantColumnsNotNull() throws Exception {
        List<ColumnInfo> columns = readColumns(jdbcUrl);
        require(columns.size() == 3,
                "The migrated grant table does not contain exactly three columns");
        requireColumn(columns, "principal_id", 1, 1);
        requireColumn(columns, "repository_id", 1, 2);
        requireColumn(columns, "permission", 1, 3);
    }

    void requireExactPermissionCheck(String read, String push) throws Exception {
        require("REPOSITORY_READ".equals(read) && "REPOSITORY_PUSH".equals(push),
                "The scenario supplied an unexpected direct-permission catalogue");
        requireExactPermissionCheck(jdbcUrl);

        List<GrantTuple> before = readGrantTuples(jdbcUrl);
        boolean rejected = false;
        try (Connection connection = open(jdbcUrl);
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(
                            principal_id, repository_id, permission)
                        VALUES ('closed-catalogue-probe', ?, 'REPOSITORY_CREATE')
                        """)) {
            insert.setString(1, preMigrationRepository.repositoryId());
            insert.executeUpdate();
        } catch (SQLException expected) {
            rejected = true;
        }
        require(rejected,
                "The migrated permission CHECK admitted a value outside READ/PUSH");
        require(readGrantTuples(jdbcUrl).equals(before),
                "The rejected permission probe changed the direct-grant tuples");
    }

    void requireExactPrimaryKey() throws Exception {
        List<ColumnInfo> columns = readColumns(jdbcUrl);
        requireColumn(columns, "principal_id", 1, 1);
        requireColumn(columns, "repository_id", 1, 2);
        requireColumn(columns, "permission", 1, 3);
        require(columns.stream().filter(column -> column.primaryKeyPosition() > 0).count() == 3,
                "The migrated grant table has an unexpected primary-key column");
    }

    void createStableParent(String parentGroupId, String canonicalRoute) throws Exception {
        require(adapter != null, "The migrated production adapter is absent");
        stableParentId = GroupId.of(UUID.fromString(parentGroupId));
        stableParentRoute = canonicalRoute;
        List<String> segments = List.of(canonicalRoute.split("/", -1));
        require(segments.size() == 2 && segments.stream().noneMatch(String::isBlank),
                "The REQ-SQLITE-010 parent fixture requires one root and one subgroup");

        try (Connection connection = open(jdbcUrl)) {
            connection.setAutoCommit(false);
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO namespace_group_catalog(
                        group_id, slug, scope, parent_group_id, canonical_route)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                insert.setString(1, ROOT_GROUP_ID.toString());
                insert.setString(2, segments.getFirst());
                insert.setString(3, "INSTALLATION_ROOT");
                insert.setNull(4, java.sql.Types.VARCHAR);
                insert.setString(5, segments.getFirst());
                require(insert.executeUpdate() == 1,
                        "The stable root Group fixture was not inserted");

                insert.setString(1, stableParentId.value().toString());
                insert.setString(2, segments.getLast());
                insert.setString(3, ROOT_GROUP_ID.toString());
                insert.setString(4, ROOT_GROUP_ID.toString());
                insert.setString(5, stableParentRoute);
                require(insert.executeUpdate() == 1,
                        "The stable parent Group fixture was not inserted");
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingFailure(connection, failure);
                throw failure;
            }
        }
        require(count(jdbcUrl, """
                SELECT COUNT(*)
                FROM namespace_group_catalog
                WHERE group_id = ? AND canonical_route = ?
                """, stableParentId.value().toString(), stableParentRoute) == 1,
                "The migrated catalog does not contain the exact stable parent Group");
    }

    void createAuthoritativeRepository(DataTable table) {
        require(stableParentId != null, "The stable parent Group fixture is absent");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1,
                "REQ-SQLITE-010 requires exactly one authoritative Repository row");
        Map<String, String> row = rows.getFirst();
        RepositoryId repositoryId = new RepositoryId(
                UUID.fromString(requireFact(row, "RepositoryId")));
        GroupId parentId = GroupId.of(
                UUID.fromString(requireFact(row, "parent GroupId")));
        RepositoryName name = new RepositoryName(
                requireFact(row, "exact RepositoryName"));
        RepositoryKind kind = RepositoryKind.valueOf(
                requireFact(row, "RepositoryKind"));
        RepositoryState state = RepositoryState.valueOf(
                requireFact(row, "RepositoryState"));
        require(stableParentId.equals(parentId),
                "The authoritative Repository uses a different stable parent GroupId");
        require(state == RepositoryState.RECOVERY_REQUIRED,
                "REQ-SQLITE-010 must not infer or persist READY");

        authoritativeRepository = Repository.admitRecoveryRequired(
                repositoryId, parentId, name, kind);
        Repository committed = new AdmitRepositoryCurrentStateUseCase(adapter)
                .execute(authoritativeRepository)
                .block();
        require(committed != null,
                "The production current-state command emitted no committed Repository");
        requireExactRepository(committed, authoritativeRepository);
        try {
            require(count(jdbcUrl, """
                    SELECT COUNT(*)
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                      AND parent_group_id = ?
                      AND repository_name = ?
                      AND repository_kind = ?
                      AND repository_state = ?
                    """,
                    repositoryId.value().toString(),
                    parentId.value().toString(),
                    name.value(),
                    kind.name(),
                    state.name()) == 1,
                    "The authoritative Repository row was not committed exactly once");
            require(count(jdbcUrl, """
                    SELECT COUNT(*) FROM catalog_repository WHERE repository_id = ?
                    """, repositoryId.value().toString()) == 0,
                    "Catalog setup fabricated a legacy catalog_repository row");
        } catch (SQLException failure) {
            throw new IllegalStateException("Authoritative Repository verification failed", failure);
        }
    }

    void saveAuthoritativeRepositoryGrants(
            String principalId,
            String firstPermission,
            String secondPermission,
            String repositoryId) {
        require(authoritativeRepository != null, "The authoritative Repository is absent");
        RepositoryId requestedId = new RepositoryId(UUID.fromString(repositoryId));
        require(authoritativeRepository.id().equals(requestedId),
                "The permission command targeted a different RepositoryId");
        creatorPrincipalId = principalId;
        creatorPermissions = List.of(
                RepositoryPermission.valueOf(firstPermission),
                RepositoryPermission.valueOf(secondPermission));
        require(creatorPermissions.equals(List.of(
                        RepositoryPermission.REPOSITORY_READ,
                        RepositoryPermission.REPOSITORY_PUSH)),
                "The production command did not receive READ followed by PUSH");

        CurrentRepositoryPermissionCommandRepository commands = adapter;
        for (RepositoryPermission permission : creatorPermissions) {
            commands.saveCurrentRepositoryPermissionGrant(
                            new CurrentRepositoryPermissionGrantRow(
                                    creatorPrincipalId,
                                    requestedId.value(),
                                    permission))
                    .block();
        }
    }

    void queryAuthoritativeRepositoryGrants() {
        require(creatorPermissions != null, "The creator grants were not saved");
        CurrentRepositoryPermissionQueryRepository queries = adapter;
        List<GrantTuple> results = new ArrayList<>();
        for (RepositoryPermission permission : creatorPermissions) {
            CurrentRepositoryPermissionGrantRow row = queries
                    .findCurrentRepositoryPermission(
                            creatorPrincipalId,
                            authoritativeRepository.id().value(),
                            permission)
                    .block();
            require(row != null,
                    "The production current-permission query emitted no " + permission);
            results.add(GrantTuple.from(row));
        }
        queriedGrants = sorted(results);
    }

    void requireQueriedGrants(DataTable table) {
        require(queriedGrants != null, "The current-permission query was not executed");
        require(queriedGrants.equals(grantTuples(table)),
                "The production current-permission query changed or omitted a direct grant");
    }

    void requireAllFourGrantsExactlyOnce() throws Exception {
        List<GrantTuple> expected = new ArrayList<>(preMigrationGrants);
        for (RepositoryPermission permission : creatorPermissions) {
            expected.add(new GrantTuple(
                    creatorPrincipalId,
                    authoritativeRepository.id().value().toString(),
                    permission.name()));
        }
        require(expected.size() == 4, "The expected grant union is not exactly four tuples");
        require(readGrantTuples(jdbcUrl).equals(sorted(expected)),
                "The grant table does not contain exactly the two migrated and two new tuples");
    }

    void requireLegacyCatalogUnchanged(String authoritativeRepositoryId) throws Exception {
        require(authoritativeRepository.id().value().toString()
                        .equals(UUID.fromString(authoritativeRepositoryId).toString()),
                "The final assertion named a different authoritative RepositoryId");
        require(readLegacyRepositories(jdbcUrl).equals(List.of(preMigrationRepository)),
                "The migration or current grant commands changed the legacy catalog projection");
        require(count(jdbcUrl, """
                SELECT COUNT(*) FROM catalog_repository WHERE repository_id = ?
                """, authoritativeRepositoryId) == 0,
                "A forbidden legacy catalog_repository row was fabricated for the authoritative Repository");
    }

    private void prepareFailedMigrationProbe() throws Exception {
        failedMigrationDatabaseFile = temporaryDirectory.resolve("failed-rebuild-probe.sqlite");
        Files.copy(databaseFile, failedMigrationDatabaseFile,
                StandardCopyOption.REPLACE_EXISTING);
        String failedUrl = jdbcUrl(failedMigrationDatabaseFile);
        try (Connection connection = open(failedUrl);
                Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA ignore_check_constraints = ON");
            statement.executeUpdate("""
                    INSERT INTO current_repository_permission_grant(
                        principal_id, repository_id, permission)
                    SELECT 'corrupt-probe', repository_id, 'NOT_A_PERMISSION'
                    FROM catalog_repository
                    """);
            statement.execute("PRAGMA ignore_check_constraints = OFF");
        }
    }

    private void requireFreshSchemaUsesStableRepositoryIds() throws Exception {
        Path freshDatabase = temporaryDirectory.resolve("fresh-schema-probe.sqlite");
        String freshUrl = jdbcUrl(freshDatabase);
        try (SqliteNamespaceCatalogAdapter freshAdapter =
                new SqliteNamespaceCatalogAdapter(
                        freshUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP)) {
            freshAdapter.initialize().block();
        }
        requireNoGrantForeignKeys(freshUrl);
        require(readGrantTuples(freshUrl).isEmpty(),
                "A fresh grant table contains an unexpected tuple");
        requireGrantTableShape(freshUrl);
        requireLookupIndex(freshUrl);
        requireExactPermissionCheck(freshUrl);
        requireDatabasePolicyAndIntegrity(freshUrl);
    }

    private void requireFailedRebuildRollsBackCompletely() throws Exception {
        require(failedMigrationDatabaseFile != null,
                "The failed-migration probe was not prepared");
        String failedUrl = jdbcUrl(failedMigrationDatabaseFile);
        List<GrantTuple> grantsBefore = readGrantTuples(failedUrl);
        List<LegacyRepositoryTuple> catalogBefore = readLegacyRepositories(failedUrl);
        String tableSqlBefore = tableSql(failedUrl, GRANT_TABLE);
        List<ForeignKeyInfo> foreignKeysBefore = readForeignKeys(failedUrl);

        RuntimeException observedFailure = null;
        try (SqliteNamespaceCatalogAdapter failedAdapter =
                new SqliteNamespaceCatalogAdapter(
                        failedUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP)) {
            try {
                failedAdapter.initialize().block();
            } catch (RuntimeException failure) {
                observedFailure = failure;
            }
        }
        require(observedFailure != null,
                "A constraint-invalid legacy grant table did not fail the production rebuild");
        require(readGrantTuples(failedUrl).equals(grantsBefore),
                "The failed rebuild did not preserve every source grant tuple");
        require(readLegacyRepositories(failedUrl).equals(catalogBefore),
                "The failed rebuild changed the legacy catalog projection");
        require(tableSql(failedUrl, GRANT_TABLE).equals(tableSqlBefore),
                "The failed rebuild changed the legacy grant-table definition");
        require(readForeignKeys(failedUrl).equals(foreignKeysBefore),
                "The failed rebuild removed or changed the legacy foreign key");
        requireLegacyForeignKey(failedUrl);
        requireLookupIndex(failedUrl);
        require(count(failedUrl, """
                SELECT COUNT(*)
                FROM sqlite_schema
                WHERE type = 'table'
                  AND name <> 'current_repository_permission_grant'
                  AND name LIKE 'current_repository_permission_grant%migration%'
                """) == 0,
                "The failed rebuild left a partial migration table");
        requireForeignKeysEnabled(failedUrl);
    }

    private static void createLegacyGroupHierarchy(
            Connection connection, String groupPath) throws SQLException {
        List<String> segments = List.of(groupPath.split("/", -1));
        require(!segments.isEmpty() && segments.stream().noneMatch(String::isBlank),
                "The legacy group_path contains an empty segment");
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)")) {
            String parent = null;
            for (int index = 0; index < segments.size(); index++) {
                String path = String.join("/", segments.subList(0, index + 1));
                insert.setString(1, path);
                if (parent == null) {
                    insert.setNull(2, java.sql.Types.VARCHAR);
                } else {
                    insert.setString(2, parent);
                }
                require(insert.executeUpdate() == 1,
                        "A legacy namespace_group fixture row was not inserted");
                parent = path;
            }
        }
    }

    private static List<GrantTuple> grantTuples(DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        List<GrantTuple> grants = new ArrayList<>();
        for (Map<String, String> row : rows) {
            String repositoryIdHeader = row.containsKey("repository_id")
                    ? "repository_id"
                    : "RepositoryId";
            grants.add(new GrantTuple(
                    requireFact(row, "principal_id"),
                    UUID.fromString(requireFact(row, repositoryIdHeader)).toString(),
                    RepositoryPermission.valueOf(requireFact(row, "permission")).name()));
        }
        return sorted(grants);
    }

    private static List<GrantTuple> readGrantTuples(String url) throws SQLException {
        List<GrantTuple> rows = new ArrayList<>();
        try (Connection connection = open(url);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT principal_id, repository_id, permission
                        FROM current_repository_permission_grant
                        ORDER BY principal_id, repository_id, permission
                        """);
                ResultSet results = query.executeQuery()) {
            while (results.next()) {
                rows.add(new GrantTuple(
                        results.getString("principal_id"),
                        results.getString("repository_id"),
                        results.getString("permission")));
            }
        }
        return sorted(rows);
    }

    private static List<LegacyRepositoryTuple> readLegacyRepositories(String url)
            throws SQLException {
        List<LegacyRepositoryTuple> rows = new ArrayList<>();
        try (Connection connection = open(url);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT repository_id, group_path, name, canonical_path
                        FROM catalog_repository
                        ORDER BY repository_id
                        """);
                ResultSet results = query.executeQuery()) {
            while (results.next()) {
                rows.add(new LegacyRepositoryTuple(
                        results.getString("repository_id"),
                        results.getString("group_path"),
                        results.getString("name"),
                        results.getString("canonical_path")));
            }
        }
        return List.copyOf(rows);
    }

    private static List<ColumnInfo> readColumns(String url) throws SQLException {
        List<ColumnInfo> columns = new ArrayList<>();
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA table_info('current_repository_permission_grant')")) {
            while (results.next()) {
                columns.add(new ColumnInfo(
                        results.getInt("cid"),
                        results.getString("name"),
                        results.getString("type"),
                        results.getInt("notnull"),
                        results.getInt("pk")));
            }
        }
        return List.copyOf(columns);
    }

    private static List<ForeignKeyInfo> readForeignKeys(String url) throws SQLException {
        List<ForeignKeyInfo> foreignKeys = new ArrayList<>();
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA foreign_key_list('current_repository_permission_grant')")) {
            while (results.next()) {
                foreignKeys.add(new ForeignKeyInfo(
                        results.getInt("id"),
                        results.getInt("seq"),
                        results.getString("table"),
                        results.getString("from"),
                        results.getString("to")));
            }
        }
        return List.copyOf(foreignKeys);
    }

    private static void requireLegacyForeignKey(String url) throws SQLException {
        require(readForeignKeys(url).equals(List.of(new ForeignKeyInfo(
                        0, 0, "catalog_repository", "repository_id", "repository_id"))),
                "The pre-migration grant table does not have exactly the legacy catalog foreign key");
    }

    private static void requireNoGrantForeignKeys(String url) throws SQLException {
        require(readForeignKeys(url).isEmpty(),
                "current_repository_permission_grant still has a legacy catalog foreign key");
    }

    private static void requireGrantTableShape(String url) throws SQLException {
        List<ColumnInfo> columns = readColumns(url);
        require(columns.size() == 3,
                "The current grant table does not have exactly three columns");
        requireColumn(columns, "principal_id", 1, 1);
        requireColumn(columns, "repository_id", 1, 2);
        requireColumn(columns, "permission", 1, 3);
    }

    private static void requireColumn(
            List<ColumnInfo> columns,
            String name,
            int expectedNotNull,
            int expectedPrimaryKeyPosition) {
        ColumnInfo column = columns.stream()
                .filter(candidate -> name.equals(candidate.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing grant column: " + name));
        require("TEXT".equalsIgnoreCase(column.type()),
                "Grant column " + name + " is not TEXT");
        require(column.notNull() == expectedNotNull,
                "Grant column " + name + " did not retain NOT NULL");
        require(column.primaryKeyPosition() == expectedPrimaryKeyPosition,
                "Grant column " + name + " has the wrong primary-key position");
    }

    private static void requireExactPermissionCheck(String url) throws SQLException {
        String normalized = tableSql(url, GRANT_TABLE)
                .toUpperCase(Locale.ROOT)
                .replaceAll("\\s+", "");
        require(normalized.contains(
                        "CHECK(PERMISSIONIN('REPOSITORY_READ','REPOSITORY_PUSH'))"),
                "The grant table does not retain the exact closed READ/PUSH permission CHECK");
        require(countOccurrences(normalized, "'REPOSITORY_READ'") == 1
                        && countOccurrences(normalized, "'REPOSITORY_PUSH'") == 1,
                "The grant-table DDL contains an unexpected permission alternative");
    }

    private static void requireLookupIndex(String url) throws SQLException {
        boolean indexFound = false;
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_list('current_repository_permission_grant')")) {
            while (results.next()) {
                if (GRANT_INDEX.equals(results.getString("name"))) {
                    require(results.getInt("unique") == 0,
                            "The direct-grant lookup index unexpectedly became unique");
                    indexFound = true;
                }
            }
        }
        require(indexFound, "The direct-grant lookup index was not recreated");

        List<String> columns = new ArrayList<>();
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_info('current_repository_permission_lookup')")) {
            while (results.next()) {
                columns.add(results.getString("name"));
            }
        }
        require(columns.equals(List.of("repository_id", "permission", "principal_id")),
                "The direct-grant lookup index has different columns or order");
    }

    private static void requireDatabasePolicyAndIntegrity(String url) throws SQLException {
        requireForeignKeysEnabled(url);
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet foreignKeyFailures = statement.executeQuery(
                        "PRAGMA foreign_key_check")) {
            require(!foreignKeyFailures.next(),
                    "SQLite foreign_key_check found an integrity violation after migration");
        }
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet integrity = statement.executeQuery("PRAGMA integrity_check")) {
            require(integrity.next() && "ok".equalsIgnoreCase(integrity.getString(1)),
                    "SQLite integrity_check did not return ok after migration");
            require(!integrity.next(),
                    "SQLite integrity_check returned more than the single ok result");
        }
    }

    private static void requireForeignKeysEnabled(String url) throws SQLException {
        try (Connection connection = open(url);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            require(result.next() && result.getInt(1) == 1,
                    "The SQLite foreign_keys connection policy was not restored to ON");
        }
    }

    private static String tableSql(String url, String tableName) throws SQLException {
        try (Connection connection = open(url);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT sql FROM sqlite_schema WHERE type = 'table' AND name = ?
                        """)) {
            query.setString(1, tableName);
            try (ResultSet result = query.executeQuery()) {
                require(result.next(), "Missing SQLite table definition for " + tableName);
                String sql = result.getString(1);
                require(sql != null, "SQLite returned a null table definition for " + tableName);
                require(!result.next(), "SQLite returned duplicate table definitions for " + tableName);
                return sql;
            }
        }
    }

    private static long count(String url, String sql, String... parameters)
            throws SQLException {
        try (Connection connection = open(url);
                PreparedStatement query = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                query.setString(index + 1, parameters[index]);
            }
            try (ResultSet result = query.executeQuery()) {
                require(result.next(), "A SQLite count query returned no row");
                return result.getLong(1);
            }
        }
    }

    private static Connection open(String url) throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        boolean valid = false;
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            valid = result.next() && result.getInt(1) == 1;
        } finally {
            if (!valid) {
                connection.close();
            }
        }
        require(valid, "The real SQLite fixture connection did not enable foreign keys");
        return connection;
    }

    private static String jdbcUrl(Path databaseFile) {
        return "jdbc:sqlite:" + databaseFile.toAbsolutePath() + "?foreign_keys=on";
    }

    private static void requireExactRepository(
            Repository actual, Repository expected) {
        require(actual.id().equals(expected.id()), "The committed RepositoryId changed");
        require(actual.parentId().equals(expected.parentId()),
                "The committed parent GroupId changed");
        require(actual.name().equals(expected.name()),
                "The committed RepositoryName changed");
        require(actual.kind() == expected.kind(), "The committed RepositoryKind changed");
        require(actual.state() == expected.state(), "The committed RepositoryState changed");
    }

    private static List<GrantTuple> sorted(List<GrantTuple> grants) {
        return grants.stream()
                .sorted(Comparator.comparing(GrantTuple::principalId)
                        .thenComparing(GrantTuple::repositoryId)
                        .thenComparing(GrantTuple::permission))
                .toList();
    }

    private static String requireFact(Map<String, String> row, String name) {
        String value = row.get(name);
        require(value != null && !value.isBlank(), "Missing table fact: " + name);
        return value;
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

    private static void rollbackPreservingFailure(
            Connection connection, Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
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
        if (temporaryDirectory != null && Files.exists(temporaryDirectory)) {
            try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException failure) {
                throw failure;
            }
        }
    }

    private record LegacyRepositoryTuple(
            String repositoryId,
            String groupPath,
            String name,
            String canonicalPath) {
    }

    private record GrantTuple(
            String principalId,
            String repositoryId,
            String permission) {

        private static GrantTuple from(CurrentRepositoryPermissionGrantRow row) {
            return new GrantTuple(
                    row.principalId(), row.repositoryId().toString(), row.permission().name());
        }
    }

    private record ColumnInfo(
            int ordinal,
            String name,
            String type,
            int notNull,
            int primaryKeyPosition) {
    }

    private record ForeignKeyInfo(
            int id,
            int sequence,
            String referencedTable,
            String sourceColumn,
            String targetColumn) {
    }
}
