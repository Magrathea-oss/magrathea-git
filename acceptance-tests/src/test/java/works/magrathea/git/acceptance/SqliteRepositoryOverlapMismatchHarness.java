package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;
import java.util.stream.Stream;
import reactor.core.publisher.Signal;
import works.magrathea.git.namespace.catalog.application.QueryRepositoryRouteProjectionsUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjection;

/** Real-file SQLite acceptance harness for the five REQ-SQLITE-008 overlap mismatches. */
final class SqliteRepositoryOverlapMismatchHarness implements AutoCloseable {
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final String EXPECTED_PARENT_GROUP_ID =
            "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d";
    private static final String EXPECTED_PARENT_ROUTE = "engineering/platform";
    private static final String EXPECTED_REPOSITORY_ID =
            "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c";
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final int PROJECTION_LIMIT = 10;
    private static final Duration HANG_GUARD = Duration.ofSeconds(10);

    private static final AuthoritativeRowSnapshot EXPECTED_AUTHORITATIVE_ROW =
            new AuthoritativeRowSnapshot(
                    EXPECTED_REPOSITORY_ID,
                    EXPECTED_PARENT_GROUP_ID,
                    "road-runner",
                    "VANILLA",
                    "RECOVERY_REQUIRED");
    private static final StableReservationSnapshot EXPECTED_STABLE_RESERVATION =
            new StableReservationSnapshot(
                    EXPECTED_PARENT_GROUP_ID,
                    "road-runner",
                    "REPOSITORY",
                    EXPECTED_REPOSITORY_ID);
    private static final List<LegacyFixtureSnapshot> EXPECTED_MISMATCH_MATRIX = List.of(
            new LegacyFixtureSnapshot(
                    "same RepositoryId but different parent/group_path",
                    EXPECTED_REPOSITORY_ID,
                    "engineering/runtime",
                    "road-runner",
                    "engineering/platform/road-runner"),
            new LegacyFixtureSnapshot(
                    "same RepositoryId but different name",
                    EXPECTED_REPOSITORY_ID,
                    EXPECTED_PARENT_ROUTE,
                    "coyote",
                    "engineering/platform/road-runner"),
            new LegacyFixtureSnapshot(
                    "same RepositoryId but different canonical_path",
                    EXPECTED_REPOSITORY_ID,
                    EXPECTED_PARENT_ROUTE,
                    "road-runner",
                    "engineering/platform/coyote"),
            new LegacyFixtureSnapshot(
                    "different RepositoryId claiming the same parent route/name",
                    "8b0f1464-c642-4d4f-b110-68d6ec729c0a",
                    EXPECTED_PARENT_ROUTE,
                    "road-runner",
                    "engineering/platform/coyote"),
            new LegacyFixtureSnapshot(
                    "different RepositoryId claiming the same canonical_path",
                    "8b0f1464-c642-4d4f-b110-68d6ec729c0a",
                    "engineering/runtime",
                    "coyote",
                    "engineering/platform/road-runner"));

    private ParentFixture parent;
    private AuthoritativeRowSnapshot authoritativeRow;
    private final List<MismatchCatalog> catalogs = new ArrayList<>();

    void defineStableParent(String parentGroupIdText, String currentParentRoute) {
        require(parent == null, "The stable parent fixture was already defined");
        require(EXPECTED_PARENT_GROUP_ID.equals(parentGroupIdText),
                "REQ-SQLITE-008 requires its fixed stable parent GroupId");
        require(EXPECTED_PARENT_ROUTE.equals(currentParentRoute),
                "REQ-SQLITE-008 requires its fixed current parent route");
        parent = ParentFixture.from(parentGroupIdText, currentParentRoute);
    }

