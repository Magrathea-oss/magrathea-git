package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import works.magrathea.git.namespace.catalog.application.AdmitLegacyVanillaRepositoryUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.LegacyVanillaAdmissionResult;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryCatalogIntegrityException;

/** Real-SQLite semantic harness for exact REQ-SQLITE-009 admission and replay. */
final class SqliteLegacyVanillaAdmissionHarness implements AutoCloseable {

    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final List<String> SNAPSHOT_TABLES = List.of(
            "catalog_repository",
            "namespace_group",
            "namespace_group_catalog",
            "namespace_sibling_reservation",
            "vanilla_repository_provisioning",
            "repository_governance_metadata",
            "namespace_repository_catalog",
            "namespace_stable_sibling_reservation");
    private static final List<String> FORBIDDEN_INSPECTION_MARKERS = List.of(
            "current_group_permission_grant",
            "current_repository_permission_grant",
            "permission_grant",
            "ssh_key_probe",
            "git_state_probe");

    private Path temporaryDirectory;
    private String directJdbcUrl;
    private RecordingSqliteDriver recordingDriver;
    private SqliteNamespaceCatalogAdapter adapter;
    private RepositoryId repositoryId;
    private String parentRoute;
    private RepositoryName repositoryName;
    private String canonicalRoute;
    private GroupId parentGroupId;
    private String principalId;
    private String keyFingerprint;
    private Object admissionUseCase;
    private Object admittedResult;
    private Object replayedResult;
    private int admittedEmissionCount;
    private int replayedEmissionCount;
    private boolean committedStateVisibleAtAdmittedEmission;
    private boolean committedStateVisibleAtReplayedEmission;
    private boolean commitObservedBeforeAdmittedEmission;
    private boolean commitObservedBeforeReplayedEmission;
    private JdbcRecording admittedRecording;
    private JdbcRecording replayedRecording;
    private SourceSnapshot sourceBaseline;
    private ForbiddenStateSnapshot forbiddenStateBaseline;
    private Signal<LegacyVanillaAdmissionResult> parentAdmissionOutcome;
    private boolean secondParentInserted;

    void introduceParentDefect(String defect) throws SQLException {
        String id = parentGroupId.value().toString();
        switch (defect) {
            case "no group at the parent route" -> changeParentFixture(
                    "UPDATE namespace_group_catalog SET canonical_route = ? WHERE group_id = ?",
                    parentRoute + "-elsewhere", id);
            case "parent row without an ID" -> changeParentFixture(
                    "UPDATE namespace_group_catalog SET group_id = NULL WHERE group_id = ?", id);
            case "noncanonical parent ID" -> changeParentFixture(
                    "UPDATE namespace_group_catalog SET group_id = upper(group_id) WHERE group_id = ?", id);
            case "two groups at the parent route", "same parent UUID spelled differently elsewhere" -> {
                boolean sameRoute = defect.equals("two groups at the parent route");
                changeParentFixture("""
                        INSERT INTO namespace_group_catalog(group_id, slug, scope, parent_group_id, canonical_route)
                        SELECT ?, 'other-parent', scope, parent_group_id, ?
                        FROM namespace_group_catalog WHERE group_id = ?
                        """, sameRoute ? "b27690e2-76b2-4b9d-9aaf-845fb1c75569" : id.toUpperCase(java.util.Locale.ROOT),
                        sameRoute ? parentRoute : parentRoute + "-elsewhere", id);
                secondParentInserted = true;
            }
            default -> throw new IllegalArgumentException("Unknown parent fixture: " + defect);
        }
        sourceBaseline = readSourceSnapshot();
        recordingDriver.reset();
    }

    void requestParentAdmission() {
        parentAdmissionOutcome = new AdmitLegacyVanillaRepositoryUseCase(adapter)
                .execute(repositoryId).materialize().block();
    }

    void requireInvalidParentEvidence() {
        require(parentAdmissionOutcome.getThrowable() instanceof RepositoryCatalogIntegrityException failure
                        && failure.reason() == RepositoryCatalogIntegrityException.Reason.LEGACY_VANILLA_EVIDENCE_INVALID
                        && failure.repositoryId().equals(repositoryId),
                "Expected invalid legacy evidence for the requested repository, received " + parentAdmissionOutcome);
    }

    void requireNoRejectedAdmissionWrites() throws Exception {
        JdbcRecording recording = recordingDriver.snapshot();
        require(recording.dml().isEmpty() && recording.commits() == 0 && recording.rollbacks() == 1,
                "Invalid parent evidence must roll back before the first write");
        requireSourceRowsUnchanged();
        require(targetStateCounts().equals(new TargetStateCounts(0, 0)),
                "Invalid parent evidence left an authoritative repository or stable reservation");
    }

    void restoreParentAndRetry() throws SQLException {
        if (secondParentInserted) {
            changeParentFixture("DELETE FROM namespace_group_catalog WHERE parent_group_id = ? AND slug = 'other-parent'",
                    ROOT_GROUP_ID.toString());
        } else {
            changeParentFixture("""
                    UPDATE namespace_group_catalog SET group_id = ?, canonical_route = ?
                    WHERE parent_group_id = ? AND slug = ?
                    """, parentGroupId.value().toString(), parentRoute, ROOT_GROUP_ID.toString(),
                    parentRoute.substring(parentRoute.lastIndexOf('/') + 1));
        }
        recordingDriver.reset();
        requestAdmission(repositoryId.value().toString());
    }

