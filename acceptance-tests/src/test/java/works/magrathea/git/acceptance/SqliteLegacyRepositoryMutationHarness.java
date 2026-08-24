package works.magrathea.git.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import works.magrathea.git.namespace.catalog.application.ResolveRepositoryForMutationUseCase;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.LegacyRepositoryMutationBlocked;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** Real-SQLite acceptance harness for the first additive Repository aggregate migration slice. */
final class SqliteLegacyRepositoryMutationHarness implements AutoCloseable {
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final String LEGACY_PARENT_ROUTE = "engineering/platform";
    private static final String LEGACY_GRANTEE = "legacy-reader";
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;

    private Path temporaryDirectory;
    private Path databaseFile;
    private Path gitStateMarker;
    private String jdbcUrl;
    private UUID repositoryId;
    private String repositoryName;
    private String parentRoute;
    private UUID parentGroupId;
    private String canonicalRoute;
    private SqliteNamespaceCatalogAdapter adapter;
    private RepositoryRow compatibilityProjection;
    private int compatibilityQueryInvocations;
    private LegacyRepositoryMutationBlocked mutationResolution;
    private LegacyStateSnapshot baselineState;
    private byte[] baselineGitState;

    void createLegacyCatalog(String repositoryIdText, String exactName) throws Exception {
        require(temporaryDirectory == null, "The legacy fixture was already created");
        repositoryId = UUID.fromString(repositoryIdText);
        repositoryName = exactName;
        parentRoute = LEGACY_PARENT_ROUTE;
        canonicalRoute = parentRoute + "/" + repositoryName;
        temporaryDirectory = Files.createTempDirectory("req-sqlite-005-");
        databaseFile = temporaryDirectory.resolve("legacy-catalog.sqlite");
        gitStateMarker = temporaryDirectory.resolve("hosted-git-state.marker");
        jdbcUrl = "jdbc:sqlite:" + databaseFile;

        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("""
                        CREATE TABLE namespace_group (
                            path TEXT PRIMARY KEY,
                            parent_path TEXT REFERENCES namespace_group(path)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE catalog_repository (
                            repository_id TEXT PRIMARY KEY,
                            group_path TEXT NOT NULL REFERENCES namespace_group(path),
                            name TEXT NOT NULL,
                            canonical_path TEXT NOT NULL UNIQUE,
                            UNIQUE (group_path, name)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE namespace_group_catalog (
                            group_id TEXT PRIMARY KEY,
                            slug TEXT NOT NULL,
                            scope TEXT NOT NULL,
                            parent_group_id TEXT,
                            canonical_route TEXT NOT NULL,
                            UNIQUE (scope, slug)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE namespace_sibling_reservation (
                            parent_scope TEXT NOT NULL,
                            sibling_slug TEXT NOT NULL,
                            UNIQUE (parent_scope, sibling_slug)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE current_repository_permission_grant (
                            principal_id TEXT NOT NULL,
                            repository_id TEXT NOT NULL REFERENCES catalog_repository(repository_id),
                            permission TEXT NOT NULL
                                CHECK (permission IN ('REPOSITORY_READ', 'REPOSITORY_PUSH')),
                            PRIMARY KEY (principal_id, repository_id, permission)
                        )
                        """);
                statement.execute("""
                        CREATE TABLE vanilla_repository_provisioning (
                            repository_id TEXT PRIMARY KEY REFERENCES catalog_repository(repository_id),
                            canonical_path TEXT NOT NULL UNIQUE,
                            principal_id TEXT NOT NULL,
                            key_fingerprint TEXT NOT NULL
                        )
                        """);
                statement.execute("""
                        CREATE TABLE repository_governance_metadata (
                            repository_id TEXT PRIMARY KEY REFERENCES catalog_repository(repository_id),
                            lifetime_governance_family TEXT NOT NULL,
                            write_state TEXT NOT NULL
                        )
                        """);
            }
            try (PreparedStatement legacyGroup = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement legacyRepository = connection.prepareStatement("""
                            INSERT INTO catalog_repository(
                                repository_id, group_path, name, canonical_path)
                            VALUES (?, ?, ?, ?)
                            """)) {
                legacyGroup.setString(1, "engineering");
                legacyGroup.setNull(2, java.sql.Types.VARCHAR);
                legacyGroup.executeUpdate();
                legacyGroup.setString(1, parentRoute);
                legacyGroup.setString(2, "engineering");
                legacyGroup.executeUpdate();

                legacyRepository.setString(1, repositoryId.toString());
                legacyRepository.setString(2, parentRoute);
                legacyRepository.setString(3, repositoryName);
                legacyRepository.setString(4, canonicalRoute);
                legacyRepository.executeUpdate();
            }
            connection.commit();
        }

        Files.writeString(gitStateMarker, "unchanged external Git authority state\n");
        requireLegacyRepositoryCount(1);
    }

    void requireStableParent(String exactParentRoute, String parentGroupIdText) throws Exception {
        require(parentRoute.equals(exactParentRoute),
                "The scenario parent route differs from the legacy repository row");
        parentGroupId = UUID.fromString(parentGroupIdText);

        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            connection.setAutoCommit(false);
            try (PreparedStatement stableGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement stableGroupReservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                stableGroup.setString(1, ROOT_GROUP_ID.toString());
                stableGroup.setString(2, "engineering");
                stableGroup.setString(3, "INSTALLATION_ROOT");
                stableGroup.setNull(4, java.sql.Types.VARCHAR);
                stableGroup.setString(5, "engineering");
                stableGroup.executeUpdate();

                stableGroup.setString(1, parentGroupId.toString());
                stableGroup.setString(2, "platform");
                stableGroup.setString(3, ROOT_GROUP_ID.toString());
                stableGroup.setString(4, ROOT_GROUP_ID.toString());
                stableGroup.setString(5, parentRoute);
                stableGroup.executeUpdate();

                // The existing migration backfills these group reservations. Seed
                // them in the coherent legacy fixture so the migration changes no
                // pre-existing reservation data in this scenario.
                stableGroupReservation.setString(1, "INSTALLATION_ROOT");
                stableGroupReservation.setString(2, "engineering");
                stableGroupReservation.executeUpdate();
                stableGroupReservation.setString(1, "engineering");
                stableGroupReservation.setString(2, "platform");
                stableGroupReservation.executeUpdate();
            }
            connection.commit();
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*), MIN(group_id)
                        FROM namespace_group_catalog
                        WHERE canonical_route = ?
                        """)) {
            statement.setString(1, parentRoute);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The stable-parent query returned no count");
                require(result.getInt(1) == 1, "The legacy parent route was not unambiguous");
                require(parentGroupId.toString().equals(result.getString(2)),
                        "The legacy parent route resolved to a different GroupId");
            }
        }
    }

    void requireCanonicalRoute(String exactCanonicalRoute) throws Exception {
        require(exactCanonicalRoute.equals(canonicalRoute),
                "The scenario canonical route disagrees with its parent route and name");
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM catalog_repository
                        WHERE repository_id = ?
                          AND group_path = ?
                          AND name = ?
                          AND canonical_path = ?
                        """)) {
            statement.setString(1, repositoryId.toString());
            statement.setString(2, parentRoute);
            statement.setString(3, repositoryName);
            statement.setString(4, canonicalRoute);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1,
                        "The legacy repository did not retain its exact canonical route");
            }
        }
    }

    void requireCoherentSiblingReservation(String exactName, String repositoryIdText)
            throws Exception {
        require(repositoryName.equals(exactName), "The reservation name was not exact");
        require(repositoryId.equals(UUID.fromString(repositoryIdText)),
                "The reservation referred to a different RepositoryId");
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement reservation = connection.prepareStatement("""
                        INSERT INTO namespace_sibling_reservation(parent_scope, sibling_slug)
                        VALUES (?, ?)
                        """);
                PreparedStatement grant = connection.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(
                            principal_id, repository_id, permission)
                        VALUES (?, ?, 'REPOSITORY_READ')
                        """)) {
            reservation.setString(1, parentRoute);
            reservation.setString(2, repositoryName);
            require(reservation.executeUpdate() == 1, "The sibling reservation was not inserted");
            grant.setString(1, LEGACY_GRANTEE);
            grant.setString(2, repositoryId.toString());
            require(grant.executeUpdate() == 1, "The legacy grant sentinel was not inserted");
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM namespace_sibling_reservation reservation
                        JOIN catalog_repository repository
                          ON repository.group_path = reservation.parent_scope
                         AND repository.name = reservation.sibling_slug
                        JOIN namespace_group_catalog parent_group
                          ON parent_group.canonical_route = repository.group_path
                        WHERE parent_group.group_id = ?
                          AND repository.repository_id = ?
                          AND reservation.sibling_slug = ?
                        """)) {
            statement.setString(1, parentGroupId.toString());
            statement.setString(2, repositoryId.toString());
            statement.setString(3, repositoryName);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1,
                        "The sibling reservation did not coherently identify the legacy repository");
            }
        }
    }

    void requireNoKindEvidence() throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM vanilla_repository_provisioning
                             WHERE repository_id = ?),
                            (SELECT COUNT(*) FROM repository_governance_metadata
                             WHERE repository_id = ?)
                        """)) {
            statement.setString(1, repositoryId.toString());
            statement.setString(2, repositoryId.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The kind-evidence query returned no row");
                require(result.getInt(1) == 0, "Unexpected VANILLA evidence exists");
                require(result.getInt(2) == 0, "Unexpected GOVERNED evidence exists");
            }
        }
        baselineState = readLegacyState();
        baselineGitState = Files.readAllBytes(gitStateMarker);
    }

    void applyProductionMigration() {
        adapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        adapter.initialize().block();
    }

    void executeCompatibilityQuery() {
        compatibilityQueryInvocations++;
        compatibilityProjection = adapter.findRepositoryById(repositoryId).block();
    }

    void requireUnchangedCompatibilityProjection(
            String repositoryIdText, String exactName, String exactCanonicalRoute) {
        require(compatibilityQueryInvocations == 1,
                "The compatibility query was not executed exactly once");
        require(compatibilityProjection != null,
                "The existing compatibility query did not return the legacy projection");
        require(UUID.fromString(repositoryIdText).equals(compatibilityProjection.repositoryId()),
                "The compatibility projection changed RepositoryId");
        require(exactName.equals(compatibilityProjection.name()),
                "The compatibility projection changed the exact repository name");
        require(exactCanonicalRoute.equals(
                        compatibilityProjection.canonicalPath().canonicalPath()),
                "The compatibility projection changed the canonical route");
        require(parentRoute.equals(compatibilityProjection.groupPath().canonicalPath()),
                "The compatibility projection changed the legacy parent route");
    }

    void resolveForMutation(String repositoryIdText) {
        require(repositoryId.equals(UUID.fromString(repositoryIdText)),
                "Mutation resolution requested a different RepositoryId");
        mutationResolution = new ResolveRepositoryForMutationUseCase(adapter)
                .resolve(new RepositoryId(repositoryId))
                .block();
    }

    void requireTypedLegacyMutationBlock(String expectedReason) {
        require(mutationResolution != null,
                "Command-side mutation resolution returned no legacy block");
        require(new RepositoryId(repositoryId).equals(mutationResolution.repositoryId()),
                "LegacyRepositoryMutationBlocked changed RepositoryId");
        require(expectedReason.equals(mutationResolution.reason().name()),
                "LegacyRepositoryMutationBlocked returned the wrong sanitized reason");
    }

    void requireNoAuthoritativeRepositoryRow() throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM namespace_repository_catalog
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, repositoryId.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 0,
                        "A complete authoritative Repository aggregate row was fabricated");
            }
        }
    }

    void requireSourceAndExternalStateUnchanged() throws Exception {
        require(baselineState != null, "The source-state baseline was not captured");
        require(baselineState.equals(readLegacyState()),
                "Legacy repository, reservation, evidence, or grant state changed");
        require(Arrays.equals(baselineGitState, Files.readAllBytes(gitStateMarker)),
                "External Git authority state changed");
        requireLegacyRepositoryCount(1);
    }

    private void requireLegacyRepositoryCount(int expected) throws SQLException {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM catalog_repository
                        WHERE repository_id = ? AND name = ?
                        """)) {
            statement.setString(1, repositoryId.toString());
            statement.setString(2, repositoryName);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == expected,
                        "The legacy catalog did not contain the expected repository count");
            }
        }
    }

    private LegacyStateSnapshot readLegacyState() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            appendRows(connection, rows, "namespace_group",
                    "SELECT path, parent_path FROM namespace_group ORDER BY path", 2);
            appendRows(connection, rows, "catalog_repository", """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository
                    ORDER BY repository_id
                    """, 4);
            appendRows(connection, rows, "namespace_group_catalog", """
                    SELECT group_id, slug, scope, parent_group_id, canonical_route
                    FROM namespace_group_catalog
                    ORDER BY group_id
                    """, 5);
            appendRows(connection, rows, "namespace_sibling_reservation", """
                    SELECT parent_scope, sibling_slug
                    FROM namespace_sibling_reservation
                    ORDER BY parent_scope, sibling_slug
                    """, 2);
            appendRows(connection, rows, "vanilla_repository_provisioning", """
                    SELECT repository_id, canonical_path, principal_id, key_fingerprint
                    FROM vanilla_repository_provisioning
                    ORDER BY repository_id
                    """, 4);
            appendRows(connection, rows, "repository_governance_metadata", """
                    SELECT repository_id, lifetime_governance_family, write_state
                    FROM repository_governance_metadata
                    ORDER BY repository_id
                    """, 3);
            appendRows(connection, rows, "current_repository_permission_grant", """
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    ORDER BY principal_id, repository_id, permission
                    """, 3);
        }
        return new LegacyStateSnapshot(List.copyOf(rows));
    }

    private static void appendRows(
            Connection connection,
            List<String> target,
            String table,
            String query,
            int columnCount) throws SQLException {
        target.add("table:" + table);
        try (Statement statement = connection.createStatement();
                ResultSet results = statement.executeQuery(query)) {
            while (results.next()) {
                StringBuilder row = new StringBuilder();
                for (int column = 1; column <= columnCount; column++) {
                    if (column > 1) {
                        row.append('|');
                    }
                    String value = results.getString(column);
                    row.append(value == null ? "<null>" : value);
                }
                target.add(row.toString());
            }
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

    private record LegacyStateSnapshot(List<String> rows) {
    }
}
