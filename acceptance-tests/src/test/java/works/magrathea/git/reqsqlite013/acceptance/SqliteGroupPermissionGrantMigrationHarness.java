package works.magrathea.git.reqsqlite013.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.RepositoryDetailProjection;
import works.magrathea.git.namespace.catalog.application.RepositoryReadDecision;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Real file-backed SQLite acceptance harness for REQ-SQLITE-013. */
final class SqliteGroupPermissionGrantMigrationHarness implements AutoCloseable {

    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 32;
    private static final String GRANT_TABLE = "current_group_permission_grant";
    private static final String LEGACY_INDEX =
            "current_group_permission_scope_lookup";
    private static final String STABLE_INDEX =
            "current_group_permission_group_lookup";
    private static final String MIGRATION_TABLE =
            "current_group_permission_grant_migration";
    private static final String SAFE_CATEGORY =
            "GROUP_PERMISSION_GRANT_MIGRATION_FAILED";
    private static final String SAFE_MESSAGE =
            "Current Group permission-grant migration failed";
    private static final String REQUIREMENT_TAG = "@REQ-SQLITE-013";
    private static final String FEATURE_PATH =
            "src/test/resources/features/sqlite-operational-boundaries.feature";
    private static final String PROMOTED_REQUIREMENT_TAG_LINE =
            "@REQ-SQLITE-013 @functional-requirement "
                    + "@non-functional-requirement @implemented-and-validated";
    private static final String PROMOTED_SCENARIO_TITLE =
            "Scenario: Migrate current Group grants from canonical routes "
                    + "to stable GroupId authority";
    private static final String PROMOTED_SCENARIO_BLOCK_SHA256 =
            "7ec9d1eb765ec2e145f671fe80a38f0b15e3ac6e39da7d9126308287ff1c7ece";
    private static final String PROMOTED_CHECK_FOUR =
            "inventory and ARC42/C4 were synchronized and independent "
                    + "pre-promotion review passed before promotion; completion "
                    + "remains withheld until a fresh independent final review "
                    + "passes on the exact promoted revision";
    private static final String OBSOLETE_WORDING_FOUR =
            "inventory and ARC42/C4 are synchronized, an independent "
                    + "pre-promotion requirements-quality review passes, only then "
                    + "is REQ-SQLITE-013 promoted, and a fresh independent final "
                    + "review passes on that exact promoted revision";
    private static final String BASELINE_DOCUMENT_COMMIT =
            "36899f8a188226295c5d76238c05a5371ecc1d9b";
    private static final String BASELINE_PATH =
            "docs/baseline-stable-group-permission-grant-migration-receipt.md";
    private static final String BASELINE_SHA256 =
            "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b";
    private static final String TECHNICAL_V3_MANIFEST_PATH =
            "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest.json";
    private static final String TECHNICAL_V3_MANIFEST_SHA256 =
            "626ce7bded6009a5e9487e6b00d448a6d293181f2097ff02166084cd3d412e3e";
    private static final String COVERAGE_V3_MANIFEST_PATH =
            "docs/reports/req-sqlite-013-stable-group-grants-coverage-v3/manifest.json";
    private static final String COVERAGE_V3_MANIFEST_SHA256 =
            "aaff05bc98acb005e16eded6029247df6dd3e3f29705d45175ba3b78dbc55a1c";
    private static final String RED_V3_RECEIPT_PATH =
            "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/"
                    + "refinement-red-receipt.json";
    private static final String RED_V3_RECEIPT_SHA256 =
            "3d0446690b44611625d4d87eefe9af2452c48b6c15044c351cdfbf9b2df724e3";
    private static final String RED_V3_LOG_PATH =
            "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/"
                    + "refinement-red.log";
    private static final String RED_V3_LOG_SHA256 =
            "22b0bf9f60dd0ad6e4872d5f9ffd01e203c92a9bc9b40f01f5ecf396d57c741c";
    private static final String ENGINEERING_ID =
            "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6";
    private static final String PLATFORM_ID =
            "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d";
    private static final String SECURITY_ID =
            "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a";
    private static final String RUNTIME_ID =
            "b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d";
    private static final String REPOSITORY_ID =
            "22222222-3333-4444-5555-666666666666";
    private static final String READ_PROBE_PRINCIPAL_ID =
            "11111111-2222-4333-8444-555555555555";
    private static final String READ_PROBE_GROUP_ID =
            "22222222-3333-4444-8555-666666666666";
    private static final String CREATE_PROBE_PRINCIPAL_ID =
            "33333333-4444-4555-8666-777777777777";
    private static final String CREATE_PROBE_GROUP_ID =
            "44444444-5555-4666-8777-888888888888";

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
    private static final String CREATE_LEGACY_INDEX = """
            CREATE INDEX current_group_permission_scope_lookup
            ON current_group_permission_grant(
                permission_scope, permission, principal_id)
            """;
    private static final String CREATE_STABLE_TABLE = """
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
    private static final String CREATE_RESTRICTIVE_STABLE_TABLE = """
            CREATE TABLE current_group_permission_grant (
                principal_id TEXT NOT NULL,
                group_id TEXT NOT NULL,
                permission TEXT NOT NULL
                    CHECK (permission IN (
                        'REPOSITORY_CREATE',
                        'REPOSITORY_READ'))
                    CHECK (length(permission) = 15),
                PRIMARY KEY (principal_id, group_id, permission)
            )
            """;
    private static final String CREATE_STABLE_INDEX = """
            CREATE INDEX current_group_permission_group_lookup
            ON current_group_permission_grant(
                group_id, permission, principal_id)
            """;

    private Path temporaryDirectory;
    private Path databaseFile;
    private Path pristinePreMigrationFile;
    private Path hostedGitDirectory;
    private SqliteNamespaceCatalogAdapter adapter;
    private boolean identityOwnershipDeclared;
    private boolean namespacePublicationDeclared;
    private boolean colocationBoundaryDeclared;
    private List<GroupFixture> groups = List.of();
    private List<LegacyGrant> legacyGrants = List.of();
    private List<StableGrant> expectedMigratedGrants = List.of();
    private DatabaseSnapshot preMigrationUnrelated;
    private GrantSnapshot preMigrationGrant;
    private String preMigrationHostedGitHash;
    private GroupFixture runtimeGroup;
    private List<StableGrant> runtimeGrants = List.of();
    private GroupId nearestInheritedResult;
    private int creationRouteResolutionCount;
    private int creationPermissionQueryCount;
    private List<String> creationInvocationOrder = List.of();
    private Object[] creationPermissionArguments;
    private GroupId creationPermissionResult;
    private boolean creationAllowed;
    private RepositoryReadDecision repositoryReadDecision;
    private RepositoryDetailProjection repositoryDetailProjection;
    private GrantSnapshot replayBefore;
    private GrantSnapshot replayAfter;
    private DatabaseSnapshot replayUnrelatedBefore;
    private DatabaseSnapshot replayUnrelatedAfter;
    private boolean replayDataVersionUnchanged;
    private Path freshDatabaseFile;
    private Path emptyLegacyDatabaseFile;
    private final Map<String, RejectionFixture> rejectionFixtures =
            new LinkedHashMap<>();
    private boolean evidencePreconditionsValidated;

    void declareIdentityAndAccessOwnership() {
        identityOwnershipDeclared = true;
    }

    void declareNamespaceCatalogPublication() {
        require(identityOwnershipDeclared,
                "Identity and Access ownership must be declared first");
        namespacePublicationDeclared = true;
    }

    void declareColocationBoundary() {
        require(namespacePublicationDeclared,
                "Namespace Catalog publication must be declared first");
        colocationBoundaryDeclared = true;
    }

    void createPreMigrationDatabase(DataTable table) throws Exception {
        require(colocationBoundaryDeclared,
                "The bounded-context ownership declarations are incomplete");
        require(temporaryDirectory == null,
                "The pre-migration database already exists");
        requireExpectedColumns(table, List.of(
                new ExpectedColumn(0, "principal_id", "TEXT", "NOT NULL", 1),
                new ExpectedColumn(1, "permission_scope", "TEXT", "NOT NULL", 2),
                new ExpectedColumn(2, "permission", "TEXT", "NOT NULL", 3)));

        temporaryDirectory = Files.createTempDirectory("req-sqlite-013-");
        databaseFile = temporaryDirectory.resolve("pre-migration.sqlite");
        hostedGitDirectory = temporaryDirectory.resolve("hosted-git");
        Files.createDirectories(hostedGitDirectory.resolve("objects"));
        Files.createDirectories(hostedGitDirectory.resolve("refs/heads"));
        Files.writeString(hostedGitDirectory.resolve("HEAD"),
                "ref: refs/heads/main\n", StandardCharsets.UTF_8);
        Files.writeString(hostedGitDirectory.resolve("refs/heads/main"),
                "0123456789012345678901234567890123456789\n",
                StandardCharsets.UTF_8);
        Files.write(hostedGitDirectory.resolve("objects/fixture"),
                new byte[] {0, 1, 2, 3, 4, 5});

        try (SqliteNamespaceCatalogAdapter initializer = adapter(databaseFile)) {
            initializer.initialize().block();
        }
        try (Connection connection = open(databaseFile)) {
            connection.setAutoCommit(false);
            try {
                execute(connection, "DROP INDEX IF EXISTS " + STABLE_INDEX);
                execute(connection, "DROP INDEX IF EXISTS " + LEGACY_INDEX);
                execute(connection, "DROP TABLE IF EXISTS " + MIGRATION_TABLE);
                execute(connection, "DROP TABLE IF EXISTS " + GRANT_TABLE);
                execute(connection, CREATE_LEGACY_TABLE);
                execute(connection, CREATE_LEGACY_INDEX);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
        requireForeignKeysEnabled(databaseFile);
        requireColumns(databaseFile, expectedLegacyColumns());
    }

    void requireLegacyCheckAndPrimaryKey(String create, String read)
            throws Exception {
        require("REPOSITORY_CREATE".equals(create)
                        && "REPOSITORY_READ".equals(read),
                "The scenario supplied an unexpected Group permission catalogue");
        requireExactPermissionCheck(databaseFile);
        requireColumns(databaseFile, expectedLegacyColumns());
    }

    void requireLegacyForeignKey() throws Exception {
        List<ForeignKeyShape> foreignKeys = readForeignKeys(databaseFile);
        require(foreignKeys.equals(List.of(new ForeignKeyShape(
                        0, 0, "namespace_group", "permission_scope", "path",
                        "NO ACTION", "NO ACTION", "NONE"))),
                "The fixture does not have exactly the legacy namespace_group foreign key");
    }

    void requireLegacyLookupIndex() throws Exception {
        requireExactExplicitIndex(databaseFile, LEGACY_INDEX,
                List.of("permission_scope", "permission", "principal_id"), false);
    }

    void createExactGroupHierarchy(DataTable table) throws Exception {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 3,
                "REQ-SQLITE-013 requires exactly three pre-migration Groups");
        List<GroupFixture> parsed = new ArrayList<>();
        for (Map<String, String> row : rows) {
            String parentId = nullableFact(row, "parent GroupId or SQL NULL");
            String legacyParent = nullableFact(
                    row, "legacy parent_path or SQL NULL");
            parsed.add(new GroupFixture(
                    fact(row, "Group role"),
                    canonicalUuid(fact(row, "stable GroupId")),
                    parentId,
                    fact(row, "exact slug"),
                    fact(row, "exact canonical route"),
                    fact(row, "legacy namespace_group.path"),
                    legacyParent));
        }
        require(parsed.getFirst().groupId().equals(ENGINEERING_ID)
                        && parsed.get(1).groupId().equals(PLATFORM_ID)
                        && parsed.getLast().groupId().equals(SECURITY_ID),
                "The scenario supplied unexpected stable GroupIds");
        groups = List.copyOf(parsed);

        try (Connection connection = open(databaseFile)) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacy = connection.prepareStatement("""
                    INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)
                    """);
                    PreparedStatement stable = connection.prepareStatement("""
                    INSERT INTO namespace_group_catalog(
                        group_id, slug, scope, parent_group_id, canonical_route)
                    VALUES (?, ?, ?, ?, ?)
                    """);
                    PreparedStatement sibling = connection.prepareStatement("""
                    INSERT INTO namespace_sibling_reservation(
                        parent_scope, sibling_slug)
                    VALUES (?, ?)
                    """)) {
                for (GroupFixture group : groups) {
                    legacy.setString(1, group.legacyPath());
                    setNullable(legacy, 2, group.legacyParent());
                    require(legacy.executeUpdate() == 1,
                            "A legacy Group path was not inserted");

                    stable.setString(1, group.groupId());
                    stable.setString(2, group.slug());
                    stable.setString(3, group.parentGroupId() == null
                            ? "INSTALLATION_ROOT"
                            : group.parentGroupId());
                    setNullable(stable, 4, group.parentGroupId());
                    stable.setString(5, group.canonicalRoute());
                    require(stable.executeUpdate() == 1,
                            "A stable Namespace Catalog Group was not inserted");

                    String parentScope = group.parentGroupId() == null
                            ? "INSTALLATION_ROOT"
                            : group.canonicalRoute().substring(
                                    0,
                                    group.canonicalRoute().length()
                                            - group.slug().length() - 1);
                    sibling.setString(1, parentScope);
                    sibling.setString(2, group.slug());
                    require(sibling.executeUpdate() == 1,
                            "A current sibling reservation was not inserted");
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
        require(readLegacyGroups(databaseFile).equals(groups.stream()
                        .map(group -> new LegacyGroup(
                                group.legacyPath(), group.legacyParent()))
                        .sorted()
                        .toList()),
                "The legacy Group hierarchy differs from the scenario");
        require(readStableGroups(databaseFile).equals(groups.stream()
                        .map(GroupFixture::stableRow)
                        .sorted()
                        .toList()),
                "The stable Group hierarchy differs from the scenario");
    }

    void insertLegacyGrants(DataTable table) throws Exception {
        require(groups.size() == 3, "The Group hierarchy is absent");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 5,
                "REQ-SQLITE-013 requires exactly five legacy grants");
        List<LegacyGrant> source = new ArrayList<>();
        List<StableGrant> mapped = new ArrayList<>();
        try (Connection connection = open(databaseFile);
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO current_group_permission_grant(
                            principal_id, permission_scope, permission)
                        VALUES (?, ?, ?)
                        """)) {
            int expectedOrdinal = 1;
            for (Map<String, String> row : rows) {
                require(Integer.parseInt(fact(row, "insertion ordinal"))
                                == expectedOrdinal++,
                        "Legacy grants were not declared in exact insertion order");
                LegacyGrant grant = new LegacyGrant(
                        fact(row, "principal_id"),
                        fact(row, "permission_scope"),
                        requireGroupPermission(fact(row, "permission")));
                String mappedGroupId = canonicalUuid(
                        fact(row, "exact mapped GroupId"));
                GroupFixture mappedGroup = groups.stream()
                        .filter(group -> group.canonicalRoute()
                                .equals(grant.permissionScope()))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError(
                                "A legacy scope has no exact fixture mapping"));
                require(mappedGroup.groupId().equals(mappedGroupId),
                        "A declared route-to-GroupId mapping is inconsistent");
                source.add(grant);
                mapped.add(new StableGrant(
                        grant.principalId(), mappedGroupId, grant.permission()));

                insert.setString(1, grant.principalId());
                insert.setString(2, grant.permissionScope());
                insert.setString(3, grant.permission());
                require(insert.executeUpdate() == 1,
                        "A legacy Group grant was not inserted");
            }
        }
        legacyGrants = List.copyOf(source);
        expectedMigratedGrants = sortedStable(mapped);
        require(readLegacyGrants(databaseFile).equals(sortedLegacy(source)),
                "The legacy grant table does not contain the exact five tuples");
    }

    void createAndCaptureUnrelatedAuthorities(DataTable table) throws Exception {
        Set<String> authorities = table.asMaps(String.class, String.class).stream()
                .map(row -> fact(row, "authority"))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        require(authorities.equals(new LinkedHashSet<>(List.of(
                        "Repository aggregate",
                        "direct Repository grant",
                        "catalog and creation authorities",
                        "other Identity and Access state",
                        "hosted Git authority"))),
                "The unrelated-authority fixture list changed");

        try (Connection connection = open(databaseFile)) {
            connection.setAutoCommit(false);
            try (PreparedStatement repository = connection.prepareStatement("""
                    INSERT INTO namespace_repository_catalog(
                        repository_id, parent_group_id, repository_name,
                        repository_kind, repository_state)
                    VALUES (?, ?, ?, 'VANILLA', 'READY')
                    """);
                    PreparedStatement directGrant = connection.prepareStatement("""
                    INSERT INTO current_repository_permission_grant(
                        principal_id, repository_id, permission)
                    VALUES ('carol', ?, 'REPOSITORY_READ')
                    """)) {
                repository.setString(1, REPOSITORY_ID);
                repository.setString(2, SECURITY_ID);
                repository.setString(3, "key-service");
                require(repository.executeUpdate() == 1,
                        "The unrelated Repository aggregate was not inserted");
                directGrant.setString(1, REPOSITORY_ID);
                require(directGrant.executeUpdate() == 1,
                        "The unrelated direct Repository grant was not inserted");
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
        preMigrationUnrelated = snapshotDatabaseExcludingGroupGrant(databaseFile);
        preMigrationHostedGitHash = hashTree(hostedGitDirectory);
    }

    void captureRollbackOracle() throws Exception {
        require(preMigrationUnrelated != null,
                "The unrelated-authority snapshot is absent");
        preMigrationGrant = snapshotGrant(databaseFile);
        require(preMigrationGrant.columns().equals(expectedLegacyColumns()),
                "The rollback oracle is not the exact legacy shape");
        pristinePreMigrationFile = temporaryDirectory.resolve(
                "pristine-pre-migration.sqlite");
        Files.copy(databaseFile, pristinePreMigrationFile,
                StandardCopyOption.REPLACE_EXISTING);
    }

    void applyProductionMigration() {
        require(preMigrationGrant != null,
                "The pre-migration rollback oracle is absent");
        adapter = adapter(databaseFile);
        adapter.initialize().block();
    }

    void requireAtomicProductionMigration() throws Exception {
        require(adapter != null, "The production migration was not requested");
        List<ColumnShape> columns = readColumns(databaseFile);
        if (columns.stream().anyMatch(column ->
                "permission_scope".equals(column.name()))) {
            requireLegacyForeignKey();
            Object oldResult = invokeLegacyRouteQueryForRed();
            require(oldResult instanceof NamespacePath path
                            && "engineering/platform".equals(path.canonicalPath()),
                    "The legacy production route query did not return its nearer route scope");
            throw new AssertionError(
                    "Meaningful RED: production retained permission_scope, the namespace_group foreign key, and route-keyed current authorization");
        }
        require(columns.equals(expectedStableColumns()),
                "The production migration did not commit the exact stable table shape");
        require(readStableGrants(databaseFile).equals(expectedMigratedGrants),
                "The production migration did not atomically preserve the mapped tuples");
        require(!tableExists(databaseFile, MIGRATION_TABLE),
                "The production migration committed a temporary table");
    }

    private Object invokeLegacyRouteQueryForRed() throws Exception {
        Method method = adapter.getClass().getMethod(
                "findCurrentGroupPermissionScope",
                String.class,
                NamespacePath.class,
                RepositoryPermission.class);
        Object publisher = method.invoke(
                adapter,
                "carol",
                new NamespacePath(List.of("engineering", "platform", "security")),
                RepositoryPermission.REPOSITORY_READ);
        return ((Mono<?>) publisher).block();
    }

    void requireBinaryExactMappings() throws Exception {
        for (LegacyGrant grant : legacyGrants) {
            List<StableGroup> matching = readStableGroups(databaseFile).stream()
                    .filter(group -> group.canonicalRoute()
                            .equals(grant.permissionScope()))
                    .toList();
            require(matching.size() == 1,
                    "A retained legacy route did not have one binary-exact mapping");
        }
        require(readStableGrants(databaseFile).equals(expectedMigratedGrants),
                "A binary-exact mapping did not preserve its stable tuple");
    }

    void requireMappedGroupIdsOnly() throws Exception {
        Set<String> catalogIds = readStableGroups(databaseFile).stream()
                .map(StableGroup::groupId)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> actualIds = readStableGrants(databaseFile).stream()
                .map(StableGrant::groupId)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> expectedIds = expectedMigratedGrants.stream()
                .map(StableGrant::groupId)
                .collect(java.util.stream.Collectors.toSet());
        require(actualIds.equals(expectedIds) && catalogIds.containsAll(actualIds),
                "The migration used an ID outside the exact catalog mapping");
    }

    void requireExactCopyProof(int sourceCount, int targetCount) throws Exception {
        require(sourceCount == 5 && targetCount == 5,
                "The scenario supplied an unexpected migration count proof");
        List<StableGrant> actual = readStableGrants(databaseFile);
        require(legacyGrants.size() == sourceCount
                        && actual.size() == targetCount,
                "The migration source/target counts differ");
        require(new LinkedHashSet<>(expectedMigratedGrants)
                        .equals(new LinkedHashSet<>(actual)),
                "The migration bidirectional set proof failed");
    }

    void requireExactStableTuples(DataTable table) throws Exception {
        List<StableGrant> expected = stableGrants(table);
        require(expected.equals(expectedMigratedGrants),
                "The scenario stable tuples differ from the exact route mappings");
        require(readStableGrants(databaseFile).equals(expected),
                "The stable grant table differs from the declared tuples");
    }

    void requireExactStableColumns(DataTable table) throws Exception {
        requireExpectedColumns(table, List.of(
                new ExpectedColumn(0, "principal_id", "TEXT", "NOT NULL", 1),
                new ExpectedColumn(1, "group_id", "TEXT", "NOT NULL", 2),
                new ExpectedColumn(2, "permission", "TEXT", "NOT NULL", 3)));
        requireColumns(databaseFile, expectedStableColumns());
    }

    void requireStableCheckAndPrimaryKey(String create, String read)
            throws Exception {
        require("REPOSITORY_CREATE".equals(create)
                        && "REPOSITORY_READ".equals(read),
                "The scenario supplied an unexpected stable permission catalogue");
        requireExactPermissionCheck(databaseFile);
        requireColumns(databaseFile, expectedStableColumns());
    }

    void requireExactPermissionConstraint(String create, String read)
            throws Exception {
        require("REPOSITORY_CREATE".equals(create)
                        && "REPOSITORY_READ".equals(read),
                "The scenario supplied an unexpected permission admission oracle");
        PermissionAdmission admission = behaviorallyProbePermissions(databaseFile);
        require(admission.equals(new PermissionAdmission(true, true)),
                "The independent SQLite oracle did not admit both CREATE and READ");
    }

    void requireNoStableForeignKeys() throws Exception {
        require(readForeignKeys(databaseFile).isEmpty(),
                "The stable current Group grant table retained a foreign key");
    }

    void requireStableLookupIndex() throws Exception {
        requireExactExplicitIndex(databaseFile, STABLE_INDEX,
                List.of("group_id", "permission", "principal_id"), false);
    }

    void requireBinaryAscendingIndexMetadata(String collation)
            throws Exception {
        require("BINARY".equals(collation),
                "The scenario supplied an unexpected SQLite collation");
        requireExactIndexMetadata(
                databaseFile,
                STABLE_INDEX,
                List.of("principal_id", "group_id", "permission"),
                List.of("group_id", "permission", "principal_id"));
    }

    void requireNoMigrationResidue() throws Exception {
        Set<String> names = grantSchemaObjectNames(databaseFile);
        require(names.equals(Set.of(GRANT_TABLE, STABLE_INDEX)),
                "The committed database retained a legacy or migration schema object");
    }

    void requireSqliteIntegrity(int enabled, String integrity) throws Exception {
        require(enabled == 1 && "ok".equals(integrity),
                "The scenario supplied an unexpected SQLite integrity oracle");
        requireForeignKeysEnabled(databaseFile);
        requireDatabaseIntegrity(databaseFile);
    }

    void requireUnrelatedAuthoritiesUnchanged() throws Exception {
        require(snapshotDatabaseExcludingGroupGrant(databaseFile)
                        .equals(preMigrationUnrelated),
                "The migration changed a Group row or unrelated SQLite authority");
        require(hashTree(hostedGitDirectory).equals(preMigrationHostedGitHash),
                "The migration changed hosted Git authority");
    }

    void requireNoMigrationSideEffects() throws Exception {
        requireUnrelatedAuthoritiesUnchanged();
        require(grantSchemaObjectNames(databaseFile)
                        .equals(Set.of(GRANT_TABLE, STABLE_INDEX)),
                "The migration emitted a grant-adjacent durable side effect");
    }

    void addAuthoritativeOnlyGroup(DataTable table) throws Exception {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1,
                "REQ-SQLITE-013 requires one authoritative-only Group");
        Map<String, String> row = rows.getFirst();
        require("absent".equals(fact(row, "legacy namespace_group.path")),
                "The fourth Group must have no legacy route row");
        runtimeGroup = new GroupFixture(
                fact(row, "Group role"),
                canonicalUuid(fact(row, "stable GroupId")),
                canonicalUuid(fact(row, "parent GroupId")),
                fact(row, "exact slug"),
                fact(row, "exact canonical route"),
                null,
                null);
        require(RUNTIME_ID.equals(runtimeGroup.groupId()),
                "The authoritative-only GroupId changed");
        Group admitted = Group.admitSubgroup(
                groupId(runtimeGroup.groupId()),
                GroupSlug.of(runtimeGroup.slug()),
                SubgroupScope.of(groupId(runtimeGroup.parentGroupId())),
                List.of("engineering"));
        NamespaceGroupRow created = adapter.createSubgroup(new NamespaceGroupRow(
                        admitted.id(),
                        admitted.slug(),
                        admitted.scope(),
                        admitted.route()))
                .block();
        require(created != null
                        && created.id().equals(groupId(runtimeGroup.groupId()))
                        && created.route().canonicalPath()
                                .equals(runtimeGroup.canonicalRoute()),
                "The production Namespace Catalog command did not create the fourth Group");
        require(count(databaseFile,
                        "SELECT COUNT(*) FROM namespace_group WHERE path = ?",
                        runtimeGroup.canonicalRoute()) == 0,
                "A legacy Group row was fabricated for the fourth Group");
    }

    void writeStableGroupGrants(DataTable table) throws Exception {
        require(runtimeGroup != null,
                "The authoritative-only Group is absent");
        List<StableGrant> requested = stableGrantsWithGroupIdHeader(table);
        require(requested.equals(sortedStable(List.of(
                        new StableGrant("dana", RUNTIME_ID, "REPOSITORY_READ"),
                        new StableGrant("dana", RUNTIME_ID, "REPOSITORY_CREATE")))),
                "The stable command fixture changed");
        Class<?> rowType = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow");
        Class<?> commandPort = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionCommandRepository");
        require(commandPort.isInstance(adapter),
                "The production adapter does not implement the dedicated Group command port");
        Constructor<?> constructor = rowType.getConstructor(
                String.class, GroupId.class, RepositoryPermission.class);
        Method save = commandPort.getMethod(
                "saveCurrentGroupPermissionGrant", rowType);
        for (StableGrant grant : requested) {
            Object row = constructor.newInstance(
                    grant.principalId(),
                    groupId(grant.groupId()),
                    RepositoryPermission.valueOf(grant.permission()));
            ((Mono<?>) save.invoke(adapter, row)).block();
        }
        runtimeGrants = requested;
    }

    void requireExactStableQueryResult() throws Exception {
        Class<?> queryPort = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository");
        Class<?> rowType = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow");
        Method query = queryPort.getMethod(
                "findCurrentGroupPermission",
                String.class,
                GroupId.class,
                RepositoryPermission.class);
        List<StableGrant> actual = new ArrayList<>();
        for (StableGrant expected : runtimeGrants) {
            Object row = ((Mono<?>) query.invoke(
                    adapter,
                    expected.principalId(),
                    groupId(expected.groupId()),
                    RepositoryPermission.valueOf(expected.permission()))).block();
            require(row != null && rowType.isInstance(row),
                    "The exact stable query emitted no typed current grant");
            actual.add(stableGrantFromRow(row));
        }
        require(sortedStable(actual).equals(runtimeGrants),
                "The exact stable Group-permission query changed a tuple");
    }

    void requireJavaAndDatabasePermissionRejection(String permission)
            throws Exception {
        require("REPOSITORY_PUSH".equals(permission),
                "The rejection probe must use REPOSITORY_PUSH");
        List<StableGrant> before = readStableGrants(databaseFile);
        Class<?> rowType = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow");
        Constructor<?> constructor = rowType.getConstructor(
                String.class, GroupId.class, RepositoryPermission.class);
        requireConstructorRejected(constructor,
                "dana", groupId(RUNTIME_ID), RepositoryPermission.REPOSITORY_PUSH);

        boolean databaseRejected = false;
        try (Connection connection = open(databaseFile);
                PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO current_group_permission_grant(
                            principal_id, group_id, permission)
                        VALUES ('dana', ?, 'REPOSITORY_PUSH')
                        """)) {
            insert.setString(1, RUNTIME_ID);
            insert.executeUpdate();
        } catch (SQLException expected) {
            databaseRejected = true;
        }
        require(databaseRejected,
                "SQLite admitted REPOSITORY_PUSH for a current Group grant");
        require(readStableGrants(databaseFile).equals(before),
                "A rejected PUSH probe changed the stable grants");
    }

    void requireNoLegacyFallbackForAuthoritativeGroup() throws Exception {
        require(count(databaseFile,
                        "SELECT COUNT(*) FROM namespace_group WHERE path = ?",
                        runtimeGroup.canonicalRoute()) == 0,
                "A legacy namespace_group row was fabricated");
        require(!readColumns(databaseFile).stream().anyMatch(column ->
                        "permission_scope".equals(column.name())),
                "A route-keyed grant column was fabricated");
        require(readStableGrants(databaseFile).stream()
                        .filter(grant -> RUNTIME_ID.equals(grant.groupId()))
                        .toList()
                        .equals(runtimeGrants),
                "The authoritative-only grants do not use only GroupId");
    }

    void queryNearestInheritedRead(String principalId, String targetGroupId)
            throws Exception {
        require("carol".equals(principalId)
                        && SECURITY_ID.equals(canonicalUuid(targetGroupId)),
                "The nearest-ancestor fixture changed");
        nearestInheritedResult = invokeNearestQuery(principalId,
                groupId(targetGroupId), RepositoryPermission.REPOSITORY_READ);
    }

    void requireNearestInheritedGroup(String expectedGroupId) {
        require(nearestInheritedResult != null
                        && nearestInheritedResult.equals(groupId(expectedGroupId))
                        && !nearestInheritedResult.equals(groupId(ENGINEERING_ID)),
                "The stable query did not select the nearer ancestor GroupId");
    }

    void requireMissingInheritedGrantIsEmpty(String principalId) throws Exception {
        require("mallory".equals(principalId),
                "The empty inherited-grant fixture changed");
        require(invokeNearestQuery(principalId, groupId(SECURITY_ID),
                        RepositoryPermission.REPOSITORY_READ) == null,
                "A missing stable Group grant used a fallback");
    }

    void authorizeCreationThroughCompatibilityRoute(
            String route, String principalId) throws Exception {
        require("engineering/platform/security".equals(route)
                        && "alice".equals(principalId),
                "The compatibility creation fixture changed");
        Class<?> groupQueries = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository");
        Class<?> permissionQueries = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository");
        List<String> order = new ArrayList<>();
        Object groupProxy = Proxy.newProxyInstance(
                groupQueries.getClassLoader(),
                new Class<?>[] {groupQueries},
                (proxy, method, arguments) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return objectMethod(proxy, method, arguments);
                    }
                    if ("findGroupByCanonicalPath".equals(method.getName())) {
                        creationRouteResolutionCount++;
                        order.add("route-resolution");
                    }
                    return invokeDelegate(method, adapter, arguments);
                });
        Object permissionProxy = Proxy.newProxyInstance(
                permissionQueries.getClassLoader(),
                new Class<?>[] {permissionQueries},
                (proxy, method, arguments) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return objectMethod(proxy, method, arguments);
                    }
                    if ("findNearestCurrentGroupPermission".equals(method.getName())) {
                        creationPermissionQueryCount++;
                        creationPermissionArguments = arguments.clone();
                        order.add("permission-query");
                        Mono<?> result = (Mono<?>) invokeDelegate(
                                method, adapter, arguments);
                        return result.doOnNext(value ->
                                creationPermissionResult = (GroupId) value);
                    }
                    return invokeDelegate(method, adapter, arguments);
                });
        Class<?> authorizationType = Class.forName(
                "works.magrathea.git.namespace.catalog.application.CurrentGroupRepositoryCreationAuthorization");
        Constructor<?> constructor = authorizationType.getConstructor(
                groupQueries, permissionQueries);
        Object authorization = constructor.newInstance(groupProxy, permissionProxy);
        Method mayCreate = authorizationType.getMethod(
                "mayCreate", String.class, NamespacePath.class, String.class);
        creationAllowed = Boolean.TRUE.equals(((Mono<?>) mayCreate.invoke(
                authorization,
                principalId,
                new NamespacePath(List.of(route.split("/", -1))),
                "migration-acceptance-probe")).block());
        creationInvocationOrder = List.copyOf(order);
    }

    void requireSingleRouteResolution(String targetGroupId) {
        require(creationRouteResolutionCount == 1,
                "The compatibility route was not resolved exactly once");
        require(creationInvocationOrder.equals(
                        List.of("route-resolution", "permission-query")),
                "Stable route resolution did not precede the permission query");
        require(creationPermissionArguments != null
                        && groupId(targetGroupId).equals(
                                creationPermissionArguments[1]),
                "The permission query received a different target GroupId");
    }

    void requireStableCreationQuery(
            String principalId, String permission, String ancestorGroupId) {
        require(creationPermissionQueryCount == 1,
                "Repository creation performed a different number of stable permission queries");
        require(creationPermissionArguments.length == 3
                        && principalId.equals(creationPermissionArguments[0])
                        && groupId(SECURITY_ID).equals(creationPermissionArguments[1])
                        && RepositoryPermission.valueOf(permission)
                                == creationPermissionArguments[2],
                "Repository creation supplied route or non-approved permission facts");
        require(groupId(ancestorGroupId).equals(creationPermissionResult)
                        && creationAllowed,
                "Repository creation did not use the nearest stable CREATE grant");
    }

    void authorizeRepositoryDetail(String repositoryId, String principalId) {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId))
                        && "carol".equals(principalId),
                "The repository-detail fixture changed");
        repositoryReadDecision = adapter.authorizeRepositoryRead(
                principalId, new RepositoryId(UUID.fromString(repositoryId))).block();
        repositoryDetailProjection = adapter.projectRepositoryDetail(
                new RepositoryId(UUID.fromString(repositoryId))).block();
    }

    void requireDirectRepositoryGrantPrecedence() {
        require(repositoryReadDecision instanceof RepositoryReadDecision.Allowed allowed
                        && allowed.basis()
                                instanceof RepositoryReadDecision.DirectRepositoryGrant,
                "Repository detail did not select the direct Repository READ first");
    }

    void requireInternalAuthorizationProvenance() {
        require(repositoryDetailProjection != null
                        && repositoryDetailProjection.repositoryId()
                                .equals(new RepositoryId(UUID.fromString(REPOSITORY_ID)))
                        && repositoryDetailProjection.parentGroupId()
                                .equals(groupId(SECURITY_ID))
                        && "engineering/platform/security/key-service".equals(
                                repositoryDetailProjection.canonicalPath()),
                "Repository detail projection changed authoritative facts");
        String publicProjection = repositoryDetailProjection.toString();
        require(!publicProjection.contains("grant")
                        && !publicProjection.contains("permission")
                        && !publicProjection.contains("basis"),
                "Repository detail exposed internal authorization provenance");
    }

    void replayStableSchema() throws Exception {
        require(readStableGrants(databaseFile).size() == 7,
                "Stable replay requires all seven current Group grants");
        replayBefore = snapshotGrant(databaseFile);
        replayUnrelatedBefore = snapshotDatabaseExcludingGroupGrant(databaseFile);
        try (Connection observer = open(databaseFile)) {
            int beforeVersion = pragmaInt(observer, "data_version");
            try (SqliteNamespaceCatalogAdapter replay = adapter(databaseFile)) {
                replay.initialize().block();
            }
            int afterVersion = pragmaInt(observer, "data_version");
            replayDataVersionUnchanged = beforeVersion == afterVersion;
        }
        replayAfter = snapshotGrant(databaseFile);
        replayUnrelatedAfter = snapshotDatabaseExcludingGroupGrant(databaseFile);
    }

    void requireStableReplayUnchanged() throws Exception {
        require(replayBefore != null && replayBefore.equals(replayAfter),
                "Stable schema replay changed Group-grant tuples or schema");
        require(replayUnrelatedBefore.equals(replayUnrelatedAfter),
                "Stable schema replay changed an unrelated authority");
        require(replayDataVersionUnchanged,
                "Stable schema replay committed a database change");
        requireNoStableForeignKeys();
        requireStableLookupIndex();
    }

    void initializeFreshDatabase() throws Exception {
        freshDatabaseFile = temporaryDirectory.resolve("fresh.sqlite");
        try (SqliteNamespaceCatalogAdapter fresh = adapter(freshDatabaseFile)) {
            fresh.initialize().block();
        }
    }

    void requireFreshStableSchema() throws Exception {
        requireColumns(freshDatabaseFile, expectedStableColumns());
        require(readStableGrants(freshDatabaseFile).isEmpty(),
                "A fresh stable Group-grant table contains a tuple");
        requireNoForeignKeys(freshDatabaseFile);
        requireExactExplicitIndex(freshDatabaseFile, STABLE_INDEX,
                List.of("group_id", "permission", "principal_id"), false);
        require(!tableSql(freshDatabaseFile, GRANT_TABLE)
                        .contains("permission_scope"),
                "Fresh initialization retained route-keyed grant authority");
        require(!schemaObjectExists(freshDatabaseFile, LEGACY_INDEX),
                "Fresh initialization created the legacy lookup index");
    }

    void migrateEmptyLegacyDatabase() throws Exception {
        emptyLegacyDatabaseFile = temporaryDirectory.resolve("empty-legacy.sqlite");
        try (SqliteNamespaceCatalogAdapter initializer =
                adapter(emptyLegacyDatabaseFile)) {
            initializer.initialize().block();
        }
        resetToLegacyGrantSchema(emptyLegacyDatabaseFile);
        require(readLegacyGrants(emptyLegacyDatabaseFile).isEmpty(),
                "The empty legacy fixture contains a grant");
        try (SqliteNamespaceCatalogAdapter migration =
                adapter(emptyLegacyDatabaseFile)) {
            migration.initialize().block();
        }
    }

    void requireEmptyLegacyMigration() throws Exception {
        requireColumns(emptyLegacyDatabaseFile, expectedStableColumns());
        require(readStableGrants(emptyLegacyDatabaseFile).isEmpty(),
                "The empty legacy migration invented a grant");
        requireNoForeignKeys(emptyLegacyDatabaseFile);
        requireExactExplicitIndex(emptyLegacyDatabaseFile, STABLE_INDEX,
                List.of("group_id", "permission", "principal_id"), false);
        requireDatabaseIntegrity(emptyLegacyDatabaseFile);
        require(grantSchemaObjectNames(emptyLegacyDatabaseFile)
                        .equals(Set.of(GRANT_TABLE, STABLE_INDEX)),
                "The empty legacy migration left residue");
    }

    void prepareIndependentRejectionFixtures(DataTable table) throws Exception {
        require(pristinePreMigrationFile != null,
                "The pristine pre-migration copy is absent");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        List<String> expectedNames = List.of(
                "unmapped route",
                "case mismatch",
                "normalization mismatch",
                "ambiguous route",
                "wrong column name",
                "wrong column type",
                "wrong column nullability",
                "wrong column order",
                "missing column",
                "extra column",
                "wrong primary key",
                "legacy principal collation",
                "legacy scope collation",
                "legacy descending primary key",
                "stable principal collation",
                "stable GroupId collation",
                "stable descending primary key",
                "stable lookup collation",
                "stable descending lookup",
                "altered permission CHECK",
                "extra stable permission CHECK",
                "missing foreign key",
                "unexpected foreign key",
                "missing lookup index",
                "unique lookup index",
                "wrong-order lookup index",
                "residual migration table",
                "source foreign-key failure",
                "source integrity failure");
        require(rows.stream().map(row -> fact(row, "rejection fixture")).toList()
                        .equals(expectedNames),
                "The rejection matrix changed or is not in its declared order");

        for (Map<String, String> row : rows) {
            String name = fact(row, "rejection fixture");
            String condition = fact(row, "sole source condition");
            Path copy = temporaryDirectory.resolve(
                    "rejection-" + rejectionFixtures.size() + ".sqlite");
            Files.copy(pristinePreMigrationFile, copy,
                    StandardCopyOption.REPLACE_EXISTING);
            mutateRejectionFixture(copy, name);
            RejectionFixture fixture = new RejectionFixture(
                    name,
                    condition,
                    copy,
                    snapshotGrant(copy),
                    snapshotDatabaseExcludingGroupGrant(copy),
                    hashTree(hostedGitDirectory),
                    null,
                    false);
            rejectionFixtures.put(name, fixture);
        }
        require(rejectionFixtures.size() == 29,
                "The complete twenty-nine-fixture rejection matrix was not prepared");
    }

    void requireRejectionOraclesCaptured() {
        require(rejectionFixtures.size() == 29
                        && rejectionFixtures.values().stream()
                                .allMatch(fixture -> fixture.beforeGrant() != null
                                        && fixture.beforeUnrelated() != null
                                        && fixture.beforeHostedHash() != null),
                "A rejection fixture is missing its independent pre-attempt oracle");
    }

    void attemptEveryRejectedMigration() throws Exception {
        requireRejectionOraclesCaptured();
        List<String> admittedMalformedMetadata = new ArrayList<>();
        for (Map.Entry<String, RejectionFixture> entry
                : new ArrayList<>(rejectionFixtures.entrySet())) {
            RejectionFixture fixture = entry.getValue();
            Throwable failure = null;
            try (SqliteNamespaceCatalogAdapter rejected = adapter(fixture.file())) {
                try {
                    rejected.initialize().block();
                } catch (Throwable observed) {
                    failure = observed;
                }
            }
            if (failure == null) {
                admittedMalformedMetadata.add(fixture.name());
            } else {
                rejectionFixtures.put(entry.getKey(), fixture.withFailure(failure));
            }
        }
        require(admittedMalformedMetadata.isEmpty(),
                "MEANINGFUL_PRODUCTION_EXACT_PERMISSION_CONSTRAINT_RED: production schema helper admitted an integrity-valid empty stable table whose additional permission constraint rejects a valid REPOSITORY_CREATE grant: "
                        + String.join(", ", admittedMalformedMetadata));
    }

    void requireTypedSafeFailures(String category, String message) {
        require(SAFE_CATEGORY.equals(category) && SAFE_MESSAGE.equals(message),
                "The scenario supplied a different safe failure contract");
        for (RejectionFixture fixture : rejectionFixtures.values()) {
            Throwable failure = fixture.failure();
            require(failure != null,
                    "A rejection fixture has no observed failure");
            require("works.magrathea.git.namespace.catalog.application.CurrentGroupPermissionGrantMigrationException"
                            .equals(failure.getClass().getName()),
                    "A rejection fixture emitted an untyped migration failure: "
                            + fixture.name() + " -> " + failure.getClass().getName());
            require(SAFE_MESSAGE.equals(failure.getMessage()),
                    "A rejection fixture emitted a non-stable message");
            try {
                Object actualCategory = failure.getClass()
                        .getMethod("category")
                        .invoke(failure);
                require(SAFE_CATEGORY.equals(actualCategory.toString()),
                        "A rejection fixture emitted a different category");
            } catch (ReflectiveOperationException reflectionFailure) {
                throw new AssertionError(
                        "The typed migration category is not publicly readable",
                        reflectionFailure);
            }
        }
    }

    void requireSanitizedFailureChains() {
        for (RejectionFixture fixture : rejectionFixtures.values()) {
            Throwable failure = fixture.failure();
            require(failure.getCause() == null,
                    "A migration failure retained a data-bearing cause");
            require(Stream.of(failure.getSuppressed()).allMatch(suppressed -> {
                        String detail = Objects.toString(suppressed.getMessage(), "")
                                .toLowerCase(Locale.ROOT);
                        return !detail.contains("jdbc:")
                                && !detail.contains("engineering")
                                && !detail.contains("permission_scope")
                                && !detail.contains("create table");
                    }),
                    "A migration failure retained data-bearing suppressed detail");
            require(SAFE_MESSAGE.equals(failure.getMessage()),
                    "A migration failure exposed source-condition detail");
            String lower = failure.getMessage().toLowerCase(Locale.ROOT);
            require(!lower.contains("jdbc:")
                            && !lower.contains("select ")
                            && !lower.contains("create table")
                            && !lower.contains("engineering")
                            && !lower.contains("alice")
                            && !lower.contains("group_id")
                            && !lower.contains("permission_scope"),
                    "A migration failure exposed a protected value");
        }
    }

    void requireCompleteRollback() throws Exception {
        for (Map.Entry<String, RejectionFixture> entry
                : new ArrayList<>(rejectionFixtures.entrySet())) {
            RejectionFixture fixture = entry.getValue();
            boolean unchanged = snapshotGrant(fixture.file())
                            .equals(fixture.beforeGrant())
                    && snapshotDatabaseExcludingGroupGrant(fixture.file())
                            .equals(fixture.beforeUnrelated())
                    && hashTree(hostedGitDirectory)
                            .equals(fixture.beforeHostedHash());
            require(unchanged,
                    "A rejected migration did not completely restore its source copy: "
                            + fixture.name());
            rejectionFixtures.put(entry.getKey(), fixture.withRollbackVerified());
        }
    }

    void requireRejectedAttemptsLeaveNoEffects() throws Exception {
        for (RejectionFixture fixture : rejectionFixtures.values()) {
            require(fixture.rollbackVerified(),
                    "A rejection fixture has no rollback proof");
            require(schemaObjectExists(fixture.file(), STABLE_INDEX)
                            == fixture.beforeGrant().schemaObjectNames()
                                    .contains(STABLE_INDEX),
                    "A rejection fixture changed stable lookup-index presence");
            Set<String> currentNames = grantSchemaObjectNames(fixture.file());
            require(currentNames.equals(fixture.beforeGrant().schemaObjectNames()),
                    "A rejection fixture retained migration residue");
        }
    }

    void requireFourthShapesRejected() {
        Set<String> shapeFailures = Set.of(
                "wrong column name",
                "wrong column type",
                "wrong column nullability",
                "wrong column order",
                "missing column",
                "extra column",
                "wrong primary key",
                "legacy principal collation",
                "legacy scope collation",
                "legacy descending primary key",
                "stable principal collation",
                "stable GroupId collation",
                "stable descending primary key",
                "stable lookup collation",
                "stable descending lookup",
                "altered permission CHECK",
                "extra stable permission CHECK",
                "missing foreign key",
                "unexpected foreign key",
                "missing lookup index",
                "unique lookup index",
                "wrong-order lookup index",
                "residual migration table");
        require(shapeFailures.stream().allMatch(name -> {
                    RejectionFixture fixture = rejectionFixtures.get(name);
                    return fixture != null && fixture.failure() != null
                            && fixture.rollbackVerified();
                }),
                "An unexpected fourth schema shape was guessed or repaired");
    }

    void requireStableOnlyCurrentContracts() throws Exception {
        Path root = projectRoot();
        List<Path> productionJava;
        try (Stream<Path> files = Files.walk(root, 20)) {
            productionJava = files
                    .filter(path -> path.toString().contains("src/main/java"))
                    .filter(path -> path.toString().endsWith(".java"))
                    .toList();
        }
        List<Path> permissionScopeSites = new ArrayList<>();
        for (Path path : productionJava) {
            if (Files.readString(path).contains("permission_scope")) {
                permissionScopeSites.add(path);
            }
        }
        require(permissionScopeSites.size() == 1
                        && permissionScopeSites.getFirst().getFileName().toString()
                                .equals("SqliteCurrentGroupPermissionGrantSchema.java"),
                "permission_scope remains outside the dedicated legacy-source migrator");

        Class<?> rowType = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow");
        require(rowType.isRecord(),
                "The current Group grant fact is not immutable record data");
        List<String> components = Stream.of(rowType.getRecordComponents())
                .map(component -> component.getName() + ":"
                        + component.getType().getSimpleName())
                .toList();
        require(components.equals(List.of(
                        "principalId:String",
                        "groupId:GroupId",
                        "permission:RepositoryPermission")),
                "The current Group grant fact carries a route or wrong identity");
        requireClassAbsent(
                "works.magrathea.git.namespace.catalog.repository.application.GroupPermissionGrantRow");

        Class<?> commandPort = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionCommandRepository");
        Class<?> queryPort = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository");
        require(commandPort.getMethods().length == 1,
                "The dedicated current Group command port has extra behavior");
        for (Method method : queryPort.getMethods()) {
            require(method.getReturnType() == Mono.class,
                    "A Group query lost natural 0..1 cardinality");
            require(Stream.of(method.getParameterTypes())
                            .noneMatch(NamespacePath.class::equals),
                    "A current Group query still accepts a route");
        }

        Constructor<?> constructor = rowType.getConstructor(
                String.class, GroupId.class, RepositoryPermission.class);
        requireConstructorRejected(constructor,
                " ", groupId(ENGINEERING_ID), RepositoryPermission.REPOSITORY_READ);
        requireConstructorRejected(constructor,
                null, groupId(ENGINEERING_ID), RepositoryPermission.REPOSITORY_READ);
        requireConstructorRejected(constructor,
                "alice", null, RepositoryPermission.REPOSITORY_READ);
        requireConstructorRejected(constructor,
                "alice", groupId(ENGINEERING_ID), null);
    }

    void requireBoundedReactiveBoundary() throws Exception {
        Path root = projectRoot();
        List<Path> affected = List.of(
                root.resolve("namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java"),
                root.resolve("namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java"),
                root.resolve("namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java"),
                root.resolve("namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java"),
                root.resolve("namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java"));
        for (Path path : affected) {
            String source = Files.readString(path);
            for (String forbidden : List.of(
                    ".block(", ".blockLast(", ".subscribe(",
                    "Future.get(", ".collectList(")) {
                require(!source.contains(forbidden),
                        "An affected production chain contains forbidden reactive bridging");
            }
        }
        String adapterSource = Files.readString(affected.getFirst());
        require(adapterSource.contains("Schedulers.newBoundedElastic"),
                "SQLite work is not isolated on the existing bounded scheduler");
    }

    void requireNoExcludedCapabilities() throws Exception {
        Set<String> names = grantSchemaObjectNames(databaseFile);
        require(names.equals(Set.of(GRANT_TABLE, STABLE_INDEX)),
                "The slice added a grant history, cache, WAL, outbox, or queue object");
        require(snapshotDatabaseExcludingGroupGrant(databaseFile).schema().stream()
                        .noneMatch(entry -> entry.name().startsWith(
                                "current_group_permission_event")
                                || entry.name().startsWith(
                                        "current_group_permission_outbox")
                                || entry.name().startsWith(
                                        "current_group_permission_wal")
                                || entry.name().startsWith(
                                        "current_group_permission_cache")),
                "The slice introduced an excluded durable mechanism");
    }

    void requireOrderedEvidencePreconditions(DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 4
                        && rows.stream().map(row -> fact(row, "check"))
                                .toList().equals(List.of("1", "2", "3", "4"))
                        && rows.stream().allMatch(row ->
                                !fact(row, "required evidence").isBlank()),
                "The ordered evidence precondition table changed");
        String checkFour = fact(rows.getLast(), "required evidence");
        require(PROMOTED_CHECK_FOUR.equals(checkFour)
                        && !OBSOLETE_WORDING_FOUR.equals(checkFour),
                "The promoted check-four wording changed or regressed");

        Path root = projectRoot();
        try {
            String feature = Files.readString(
                    root.resolve(FEATURE_PATH), StandardCharsets.UTF_8);
            require(promotedRequirementBlockAccepted(feature),
                    "The exact promoted REQ-SQLITE-013 tag, title, or scoped block changed");
            String downgraded = replaceExactlyOnce(
                    feature,
                    PROMOTED_REQUIREMENT_TAG_LINE,
                    PROMOTED_REQUIREMENT_TAG_LINE.replace(
                            "@implemented-and-validated", "@not-implemented"));
            require(!promotedRequirementBlockAccepted(downgraded),
                    "An in-memory REQ-SQLITE-013 status downgrade was accepted");
            String obsoleteWording = replaceExactlyOnce(
                    feature, PROMOTED_CHECK_FOUR, OBSOLETE_WORDING_FOUR);
            require(!promotedRequirementBlockAccepted(obsoleteWording),
                    "The obsolete REQ-SQLITE-013 four-part wording was accepted");

            requirePinnedGitBlob(
                    root,
                    BASELINE_DOCUMENT_COMMIT,
                    BASELINE_PATH,
                    BASELINE_SHA256,
                    "immutable REQ-SQLITE-013 promotion-evidence document");
            requirePinnedFile(
                    root.resolve(TECHNICAL_V3_MANIFEST_PATH),
                    TECHNICAL_V3_MANIFEST_SHA256,
                    "REQ-SQLITE-013 V3 technical manifest");
            requirePinnedFile(
                    root.resolve(COVERAGE_V3_MANIFEST_PATH),
                    COVERAGE_V3_MANIFEST_SHA256,
                    "REQ-SQLITE-013 V3 aggregate coverage manifest");
            requirePinnedFile(
                    root.resolve(RED_V3_RECEIPT_PATH),
                    RED_V3_RECEIPT_SHA256,
                    "REQ-SQLITE-013 V3 RED receipt");
            requirePinnedFile(root.resolve(RED_V3_LOG_PATH), RED_V3_LOG_SHA256,
                    "REQ-SQLITE-013 V3 RED log");
        } catch (IOException failure) {
            throw new AssertionError(
                    "The promoted REQ-SQLITE-013 evidence precondition could not be read",
                    failure);
        }
        evidencePreconditionsValidated = true;
    }

    void requireStoryEvidenceBoundary() {
        require(evidencePreconditionsValidated,
                "The ordered Story BDD evidence preconditions were not validated");
        require(preMigrationGrant != null
                        && replayAfter != null
                        && rejectionFixtures.size() == 29,
                "The scenario lacks its meaningful RED/GREEN evidence boundaries");
    }

    private static boolean promotedRequirementBlockAccepted(String feature) {
        String block = extractRequirementScenarioBlock(feature);
        String promotedHeader = "  " + PROMOTED_REQUIREMENT_TAG_LINE + "\n  "
                + PROMOTED_SCENARIO_TITLE + "\n";
        return block.startsWith(promotedHeader)
                && PROMOTED_SCENARIO_BLOCK_SHA256.equals(
                        sha256(block.getBytes(StandardCharsets.UTF_8)));
    }

    private static String extractRequirementScenarioBlock(String feature) {
        int start = -1;
        int end = feature.length();
        int targetTagLines = 0;
        int cursor = 0;
        while (cursor < feature.length()) {
            int newline = feature.indexOf('\n', cursor);
            int lineEnd = newline < 0 ? feature.length() : newline;
            int nextLine = newline < 0 ? feature.length() : newline + 1;
            String trimmed = feature.substring(cursor, lineEnd).trim();
            List<String> tags = trimmed.isEmpty()
                    ? List.of()
                    : List.of(trimmed.split("\\s+"));
            if (isRequirementTagLine(tags)) {
                if (tags.contains(REQUIREMENT_TAG)) {
                    targetTagLines++;
                    if (start < 0) {
                        start = cursor;
                    }
                } else if (start >= 0 && end == feature.length()) {
                    end = cursor;
                }
            }
            cursor = nextLine;
        }
        require(targetTagLines == 1,
                "The canonical feature must contain exactly one REQ-SQLITE-013 tag line");
        return feature.substring(start, end);
    }

    private static boolean isRequirementTagLine(List<String> tags) {
        return !tags.isEmpty()
                && tags.stream().allMatch(tag -> tag.startsWith("@"))
                && tags.stream().anyMatch(tag -> tag.startsWith("@REQ-"));
    }

    private static String replaceExactlyOnce(
            String source, String expected, String replacement) {
        int first = source.indexOf(expected);
        require(first >= 0
                        && source.indexOf(expected, first + expected.length()) < 0,
                "The in-memory promotion probe source was absent or ambiguous");
        return source.substring(0, first)
                + replacement
                + source.substring(first + expected.length());
    }

    private static void requirePinnedFile(
            Path path, String expectedSha256, String subject) throws IOException {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                        && expectedSha256.equals(sha256(Files.readAllBytes(path))),
                "The pinned " + subject + " changed");
    }

    private static void requirePinnedGitBlob(
            Path root,
            String documentCommit,
            String documentPath,
            String expectedSha256,
            String subject)
            throws IOException {
        byte[] blob = gitBlob(root, documentCommit, documentPath);
        require(expectedSha256.equals(sha256(blob)), "The pinned " + subject + " changed");
    }

    private static byte[] gitBlob(Path root, String documentCommit, String documentPath)
            throws IOException {
        try {
            Process process = new ProcessBuilder(
                            "git", "show", documentCommit + ":" + documentPath)
                    .directory(root.toFile())
                    .redirectErrorStream(true)
                    .start();
            byte[] blob = process.getInputStream().readAllBytes();
            int exit = process.waitFor();
            require(exit == 0 && blob.length > 0,
                    "The promotion-evidence document is not readable from git");
            return blob;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException(
                    "Interrupted while reading the promotion-evidence document",
                    interrupted);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError("SHA-256 is unavailable", impossible);
        }
    }

    private GroupId invokeNearestQuery(
            String principalId,
            GroupId targetGroupId,
            RepositoryPermission permission) throws Exception {
        Class<?> queryPort = Class.forName(
                "works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository");
        Method query = queryPort.getMethod(
                "findNearestCurrentGroupPermission",
                String.class,
                GroupId.class,
                RepositoryPermission.class);
        return (GroupId) ((Mono<?>) query.invoke(
                adapter, principalId, targetGroupId, permission)).block();
    }

    private void mutateRejectionFixture(Path file, String name) throws Exception {
        switch (name) {
            case "unmapped route" -> {
                execute(file, """
                        INSERT INTO namespace_group(path, parent_path)
                        VALUES ('engineering/research', 'engineering')
                        """);
                execute(file, """
                        INSERT INTO current_group_permission_grant(
                            principal_id, permission_scope, permission)
                        VALUES ('research-reader', 'engineering/research',
                                'REPOSITORY_READ')
                        """);
            }
            case "case mismatch" -> {
                execute(file, """
                        INSERT INTO namespace_group(path, parent_path)
                        VALUES ('Engineering', NULL)
                        """);
                execute(file, """
                        INSERT INTO current_group_permission_grant(
                            principal_id, permission_scope, permission)
                        VALUES ('case-reader', 'Engineering', 'REPOSITORY_READ')
                        """);
            }
            case "normalization mismatch" -> {
                execute(file, """
                        INSERT INTO namespace_group(path, parent_path)
                        VALUES ('engineering/platform/', 'engineering/platform')
                        """);
                execute(file, """
                        INSERT INTO current_group_permission_grant(
                            principal_id, permission_scope, permission)
                        VALUES ('normalization-reader',
                                'engineering/platform/', 'REPOSITORY_READ')
                        """);
            }
            case "ambiguous route" -> execute(file, """
                    INSERT INTO namespace_group_catalog(
                        group_id, slug, scope, parent_group_id, canonical_route)
                    VALUES (
                        'f3e4d5c6-b7a8-49c0-8d1e-2f3a4b5c6d7e',
                        'platform-duplicate',
                        'e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6',
                        'e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6',
                        'engineering/platform')
                    """);
            case "wrong column name" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        group_path TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, group_path, permission)
                    )
                    """, """
                    INSERT INTO current_group_permission_grant(
                        principal_id, group_path, permission) VALUES (?, ?, ?)
                    """, InsertMode.STANDARD);
            case "wrong column type" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope BLOB NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "wrong column nullability" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "wrong column order" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, """
                    INSERT INTO current_group_permission_grant(
                        principal_id, permission, permission_scope) VALUES (?, ?, ?)
                    """, InsertMode.WRONG_ORDER);
            case "missing column" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        PRIMARY KEY (principal_id, permission_scope)
                    )
                    """, """
                    INSERT INTO current_group_permission_grant(
                        principal_id, permission_scope) VALUES (?, ?)
                    """, InsertMode.MISSING_PERMISSION);
            case "extra column" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        migrated_at TEXT NOT NULL,
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, """
                    INSERT INTO current_group_permission_grant(
                        principal_id, permission_scope, permission, migrated_at)
                    VALUES (?, ?, ?, 'fixture')
                    """, InsertMode.STANDARD);
            case "wrong primary key" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (permission_scope, principal_id, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "legacy principal collation" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT COLLATE NOCASE NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "legacy scope collation" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT COLLATE RTRIM NOT NULL
                            REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "legacy descending primary key" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id DESC, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "stable principal collation" -> rebuildStableShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT COLLATE NOCASE NOT NULL,
                        group_id TEXT NOT NULL,
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, group_id, permission)
                    )
                    """, CREATE_STABLE_INDEX);
            case "stable GroupId collation" -> rebuildStableShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        group_id TEXT COLLATE RTRIM NOT NULL,
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, group_id, permission)
                    )
                    """, CREATE_STABLE_INDEX);
            case "stable descending primary key" -> rebuildStableShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        group_id TEXT NOT NULL,
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id DESC, group_id, permission)
                    )
                    """, CREATE_STABLE_INDEX);
            case "stable lookup collation" -> rebuildStableShape(
                    file,
                    CREATE_STABLE_TABLE,
                    """
                    CREATE INDEX current_group_permission_group_lookup
                    ON current_group_permission_grant(
                        group_id COLLATE NOCASE, permission, principal_id)
                    """);
            case "stable descending lookup" -> rebuildStableShape(
                    file,
                    CREATE_STABLE_TABLE,
                    """
                    CREATE INDEX current_group_permission_group_lookup
                    ON current_group_permission_grant(
                        group_id DESC, permission, principal_id)
                    """);
            case "altered permission CHECK" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ',
                            'REPOSITORY_PUSH')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "extra stable permission CHECK" -> {
                rebuildEmptyStableShape(file, CREATE_RESTRICTIVE_STABLE_TABLE);
                requireColumns(file, expectedStableColumns());
                requireNoForeignKeys(file);
                requireExactExplicitIndex(file, STABLE_INDEX,
                        List.of("group_id", "permission", "principal_id"), false);
                requireExactIndexMetadata(
                        file,
                        STABLE_INDEX,
                        List.of("principal_id", "group_id", "permission"),
                        List.of("group_id", "permission", "principal_id"));
                require(readStableGrants(file).isEmpty(),
                        "The restrictive stable fixture is not empty");
                requireDatabaseIntegrity(file);
                PermissionAdmission admission = behaviorallyProbePermissions(file);
                require(admission.equals(new PermissionAdmission(true, false)),
                        "The restrictive fixture did not admit READ and reject CREATE");
            }
            case "missing foreign key" -> rebuildLegacyShape(file, """
                    CREATE TABLE current_group_permission_grant (
                        principal_id TEXT NOT NULL,
                        permission_scope TEXT NOT NULL,
                        permission TEXT NOT NULL CHECK (permission IN (
                            'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                        PRIMARY KEY (principal_id, permission_scope, permission)
                    )
                    """, standardInsert(), InsertMode.STANDARD);
            case "unexpected foreign key" -> {
                try (Connection connection = open(file)) {
                    connection.setAutoCommit(false);
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, NULL)")) {
                        for (String principal : legacyGrants.stream()
                                .map(LegacyGrant::principalId).distinct().toList()) {
                            insert.setString(1, principal);
                            insert.executeUpdate();
                        }
                        connection.commit();
                    } catch (SQLException | RuntimeException failure) {
                        rollback(connection, failure);
                        throw failure;
                    }
                }
                rebuildLegacyShape(file, """
                        CREATE TABLE current_group_permission_grant (
                            principal_id TEXT NOT NULL REFERENCES namespace_group(path),
                            permission_scope TEXT NOT NULL REFERENCES namespace_group(path),
                            permission TEXT NOT NULL CHECK (permission IN (
                                'REPOSITORY_CREATE', 'REPOSITORY_READ')),
                            PRIMARY KEY (principal_id, permission_scope, permission)
                        )
                        """, standardInsert(), InsertMode.STANDARD);
            }
            case "missing lookup index" -> execute(file,
                    "DROP INDEX current_group_permission_scope_lookup");
            case "unique lookup index" -> {
                execute(file, "DROP INDEX current_group_permission_scope_lookup");
                execute(file, """
                        CREATE UNIQUE INDEX current_group_permission_scope_lookup
                        ON current_group_permission_grant(
                            permission_scope, permission, principal_id)
                        """);
            }
            case "wrong-order lookup index" -> {
                execute(file, "DROP INDEX current_group_permission_scope_lookup");
                execute(file, """
                        CREATE INDEX current_group_permission_scope_lookup
                        ON current_group_permission_grant(
                            permission, permission_scope, principal_id)
                        """);
            }
            case "residual migration table" -> execute(file, """
                    CREATE TABLE current_group_permission_grant_migration (
                        principal_id TEXT NOT NULL,
                        group_id TEXT NOT NULL,
                        permission TEXT NOT NULL
                    )
                    """);
            case "source foreign-key failure" -> {
                try (Connection connection = DriverManager.getConnection(jdbcUrl(file));
                        Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = OFF");
                    statement.executeUpdate("""
                            DELETE FROM namespace_group
                            WHERE path = 'engineering/platform/security'
                            """);
                    statement.execute("PRAGMA foreign_keys = ON");
                }
            }
            case "source integrity failure" -> {
                try (Connection connection = open(file);
                        Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA ignore_check_constraints = ON");
                    statement.executeUpdate("""
                            INSERT INTO current_group_permission_grant(
                                principal_id, permission_scope, permission)
                            VALUES ('integrity-probe', 'engineering',
                                    'REPOSITORY_PUSH')
                            """);
                    statement.execute("PRAGMA ignore_check_constraints = OFF");
                }
            }
            default -> throw new AssertionError(
                    "Unknown rejection fixture: " + name);
        }
        requireDeclaredIndexMetadataMutation(file, name);
    }

    private void rebuildLegacyShape(
            Path file, String ddl, String insertSql, InsertMode mode)
            throws Exception {
        List<LegacyGrant> grants = readLegacyGrants(file);
        try (Connection connection = open(file)) {
            connection.setAutoCommit(false);
            try {
                execute(connection, "DROP INDEX IF EXISTS " + LEGACY_INDEX);
                execute(connection, "DROP TABLE " + GRANT_TABLE);
                execute(connection, ddl);
                try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                    for (LegacyGrant grant : grants) {
                        switch (mode) {
                            case STANDARD -> {
                                insert.setString(1, grant.principalId());
                                insert.setString(2, grant.permissionScope());
                                insert.setString(3, grant.permission());
                            }
                            case WRONG_ORDER -> {
                                insert.setString(1, grant.principalId());
                                insert.setString(2, grant.permission());
                                insert.setString(3, grant.permissionScope());
                            }
                            case MISSING_PERMISSION -> {
                                insert.setString(1, grant.principalId());
                                insert.setString(2, grant.permissionScope());
                            }
                        }
                        insert.executeUpdate();
                    }
                }
                if (ddl.contains("group_path TEXT")) {
                    execute(connection, """
                            CREATE INDEX current_group_permission_scope_lookup
                            ON current_group_permission_grant(
                                group_path, permission, principal_id)
                            """);
                } else if (!ddl.contains("permission TEXT")) {
                    execute(connection, """
                            CREATE INDEX current_group_permission_scope_lookup
                            ON current_group_permission_grant(
                                permission_scope, principal_id)
                            """);
                } else {
                    execute(connection, CREATE_LEGACY_INDEX);
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    private void rebuildStableShape(
            Path file, String tableDdl, String indexDdl) throws Exception {
        try (Connection connection = open(file)) {
            connection.setAutoCommit(false);
            try {
                execute(connection, "DROP INDEX IF EXISTS " + LEGACY_INDEX);
                execute(connection, "DROP INDEX IF EXISTS " + STABLE_INDEX);
                execute(connection, "DROP TABLE " + GRANT_TABLE);
                execute(connection, tableDdl);
                try (PreparedStatement insert = connection.prepareStatement("""
                        INSERT INTO current_group_permission_grant(
                            principal_id, group_id, permission)
                        VALUES (?, ?, ?)
                        """)) {
                    for (StableGrant grant : expectedMigratedGrants) {
                        insert.setString(1, grant.principalId());
                        insert.setString(2, grant.groupId());
                        insert.setString(3, grant.permission());
                        require(insert.executeUpdate() == 1,
                                "A stable malformed-shape grant was not inserted");
                    }
                }
                execute(connection, indexDdl);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    private static void rebuildEmptyStableShape(Path file, String tableDdl)
            throws Exception {
        try (Connection connection = open(file)) {
            connection.setAutoCommit(false);
            try {
                execute(connection, "DROP INDEX IF EXISTS " + LEGACY_INDEX);
                execute(connection, "DROP INDEX IF EXISTS " + STABLE_INDEX);
                execute(connection, "DROP TABLE " + GRANT_TABLE);
                execute(connection, tableDdl);
                execute(connection, CREATE_STABLE_INDEX);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    private static PermissionAdmission behaviorallyProbePermissions(Path file)
            throws Exception {
        require(Set.of(
                        canonicalUuid(READ_PROBE_PRINCIPAL_ID),
                        canonicalUuid(READ_PROBE_GROUP_ID),
                        canonicalUuid(CREATE_PROBE_PRINCIPAL_ID),
                        canonicalUuid(CREATE_PROBE_GROUP_ID))
                        .size() == 4,
                "The permission admission oracle requires distinct valid IDs");
        GrantSnapshot before = snapshotGrant(file);
        boolean readAccepted;
        boolean createAccepted;
        try (Connection connection = open(file)) {
            connection.setAutoCommit(false);
            try {
                readAccepted = permissionInsertAccepted(
                        connection,
                        READ_PROBE_PRINCIPAL_ID,
                        READ_PROBE_GROUP_ID,
                        "REPOSITORY_READ");
                createAccepted = permissionInsertAccepted(
                        connection,
                        CREATE_PROBE_PRINCIPAL_ID,
                        CREATE_PROBE_GROUP_ID,
                        "REPOSITORY_CREATE");
            } finally {
                connection.rollback();
            }
        }
        require(snapshotGrant(file).equals(before),
                "The rolled-back permission admission oracle changed SQLite state");
        return new PermissionAdmission(readAccepted, createAccepted);
    }

    private static boolean permissionInsertAccepted(
            Connection connection,
            String principalId,
            String groupId,
            String permission) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO current_group_permission_grant(
                    principal_id, group_id, permission)
                VALUES (?, ?, ?)
                """)) {
            insert.setString(1, principalId);
            insert.setString(2, groupId);
            insert.setString(3, permission);
            return insert.executeUpdate() == 1;
        } catch (SQLException failure) {
            if ((failure.getErrorCode() & 0xff) == 19) {
                return false;
            }
            throw failure;
        }
    }

    private static String standardInsert() {
        return """
                INSERT INTO current_group_permission_grant(
                    principal_id, permission_scope, permission) VALUES (?, ?, ?)
                """;
    }

    private static void resetToLegacyGrantSchema(Path file) throws Exception {
        try (Connection connection = open(file)) {
            connection.setAutoCommit(false);
            try {
                execute(connection, "DROP INDEX IF EXISTS " + STABLE_INDEX);
                execute(connection, "DROP INDEX IF EXISTS " + LEGACY_INDEX);
                execute(connection, "DROP TABLE IF EXISTS " + MIGRATION_TABLE);
                execute(connection, "DROP TABLE " + GRANT_TABLE);
                execute(connection, CREATE_LEGACY_TABLE);
                execute(connection, CREATE_LEGACY_INDEX);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        }
    }

    private static SqliteNamespaceCatalogAdapter adapter(Path file) {
        return new SqliteNamespaceCatalogAdapter(
                jdbcUrl(file), DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
    }

    private static Connection open(Path file) throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl(file));
        boolean enabled = false;
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            enabled = result.next() && result.getInt(1) == 1 && !result.next();
        } finally {
            if (!enabled) {
                connection.close();
            }
        }
        require(enabled, "The real SQLite connection did not enable foreign keys");
        return connection;
    }

    private static String jdbcUrl(Path file) {
        return "jdbc:sqlite:" + file.toAbsolutePath() + "?foreign_keys=on";
    }

    private static void execute(Path file, String sql) throws SQLException {
        try (Connection connection = open(file)) {
            execute(connection, sql);
        }
    }

    private static void execute(Connection connection, String sql)
            throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static void requireColumns(Path file, List<ColumnShape> expected)
            throws SQLException {
        require(readColumns(file).equals(expected),
                "The current Group grant columns differ from the exact shape");
    }

    private static List<ColumnShape> readColumns(Path file) throws SQLException {
        List<ColumnShape> columns = new ArrayList<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA table_xinfo('current_group_permission_grant')")) {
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

    private static List<ColumnShape> expectedLegacyColumns() {
        return List.of(
                new ColumnShape(0, "principal_id", "TEXT", 1, null, 1, 0),
                new ColumnShape(1, "permission_scope", "TEXT", 1, null, 2, 0),
                new ColumnShape(2, "permission", "TEXT", 1, null, 3, 0));
    }

    private static List<ColumnShape> expectedStableColumns() {
        return List.of(
                new ColumnShape(0, "principal_id", "TEXT", 1, null, 1, 0),
                new ColumnShape(1, "group_id", "TEXT", 1, null, 2, 0),
                new ColumnShape(2, "permission", "TEXT", 1, null, 3, 0));
    }

    private static void requireExpectedColumns(
            DataTable table, List<ExpectedColumn> expected) {
        List<ExpectedColumn> actual = table.asMaps(String.class, String.class)
                .stream()
                .map(row -> new ExpectedColumn(
                        Integer.parseInt(fact(row, "ordinal")),
                        fact(row, "column name"),
                        fact(row, "declared type"),
                        fact(row, "nullability"),
                        Integer.parseInt(fact(row, "primary-key ordinal"))))
                .toList();
        require(actual.equals(expected),
                "The scenario supplied a different ordered column contract");
    }

    private static List<ForeignKeyShape> readForeignKeys(Path file)
            throws SQLException {
        List<ForeignKeyShape> foreignKeys = new ArrayList<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA foreign_key_list('current_group_permission_grant')")) {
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
        foreignKeys.sort(Comparator.comparingInt(ForeignKeyShape::id)
                .thenComparingInt(ForeignKeyShape::sequence));
        return List.copyOf(foreignKeys);
    }

    private static void requireNoForeignKeys(Path file) throws SQLException {
        require(readForeignKeys(file).isEmpty(),
                "The stable Group-grant table has a foreign key");
    }

    private static void requireExactPermissionCheck(Path file)
            throws SQLException {
        String normalized = tableSql(file, GRANT_TABLE)
                .toUpperCase(Locale.ROOT)
                .replaceAll("\\s+", "");
        require(normalized.contains(
                        "CHECK(PERMISSIONIN('REPOSITORY_CREATE','REPOSITORY_READ'))")
                        && occurrences(normalized, "'REPOSITORY_CREATE'") == 1
                        && occurrences(normalized, "'REPOSITORY_READ'") == 1
                        && !normalized.contains("'REPOSITORY_PUSH'"),
                "The Group grant permission CHECK is not exactly CREATE/READ");
    }

    private static void requireExactExplicitIndex(
            Path file,
            String expectedName,
            List<String> expectedColumns,
            boolean expectedUnique) throws SQLException {
        List<IndexShape> explicit = readIndexes(file).stream()
                .filter(index -> "c".equals(index.origin()))
                .toList();
        require(explicit.size() == 1,
                "The Group grant table does not have exactly one explicit index");
        IndexShape index = explicit.getFirst();
        require(expectedName.equals(index.name())
                        && index.unique() == expectedUnique
                        && index.partial() == 0
                        && expectedColumns.equals(index.columns()),
                "The Group grant lookup index differs in name, uniqueness, or order");
    }

    private static void requireExactIndexMetadata(
            Path file,
            String lookupName,
            List<String> primaryKeyColumns,
            List<String> lookupColumns) throws SQLException {
        requireIndexTermMetadata(
                file,
                lookupName,
                binaryAscendingTerms(primaryKeyColumns),
                binaryAscendingTerms(lookupColumns));
    }

    private static void requireDeclaredIndexMetadataMutation(
            Path file, String fixtureName) throws SQLException {
        boolean legacy = fixtureName.startsWith("legacy ");
        boolean stable = fixtureName.startsWith("stable ");
        if (!legacy && !stable) {
            return;
        }

        List<String> primaryColumns = legacy
                ? List.of("principal_id", "permission_scope", "permission")
                : List.of("principal_id", "group_id", "permission");
        List<String> lookupColumns = legacy
                ? List.of("permission_scope", "permission", "principal_id")
                : List.of("group_id", "permission", "principal_id");
        String lookupName = legacy ? LEGACY_INDEX : STABLE_INDEX;
        if (legacy) {
            requireColumns(file, expectedLegacyColumns());
            require(readForeignKeys(file).equals(List.of(new ForeignKeyShape(
                            0, 0, "namespace_group", "permission_scope", "path",
                            "NO ACTION", "NO ACTION", "NONE"))),
                    "A malformed legacy metadata fixture changed its foreign key");
        } else {
            requireColumns(file, expectedStableColumns());
            requireNoForeignKeys(file);
        }
        requireExactPermissionCheck(file);
        requireExactExplicitIndex(file, lookupName, lookupColumns, false);

        List<IndexTermShape> primaryTerms = binaryAscendingTerms(primaryColumns);
        List<IndexTermShape> lookupTerms = binaryAscendingTerms(lookupColumns);
        switch (fixtureName) {
            case "legacy principal collation", "stable principal collation" -> {
                primaryTerms = withCollation(
                        primaryTerms, "principal_id", "NOCASE");
                lookupTerms = withCollation(
                        lookupTerms, "principal_id", "NOCASE");
            }
            case "legacy scope collation" -> {
                primaryTerms = withCollation(
                        primaryTerms, "permission_scope", "RTRIM");
                lookupTerms = withCollation(
                        lookupTerms, "permission_scope", "RTRIM");
            }
            case "stable GroupId collation" -> {
                primaryTerms = withCollation(
                        primaryTerms, "group_id", "RTRIM");
                lookupTerms = withCollation(
                        lookupTerms, "group_id", "RTRIM");
            }
            case "legacy descending primary key",
                    "stable descending primary key" -> primaryTerms =
                            withDescending(primaryTerms, "principal_id");
            case "stable lookup collation" -> lookupTerms =
                    withCollation(lookupTerms, "group_id", "NOCASE");
            case "stable descending lookup" -> lookupTerms =
                    withDescending(lookupTerms, "group_id");
            default -> throw new AssertionError(
                    "Missing index-metadata fixture oracle: " + fixtureName);
        }
        requireIndexTermMetadata(
                file, lookupName, primaryTerms, lookupTerms);
    }

    private static void requireIndexTermMetadata(
            Path file,
            String lookupName,
            List<IndexTermShape> expectedPrimaryTerms,
            List<IndexTermShape> expectedLookupTerms) throws SQLException {
        List<IndexShape> indexes = readIndexes(file);
        List<IndexShape> primary = indexes.stream()
                .filter(index -> "pk".equals(index.origin()))
                .toList();
        List<IndexShape> explicit = indexes.stream()
                .filter(index -> "c".equals(index.origin()))
                .toList();
        require(indexes.size() == 2
                        && primary.size() == 1
                        && explicit.size() == 1,
                "SQLite did not report exactly one primary and one lookup index");
        require(primary.getFirst().unique()
                        && primary.getFirst().partial() == 0
                        && primary.getFirst().terms()
                                .equals(expectedPrimaryTerms),
                "SQLite primary-key index_xinfo differs from the exact oracle");
        IndexShape lookup = explicit.getFirst();
        require(lookupName.equals(lookup.name())
                        && !lookup.unique()
                        && lookup.partial() == 0
                        && lookup.terms().equals(expectedLookupTerms),
                "SQLite lookup-index index_xinfo differs from the exact oracle");
    }

    private static List<IndexTermShape> binaryAscendingTerms(
            List<String> columns) {
        List<IndexTermShape> terms = new ArrayList<>();
        for (int sequence = 0; sequence < columns.size(); sequence++) {
            String column = columns.get(sequence);
            terms.add(new IndexTermShape(
                    sequence,
                    columnOrdinal(column),
                    column,
                    0,
                    "BINARY",
                    1));
        }
        terms.add(new IndexTermShape(
                columns.size(), -1, null, 0, "BINARY", 0));
        return List.copyOf(terms);
    }

    private static List<IndexTermShape> withCollation(
            List<IndexTermShape> source,
            String column,
            String collation) {
        List<IndexTermShape> changed = new ArrayList<>();
        boolean found = false;
        for (IndexTermShape term : source) {
            if (term.key() == 1 && column.equals(term.columnName())) {
                changed.add(new IndexTermShape(
                        term.sequence(),
                        term.columnId(),
                        term.columnName(),
                        term.descending(),
                        collation,
                        term.key()));
                found = true;
            } else {
                changed.add(term);
            }
        }
        require(found, "The collation oracle named an absent index key");
        return List.copyOf(changed);
    }

    private static List<IndexTermShape> withDescending(
            List<IndexTermShape> source, String column) {
        List<IndexTermShape> changed = new ArrayList<>();
        boolean found = false;
        for (IndexTermShape term : source) {
            if (term.key() == 1 && column.equals(term.columnName())) {
                changed.add(new IndexTermShape(
                        term.sequence(),
                        term.columnId(),
                        term.columnName(),
                        1,
                        term.collation(),
                        term.key()));
                found = true;
            } else {
                changed.add(term);
            }
        }
        require(found, "The descending-order oracle named an absent index key");
        return List.copyOf(changed);
    }

    private static int columnOrdinal(String column) {
        return switch (column) {
            case "principal_id" -> 0;
            case "permission_scope", "group_id" -> 1;
            case "permission" -> 2;
            default -> throw new AssertionError(
                    "Unknown current Group-grant index column: " + column);
        };
    }

    private static List<IndexShape> readIndexes(Path file) throws SQLException {
        List<IndexShape> indexes = new ArrayList<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_list('current_group_permission_grant')")) {
            while (results.next()) {
                String name = results.getString("name");
                indexes.add(new IndexShape(
                        results.getInt("seq"),
                        name,
                        results.getInt("unique") == 1,
                        results.getString("origin"),
                        results.getInt("partial"),
                        readIndexColumns(connection, name),
                        readIndexTerms(connection, name),
                        schemaSql(connection, "index", name)));
            }
        }
        indexes.sort(Comparator.comparing(IndexShape::name));
        return List.copyOf(indexes);
    }

    private static List<String> readIndexColumns(
            Connection connection, String indexName) throws SQLException {
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(
                        "PRAGMA index_info('" + indexName.replace("'", "''") + "')")) {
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
                                + indexName.replace("'", "''") + "')")) {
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

    private static String tableSql(Path file, String table) throws SQLException {
        try (Connection connection = open(file)) {
            String sql = schemaSql(connection, "table", table);
            require(sql != null, "A required SQLite table definition is absent");
            return sql;
        }
    }

    private static String schemaSql(
            Connection connection, String type, String name) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT sql FROM sqlite_schema WHERE type = ? AND name = ?
                """)) {
            query.setString(1, type);
            query.setString(2, name);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                String sql = result.getString(1);
                require(!result.next(), "SQLite returned a duplicate schema object");
                return sql;
            }
        }
    }

    private static boolean tableExists(Path file, String table)
            throws SQLException {
        return schemaObjectExists(file, table);
    }

    private static boolean schemaObjectExists(Path file, String name)
            throws SQLException {
        try (Connection connection = open(file);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT COUNT(*) FROM sqlite_schema WHERE name = ?
                        """)) {
            query.setString(1, name);
            try (ResultSet result = query.executeQuery()) {
                return result.next() && result.getInt(1) == 1 && !result.next();
            }
        }
    }

    private static Set<String> grantSchemaObjectNames(Path file)
            throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        try (Connection connection = open(file);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE name = 'current_group_permission_grant'
                           OR name LIKE 'current_group_permission%'
                        ORDER BY name
                        """)) {
            try (ResultSet results = query.executeQuery()) {
                while (results.next()) {
                    String name = results.getString(1);
                    if (!name.startsWith("sqlite_autoindex_")) {
                        names.add(name);
                    }
                }
            }
        }
        return Set.copyOf(names);
    }

    private static List<LegacyGrant> readLegacyGrants(Path file)
            throws SQLException {
        List<LegacyGrant> grants = new ArrayList<>();
        try (Connection connection = open(file);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT principal_id, permission_scope, permission
                        FROM current_group_permission_grant
                        ORDER BY principal_id COLLATE BINARY,
                                 permission_scope COLLATE BINARY,
                                 permission COLLATE BINARY
                        """)) {
            try (ResultSet results = query.executeQuery()) {
                while (results.next()) {
                    grants.add(new LegacyGrant(
                            results.getString(1),
                            results.getString(2),
                            results.getString(3)));
                }
            }
        }
        return List.copyOf(grants);
    }

    private static List<StableGrant> readStableGrants(Path file)
            throws SQLException {
        List<StableGrant> grants = new ArrayList<>();
        try (Connection connection = open(file);
                PreparedStatement query = connection.prepareStatement("""
                        SELECT principal_id, group_id, permission
                        FROM current_group_permission_grant
                        ORDER BY principal_id COLLATE BINARY,
                                 group_id COLLATE BINARY,
                                 permission COLLATE BINARY
                        """)) {
            try (ResultSet results = query.executeQuery()) {
                while (results.next()) {
                    grants.add(new StableGrant(
                            results.getString(1),
                            results.getString(2),
                            results.getString(3)));
                }
            }
        }
        return List.copyOf(grants);
    }

    private static List<LegacyGroup> readLegacyGroups(Path file)
            throws SQLException {
        List<LegacyGroup> groups = new ArrayList<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT path, parent_path FROM namespace_group
                        ORDER BY path COLLATE BINARY
                        """)) {
            while (results.next()) {
                groups.add(new LegacyGroup(
                        results.getString(1), results.getString(2)));
            }
        }
        return List.copyOf(groups);
    }

    private static List<StableGroup> readStableGroups(Path file)
            throws SQLException {
        List<StableGroup> groups = new ArrayList<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT group_id, slug, scope, parent_group_id,
                               canonical_route
                        FROM namespace_group_catalog
                        ORDER BY group_id COLLATE BINARY
                        """)) {
            while (results.next()) {
                groups.add(new StableGroup(
                        results.getString(1),
                        results.getString(2),
                        results.getString(3),
                        results.getString(4),
                        results.getString(5)));
            }
        }
        return List.copyOf(groups);
    }

    private static void requireForeignKeysEnabled(Path file)
            throws SQLException {
        try (Connection connection = open(file)) {
            require(pragmaInt(connection, "foreign_keys") == 1,
                    "SQLite foreign_keys is not enabled");
        }
    }

    private static int pragmaInt(Connection connection, String pragma)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA " + pragma)) {
            require(result.next(), "SQLite PRAGMA returned no row");
            int value = result.getInt(1);
            require(!result.next(), "SQLite PRAGMA returned extra rows");
            return value;
        }
    }

    private static void requireDatabaseIntegrity(Path file) throws SQLException {
        try (Connection connection = open(file);
                Statement statement = connection.createStatement()) {
            try (ResultSet failures = statement.executeQuery(
                    "PRAGMA foreign_key_check")) {
                require(!failures.next(),
                        "SQLite foreign_key_check found a violation");
            }
            try (ResultSet integrity = statement.executeQuery(
                    "PRAGMA integrity_check")) {
                require(integrity.next()
                                && "ok".equalsIgnoreCase(integrity.getString(1))
                                && !integrity.next(),
                        "SQLite integrity_check did not return exactly ok");
            }
        }
    }

    private static long count(Path file, String sql, String... parameters)
            throws SQLException {
        try (Connection connection = open(file);
                PreparedStatement query = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                query.setString(index + 1, parameters[index]);
            }
            try (ResultSet result = query.executeQuery()) {
                require(result.next(), "A SQLite count query returned no row");
                long count = result.getLong(1);
                require(!result.next(), "A SQLite count query returned extra rows");
                return count;
            }
        }
    }

    private static GrantSnapshot snapshotGrant(Path file) throws SQLException {
        return new GrantSnapshot(
                tableSql(file, GRANT_TABLE),
                readColumns(file),
                readForeignKeys(file),
                readIndexes(file),
                readGenericRows(file, GRANT_TABLE),
                grantSchemaObjectNames(file));
    }

    private static DatabaseSnapshot snapshotDatabaseExcludingGroupGrant(Path file)
            throws SQLException {
        List<SchemaEntry> schema = new ArrayList<>();
        Map<String, List<List<Cell>>> rows = new LinkedHashMap<>();
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("""
                        SELECT type, name, tbl_name, sql
                        FROM sqlite_schema
                        WHERE name NOT LIKE 'sqlite_%'
                          AND name <> 'current_group_permission_grant'
                          AND tbl_name <> 'current_group_permission_grant'
                          AND name NOT LIKE 'current_group_permission_grant%'
                          AND name NOT LIKE 'current_group_permission_%lookup'
                        ORDER BY type, name
                        """)) {
            while (results.next()) {
                schema.add(new SchemaEntry(
                        results.getString(1),
                        results.getString(2),
                        results.getString(3),
                        results.getString(4)));
            }
        }
        for (SchemaEntry entry : schema) {
            if ("table".equals(entry.type())) {
                rows.put(entry.name(), readGenericRows(file, entry.name()));
            }
        }
        return new DatabaseSnapshot(List.copyOf(schema), Map.copyOf(rows));
    }

    private static List<List<Cell>> readGenericRows(Path file, String table)
            throws SQLException {
        List<List<Cell>> rows = new ArrayList<>();
        String quoted = "\"" + table.replace("\"", "\"\"") + "\"";
        try (Connection connection = open(file);
                Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery("SELECT * FROM " + quoted)) {
            ResultSetMetaData metadata = results.getMetaData();
            while (results.next()) {
                List<Cell> cells = new ArrayList<>();
                for (int column = 1; column <= metadata.getColumnCount(); column++) {
                    Object value = results.getObject(column);
                    if (value == null) {
                        cells.add(new Cell("NULL", ""));
                    } else if (value instanceof byte[] bytes) {
                        cells.add(new Cell("BLOB",
                                Base64.getEncoder().encodeToString(bytes)));
                    } else {
                        cells.add(new Cell(
                                value.getClass().getName(), value.toString()));
                    }
                }
                rows.add(List.copyOf(cells));
            }
        }
        rows.sort(Comparator.comparing(Object::toString));
        return List.copyOf(rows);
    }

    private static String hashTree(Path root) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .sorted().toList()) {
                digest.update(root.relativize(file).toString()
                        .getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(Files.readAllBytes(file));
                digest.update((byte) 0xff);
            }
        }
        return java.util.HexFormat.of().formatHex(digest.digest());
    }

    private static List<StableGrant> stableGrants(DataTable table) {
        List<StableGrant> grants = table.asMaps(String.class, String.class).stream()
                .map(row -> new StableGrant(
                        fact(row, "principal_id"),
                        canonicalUuid(fact(row, "group_id")),
                        requireGroupPermission(fact(row, "permission"))))
                .toList();
        return sortedStable(grants);
    }

    private static List<StableGrant> stableGrantsWithGroupIdHeader(DataTable table) {
        List<StableGrant> grants = table.asMaps(String.class, String.class).stream()
                .map(row -> new StableGrant(
                        fact(row, "principal_id"),
                        canonicalUuid(fact(row, "GroupId")),
                        requireGroupPermission(fact(row, "permission"))))
                .toList();
        return sortedStable(grants);
    }

    private static StableGrant stableGrantFromRow(Object row) throws Exception {
        Method principal = row.getClass().getMethod("principalId");
        Method group = row.getClass().getMethod("groupId");
        Method permission = row.getClass().getMethod("permission");
        return new StableGrant(
                (String) principal.invoke(row),
                ((GroupId) group.invoke(row)).value().toString(),
                permission.invoke(row).toString());
    }

    private static List<LegacyGrant> sortedLegacy(List<LegacyGrant> grants) {
        return grants.stream().sorted().toList();
    }

    private static List<StableGrant> sortedStable(List<StableGrant> grants) {
        return grants.stream().sorted().toList();
    }

    private static String requireGroupPermission(String permission) {
        RepositoryPermission parsed = RepositoryPermission.valueOf(permission);
        require(parsed == RepositoryPermission.REPOSITORY_CREATE
                        || parsed == RepositoryPermission.REPOSITORY_READ,
                "A Group grant used a permission outside CREATE/READ");
        return parsed.name();
    }

    private static GroupId groupId(String value) {
        return GroupId.of(UUID.fromString(canonicalUuid(value)));
    }

    private static String canonicalUuid(String value) {
        String canonical = UUID.fromString(value).toString();
        require(canonical.equals(value), "A fixture UUID is not canonical lowercase text");
        return canonical;
    }

    private static String fact(Map<String, String> row, String name) {
        String value = row.get(name);
        require(value != null && !value.isBlank(), "Missing table fact: " + name);
        return value;
    }

    private static String nullableFact(Map<String, String> row, String name) {
        String value = fact(row, name);
        return "SQL NULL".equals(value) ? null : value;
    }

    private static void setNullable(
            PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private static Object invokeDelegate(
            Method method, Object delegate, Object[] arguments) throws Throwable {
        try {
            return method.invoke(delegate, arguments);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }

    private static Object objectMethod(
            Object proxy, Method method, Object[] arguments) {
        return switch (method.getName()) {
            case "toString" -> "REQ-SQLITE-013 recording proxy";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == arguments[0];
            default -> throw new AssertionError("Unexpected Object method");
        };
    }

    private static void requireConstructorRejected(
            Constructor<?> constructor, Object... arguments) throws Exception {
        boolean rejected = false;
        try {
            constructor.newInstance(arguments);
        } catch (InvocationTargetException failure) {
            rejected = failure.getCause() instanceof NullPointerException
                    || failure.getCause() instanceof IllegalArgumentException;
        }
        require(rejected, "Invalid current Group grant construction was accepted");
    }

    private static void requireClassAbsent(String name) {
        try {
            Class.forName(name);
            throw new AssertionError("The route-bearing legacy grant fact still exists");
        } catch (ClassNotFoundException expected) {
            // Required replacement evidence.
        }
    }

    private static Path projectRoot() {
        Path configured = Path.of(System.getProperty(
                "maven.multiModuleProjectDirectory", "."))
                .toAbsolutePath().normalize();
        if (Files.exists(configured.resolve("namespace-catalog-reactive-infrastructure"))) {
            return configured;
        }
        Path parent = configured.getParent();
        require(parent != null
                        && Files.exists(parent.resolve(
                                "namespace-catalog-reactive-infrastructure")),
                "The reactor root could not be resolved");
        return parent;
    }

    private static int occurrences(String value, String token) {
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(token, offset)) >= 0) {
            count++;
            offset += token.length();
        }
        return count;
    }

    private static void rollback(Connection connection, Throwable failure) {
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

    private enum InsertMode {
        STANDARD,
        WRONG_ORDER,
        MISSING_PERMISSION
    }

    private record ExpectedColumn(
            int ordinal,
            String name,
            String type,
            String nullability,
            int primaryKeyOrdinal) {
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
            int sequence,
            String name,
            boolean unique,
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

    private record LegacyGrant(
            String principalId,
            String permissionScope,
            String permission) implements Comparable<LegacyGrant> {

        @Override
        public int compareTo(LegacyGrant other) {
            return Comparator.comparing(LegacyGrant::principalId)
                    .thenComparing(LegacyGrant::permissionScope)
                    .thenComparing(LegacyGrant::permission)
                    .compare(this, other);
        }
    }

    private record StableGrant(
            String principalId,
            String groupId,
            String permission) implements Comparable<StableGrant> {

        @Override
        public int compareTo(StableGrant other) {
            return Comparator.comparing(StableGrant::principalId)
                    .thenComparing(StableGrant::groupId)
                    .thenComparing(StableGrant::permission)
                    .compare(this, other);
        }
    }

    private record GroupFixture(
            String role,
            String groupId,
            String parentGroupId,
            String slug,
            String canonicalRoute,
            String legacyPath,
            String legacyParent) {

        StableGroup stableRow() {
            return new StableGroup(
                    groupId,
                    slug,
                    parentGroupId == null ? "INSTALLATION_ROOT" : parentGroupId,
                    parentGroupId,
                    canonicalRoute);
        }
    }

    private record LegacyGroup(
            String path, String parentPath) implements Comparable<LegacyGroup> {

        @Override
        public int compareTo(LegacyGroup other) {
            return Comparator.comparing(LegacyGroup::path)
                    .thenComparing(group -> Objects.toString(
                            group.parentPath(), ""))
                    .compare(this, other);
        }
    }

    private record StableGroup(
            String groupId,
            String slug,
            String scope,
            String parentGroupId,
            String canonicalRoute) implements Comparable<StableGroup> {

        @Override
        public int compareTo(StableGroup other) {
            return groupId.compareTo(other.groupId);
        }
    }

    private record PermissionAdmission(
            boolean readAccepted, boolean createAccepted) {
    }

    private record Cell(String type, String value) {
    }

    private record SchemaEntry(
            String type, String name, String tableName, String sql) {
    }

    private record DatabaseSnapshot(
            List<SchemaEntry> schema,
            Map<String, List<List<Cell>>> rows) {
    }

    private record GrantSnapshot(
            String tableSql,
            List<ColumnShape> columns,
            List<ForeignKeyShape> foreignKeys,
            List<IndexShape> indexes,
            List<List<Cell>> rows,
            Set<String> schemaObjectNames) {
    }

    private record RejectionFixture(
            String name,
            String condition,
            Path file,
            GrantSnapshot beforeGrant,
            DatabaseSnapshot beforeUnrelated,
            String beforeHostedHash,
            Throwable failure,
            boolean rollbackVerified) {

        RejectionFixture withFailure(Throwable observed) {
            return new RejectionFixture(
                    name,
                    condition,
                    file,
                    beforeGrant,
                    beforeUnrelated,
                    beforeHostedHash,
                    observed,
                    rollbackVerified);
        }

        RejectionFixture withRollbackVerified() {
            return new RejectionFixture(
                    name,
                    condition,
                    file,
                    beforeGrant,
                    beforeUnrelated,
                    beforeHostedHash,
                    failure,
                    true);
        }
    }
}