    void defineAuthoritativeRepository(DataTable factsTable) {
        require(parent != null, "The stable parent fixture has not been defined");
        List<Map<String, String>> rows = factsTable.asMaps(String.class, String.class);
        require(rows.size() == 1,
                "REQ-SQLITE-008 requires exactly one authoritative Repository row");
        Map<String, String> facts = rows.getFirst();
        AuthoritativeRowSnapshot supplied = new AuthoritativeRowSnapshot(
                canonicalUuid(requireFact(facts, "RepositoryId")),
                canonicalUuid(requireFact(facts, "parent GroupId")),
                new RepositoryName(requireFact(facts, "exact RepositoryName")).value(),
                RepositoryKind.valueOf(requireFact(facts, "RepositoryKind")).name(),
                RepositoryState.valueOf(requireFact(facts, "RepositoryState")).name());
        require(EXPECTED_AUTHORITATIVE_ROW.equals(supplied),
                "The authoritative Repository facts differ from the fixed scenario");
        require(parent.groupId().value().toString().equals(supplied.parentGroupId()),
                "The authoritative Repository uses a different stable parent GroupId");
        require(RepositoryState.RECOVERY_REQUIRED.name().equals(supplied.repositoryState()),
                "The defensive dual-read fixture must remain RECOVERY_REQUIRED");
        authoritativeRow = supplied;
    }

