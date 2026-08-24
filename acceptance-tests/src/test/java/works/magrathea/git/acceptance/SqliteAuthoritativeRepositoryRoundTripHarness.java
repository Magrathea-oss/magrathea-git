package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** Real-SQLite acceptance harness for the REQ-SQLITE-007 authoritative dual-read slice. */
final class SqliteAuthoritativeRepositoryRoundTripHarness implements AutoCloseable {
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final int PROJECTION_LIMIT = 10;

    private Path temporaryDirectory;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter adapter;
    private GroupId parentGroupId;
    private String parentRoute;
    private Repository admittedRepository;
    private Repository commandResult;
    private Repository reloadedRepository;
    private int reloadEmissionCount;
    private final AtomicInteger commandEmissionCount = new AtomicInteger();
    private final AtomicBoolean authoritativeStateVisibleAtEmission = new AtomicBoolean();
    private List<ProjectionSnapshot> firstProjection;
    private List<ProjectionSnapshot> secondProjection;
    private LegacyFixtureSnapshot matchingLegacyFixture;

    void createMigratedCatalog(String parentGroupIdText, String currentParentRoute)
            throws Exception {
        require(temporaryDirectory == null, "The SQLite fixture was already created");
        parentGroupId = GroupId.of(UUID.fromString(parentGroupIdText));
        parentRoute = currentParentRoute;
        List<String> routeSegments = List.of(currentParentRoute.split("/", -1));
        require(routeSegments.size() == 2,
                "The REQ-SQLITE-007 fixture expects one root and one nested parent group");
        require(routeSegments.stream().noneMatch(String::isBlank),
                "The current parent route contains an empty segment");

        temporaryDirectory = Files.createTempDirectory("req-sqlite-007-");
        Path databaseFile = temporaryDirectory.resolve("authoritative-catalog.sqlite");
        jdbcUrl = "jdbc:sqlite:" + databaseFile;
        adapter = new SqliteNamespaceCatalogAdapter(
                jdbcUrl, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        adapter.initialize().block();

        try (Connection connection = openFixtureConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacyGroup = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement stableGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement legacyReservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                String rootRoute = routeSegments.getFirst();
                String parentSlug = routeSegments.getLast();

                legacyGroup.setString(1, rootRoute);
                legacyGroup.setNull(2, java.sql.Types.VARCHAR);
                legacyGroup.executeUpdate();
                legacyGroup.setString(1, currentParentRoute);
                legacyGroup.setString(2, rootRoute);
                legacyGroup.executeUpdate();

                stableGroup.setString(1, ROOT_GROUP_ID.toString());
                stableGroup.setString(2, rootRoute);
                stableGroup.setString(3, "INSTALLATION_ROOT");
                stableGroup.setNull(4, java.sql.Types.VARCHAR);
                stableGroup.setString(5, rootRoute);
                stableGroup.executeUpdate();
                stableGroup.setString(1, parentGroupId.value().toString());
                stableGroup.setString(2, parentSlug);
                stableGroup.setString(3, ROOT_GROUP_ID.toString());
                stableGroup.setString(4, ROOT_GROUP_ID.toString());
                stableGroup.setString(5, currentParentRoute);
                stableGroup.executeUpdate();

                legacyReservation.setString(1, "INSTALLATION_ROOT");
                legacyReservation.setString(2, rootRoute);
                legacyReservation.executeUpdate();
                legacyReservation.setString(1, rootRoute);
                legacyReservation.setString(2, parentSlug);
                legacyReservation.executeUpdate();
            }
            connection.commit();
        }

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*), MIN(canonical_route)
                        FROM namespace_group_catalog
                        WHERE group_id = ?
                        """)) {
            statement.setString(1, parentGroupId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1,
                        "The migrated catalog does not contain exactly one stable parent GroupId");
                require(parentRoute.equals(result.getString(2)),
                        "The stable parent has a different current canonical route");
            }
        }
    }

    void requireNoLegacyRepository(String repositoryIdText) throws Exception {
        UUID repositoryId = UUID.fromString(repositoryIdText);
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM catalog_repository
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, repositoryId.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 0,
                        "A legacy catalog_repository row already exists for the RepositoryId");
            }
        }
    }

    void admitRepository(DataTable factsTable) {
        List<Map<String, String>> rows = factsTable.asMaps(String.class, String.class);
        require(rows.size() == 1, "REQ-SQLITE-007 admits exactly one Repository");
        Map<String, String> facts = rows.getFirst();
        RepositoryId repositoryId = new RepositoryId(
                UUID.fromString(requireFact(facts, "RepositoryId")));
        GroupId suppliedParentId = GroupId.of(
                UUID.fromString(requireFact(facts, "parent GroupId")));
        RepositoryName repositoryName = new RepositoryName(
                requireFact(facts, "exact RepositoryName"));
        RepositoryKind repositoryKind = RepositoryKind.valueOf(
                requireFact(facts, "RepositoryKind"));
        RepositoryState suppliedState = RepositoryState.valueOf(
                requireFact(facts, "RepositoryState"));
        require(parentGroupId.equals(suppliedParentId),
                "The admitted Repository uses a different stable parent GroupId");
        require(suppliedState == RepositoryState.RECOVERY_REQUIRED,
                "This slice admits only RECOVERY_REQUIRED Repository current state");

        admittedRepository = Repository.admitRecoveryRequired(
                repositoryId, suppliedParentId, repositoryName, repositoryKind);
        requireExactFacts(admittedRepository, repositoryId, suppliedParentId,
                repositoryName, repositoryKind, suppliedState,
                "The domain did not preserve the admitted Repository facts");
    }

    void persistRepository() {
        require(admittedRepository != null, "No domain Repository was admitted");
        Object useCase = newUseCase(
                "works.magrathea.git.namespace.catalog.application.AdmitRepositoryCurrentStateUseCase");
        Mono<?> result = invokeMono(
                useCase, "execute", new Class<?>[] {Repository.class}, admittedRepository);
        Object emitted = result.doOnNext(value -> {
                    commandEmissionCount.incrementAndGet();
                    commandResult = requireRepository(value, "The command result is not a Repository");
                    authoritativeStateVisibleAtEmission.set(authoritativeStateExists());
                })
                .block();
        if (emitted != null && commandResult == null) {
            commandResult = requireRepository(emitted, "The command result is not a Repository");
        }
    }

    void requireAtomicAuthoritativeState() throws Exception {
        require(admittedRepository != null, "No Repository was admitted");
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_repository_catalog repository
                             WHERE repository.repository_id = ?
                               AND repository.parent_group_id = ?
                               AND repository.repository_name = ?
                               AND repository.repository_kind = ?
                               AND repository.repository_state = ?),
                            (SELECT COUNT(*)
                             FROM namespace_stable_sibling_reservation reservation
                             WHERE reservation.parent_group_id = ?
                               AND reservation.admitted_name = ?
                               AND reservation.owner_type = 'REPOSITORY'
                               AND reservation.owner_id = ?),
                            (SELECT COUNT(*)
                             FROM catalog_repository legacy
                             WHERE legacy.repository_id = ?),
                            (SELECT COUNT(*)
                             FROM namespace_sibling_reservation legacy_reservation
                             WHERE legacy_reservation.parent_scope = ?
                               AND legacy_reservation.sibling_slug = ?)
                        """)) {
            String repositoryId = admittedRepository.id().value().toString();
            String parentId = admittedRepository.parentId().value().toString();
            String name = admittedRepository.name().value();
            statement.setString(1, repositoryId);
            statement.setString(2, parentId);
            statement.setString(3, name);
            statement.setString(4, admittedRepository.kind().name());
            statement.setString(5, admittedRepository.state().name());
            statement.setString(6, parentId);
            statement.setString(7, name);
            statement.setString(8, repositoryId);
            statement.setString(9, repositoryId);
            statement.setString(10, parentRoute);
            statement.setString(11, name);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The committed-state query returned no result");
                require(result.getInt(1) == 1,
                        "The authoritative Repository row was not committed exactly once");
                require(result.getInt(2) == 1,
                        "The stable parent/name Repository reservation was not committed exactly once");
                require(result.getInt(3) == 0,
                        "The authoritative command wrote a forbidden legacy catalog_repository row");
                require(result.getInt(4) == 0,
                        "The authoritative command extended the legacy route-keyed reservation");
            }
        }
    }

    void requireOnePostCommitResult() {
        require(commandEmissionCount.get() == 1,
                "The current-state command did not emit exactly one result");
        require(commandResult != null, "The current-state command emitted no committed result");
        require(authoritativeStateVisibleAtEmission.get(),
                "The command emitted before the authoritative row and reservation were committed");
        requireSameRepository(admittedRepository, commandResult,
                "The committed command result changed the Repository facts");
    }

    void reloadRepository(String repositoryIdText) {
        RepositoryId requestedId = new RepositoryId(UUID.fromString(repositoryIdText));
        require(admittedRepository.id().equals(requestedId),
                "The current-state query requested a different RepositoryId");
        Object useCase = newUseCase(
                "works.magrathea.git.namespace.catalog.application.ReloadRepositoryCurrentStateUseCase");
        Mono<?> result = invokeMono(
                useCase, "execute", new Class<?>[] {RepositoryId.class}, requestedId);
        reloadEmissionCount = 0;
        Object emitted = result.doOnNext(value -> reloadEmissionCount++).block();
        reloadedRepository = emitted == null
                ? null
                : requireRepository(emitted, "The current-state query did not emit a Repository");
    }

    void requireExactReloadedRepository() {
        require(reloadEmissionCount == 1,
                "The current-state query did not emit exactly one Repository");
        require(reloadedRepository != null,
                "The current-state query did not reconstruct the Repository");
        requireSameRepository(admittedRepository, reloadedRepository,
                "The reconstructed Repository changed an exact admitted fact");
        require(reloadedRepository.state() == RepositoryState.RECOVERY_REQUIRED,
                "The current-state query fabricated READY state");
    }

    void queryRouteProjection(String parentGroupIdText) {
        GroupId requestedParentId = GroupId.of(UUID.fromString(parentGroupIdText));
        require(parentGroupId.equals(requestedParentId),
                "The route projection requested a different stable parent GroupId");
        firstProjection = executeProjectionQuery(requestedParentId);
    }

    void requireDerivedRoute(
            String expectedCanonicalRoute,
            String expectedParentRoute,
            String expectedRepositoryName) {
        ProjectionSnapshot projection = onlyProjection(firstProjection);
        require(expectedParentRoute.equals(projection.parentRoute()),
                "The projection did not use the current parent canonical route");
        require(expectedRepositoryName.equals(projection.repositoryName().value()),
                "The projection changed the exact RepositoryName");
        require(expectedCanonicalRoute.equals(projection.canonicalRoute()),
                "The projection did not derive the expected canonical route");
        require((expectedParentRoute + "/" + expectedRepositoryName)
                        .equals(projection.canonicalRoute()),
                "The projection route was not derived from parent route plus RepositoryName");
    }

    void requireOneAuthoritativeProjectionWithoutLegacy() throws Exception {
        long matchingItems = firstProjection.stream()
                .filter(item -> item.repositoryId().equals(admittedRepository.id()))
                .count();
        require(matchingItems == 1,
                "The authoritative RepositoryId was not projected exactly once");
        require(firstProjection.size() <= PROJECTION_LIMIT,
                "The route projection exceeded its requested bound");
        requireLegacyRepositoryCount(0);
    }

    void addMatchingLegacyFixture(DataTable rowsTable) throws Exception {
        List<Map<String, String>> rows = rowsTable.asMaps(String.class, String.class);
        require(rows.size() == 1, "The migration fixture must contain exactly one legacy row");
        Map<String, String> row = rows.getFirst();
        matchingLegacyFixture = new LegacyFixtureSnapshot(
                requireFact(row, "repository_id"),
                requireFact(row, "group_path"),
                requireFact(row, "name"),
                requireFact(row, "canonical_path"));
        require(admittedRepository.id().value().toString()
                        .equals(matchingLegacyFixture.repositoryId()),
                "The legacy fixture RepositoryId is not an exact match");
        require(parentRoute.equals(matchingLegacyFixture.groupPath()),
                "The legacy fixture parent route is not an exact match");
        require(admittedRepository.name().value().equals(matchingLegacyFixture.name()),
                "The legacy fixture name is not an exact match");
        require((parentRoute + "/" + admittedRepository.name().value())
                        .equals(matchingLegacyFixture.canonicalPath()),
                "The legacy fixture canonical route is not an exact match");

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO catalog_repository(
                            repository_id, group_path, name, canonical_path)
                        VALUES (?, ?, ?, ?)
                        """)) {
            statement.setString(1, matchingLegacyFixture.repositoryId());
            statement.setString(2, matchingLegacyFixture.groupPath());
            statement.setString(3, matchingLegacyFixture.name());
            statement.setString(4, matchingLegacyFixture.canonicalPath());
            require(statement.executeUpdate() == 1,
                    "The exactly matching legacy migration fixture was not inserted");
        }
        require(matchingLegacyFixture.equals(readLegacyFixture()),
                "The inserted legacy migration fixture changed unexpectedly");
    }

    void queryRouteProjectionAgain() {
        secondProjection = executeProjectionQuery(parentGroupId);
    }

    void requireMatchingOverlapDeduplicated() {
        require(firstProjection != null && secondProjection != null,
                "Both bounded projection snapshots are required");
        require(firstProjection.size() == 1,
                "The first projection did not contain exactly one item");
        require(secondProjection.size() == 1,
                "The matching authoritative/legacy overlap produced a duplicate");
        require(firstProjection.equals(secondProjection),
                "The matching legacy overlap changed the authoritative projection");
    }

    void requireMatchingLegacyFixtureUnchanged() throws Exception {
        require(matchingLegacyFixture != null, "No matching legacy fixture was captured");
        require(matchingLegacyFixture.equals(readLegacyFixture()),
                "The dual-read query mutated the matching legacy catalog_repository row");
        requireLegacyRepositoryCount(1);
    }

    private List<ProjectionSnapshot> executeProjectionQuery(GroupId requestedParentId) {
        Object useCase = newUseCase(
                "works.magrathea.git.namespace.catalog.application.QueryRepositoryRouteProjectionsUseCase");
        Flux<?> results = invokeFlux(
                useCase,
                "execute",
                new Class<?>[] {GroupId.class, int.class},
                requestedParentId,
                PROJECTION_LIMIT);
        List<?> emitted = results.collectList().block();
        require(emitted != null, "The bounded projection query did not complete");
        require(emitted.size() <= PROJECTION_LIMIT,
                "The bounded projection query emitted more than its requested limit");
        List<ProjectionSnapshot> snapshots = new ArrayList<>();
        for (Object projection : emitted) {
            snapshots.add(projectionSnapshot(projection));
        }
        return List.copyOf(snapshots);
    }

    private ProjectionSnapshot projectionSnapshot(Object projection) {
        return new ProjectionSnapshot(
                invokeAccessor(projection, "repositoryId", RepositoryId.class),
                invokeAccessor(projection, "parentGroupId", GroupId.class),
                invokeAccessor(projection, "repositoryName", RepositoryName.class),
                invokeAccessor(projection, "parentRoute", String.class),
                invokeAccessor(projection, "canonicalRoute", String.class));
    }

    private Object newUseCase(String className) {
        try {
            Class<?> type = Class.forName(className);
            Constructor<?> constructor = Stream.of(type.getConstructors())
                    .filter(candidate -> candidate.getParameterCount() == 1)
                    .filter(candidate -> candidate.getParameterTypes()[0].isInstance(adapter))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "The application use case is not delegated to the production SQLite port: "
                                    + className));
            return constructor.newInstance(adapter);
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(
                    "The required REQ-SQLITE-007 application use case is absent: " + className,
                    failure);
        } catch (InstantiationException | IllegalAccessException failure) {
            throw new AssertionError("The application use case could not be constructed", failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private static Mono<?> invokeMono(
            Object target, String methodName, Class<?>[] parameterTypes, Object... arguments) {
        Object result = invoke(target, methodName, parameterTypes, arguments);
        require(result instanceof Mono<?>,
                "The application use case did not preserve singular Mono cardinality");
        return (Mono<?>) result;
    }

    private static Flux<?> invokeFlux(
            Object target, String methodName, Class<?>[] parameterTypes, Object... arguments) {
        Object result = invoke(target, methodName, parameterTypes, arguments);
        require(result instanceof Flux<?>,
                "The bounded projection use case did not preserve Flux 0..N cardinality");
        return (Flux<?>) result;
    }

    private static Object invoke(
            Object target, String methodName, Class<?>[] parameterTypes, Object... arguments) {
        try {
            Method method = target.getClass().getMethod(methodName, parameterTypes);
            return method.invoke(target, arguments);
        } catch (NoSuchMethodException failure) {
            throw new AssertionError(
                    "The required application method is absent: " + methodName, failure);
        } catch (IllegalAccessException failure) {
            throw new AssertionError(
                    "The required application method is not accessible: " + methodName, failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private static RuntimeException propagateInvocationFailure(InvocationTargetException failure) {
        Throwable cause = failure.getCause();
        if (cause instanceof RuntimeException runtimeFailure) {
            return runtimeFailure;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        return new IllegalStateException("Application invocation failed", cause);
    }

    private static <T> T invokeAccessor(Object target, String accessorName, Class<T> type) {
        Objects.requireNonNull(target, "projection");
        try {
            Object value = target.getClass().getMethod(accessorName).invoke(target);
            require(type.isInstance(value),
                    "Projection accessor " + accessorName + " has the wrong type");
            return type.cast(value);
        } catch (NoSuchMethodException | IllegalAccessException failure) {
            throw new AssertionError(
                    "The typed projection is missing accessor " + accessorName, failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private boolean authoritativeStateExists() {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_repository_catalog
                             WHERE repository_id = ?),
                            (SELECT COUNT(*)
                             FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ?
                               AND admitted_name = ?
                               AND owner_type = 'REPOSITORY'
                               AND owner_id = ?)
                        """)) {
            String repositoryId = admittedRepository.id().value().toString();
            statement.setString(1, repositoryId);
            statement.setString(2, admittedRepository.parentId().value().toString());
            statement.setString(3, admittedRepository.name().value());
            statement.setString(4, repositoryId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) == 1 && result.getInt(2) == 1;
            }
        } catch (SQLException failure) {
            throw new AssertionError(
                    "Committed Repository state was not readable when the command emitted",
                    failure);
        }
    }

    private LegacyFixtureSnapshot readLegacyFixture() throws Exception {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_id, group_path, name, canonical_path
                        FROM catalog_repository
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, admittedRepository.id().value().toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The matching legacy fixture is absent");
                LegacyFixtureSnapshot snapshot = new LegacyFixtureSnapshot(
                        result.getString("repository_id"),
                        result.getString("group_path"),
                        result.getString("name"),
                        result.getString("canonical_path"));
                require(!result.next(), "More than one legacy fixture row was returned");
                return snapshot;
            }
        }
    }

    private void requireLegacyRepositoryCount(int expected) throws Exception {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM catalog_repository
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, admittedRepository.id().value().toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == expected,
                        "The legacy Repository row count differs from the scenario");
            }
        }
    }

    private Connection openFixtureConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static ProjectionSnapshot onlyProjection(List<ProjectionSnapshot> projections) {
        require(projections != null && projections.size() == 1,
                "The bounded query did not return exactly one projection");
        return projections.getFirst();
    }

    private static Repository requireRepository(Object value, String message) {
        require(value instanceof Repository, message);
        return (Repository) value;
    }

    private static void requireSameRepository(
            Repository expected, Repository actual, String message) {
        requireExactFacts(actual, expected.id(), expected.parentId(), expected.name(),
                expected.kind(), expected.state(), message);
    }

    private static void requireExactFacts(
            Repository actual,
            RepositoryId expectedId,
            GroupId expectedParentId,
            RepositoryName expectedName,
            RepositoryKind expectedKind,
            RepositoryState expectedState,
            String message) {
        require(actual != null
                        && expectedId.equals(actual.id())
                        && expectedParentId.equals(actual.parentId())
                        && expectedName.equals(actual.name())
                        && expectedKind == actual.kind()
                        && expectedState == actual.state(),
                message);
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

    private record ProjectionSnapshot(
            RepositoryId repositoryId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            String parentRoute,
            String canonicalRoute) {
    }

    private record LegacyFixtureSnapshot(
            String repositoryId,
            String groupPath,
            String name,
            String canonicalPath) {
    }
}