    private void changeParentFixture(String sql, String... parameters) throws SQLException {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setString(index + 1, parameters[index]);
            }
            require(statement.executeUpdate() == 1, "Expected to change exactly one parent fixture row");
        }
    }

    void createCanonicalLegacyRepository(DataTable table) throws Exception {
        Map<String, String> row = onlyRow(table, "canonical legacy repository");
        String repositoryIdText = requireFact(row, "repository_id");
        UUID parsedRepositoryId = requireCanonicalUuid(repositoryIdText, "legacy RepositoryId");
        repositoryId = new RepositoryId(parsedRepositoryId);
        parentRoute = requireFact(row, "group_path");
        repositoryName = new RepositoryName(requireFact(row, "name"));
        canonicalRoute = requireFact(row, "canonical_path");
        require(!parentRoute.isBlank(), "The legacy parent route must not be blank");
        require((parentRoute + "/" + repositoryName.value()).equals(canonicalRoute),
                "The legacy canonical_path is not exactly group_path/name");

        temporaryDirectory = Files.createTempDirectory("req-sqlite-009-");
        directJdbcUrl = "jdbc:sqlite:"
                + temporaryDirectory.resolve("legacy-vanilla-admission.sqlite");
        recordingDriver = RecordingSqliteDriver.register(directJdbcUrl);
        adapter = new SqliteNamespaceCatalogAdapter(
                recordingDriver.recordingUrl(), DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        adapter.initialize().block();

        List<String> segments = List.of(parentRoute.split("/", -1));
        require(segments.size() >= 2 && segments.stream().noneMatch(String::isBlank),
                "The legacy parent route must contain canonical nonblank segments");
        try (Connection connection = openFixtureConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement group = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement repository = connection.prepareStatement("""
                            INSERT INTO catalog_repository(
                                repository_id, group_path, name, canonical_path)
                            VALUES (?, ?, ?, ?)
                            """)) {
                String previous = null;
                for (int length = 1; length <= segments.size(); length++) {
                    String route = String.join("/", segments.subList(0, length));
                    group.setString(1, route);
                    if (previous == null) {
                        group.setNull(2, java.sql.Types.VARCHAR);
                    } else {
                        group.setString(2, previous);
                    }
                    require(group.executeUpdate() == 1,
                            "The legacy group hierarchy was not inserted exactly once");
                    previous = route;
                }
                repository.setString(1, repositoryIdText);
                repository.setString(2, parentRoute);
                repository.setString(3, repositoryName.value());
                repository.setString(4, canonicalRoute);
                require(repository.executeUpdate() == 1,
                        "The canonical legacy Repository row was not inserted");
            }
            connection.commit();
        }

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*),
                               SUM(CASE WHEN repository_id = ?
                                            AND group_path = ?
                                            AND name = ?
                                            AND canonical_path = ?
                                        THEN 1 ELSE 0 END)
                        FROM catalog_repository
                        """)) {
            statement.setString(1, repositoryIdText);
            statement.setString(2, parentRoute);
            statement.setString(3, repositoryName.value());
            statement.setString(4, canonicalRoute);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1 && result.getInt(2) == 1,
                        "The migrated catalog does not contain exactly the canonical legacy row");
            }
        }
    }

    void mapStableParentAndReserveRoute(DataTable table) throws Exception {
        Map<String, String> row = onlyRow(table, "stable parent and route reservation");
        String expectedParentRoute = requireFact(row, "parent canonical route");
        require(parentRoute.equals(expectedParentRoute),
                "The stable parent route differs from the legacy group_path");
        String parentGroupIdText = requireFact(row, "stable parent GroupId");
        parentGroupId = GroupId.of(requireCanonicalUuid(
                parentGroupIdText, "stable parent GroupId"));
        String reservationScope = requireFact(row, "reservation parent_scope");
        String reservationSlug = requireFact(row, "reservation sibling_slug");
        require(parentRoute.equals(reservationScope),
                "The route-keyed reservation uses another parent scope");
        require(repositoryName.value().equals(reservationSlug),
                "The route-keyed reservation uses another exact name");

        List<String> routeSegments = List.of(parentRoute.split("/", -1));
        String rootRoute = routeSegments.getFirst();
        String parentSlug = routeSegments.getLast();
        try (Connection connection = openFixtureConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement stableGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement reservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                stableGroup.setString(1, ROOT_GROUP_ID.toString());
                stableGroup.setString(2, rootRoute);
                stableGroup.setString(3, "INSTALLATION_ROOT");
                stableGroup.setNull(4, java.sql.Types.VARCHAR);
                stableGroup.setString(5, rootRoute);
                require(stableGroup.executeUpdate() == 1,
                        "The stable root Group fixture was not inserted");

                stableGroup.setString(1, parentGroupId.value().toString());
                stableGroup.setString(2, parentSlug);
                stableGroup.setString(3, ROOT_GROUP_ID.toString());
                stableGroup.setString(4, ROOT_GROUP_ID.toString());
                stableGroup.setString(5, parentRoute);
                require(stableGroup.executeUpdate() == 1,
                        "The stable parent Group fixture was not inserted");

                reservation.setString(1, reservationScope);
                reservation.setString(2, reservationSlug);
                require(reservation.executeUpdate() == 1,
                        "The coherent route-keyed reservation was not inserted");
            }
            connection.commit();
        }

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_group_catalog
                             WHERE canonical_route = ? AND group_id = ?),
                            (SELECT COUNT(*)
                             FROM namespace_group_catalog
                             WHERE canonical_route = ?),
                            (SELECT COUNT(*)
                             FROM namespace_sibling_reservation
                             WHERE parent_scope = ? AND sibling_slug = ?)
                        """)) {
            statement.setString(1, parentRoute);
            statement.setString(2, parentGroupId.value().toString());
            statement.setString(3, parentRoute);
            statement.setString(4, parentRoute);
            statement.setString(5, repositoryName.value());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 1
                                && result.getInt(2) == 1
                                && result.getInt(3) == 1,
                        "The stable parent mapping or route reservation is not unique and coherent");
            }
        }
    }

    void requireNoCompetingChildOrRepositoryClaim() throws Exception {
        require(parentGroupId != null, "The stable parent mapping has not been created");
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_group
                             WHERE path = ?),
                            (SELECT COUNT(*)
                             FROM namespace_group_catalog
                             WHERE canonical_route = ?
                                OR (parent_group_id = ? AND slug = ?)),
                            (SELECT COUNT(*)
                             FROM catalog_repository
                             WHERE repository_id <> ?
                               AND ((group_path = ? AND name = ?)
                                    OR canonical_path = ?))
                        """)) {
            statement.setString(1, canonicalRoute);
            statement.setString(2, canonicalRoute);
            statement.setString(3, parentGroupId.value().toString());
            statement.setString(4, repositoryName.value());
            statement.setString(5, repositoryId.value().toString());
            statement.setString(6, parentRoute);
            statement.setString(7, repositoryName.value());
            statement.setString(8, canonicalRoute);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 0
                                && result.getInt(2) == 0
                                && result.getInt(3) == 0,
                        "A child Group or another Repository already claims the exact route/name");
            }
        }
    }

    void addExactVanillaProvisioning(DataTable table) throws Exception {
        Map<String, String> row = onlyRow(table, "VANILLA provisioning evidence");
        String evidenceRepositoryId = requireFact(row, "repository_id");
        String evidencePath = requireFact(row, "canonical_path");
        principalId = requireFact(row, "principal_id");
        keyFingerprint = requireFact(row, "key_fingerprint");
        require(repositoryId.value().toString().equals(evidenceRepositoryId),
                "Provisioning evidence refers to another RepositoryId");
        require(canonicalRoute.equals(evidencePath),
                "Provisioning evidence refers to another canonical path");
        require(!principalId.isBlank(), "The exact provisioning principal must be nonblank");
        require(keyFingerprint.matches("[0-9a-f]{64}"),
                "The provisioning fingerprint must be 64 lowercase hexadecimal characters");

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO vanilla_repository_provisioning(
                            repository_id, canonical_path, principal_id, key_fingerprint)
                        VALUES (?, ?, ?, ?)
                        """)) {
            statement.setString(1, evidenceRepositoryId);
            statement.setString(2, evidencePath);
            statement.setString(3, principalId);
            statement.setString(4, keyFingerprint);
            require(statement.executeUpdate() == 1,
                    "The exact VANILLA provisioning evidence was not inserted");
        }

        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_id, canonical_path, principal_id, key_fingerprint
                        FROM vanilla_repository_provisioning
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The VANILLA provisioning row is absent");
                require(evidenceRepositoryId.equals(result.getString(1))
                                && evidencePath.equals(result.getString(2))
                                && principalId.equals(result.getString(3))
                                && keyFingerprint.equals(result.getString(4)),
                        "The VANILLA provisioning row changed an exact evidence value");
                require(!result.next(), "More than one VANILLA provisioning row exists");
            }
        }
    }

    void requireNoGovernanceOrAdmissionState() throws Exception {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM repository_governance_metadata
                             WHERE repository_id = ?),
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ?
                                OR (parent_group_id = ? AND repository_name = ?)),
                            (SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                             WHERE owner_id = ?
                                OR (parent_group_id = ? AND admitted_name = ?))
                        """)) {
            String id = repositoryId.value().toString();
            String parentId = parentGroupId.value().toString();
            String name = repositoryName.value();
            statement.setString(1, id);
            statement.setString(2, id);
            statement.setString(3, parentId);
            statement.setString(4, name);
            statement.setString(5, id);
            statement.setString(6, parentId);
            statement.setString(7, name);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 0
                                && result.getInt(2) == 0
                                && result.getInt(3) == 0,
                        "Governed evidence or partial authoritative admission state already exists");
            }
        }

        installForbiddenInspectionSentinels();
        sourceBaseline = readSourceSnapshot();
        forbiddenStateBaseline = readForbiddenState();
        recordingDriver.reset();
    }

    void requestAdmission(String repositoryIdText) {
        require(repositoryId.equals(new RepositoryId(
                        requireCanonicalUuid(repositoryIdText, "requested RepositoryId"))),
                "Admission requested another RepositoryId");
        admissionUseCase = newAdmissionUseCase();
        Mono<?> result = invokeAdmission(admissionUseCase, repositoryId);
        admittedEmissionCount = 0;
        Object emitted = result.doOnNext(value -> {
                    admittedEmissionCount++;
                    commitObservedBeforeAdmittedEmission = recordingDriver.commitCount() == 1;
                    committedStateVisibleAtAdmittedEmission = authoritativeStateExists();
                })
                .block();
        admittedResult = emitted;
        admittedRecording = recordingDriver.snapshot();
    }

    void requireOneSnapshotValidation() {
        requireSingleTransactionalSnapshot(admittedRecording, "first admission");
    }

    void requireConstructedAggregate(DataTable table) {
        Repository actual = repositoryFrom(admittedResult);
        Map<String, String> row = onlyRow(table, "admitted aggregate facts");
        RepositoryId expectedId = new RepositoryId(requireCanonicalUuid(
                requireFact(row, "RepositoryId"), "expected RepositoryId"));
        GroupId expectedParentId = GroupId.of(requireCanonicalUuid(
                requireFact(row, "parent GroupId"), "expected parent GroupId"));
        RepositoryName expectedName = new RepositoryName(
                requireFact(row, "exact RepositoryName"));
        RepositoryKind expectedKind = RepositoryKind.valueOf(
                requireFact(row, "RepositoryKind"));
        RepositoryState expectedState = RepositoryState.valueOf(
                requireFact(row, "RepositoryState"));
        requireExactRepository(actual, expectedId, expectedParentId, expectedName,
                expectedKind, expectedState,
                "The approved domain admission path did not preserve exact aggregate facts");
    }

    void requireAtomicCommit(DataTable table) throws Exception {
        Map<String, String> row = onlyRow(table, "stable-ID reservation");
        require(parentGroupId.value().toString().equals(requireFact(row, "parent_group_id")),
                "The committed reservation uses another parent GroupId");
        require(repositoryName.value().equals(requireFact(row, "admitted_name")),
                "The committed reservation uses another exact name");
        require("REPOSITORY".equals(requireFact(row, "owner_type")),
                "The committed reservation owner type is not REPOSITORY");
        require(repositoryId.value().toString().equals(requireFact(row, "owner_id")),
                "The committed reservation uses another owner ID");
        requireExactTargetState();
        require(admittedRecording.dml().size() == 2,
                "The first admission did not perform exactly the two authoritative inserts");
        require(admittedRecording.hasDml("insert", "namespace_repository_catalog"),
                "The first transaction did not insert the authoritative Repository row");
        require(admittedRecording.hasDml("insert", "namespace_stable_sibling_reservation"),
                "The first transaction did not insert the stable-ID reservation");
        require(admittedRecording.commits() == 1 && admittedRecording.rollbacks() == 0,
                "The first admission did not commit exactly one successful transaction");
    }

    void requireAdmittedResult(String expectedOutcome) {
        require(admittedEmissionCount == 1,
                "The first admission did not emit exactly one singular result");
        require(expectedOutcome.equals(effectName(admittedResult)),
                "The first admission emitted another outcome");
        require(commitObservedBeforeAdmittedEmission,
                "The ADMITTED result was emitted before the transaction commit was observed");
        require(committedStateVisibleAtAdmittedEmission,
                "The ADMITTED result was emitted before both committed rows were externally visible");
        requireExactRepository(repositoryFrom(admittedResult), repositoryId, parentGroupId,
                repositoryName, RepositoryKind.VANILLA, RepositoryState.RECOVERY_REQUIRED,
                "The ADMITTED result changed aggregate facts");
    }

    void requireSourceRowsUnchanged() throws Exception {
        require(sourceBaseline != null, "The source-evidence baseline was not captured");
        require(sourceBaseline.equals(readSourceSnapshot()),
                "Admission changed a source or evidence row");
    }

    void requireNoForbiddenInspection() throws Exception {
        requireNoForbiddenInspection(admittedRecording, "first admission");
        require(forbiddenStateBaseline.equals(readForbiddenState()),
                "Admission changed a permission, SSH-key, or Git-state sentinel");
    }

    void requireNoReadinessOrReadyState() throws Exception {
        Repository admitted = repositoryFrom(admittedResult);
        require(admitted.state() == RepositoryState.RECOVERY_REQUIRED,
                "Admission inferred READY aggregate state");
        require(databaseRepositoryState().equals(RepositoryState.RECOVERY_REQUIRED.name()),
                "Admission persisted READY instead of RECOVERY_REQUIRED");
        Method execute = findExecuteMethod(admissionUseCase.getClass());
        require(List.of(execute.getParameterTypes()).equals(List.of(RepositoryId.class)),
                "The admission use case requested readiness verification input");
        require(admittedRecording.sql().stream()
                        .map(String::toLowerCase)
                        .noneMatch(sql -> sql.contains("readiness") || sql.contains("'ready'")),
                "The admission transaction requested readiness verification or READY state");
    }

    void requestAdmissionAgain() {
        require(repositoryId != null, "No stable RepositoryId is available for exact replay");
        recordingDriver.reset();
        replayedEmissionCount = 0;
        Object emitted = invokeAdmission(admissionUseCase, repositoryId)
                .doOnNext(value -> {
                    replayedEmissionCount++;
                    commitObservedBeforeReplayedEmission = recordingDriver.commitCount() == 1;
                    committedStateVisibleAtReplayedEmission = authoritativeStateExists();
                })
                .block();
        replayedResult = emitted;
        replayedRecording = recordingDriver.snapshot();
    }

    void requireReplayedResult(String expectedOutcome) {
        require(replayedEmissionCount == 1,
                "Exact replay did not emit exactly one singular result");
        require(expectedOutcome.equals(effectName(replayedResult)),
                "Exact replay emitted another outcome");
        requireSameRepository(repositoryFrom(admittedResult), repositoryFrom(replayedResult),
                "REPLAYED aggregate facts differ from ADMITTED aggregate facts");
        require(commitObservedBeforeReplayedEmission,
                "The REPLAYED result was emitted before its validating transaction completed");
        require(committedStateVisibleAtReplayedEmission,
                "The REPLAYED result was emitted without exact committed admission state");
        requireSingleTransactionalSnapshot(replayedRecording, "exact replay");
    }

    void requireZeroReplayDml() throws Exception {
        require(replayedRecording.dml().isEmpty(),
                "Exact replay performed an INSERT, UPDATE, or DELETE");
        require(replayedRecording.commits() == 1 && replayedRecording.rollbacks() == 0,
                "Exact replay did not complete one read-only validating transaction");
        requireExactTargetState();
    }

    void requireFirstSourceSnapshotStillExact() throws Exception {
        requireSourceRowsUnchanged();
        requireNoForbiddenInspection(replayedRecording, "exact replay");
        require(forbiddenStateBaseline.equals(readForbiddenState()),
                "Exact replay changed a permission, SSH-key, or Git-state sentinel");
    }

    private void installForbiddenInspectionSentinels() throws Exception {
        try (Connection connection = openFixtureConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement groupGrant = connection.prepareStatement("""
                            INSERT INTO current_group_permission_grant(
                                principal_id, group_id, permission)
                            VALUES ('admission-read-probe', ?, 'REPOSITORY_READ')
                            """);
                    PreparedStatement repositoryGrant = connection.prepareStatement("""
                            INSERT INTO current_repository_permission_grant(
                                principal_id, repository_id, permission)
                            VALUES ('admission-read-probe', ?, 'REPOSITORY_READ')
                            """);
                    Statement statement = connection.createStatement()) {
                groupGrant.setString(1, parentGroupId.value().toString());
                groupGrant.executeUpdate();
                repositoryGrant.setString(1, repositoryId.value().toString());
                repositoryGrant.executeUpdate();
                statement.executeUpdate("""
                        CREATE TABLE ssh_key_probe (
                            principal_id TEXT PRIMARY KEY,
                            fingerprint TEXT NOT NULL)
                        """);
                statement.executeUpdate("""
                        INSERT INTO ssh_key_probe(principal_id, fingerprint)
                        VALUES ('admission-read-probe', 'must-not-be-inspected')
                        """);
                statement.executeUpdate("""
                        CREATE TABLE git_state_probe (
                            repository_id TEXT PRIMARY KEY,
                            state TEXT NOT NULL)
                        """);
                statement.executeUpdate("""
                        INSERT INTO git_state_probe(repository_id, state)
                        VALUES ('6f73a6dd-9f4e-4b47-8615-e38b68d01a4c',
                                'must-not-be-inspected')
                        """);
            }
            connection.commit();
        }
    }

    private Object newAdmissionUseCase() {
        String className =
                "works.magrathea.git.namespace.catalog.application.AdmitLegacyVanillaRepositoryUseCase";
        try {
            Class<?> type = Class.forName(className);
            Constructor<?> constructor = Stream.of(type.getConstructors())
                    .filter(candidate -> candidate.getParameterCount() == 1)
                    .filter(candidate -> candidate.getParameterTypes()[0].isInstance(adapter))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "The REQ-SQLITE-009 use case does not delegate to the production SQLite admission port"));
            return constructor.newInstance(adapter);
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(
                    "The required REQ-SQLITE-009 application use case is absent: " + className,
                    failure);
        } catch (InstantiationException | IllegalAccessException failure) {
            throw new AssertionError("The admission use case could not be constructed", failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private static Mono<?> invokeAdmission(Object useCase, RepositoryId requestedId) {
        try {
            Object result = findExecuteMethod(useCase.getClass()).invoke(useCase, requestedId);
            require(result instanceof Mono<?>,
                    "Legacy Repository admission did not preserve singular Mono cardinality");
            return (Mono<?>) result;
        } catch (IllegalAccessException failure) {
            throw new AssertionError("The admission use-case method is not accessible", failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private static Method findExecuteMethod(Class<?> type) {
        try {
            return type.getMethod("execute", RepositoryId.class);
        } catch (NoSuchMethodException failure) {
            throw new AssertionError(
                    "The required execute(RepositoryId) admission method is absent", failure);
        }
    }

    private static Repository repositoryFrom(Object result) {
        require(result != null, "The admission result is absent");
        try {
            Object repository = result.getClass().getMethod("repository").invoke(result);
            require(repository instanceof Repository,
                    "The admission result does not carry a Repository aggregate");
            return (Repository) repository;
        } catch (NoSuchMethodException | IllegalAccessException failure) {
            throw new AssertionError(
                    "The typed admission result is missing Repository repository()", failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private static String effectName(Object result) {
        require(result != null, "The admission result is absent");
        try {
            Object effect = result.getClass().getMethod("effect").invoke(result);
            require(effect instanceof Enum<?>,
                    "The admission result effect is not a closed enum");
            return ((Enum<?>) effect).name();
        } catch (NoSuchMethodException | IllegalAccessException failure) {
            throw new AssertionError(
                    "The typed admission result is missing Effect effect()", failure);
        } catch (InvocationTargetException failure) {
            throw propagateInvocationFailure(failure);
        }
    }

    private void requireSingleTransactionalSnapshot(JdbcRecording recording, String operation) {
        require(recording != null, "No JDBC recording exists for " + operation);
        require(recording.connectionCount() == 1,
                operation + " opened more than one SQLite connection/snapshot");
        require(recording.autoCommitDisabled() == 1,
                operation + " did not establish exactly one explicit transaction");
        require(recording.commits() == 1 && recording.rollbacks() == 0,
                operation + " did not complete one successful transaction");
        require(recording.firstIndex(JdbcOperationKind.AUTO_COMMIT_DISABLED)
                        < recording.firstIndex(JdbcOperationKind.READ),
                operation + " read evidence before starting its transaction snapshot");
        require(recording.lastReadOrDmlIndex()
                        < recording.firstIndex(JdbcOperationKind.COMMIT),
                operation + " committed before completing its validation and effects");
        for (String table : SNAPSHOT_TABLES) {
            require(recording.readsTable(table),
                    operation + " did not validate " + table + " in the one snapshot");
        }
    }

    private static void requireNoForbiddenInspection(
            JdbcRecording recording, String operation) {
        for (String sql : recording.readSql()) {
            String normalized = sql.toLowerCase();
            for (String marker : FORBIDDEN_INSPECTION_MARKERS) {
                require(!normalized.contains(marker),
                        operation + " inspected forbidden permission, SSH-key, or Git state");
            }
        }
    }

    private boolean authoritativeStateExists() {
        try {
            return targetStateCounts().equals(new TargetStateCounts(1, 1));
        } catch (SQLException failure) {
            throw new AssertionError(
                    "Committed admission state was not readable when the result emitted", failure);
        }
    }

    private void requireExactTargetState() throws Exception {
        require(targetStateCounts().equals(new TargetStateCounts(1, 1)),
                "The database does not contain exactly one authoritative row and reservation");
        require(RepositoryState.RECOVERY_REQUIRED.name().equals(databaseRepositoryState()),
                "The authoritative Repository state is not RECOVERY_REQUIRED");
    }

    private TargetStateCounts targetStateCounts() throws SQLException {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_repository_catalog
                             WHERE repository_id = ?
                               AND parent_group_id = ?
                               AND repository_name = ?
                               AND repository_kind = 'VANILLA'
                               AND repository_state = 'RECOVERY_REQUIRED'),
                            (SELECT COUNT(*)
                             FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ?
                               AND admitted_name = ?
                               AND owner_type = 'REPOSITORY'
                               AND owner_id = ?)
                        """)) {
            String id = repositoryId.value().toString();
            String parentId = parentGroupId.value().toString();
            String name = repositoryName.value();
            statement.setString(1, id);
            statement.setString(2, parentId);
            statement.setString(3, name);
            statement.setString(4, parentId);
            statement.setString(5, name);
            statement.setString(6, id);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The target-state count query returned no row");
                return new TargetStateCounts(result.getInt(1), result.getInt(2));
            }
        }
    }

    private String databaseRepositoryState() throws SQLException {
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_state
                        FROM namespace_repository_catalog
                        WHERE repository_id = ?
                        """)) {
            statement.setString(1, repositoryId.value().toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The authoritative Repository row is absent");
                String state = result.getString(1);
                require(!result.next(), "More than one authoritative Repository row exists");
                return state;
            }
        }
    }

    private SourceSnapshot readSourceSnapshot() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = openFixtureConnection()) {
            appendRows(connection, rows, "namespace_group", """
                    SELECT path, parent_path
                    FROM namespace_group
                    ORDER BY path
                    """, 2);
            appendRows(connection, rows, "namespace_group_catalog", """
                    SELECT group_id, slug, scope, parent_group_id, canonical_route
                    FROM namespace_group_catalog
                    ORDER BY group_id
                    """, 5);
            appendRows(connection, rows, "catalog_repository", """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository
                    ORDER BY repository_id
                    """, 4);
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
        }
        return new SourceSnapshot(List.copyOf(rows));
    }

    private ForbiddenStateSnapshot readForbiddenState() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = openFixtureConnection()) {
            appendRows(connection, rows, "current_group_permission_grant", """
                    SELECT principal_id, group_id, permission
                    FROM current_group_permission_grant
                    ORDER BY principal_id, group_id, permission
                    """, 3);
            appendRows(connection, rows, "current_repository_permission_grant", """
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    ORDER BY principal_id, repository_id, permission
                    """, 3);
            appendRows(connection, rows, "ssh_key_probe", """
                    SELECT principal_id, fingerprint
                    FROM ssh_key_probe
                    ORDER BY principal_id
                    """, 2);
            appendRows(connection, rows, "git_state_probe", """
                    SELECT repository_id, state
                    FROM git_state_probe
                    ORDER BY repository_id
                    """, 2);
        }
        return new ForbiddenStateSnapshot(List.copyOf(rows));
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

    private Connection openFixtureConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(directJdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static Map<String, String> onlyRow(DataTable table, String description) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1, "REQ-SQLITE-009 requires exactly one " + description + " row");
        return rows.getFirst();
    }

    private static String requireFact(Map<String, String> facts, String key) {
        String value = facts.get(key);
        require(value != null, "The data table is missing column " + key);
        return value;
    }

    private static UUID requireCanonicalUuid(String text, String description) {
        UUID value = UUID.fromString(text);
        require(value.toString().equals(text), description + " is not canonical lowercase UUID text");
        return value;
    }

    private static void requireSameRepository(
            Repository expected, Repository actual, String message) {
        requireExactRepository(actual, expected.id(), expected.parentId(), expected.name(),
                expected.kind(), expected.state(), message);
    }

    private static void requireExactRepository(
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
        if (recordingDriver != null) {
            recordingDriver.close();
            recordingDriver = null;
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

    private record SourceSnapshot(List<String> rows) {
    }

    private record ForbiddenStateSnapshot(List<String> rows) {
    }

    private record TargetStateCounts(int repositoryRows, int reservationRows) {
    }

    private enum JdbcOperationKind {
        CONNECTION_OPEN,
        AUTO_COMMIT_DISABLED,
        READ,
        INSERT,
        UPDATE,
        DELETE,
        DDL,
        OTHER,
        COMMIT,
        ROLLBACK,
        CONNECTION_CLOSE
    }

    private record JdbcOperation(long connectionId, JdbcOperationKind kind, String sql) {
    }

    private record JdbcRecording(List<JdbcOperation> operations) {

        JdbcRecording {
            operations = List.copyOf(operations);
        }

        long connectionCount() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.CONNECTION_OPEN)
                    .map(JdbcOperation::connectionId)
                    .distinct()
                    .count();
        }

        long autoCommitDisabled() {
            return count(JdbcOperationKind.AUTO_COMMIT_DISABLED);
        }

        long commits() {
            return count(JdbcOperationKind.COMMIT);
        }

        long rollbacks() {
            return count(JdbcOperationKind.ROLLBACK);
        }

        List<JdbcOperation> dml() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.INSERT
                            || operation.kind() == JdbcOperationKind.UPDATE
                            || operation.kind() == JdbcOperationKind.DELETE)
                    .toList();
        }

        List<String> readSql() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.READ)
                    .map(JdbcOperation::sql)
                    .toList();
        }

        List<String> sql() {
            return operations.stream()
                    .map(JdbcOperation::sql)
                    .filter(Objects::nonNull)
                    .toList();
        }

        boolean readsTable(String table) {
            Pattern tableName = Pattern.compile("(?s).*\\b" + Pattern.quote(table) + "\\b.*",
                    Pattern.CASE_INSENSITIVE);
            return readSql().stream().anyMatch(sql -> tableName.matcher(sql).matches());
        }

        boolean hasDml(String operation, String table) {
            String expectedKind = operation.toUpperCase();
            return dml().stream().anyMatch(item -> item.kind().name().equals(expectedKind)
                    && item.sql().toLowerCase().contains(table.toLowerCase()));
        }

        int firstIndex(JdbcOperationKind kind) {
            for (int index = 0; index < operations.size(); index++) {
                if (operations.get(index).kind() == kind) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }

        int lastReadOrDmlIndex() {
            int last = -1;
            for (int index = 0; index < operations.size(); index++) {
                JdbcOperationKind kind = operations.get(index).kind();
                if (kind == JdbcOperationKind.READ
                        || kind == JdbcOperationKind.INSERT
                        || kind == JdbcOperationKind.UPDATE
                        || kind == JdbcOperationKind.DELETE) {
                    last = index;
                }
            }
            return last;
        }

        private long count(JdbcOperationKind kind) {
            return operations.stream().filter(operation -> operation.kind() == kind).count();
        }
    }

    /** JDBC proxy recording only production-adapter connections for this scenario. */
    private static final class RecordingSqliteDriver implements Driver, AutoCloseable {

        private static final String PREFIX = "jdbc:req-sqlite-009:";

        private final Driver delegate;
        private final String directUrl;
        private final List<JdbcOperation> operations = new ArrayList<>();
        private long connectionSequence;

        private RecordingSqliteDriver(Driver delegate, String directUrl) {
            this.delegate = delegate;
            this.directUrl = directUrl;
        }

        static RecordingSqliteDriver register(String directUrl) throws Exception {
            Driver sqlite = (Driver) Class.forName("org.sqlite.JDBC")
                    .getConstructor()
                    .newInstance();
            RecordingSqliteDriver recording = new RecordingSqliteDriver(sqlite, directUrl);
            DriverManager.registerDriver(recording);
            return recording;
        }

        String recordingUrl() {
            return PREFIX + directUrl;
        }

        synchronized void reset() {
            operations.clear();
        }

        synchronized JdbcRecording snapshot() {
            return new JdbcRecording(List.copyOf(operations));
        }

        synchronized long commitCount() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.COMMIT)
                    .count();
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            Connection connection = delegate.connect(directUrl, info);
            if (connection == null) {
                throw new SQLException("SQLite delegate did not accept the fixture URL");
            }
            long connectionId;
            synchronized (this) {
                connectionId = ++connectionSequence;
                operations.add(new JdbcOperation(
                        connectionId, JdbcOperationKind.CONNECTION_OPEN, null));
            }
            return proxyConnection(connection, connectionId);
        }

        @Override
        public boolean acceptsURL(String url) {
            return url != null && url.startsWith(PREFIX);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
                throws SQLException {
            return delegate.getPropertyInfo(directUrl, info);
        }

        @Override
        public int getMajorVersion() {
            return delegate.getMajorVersion();
        }

        @Override
        public int getMinorVersion() {
            return delegate.getMinorVersion();
        }

        @Override
        public boolean jdbcCompliant() {
            return delegate.jdbcCompliant();
        }

        @Override
        public Logger getParentLogger() {
            return Logger.getLogger(RecordingSqliteDriver.class.getName());
        }

        private Connection proxyConnection(Connection delegateConnection, long connectionId) {
            InvocationHandler handler = (proxy, method, arguments) -> {
                String name = method.getName();
                if (name.equals("prepareStatement") && arguments != null
                        && arguments.length > 0 && arguments[0] instanceof String sql) {
                    PreparedStatement prepared = (PreparedStatement) invoke(
                            delegateConnection, method, arguments);
                    return proxyStatement(prepared, PreparedStatement.class, connectionId, sql);
                }
                if (name.equals("createStatement")) {
                    Statement statement = (Statement) invoke(delegateConnection, method, arguments);
                    return proxyStatement(statement, Statement.class, connectionId, null);
                }
                if (name.equals("setAutoCommit") && arguments != null
                        && arguments.length == 1 && Boolean.FALSE.equals(arguments[0])) {
                    record(connectionId, JdbcOperationKind.AUTO_COMMIT_DISABLED, null);
                } else if (name.equals("commit")) {
                    record(connectionId, JdbcOperationKind.COMMIT, null);
                } else if (name.equals("rollback")) {
                    record(connectionId, JdbcOperationKind.ROLLBACK, null);
                } else if (name.equals("close")) {
                    record(connectionId, JdbcOperationKind.CONNECTION_CLOSE, null);
                }
                return invoke(delegateConnection, method, arguments);
            };
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, handler);
        }

        private Object proxyStatement(
                Statement delegateStatement,
                Class<?> contract,
                long connectionId,
                String preparedSql) {
            InvocationHandler handler = (proxy, method, arguments) -> {
                String name = method.getName();
                if (name.startsWith("execute") && !name.equals("executeBatch")
                        && !name.equals("executeLargeBatch")) {
                    String sql = preparedSql;
                    if (sql == null && arguments != null && arguments.length > 0
                            && arguments[0] instanceof String suppliedSql) {
                        sql = suppliedSql;
                    }
                    if (sql != null) {
                        record(connectionId, classify(sql), sql);
                    }
                }
                return invoke(delegateStatement, method, arguments);
            };
            return Proxy.newProxyInstance(
                    Statement.class.getClassLoader(), new Class<?>[] {contract}, handler);
        }

        private synchronized void record(
                long connectionId, JdbcOperationKind kind, String sql) {
            operations.add(new JdbcOperation(connectionId, kind, sql));
        }

        private static JdbcOperationKind classify(String sql) {
            String normalized = sql.stripLeading().toUpperCase();
            if (normalized.startsWith("SELECT") || normalized.startsWith("WITH")) {
                return JdbcOperationKind.READ;
            }
            if (normalized.startsWith("INSERT")) {
                return JdbcOperationKind.INSERT;
            }
            if (normalized.startsWith("UPDATE")) {
                return JdbcOperationKind.UPDATE;
            }
            if (normalized.startsWith("DELETE")) {
                return JdbcOperationKind.DELETE;
            }
            if (normalized.startsWith("CREATE")
                    || normalized.startsWith("ALTER")
                    || normalized.startsWith("DROP")) {
                return JdbcOperationKind.DDL;
            }
            return JdbcOperationKind.OTHER;
        }

        private static Object invoke(Object target, Method method, Object[] arguments)
                throws Throwable {
            try {
                return method.invoke(target, arguments);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
        }

        @Override
        public void close() throws SQLException {
            DriverManager.deregisterDriver(this);
        }
    }
}