    void createIndependentMismatchCatalogs(DataTable matrixTable) throws Exception {
        require(parent != null, "The stable parent fixture has not been defined");
        require(authoritativeRow != null, "The authoritative Repository row has not been defined");
        require(catalogs.isEmpty(), "The overlap mismatch catalogs were already created");

        List<LegacyFixtureSnapshot> suppliedMatrix = matrixTable.asMaps(String.class, String.class)
                .stream()
                .map(LegacyFixtureSnapshot::from)
                .toList();
        require(EXPECTED_MISMATCH_MATRIX.equals(suppliedMatrix),
                "The overlap mismatch table differs from the fixed five-case matrix");

        try {
            for (LegacyFixtureSnapshot legacyFixture : suppliedMatrix) {
                catalogs.add(MismatchCatalog.create(
                        parent, authoritativeRow, EXPECTED_STABLE_RESERVATION, legacyFixture));
            }
            require(catalogs.size() == EXPECTED_MISMATCH_MATRIX.size(),
                    "Not every fixed overlap mismatch received a fresh catalog");
            require(catalogs.stream().map(MismatchCatalog::databaseFile).distinct().count()
                            == EXPECTED_MISMATCH_MATRIX.size(),
                    "An overlap mismatch reused another mismatch's database file");
            for (MismatchCatalog catalog : catalogs) {
                catalog.requireExactInitialFacts();
            }
        } catch (Exception | Error failure) {
            try {
                close();
            } catch (Exception cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    void subscribeToEveryBoundedProjection(String parentGroupIdText) throws Exception {
        require(catalogs.size() == EXPECTED_MISMATCH_MATRIX.size(),
                "The five independent mismatch catalogs are not ready");
        GroupId requestedParentId = GroupId.of(UUID.fromString(parentGroupIdText));
        require(parent.groupId().equals(requestedParentId),
                "The bounded projection requested a different stable parent GroupId");
        for (MismatchCatalog catalog : catalogs) {
            catalog.subscribe(requestedParentId);
        }
    }

    void requireTypedLegacyOverlapMismatch(String reasonText) {
        RepositoryCatalogIntegrityException.Reason expectedReason =
                RepositoryCatalogIntegrityException.Reason.valueOf(reasonText);
        require(expectedReason
                        == RepositoryCatalogIntegrityException.Reason.LEGACY_OVERLAP_MISMATCH,
                "REQ-SQLITE-008 requires LEGACY_OVERLAP_MISMATCH");
        for (MismatchCatalog catalog : queriedCatalogs()) {
            RepositoryCatalogIntegrityException failure = catalog.requireTypedFailure();
            require(failure.reason() == expectedReason,
                    "A mismatch terminated with a different integrity reason");
        }
    }

    void requireZeroProjectionItems() {
        for (MismatchCatalog catalog : queriedCatalogs()) {
            require(catalog.observation().projections().isEmpty(),
                    "A mismatch emitted a projection item before its terminal error");
        }
    }

    void requireNoLegacyFallback() {
        for (MismatchCatalog catalog : queriedCatalogs()) {
            List<String> executedSql = catalog.executedSql();
            long overlapGuards = executedSql.stream()
                    .filter(SqliteRepositoryOverlapMismatchHarness::isOverlapGuardQuery)
                    .count();
            long authoritativeProjectionReads = executedSql.stream()
                    .filter(SqliteRepositoryOverlapMismatchHarness::isAuthoritativeProjectionQuery)
                    .count();
            long legacyFallbackReads = executedSql.stream()
                    .filter(SqliteRepositoryOverlapMismatchHarness::isLegacyFallbackQuery)
                    .count();
            require(overlapGuards == 1,
                    "The production query did not execute exactly one overlap guard");
            require(authoritativeProjectionReads == 0,
                    "The production query read projection rows after detecting overlap");
            require(legacyFallbackReads == 0,
                    "The production query entered the legacy fallback path");
        }
    }

    void requireCatalogSnapshotsUnchanged() throws Exception {
        for (MismatchCatalog catalog : queriedCatalogs()) {
            catalog.requireSnapshotsUnchanged();
        }
    }

    void requireSanitizedErrors(String repositoryIdText, String reasonText) {
        RepositoryId expectedRepositoryId =
                new RepositoryId(UUID.fromString(repositoryIdText));
        RepositoryCatalogIntegrityException.Reason expectedReason =
                RepositoryCatalogIntegrityException.Reason.valueOf(reasonText);
        require(EXPECTED_REPOSITORY_ID.equals(expectedRepositoryId.value().toString()),
                "The asserted RepositoryId differs from the authoritative RepositoryId");
        require(expectedReason
                        == RepositoryCatalogIntegrityException.Reason.LEGACY_OVERLAP_MISMATCH,
                "The asserted reason differs from the fail-closed overlap reason");

        String expectedMessage =
                "Repository catalog integrity failure: LEGACY_OVERLAP_MISMATCH";
        String expectedToString = RepositoryCatalogIntegrityException.class.getName()
                + ": " + expectedMessage;
        for (MismatchCatalog catalog : queriedCatalogs()) {
            RepositoryCatalogIntegrityException failure = catalog.requireTypedFailure();
            require(expectedRepositoryId.equals(failure.repositoryId()),
                    "An error exposed a non-authoritative RepositoryId");
            require(failure.reason() == expectedReason,
                    "An error exposed a non-overlap integrity reason");
            require(expectedMessage.equals(failure.getMessage()),
                    "An error message exposed data beyond the sanitized reason");
            require(expectedToString.equals(failure.toString()),
                    "An error text exposed a route, SQL text, or database location");
            require(failure.getCause() == null,
                    "An error exposed an infrastructure cause");
            require(failure.getSuppressed().length == 0,
                    "An error exposed suppressed infrastructure detail");
        }
    }

    private List<MismatchCatalog> queriedCatalogs() {
        require(catalogs.size() == EXPECTED_MISMATCH_MATRIX.size(),
                "The five mismatch catalogs are not available");
        for (MismatchCatalog catalog : catalogs) {
            require(catalog.observation() != null,
                    "A mismatch bounded projection was not subscribed");
        }
        return List.copyOf(catalogs);
    }

    @Override
    public void close() throws Exception {
        Exception cleanupFailure = null;
        for (MismatchCatalog catalog : catalogs.reversed()) {
            try {
                catalog.close();
            } catch (Exception failure) {
                if (cleanupFailure == null) {
                    cleanupFailure = failure;
                } else {
                    cleanupFailure.addSuppressed(failure);
                }
            }
        }
        catalogs.clear();
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }

    private static boolean isOverlapGuardQuery(String normalizedSql) {
        return normalizedSql.contains("WITH AUTHORITATIVE AS (")
                && normalizedSql.contains("JOIN CATALOG_REPOSITORY LEGACY")
                && normalizedSql.contains("NOT (");
    }

    private static boolean isAuthoritativeProjectionQuery(String normalizedSql) {
        return normalizedSql.startsWith(
                "SELECT REPOSITORY_ID, REPOSITORY_NAME "
                        + "FROM NAMESPACE_REPOSITORY_CATALOG WHERE PARENT_GROUP_ID = ?");
    }

    private static boolean isLegacyFallbackQuery(String normalizedSql) {
        return normalizedSql.startsWith(
                        "SELECT LEGACY.REPOSITORY_ID, LEGACY.NAME, LEGACY.CANONICAL_PATH "
                                + "FROM CATALOG_REPOSITORY LEGACY WHERE LEGACY.GROUP_PATH = ?")
                && normalizedSql.contains("NOT EXISTS (");
    }

    private static String normalizeSql(String sql) {
        return sql.strip().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    private static String canonicalUuid(String value) {
        String canonical = UUID.fromString(value).toString();
        require(canonical.equals(value), "The fixture UUID is not canonical lower-case text");
        return canonical;
    }

    private static String requireFact(Map<String, String> facts, String key) {
        String value = facts.get(key);
        require(value != null, "The data table is missing column " + key);
        return value;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record ParentFixture(GroupId groupId, String route, String rootRoute, String slug) {
        private static ParentFixture from(String groupIdText, String route) {
            List<String> routeSegments = List.of(route.split("/", -1));
            require(routeSegments.size() == 2,
                    "The REQ-SQLITE-008 fixture requires one root and one nested parent");
            require(routeSegments.stream().noneMatch(String::isBlank),
                    "The parent route contains an empty segment");
            return new ParentFixture(
                    GroupId.of(UUID.fromString(groupIdText)),
                    route,
                    routeSegments.getFirst(),
                    routeSegments.getLast());
        }
    }

    private record AuthoritativeRowSnapshot(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
    }

    private record StableReservationSnapshot(
            String parentGroupId,
            String admittedName,
            String ownerType,
            String ownerId) {
    }

    private record LegacyFixtureSnapshot(
            String mismatch,
            String repositoryId,
            String groupPath,
            String name,
            String canonicalPath) {
        private static LegacyFixtureSnapshot from(Map<String, String> row) {
            return new LegacyFixtureSnapshot(
                    requireFact(row, "overlap mismatch"),
                    canonicalUuid(requireFact(row, "repository_id")),
                    requireFact(row, "group_path"),
                    new RepositoryName(requireFact(row, "name")).value(),
                    requireFact(row, "canonical_path"));
        }

        private LegacyRowSnapshot asRow() {
            return new LegacyRowSnapshot(repositoryId, groupPath, name, canonicalPath);
        }
    }

    private record LegacyRowSnapshot(
            String repositoryId, String groupPath, String name, String canonicalPath) {
    }

    private record CatalogLogicalSnapshot(
            List<AuthoritativeRowSnapshot> authoritativeRows,
            List<StableReservationSnapshot> stableReservations,
            List<LegacyRowSnapshot> legacyRows) {
        private CatalogLogicalSnapshot {
            authoritativeRows = List.copyOf(authoritativeRows);
            stableReservations = List.copyOf(stableReservations);
            legacyRows = List.copyOf(legacyRows);
        }
    }

    private record FileByteSnapshot(long size, String sha256) {
    }

    private record DirectoryByteSnapshot(Map<String, FileByteSnapshot> files) {
        private DirectoryByteSnapshot {
            files = Map.copyOf(files);
        }
    }

    private record ProjectionSnapshot(
            RepositoryId repositoryId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            String parentRoute,
            String canonicalRoute) {
        private static ProjectionSnapshot from(RepositoryRouteProjection projection) {
            return new ProjectionSnapshot(
                    projection.repositoryId(),
                    projection.parentGroupId(),
                    projection.repositoryName(),
                    projection.parentRoute(),
                    projection.canonicalRoute());
        }
    }

    private record QueryObservation(
            List<ProjectionSnapshot> projections,
            List<Throwable> errors,
            long completionSignals) {
        private QueryObservation {
            projections = List.copyOf(projections);
            errors = List.copyOf(errors);
        }

        private static QueryObservation from(
                List<Signal<RepositoryRouteProjection>> signals) {
            List<ProjectionSnapshot> projections = signals.stream()
                    .filter(Signal::isOnNext)
                    .map(Signal::get)
                    .map(ProjectionSnapshot::from)
                    .toList();
            List<Throwable> errors = signals.stream()
                    .filter(Signal::isOnError)
                    .map(Signal::getThrowable)
                    .toList();
            long completionSignals = signals.stream().filter(Signal::isOnComplete).count();
            return new QueryObservation(projections, errors, completionSignals);
        }
    }

    private static final class MismatchCatalog implements AutoCloseable {
        private final ParentFixture parent;
        private final AuthoritativeRowSnapshot authoritativeRow;
        private final StableReservationSnapshot stableReservation;
        private final LegacyFixtureSnapshot legacyFixture;
        private final Path temporaryDirectory;
        private final Path databaseFile;
        private final String realJdbcUrl;
        private final RecordingSqliteDriver recordingDriver;
        private final SqliteNamespaceCatalogAdapter adapter;
        private final CatalogLogicalSnapshot logicalBefore;
        private final DirectoryByteSnapshot bytesBefore;

        private QueryObservation observation;
        private List<String> executedSql;
        private CatalogLogicalSnapshot logicalAfter;
        private DirectoryByteSnapshot bytesAfter;

        private MismatchCatalog(
                ParentFixture parent,
                AuthoritativeRowSnapshot authoritativeRow,
                StableReservationSnapshot stableReservation,
                LegacyFixtureSnapshot legacyFixture,
                Path temporaryDirectory,
                Path databaseFile,
                String realJdbcUrl,
                RecordingSqliteDriver recordingDriver,
                SqliteNamespaceCatalogAdapter adapter,
                CatalogLogicalSnapshot logicalBefore,
                DirectoryByteSnapshot bytesBefore) {
            this.parent = parent;
            this.authoritativeRow = authoritativeRow;
            this.stableReservation = stableReservation;
            this.legacyFixture = legacyFixture;
            this.temporaryDirectory = temporaryDirectory;
            this.databaseFile = databaseFile;
            this.realJdbcUrl = realJdbcUrl;
            this.recordingDriver = recordingDriver;
            this.adapter = adapter;
            this.logicalBefore = logicalBefore;
            this.bytesBefore = bytesBefore;
        }

        private static MismatchCatalog create(
                ParentFixture parent,
                AuthoritativeRowSnapshot authoritativeRow,
                StableReservationSnapshot stableReservation,
                LegacyFixtureSnapshot legacyFixture) throws Exception {
            Path temporaryDirectory = Files.createTempDirectory("req-sqlite-008-");
            Path databaseFile = temporaryDirectory.resolve("repository-catalog.sqlite");
            String realJdbcUrl = "jdbc:sqlite:" + databaseFile;
            String recordingJdbcUrl = "jdbc:req-sqlite-008:" + UUID.randomUUID();
            RecordingSqliteDriver recordingDriver = null;
            SqliteNamespaceCatalogAdapter adapter = null;
            try {
                Driver sqliteDriver = DriverManager.getDriver(realJdbcUrl);
                recordingDriver = new RecordingSqliteDriver(
                        recordingJdbcUrl, realJdbcUrl, sqliteDriver);
                DriverManager.registerDriver(recordingDriver);
                adapter = new SqliteNamespaceCatalogAdapter(
                        recordingJdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
                adapter.initialize().block(HANG_GUARD);
                populate(realJdbcUrl, parent, authoritativeRow, stableReservation, legacyFixture);
                CatalogLogicalSnapshot logicalBefore = readLogicalSnapshot(realJdbcUrl);
                DirectoryByteSnapshot bytesBefore = readByteSnapshot(temporaryDirectory);
                recordingDriver.clearExecutedSql();
                return new MismatchCatalog(
                        parent,
                        authoritativeRow,
                        stableReservation,
                        legacyFixture,
                        temporaryDirectory,
                        databaseFile,
                        realJdbcUrl,
                        recordingDriver,
                        adapter,
                        logicalBefore,
                        bytesBefore);
            } catch (Exception | Error failure) {
                if (adapter != null) {
                    adapter.close();
                }
                if (recordingDriver != null) {
                    try {
                        DriverManager.deregisterDriver(recordingDriver);
                    } catch (SQLException cleanupFailure) {
                        failure.addSuppressed(cleanupFailure);
                    }
                }
                try {
                    deleteRecursively(temporaryDirectory);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
                throw failure;
            }
        }

        private Path databaseFile() {
            return databaseFile;
        }

        private QueryObservation observation() {
            return observation;
        }

        private List<String> executedSql() {
            require(executedSql != null, "The production SQL observation is absent");
            return executedSql;
        }

        private void requireExactInitialFacts() {
            require(logicalBefore.authoritativeRows().equals(List.of(authoritativeRow)),
                    "A fresh catalog does not contain exactly the authoritative row");
            require(logicalBefore.stableReservations().equals(List.of(stableReservation)),
                    "A fresh catalog does not contain exactly the stable reservation");
            require(logicalBefore.legacyRows().equals(List.of(legacyFixture.asRow())),
                    "A fresh catalog does not contain exactly one shown legacy fixture");
        }

        private void subscribe(GroupId requestedParentId) throws Exception {
            require(observation == null, "A mismatch catalog was subscribed more than once");
            recordingDriver.clearExecutedSql();
            QueryRepositoryRouteProjectionsUseCase useCase =
                    new QueryRepositoryRouteProjectionsUseCase(adapter);
            List<Signal<RepositoryRouteProjection>> signals = useCase
                    .execute(requestedParentId, PROJECTION_LIMIT)
                    .materialize()
                    .collectList()
                    .block(HANG_GUARD);
            require(signals != null, "The bounded projection produced no terminal observation");
            observation = QueryObservation.from(signals);
            executedSql = recordingDriver.executedSql();
            logicalAfter = readLogicalSnapshot(realJdbcUrl);
            bytesAfter = readByteSnapshot(temporaryDirectory);
        }

        private RepositoryCatalogIntegrityException requireTypedFailure() {
            require(observation != null, "The bounded projection was not subscribed");
            require(observation.errors().size() == 1,
                    "The bounded projection did not terminate with exactly one error");
            require(observation.completionSignals() == 0,
                    "The bounded projection completed instead of failing closed");
            Throwable terminal = observation.errors().getFirst();
            require(terminal.getClass() == RepositoryCatalogIntegrityException.class,
                    "The bounded projection did not expose the exact typed integrity error");
            return (RepositoryCatalogIntegrityException) terminal;
        }

        private void requireSnapshotsUnchanged() {
            require(logicalAfter != null && bytesAfter != null,
                    "The post-query snapshots are absent");
            require(logicalBefore.equals(logicalAfter),
                    "A failed overlap query changed logical catalog facts");
            require(bytesBefore.equals(bytesAfter),
                    "A failed overlap query changed file-backed catalog bytes");
            requireExactInitialFacts();
        }

        @Override
        public void close() throws Exception {
            adapter.close();
            Exception cleanupFailure = null;
            try {
                DriverManager.deregisterDriver(recordingDriver);
            } catch (SQLException failure) {
                cleanupFailure = failure;
            }
            try {
                deleteRecursively(temporaryDirectory);
            } catch (IOException failure) {
                if (cleanupFailure == null) {
                    cleanupFailure = failure;
                } else {
                    cleanupFailure.addSuppressed(failure);
                }
            }
            if (cleanupFailure != null) {
                throw cleanupFailure;
            }
        }

        private static void populate(
                String jdbcUrl,
                ParentFixture parent,
                AuthoritativeRowSnapshot authoritativeRow,
                StableReservationSnapshot stableReservation,
                LegacyFixtureSnapshot legacyFixture) throws SQLException {
            try (Connection connection = openFixtureConnection(jdbcUrl)) {
                connection.setAutoCommit(false);
                try {
                    insertLegacyGroup(connection, parent.rootRoute(), null);
                    insertLegacyGroup(connection, parent.route(), parent.rootRoute());
                    String legacyFixtureParent = parentRouteOf(legacyFixture.groupPath());
                    require(parent.rootRoute().equals(legacyFixtureParent),
                            "The fixed legacy fixture crossed the scenario root");
                    if (!legacyFixture.groupPath().equals(parent.route())) {
                        insertLegacyGroup(
                                connection, legacyFixture.groupPath(), legacyFixtureParent);
                    }

                    insertStableGroup(
                            connection,
                            ROOT_GROUP_ID.toString(),
                            parent.rootRoute(),
                            "INSTALLATION_ROOT",
                            null,
                            parent.rootRoute());
                    insertStableGroup(
                            connection,
                            parent.groupId().value().toString(),
                            parent.slug(),
                            ROOT_GROUP_ID.toString(),
                            ROOT_GROUP_ID.toString(),
                            parent.route());

                    insertLegacyReservation(
                            connection, "INSTALLATION_ROOT", parent.rootRoute());
                    insertLegacyReservation(
                            connection, parent.rootRoute(), parent.slug());
                    if (!legacyFixture.groupPath().equals(parent.route())) {
                        insertLegacyReservation(
                                connection,
                                parent.rootRoute(),
                                lastRouteSegment(legacyFixture.groupPath()));
                    }

                    insert(connection, """
                            INSERT INTO namespace_repository_catalog(
                                repository_id, parent_group_id, repository_name,
                                repository_kind, repository_state)
                            VALUES (?, ?, ?, ?, ?)
                            """,
                            authoritativeRow.repositoryId(),
                            authoritativeRow.parentGroupId(),
                            authoritativeRow.repositoryName(),
                            authoritativeRow.repositoryKind(),
                            authoritativeRow.repositoryState());
                    insert(connection, """
                            INSERT INTO namespace_stable_sibling_reservation(
                                parent_group_id, admitted_name, owner_type, owner_id)
                            VALUES (?, ?, ?, ?)
                            """,
                            stableReservation.parentGroupId(),
                            stableReservation.admittedName(),
                            stableReservation.ownerType(),
                            stableReservation.ownerId());
                    insert(connection, """
                            INSERT INTO catalog_repository(
                                repository_id, group_path, name, canonical_path)
                            VALUES (?, ?, ?, ?)
                            """,
                            legacyFixture.repositoryId(),
                            legacyFixture.groupPath(),
                            legacyFixture.name(),
                            legacyFixture.canonicalPath());
                    connection.commit();
                } catch (SQLException | RuntimeException | Error failure) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                    throw failure;
                }
            }
        }

        private static void insertLegacyGroup(
                Connection connection, String path, String parentPath) throws SQLException {
            insert(connection,
                    "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)",
                    path,
                    parentPath);
        }

        private static void insertStableGroup(
                Connection connection,
                String groupId,
                String slug,
                String scope,
                String parentGroupId,
                String canonicalRoute) throws SQLException {
            insert(connection, """
                    INSERT INTO namespace_group_catalog(
                        group_id, slug, scope, parent_group_id, canonical_route)
                    VALUES (?, ?, ?, ?, ?)
                    """, groupId, slug, scope, parentGroupId, canonicalRoute);
        }

        private static void insertLegacyReservation(
                Connection connection, String parentScope, String siblingSlug)
                throws SQLException {
            insert(connection, """
                    INSERT INTO namespace_sibling_reservation(
                        parent_scope, sibling_slug)
                    VALUES (?, ?)
                    """, parentScope, siblingSlug);
        }

        private static void insert(
                Connection connection, String sql, String... values) throws SQLException {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (int index = 0; index < values.length; index++) {
                    String value = values[index];
                    if (value == null) {
                        statement.setNull(index + 1, Types.VARCHAR);
                    } else {
                        statement.setString(index + 1, value);
                    }
                }
                require(statement.executeUpdate() == 1,
                        "A required SQLite fixture row was not inserted exactly once");
            }
        }

        private static String parentRouteOf(String route) {
            int separator = route.lastIndexOf('/');
            require(separator > 0 && separator < route.length() - 1,
                    "A legacy fixture route is not a nested canonical route");
            return route.substring(0, separator);
        }

        private static String lastRouteSegment(String route) {
            return route.substring(route.lastIndexOf('/') + 1);
        }
    }

    private static CatalogLogicalSnapshot readLogicalSnapshot(String jdbcUrl)
            throws SQLException {
        List<AuthoritativeRowSnapshot> authoritativeRows = new ArrayList<>();
        List<StableReservationSnapshot> stableReservations = new ArrayList<>();
        List<LegacyRowSnapshot> legacyRows = new ArrayList<>();
        try (Connection connection = openFixtureConnection(jdbcUrl)) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, parent_group_id, repository_name,
                           repository_kind, repository_state
                    FROM namespace_repository_catalog
                    ORDER BY repository_id
                    """); ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    authoritativeRows.add(new AuthoritativeRowSnapshot(
                            results.getString("repository_id"),
                            results.getString("parent_group_id"),
                            results.getString("repository_name"),
                            results.getString("repository_kind"),
                            results.getString("repository_state")));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    ORDER BY parent_group_id, admitted_name
                    """); ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    stableReservations.add(new StableReservationSnapshot(
                            results.getString("parent_group_id"),
                            results.getString("admitted_name"),
                            results.getString("owner_type"),
                            results.getString("owner_id")));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository
                    ORDER BY repository_id
                    """); ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    legacyRows.add(new LegacyRowSnapshot(
                            results.getString("repository_id"),
                            results.getString("group_path"),
                            results.getString("name"),
                            results.getString("canonical_path")));
                }
            }
            try (Statement statement = connection.createStatement();
                    ResultSet results = statement.executeQuery("PRAGMA integrity_check")) {
                require(results.next() && "ok".equals(results.getString(1)) && !results.next(),
                        "The real SQLite fixture failed its integrity check");
            }
        }
        return new CatalogLogicalSnapshot(
                authoritativeRows, stableReservations, legacyRows);
    }

    private static DirectoryByteSnapshot readByteSnapshot(Path directory) throws IOException {
        Map<String, FileByteSnapshot> files = new LinkedHashMap<>();
        try (Stream<Path> paths = Files.list(directory)) {
            for (Path path : paths.filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(file -> file.getFileName().toString()))
                    .toList()) {
                byte[] bytes = Files.readAllBytes(path);
                files.put(
                        path.getFileName().toString(),
                        new FileByteSnapshot(bytes.length, sha256(bytes)));
            }
        }
        require(!files.isEmpty(), "The real file-backed SQLite catalog is absent");
        return new DirectoryByteSnapshot(files);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }

    private static Connection openFixtureConnection(String jdbcUrl) throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static void deleteRecursively(Path directory) throws IOException {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        IOException cleanupFailure = null;
        try (Stream<Path> paths = Files.walk(directory)) {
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

    private static Object invokeDelegate(
            Object delegate,
            java.lang.reflect.Method method,
            Object[] arguments) throws Throwable {
        try {
            return method.invoke(delegate, arguments);
        } catch (InvocationTargetException failure) {
            throw failure.getCause();
        }
    }

    /** Test-only JDBC recorder which delegates every operation to the real SQLite driver. */
    private static final class RecordingSqliteDriver implements Driver {
        private final String acceptedUrl;
        private final String sqliteUrl;
        private final Driver sqliteDriver;
        private final CopyOnWriteArrayList<String> executedSql = new CopyOnWriteArrayList<>();

        private RecordingSqliteDriver(
                String acceptedUrl, String sqliteUrl, Driver sqliteDriver) {
            this.acceptedUrl = acceptedUrl;
            this.sqliteUrl = sqliteUrl;
            this.sqliteDriver = sqliteDriver;
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            Connection connection = sqliteDriver.connect(sqliteUrl, info);
            if (connection == null) {
                throw new SQLException("The delegated SQLite driver rejected its URL");
            }
            String driverName = connection.getMetaData().getDriverName();
            if (driverName == null || !driverName.toLowerCase(Locale.ROOT).contains("sqlite")) {
                connection.close();
                throw new SQLException("The delegated connection is not real SQLite");
            }
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    (proxy, method, arguments) -> {
                        Object result = invokeDelegate(connection, method, arguments);
                        if ("prepareStatement".equals(method.getName())
                                && arguments != null
                                && arguments.length > 0
                                && arguments[0] instanceof String sql
                                && result instanceof PreparedStatement statement) {
                            return recordingStatement(statement, sql);
                        }
                        return result;
                    });
        }

        private PreparedStatement recordingStatement(
                PreparedStatement statement, String sql) {
            return (PreparedStatement) Proxy.newProxyInstance(
                    PreparedStatement.class.getClassLoader(),
                    new Class<?>[] {PreparedStatement.class},
                    (proxy, method, arguments) -> {
                        if ("executeQuery".equals(method.getName())
                                && (arguments == null || arguments.length == 0)) {
                            executedSql.add(normalizeSql(sql));
                        }
                        return invokeDelegate(statement, method, arguments);
                    });
        }

        private void clearExecutedSql() {
            executedSql.clear();
        }

        private List<String> executedSql() {
            return List.copyOf(executedSql);
        }

        @Override
        public boolean acceptsURL(String url) {
            return acceptedUrl.equals(url);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
                throws SQLException {
            return sqliteDriver.getPropertyInfo(sqliteUrl, info);
        }

        @Override
        public int getMajorVersion() {
            return sqliteDriver.getMajorVersion();
        }

        @Override
        public int getMinorVersion() {
            return sqliteDriver.getMinorVersion();
        }

        @Override
        public boolean jdbcCompliant() {
            return sqliteDriver.jdbcCompliant();
        }

        @Override
        public Logger getParentLogger() throws SQLFeatureNotSupportedException {
            return sqliteDriver.getParentLogger();
        }
    }
}
