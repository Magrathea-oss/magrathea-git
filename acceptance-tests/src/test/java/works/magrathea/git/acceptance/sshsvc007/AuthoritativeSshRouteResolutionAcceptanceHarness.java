package works.magrathea.git.acceptance.sshsvc007;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.Verification;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitServiceRequest;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryEvidence;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryKind;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryObservation;

/** Real migrated SQLite acceptance harness for the bounded REQ-SSH-SVC-007 admission slice. */
final class AuthoritativeSshRouteResolutionAcceptanceHarness implements AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000005");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final UUID PARENT_GROUP_ID =
            UUID.fromString("a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d");
    private static final UUID REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    private static final String REPOSITORY_NAME = "road-runner";
    private static final String PARENT_ROUTE = "engineering/platform";
    private static final String CANONICAL_ROUTE = PARENT_ROUTE + "/" + REPOSITORY_NAME;
    private static final String REQUEST_FINGERPRINT =
            "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63";

    private Path scenarioRoot;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter catalogSchema;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private SqliteUngovernedSshGitCatalogAdapter sshCatalog;
    private AuthorizeSshGitServiceUseCase authorizationUseCase;
    private DurableSnapshot preAdmissionSnapshot;
    private QueryEvidence preAdmissionQueries;
    private QueryEvidence postAdmissionQueries;
    private String identifiedPrincipalId;
    private SshGitServiceRequest validatedRequest;
    private String admittedRepositoryId;
    private RuntimeException admissionFailure;
    private int hostedReadinessInvocations;
    private int hostedReadinessInvocationsBeforeAdmission;
    private int realListenerInvocations;

    void commitReadyResult() throws Exception {
        require(scenarioRoot == null, "The READY fixture was already committed");
        scenarioRoot = Files.createTempDirectory("req-ssh-svc-007-");
        jdbcUrl = "jdbc:sqlite:" + scenarioRoot.resolve("catalog.sqlite");

        catalogSchema = new SqliteNamespaceCatalogAdapter(jdbcUrl, THREAD_CAP, QUEUE_CAP);
        catalogSchema.initialize().block(TIMEOUT);
        insertMigratedParent();

        beginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                jdbcUrl, THREAD_CAP, QUEUE_CAP, () -> REPOSITORY_ID);
        beginTransaction.initialize().block(TIMEOUT);
        OnlineVanillaRepositoryCreationBeginPort.Result begin = beginTransaction.begin(
                        new OnlineVanillaRepositoryCreationBeginPort.Request(
                                IDEMPOTENCY_KEY,
                                1,
                                REQUEST_FINGERPRINT,
                                PRINCIPAL_ID,
                                GroupId.of(PARENT_GROUP_ID),
                                new RepositoryName(REPOSITORY_NAME),
                                RepositoryKind.VANILLA))
                .block(TIMEOUT);
        require(begin != null
                        && begin.repository().id().value().equals(REPOSITORY_ID)
                        && begin.repository().state() == RepositoryState.RECOVERY_REQUIRED
                        && CANONICAL_ROUTE.equals(begin.canonicalRoute())
                        && begin.revision() == 1L
                        && begin.effect()
                                == OnlineVanillaRepositoryCreationBeginPort.Effect.STARTED,
                "The production begin transaction did not commit the exact recovery result");

        hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                scenarioRoot.resolve("hosted"), THREAD_CAP, QUEUE_CAP);
        Verification storageVerification = new LocalHostedRepositoryReadinessAcl(hostedRepositories)
                .provisionAndVerifyEmpty(new RepositoryId(REPOSITORY_ID))
                .block(TIMEOUT);
        hostedReadinessInvocations++;
        require(storageVerification != null,
                "The real hosted-storage readiness ACL emitted no verification");

        completionTransaction = new SqliteOnlineVanillaRepositoryCompletionTransaction(
                jdbcUrl, THREAD_CAP, QUEUE_CAP);
        completionTransaction.initialize().block(TIMEOUT);
        Intent intent = completionTransaction.loadExactIntent(IDEMPOTENCY_KEY).block(TIMEOUT);
        require(intent != null, "The exact creation INTENT could not be reloaded");
        OnlineVanillaRepositoryCompletionPort.Result ready = completionTransaction.complete(
                        new OnlineVanillaRepositoryCompletionPort.Request(
                                intent, storageVerification))
                .block(TIMEOUT);
        require(ready != null
                        && ready.repository().id().value().equals(REPOSITORY_ID)
                        && ready.repository().state() == RepositoryState.READY
                        && CANONICAL_ROUTE.equals(ready.canonicalRoute())
                        && ready.revision() == 2L,
                "REQ-REPO-005 did not commit the exact READY result");

        sshCatalog = new SqliteUngovernedSshGitCatalogAdapter(jdbcUrl);
        sshCatalog.validateProvisionedSchema();
        authorizationUseCase = new AuthorizeSshGitServiceUseCase(sshCatalog, sshCatalog);
        preAdmissionQueries = sshCatalog.queryEvidence();
        preAdmissionSnapshot = readDurableSnapshot();
        hostedReadinessInvocationsBeforeAdmission = hostedReadinessInvocations;
    }

    void requireAuthoritativeRepository(DataTable table) throws SQLException {
        Map<String, String> expected = oneRow(table, "authoritative Repository");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_id, parent_group_id, repository_name,
                               repository_kind, repository_state
                        FROM namespace_repository_catalog
                        ORDER BY repository_id
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The authoritative Repository row is absent");
                require(expected.get("RepositoryId").equals(result.getString("repository_id"))
                                && expected.get("parent GroupId")
                                        .equals(result.getString("parent_group_id"))
                                && expected.get("exact RepositoryName")
                                        .equals(result.getString("repository_name"))
                                && expected.get("RepositoryKind")
                                        .equals(result.getString("repository_kind"))
                                && expected.get("RepositoryState")
                                        .equals(result.getString("repository_state")),
                        "The authoritative Repository row differs from the scenario facts");
                require(!result.next(), "More than one authoritative Repository row exists");
            }
        }
    }

    void requireCurrentParentRoute(String parentGroupId, String canonicalRoute)
            throws SQLException {
        require(PARENT_GROUP_ID.equals(canonicalUuid(parentGroupId, "parent GroupId")),
                "The scenario selected an unexpected parent GroupId");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT canonical_route
                        FROM namespace_group_catalog
                        WHERE group_id = ?
                        """)) {
            statement.setString(1, parentGroupId);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && canonicalRoute.equals(result.getString("canonical_route"))
                                && !result.next(),
                        "The current parent route is absent or ambiguous");
            }
        }
    }

    void requireDerivedCanonicalRoute(String canonicalRoute, String repositoryName) {
        require(REPOSITORY_NAME.equals(repositoryName),
                "The scenario selected an unexpected RepositoryName");
        require((PARENT_ROUTE + "/" + repositoryName).equals(canonicalRoute)
                        && CANONICAL_ROUTE.equals(canonicalRoute),
                "The Repository route is not the exact parent-route/name derivation");
    }

    void requireCompletionWal(DataTable table) throws SQLException {
        Map<String, String> expected = oneRow(table, "creation WAL");
        require("CREATE_VANILLA_REPOSITORY".equals(expected.get("operation")),
                "The WAL table cannot corroborate another operation");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT idempotency_key, contract_version, request_fingerprint,
                               principal_id, repository_id, parent_group_id,
                               repository_name, repository_kind, canonical_route,
                               status, result_repository_state, revision, blocked_reason
                        FROM vanilla_repository_creation_wal
                        ORDER BY idempotency_key
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The completion WAL row is absent");
                require(expected.get("canonical idempotency key")
                                        .equals(result.getString("idempotency_key"))
                                && Integer.parseInt(expected.get("contract version"))
                                        == result.getInt("contract_version")
                                && expected.get("request fingerprint")
                                        .equals(result.getString("request_fingerprint"))
                                && expected.get("principal ID")
                                        .equals(result.getString("principal_id"))
                                && expected.get("allocated RepositoryId")
                                        .equals(result.getString("repository_id"))
                                && expected.get("stable parent GroupId")
                                        .equals(result.getString("parent_group_id"))
                                && expected.get("exact RepositoryName")
                                        .equals(result.getString("repository_name"))
                                && expected.get("RepositoryKind")
                                        .equals(result.getString("repository_kind"))
                                && expected.get("canonical route snapshot")
                                        .equals(result.getString("canonical_route"))
                                && expected.get("status").equals(result.getString("status"))
                                && expected.get("result RepositoryState")
                                        .equals(result.getString("result_repository_state"))
                                && Long.parseLong(expected.get("revision"))
                                        == result.getLong("revision")
                                && "SQL NULL".equals(expected.get("blocked reason"))
                                && result.getString("blocked_reason") == null,
                        "The WAL row is not the exact revision-2 completion corroboration");
                require(!result.next(), "More than one creation WAL row exists");
            }
        }
    }

    void identifyPrincipal(String principalId) {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "principal ID")),
                "Accepted-key identity produced an unexpected principal ID");
        identifiedPrincipalId = principalId;
    }

    void requireDirectReadGrant(DataTable table) throws SQLException {
        Map<String, String> expected = oneRow(table, "direct READ grant");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM current_repository_permission_grant
                        WHERE principal_id = ? AND repository_id = ? AND permission = ?
                        """)) {
            statement.setString(1, expected.get("principal ID"));
            statement.setString(2, expected.get("RepositoryId"));
            statement.setString(3, expected.get("permission"));
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && result.getInt(1) == 1 && !result.next(),
                        "The exact current direct READ grant does not exist once");
            }
        }
    }

    void requireNoLegacyCatalogRow(String repositoryId, String canonicalRoute)
            throws SQLException {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId"))
                        && CANONICAL_ROUTE.equals(canonicalRoute),
                "The legacy absence check does not target the authoritative identity and route");
        require(legacyCatalogClaimCount(repositoryId, canonicalRoute) == 0,
                "A legacy catalog claim overlaps the authoritative route or identity");
    }

    void authorizeRestrictedCommand(String command) {
        require(identifiedPrincipalId != null, "Accepted-key identity was not established");
        validatedRequest = SshGitServiceRequest.parseExact(command).orElseThrow(
                () -> new AssertionError("The restricted command grammar was not accepted"));
        require(validatedRequest.command() == SshGitCommand.UPLOAD_PACK
                        && CANONICAL_ROUTE.equals(validatedRequest.repositoryPath().value()),
                "The accepted command did not retain the validated upload-pack route");
        try {
            admittedRepositoryId = authorizationUseCase
                    .authorize(identifiedPrincipalId, validatedRequest)
                    .block(TIMEOUT);
        } catch (RuntimeException failure) {
            admissionFailure = failure;
        } finally {
            postAdmissionQueries = sshCatalog.queryEvidence();
        }
    }

    void requireOneQueryOnlyResolutionSnapshot() {
        require(admissionFailure == null,
                "The authoritative route was not admitted by the current resolver: "
                        + failureMessage(admissionFailure));
        require(postAdmissionQueries.pathResolutionQueries()
                                - preAdmissionQueries.pathResolutionQueries()
                        == 1L,
                "Admission did not perform exactly one route-resolution query");
        QueryObservation resolution = uniqueNewObservation(QueryKind.PATH_RESOLUTION);
        SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence snapshot =
                resolution.routeSnapshotEvidence();
        require(CANONICAL_ROUTE.equals(resolution.canonicalPath())
                        && REPOSITORY_ID.toString().equals(resolution.repositoryId()),
                "The route snapshot did not emit the current derived RepositoryId");
        require(snapshot != null
                        && snapshot.authoritativeSchemaPresent()
                        && snapshot.creationWalSchemaPresent()
                        && snapshot.authoritativeClaims() == 1L
                        && snapshot.creationWalClaims() == 1L
                        && snapshot.legacyClaims() == 0L
                        && snapshot.legacyProvisioningClaims() == 0L
                        && snapshot.selectedSource()
                                == SqliteUngovernedSshGitCatalogAdapter.ResolutionSource
                                        .AUTHORITATIVE,
                "The route snapshot did not retain exact authoritative/WAL cardinality");
    }

    void requireAuthoritativeCurrentStateAndCorroboratingWal() throws SQLException {
        require(admissionFailure == null && REPOSITORY_ID.toString().equals(admittedRepositoryId),
                "No authoritative RepositoryId was admitted");
        require(authoritativeReadyCount() == 1,
                "The current-state Repository evidence is absent or ambiguous");
        require(exactCompletedWalCount() == 1,
                "The exact completed-ready WAL corroboration is absent or ambiguous");
        require(legacyCatalogClaimCount(REPOSITORY_ID.toString(), CANONICAL_ROUTE) == 0,
                "Resolution had legacy current-state evidence available");
    }

    void requireRetainedOverlapSourcesObserved() {
        QueryObservation resolution = uniqueNewObservation(QueryKind.PATH_RESOLUTION);
        SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence snapshot =
                resolution.routeSnapshotEvidence();
        require(snapshot != null, "The route query emitted no snapshot evidence");
        require(resolution.queriedTables()
                        .equals(Set.of(
                                "sqlite_schema",
                                "namespace_repository_catalog",
                                "namespace_group_catalog",
                                "vanilla_repository_creation_wal",
                                "catalog_repository",
                                "vanilla_repository_provisioning")),
                "The route snapshot did not read exactly its bounded evidence tables");
        require(snapshot.legacySchemaPresent()
                        && snapshot.legacyProvisioningSchemaPresent(),
                "The route snapshot did not observe both retained overlap schemas");
        require(snapshot.legacyRouteProbePerformed()
                        && snapshot.legacyProvisioningRouteProbePerformed()
                        && snapshot.legacyIdentityProbeCount() == 1L
                        && snapshot.legacyProvisioningIdentityProbeCount() == 1L,
                "The route snapshot did not probe both retained tables by route and identity");
        require(snapshot.overlapProbeClaimBound() == 16
                        && snapshot.legacyIdentityProbeCount()
                                <= snapshot.overlapProbeClaimBound()
                        && snapshot.legacyProvisioningIdentityProbeCount()
                                <= snapshot.overlapProbeClaimBound(),
                "The retained-table overlap probes did not preserve their explicit bound");
    }

    void requireNoLegacyOverlapClaims() {
        SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence snapshot =
                routeSnapshotEvidence();
        require(snapshot.legacyClaims() == 0L
                        && snapshot.legacyProvisioningClaims() == 0L,
                "The authoritative no-legacy fixture emitted a retained-table claim");
    }

    void requireSelectedSourceWithoutLegacyFallback(
            String selectedSource, String forbiddenSource) {
        SqliteUngovernedSshGitCatalogAdapter.ResolutionSource selected =
                SqliteUngovernedSshGitCatalogAdapter.ResolutionSource.valueOf(selectedSource);
        SqliteUngovernedSshGitCatalogAdapter.ResolutionSource forbidden =
                SqliteUngovernedSshGitCatalogAdapter.ResolutionSource.valueOf(forbiddenSource);
        SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence snapshot =
                routeSnapshotEvidence();
        require(selected
                                == SqliteUngovernedSshGitCatalogAdapter.ResolutionSource
                                        .AUTHORITATIVE
                        && forbidden
                                == SqliteUngovernedSshGitCatalogAdapter.ResolutionSource.LEGACY
                        && snapshot.selectedSource() == selected
                        && snapshot.selectedSource() != forbidden
                        && snapshot.legacyClaims() == 0L
                        && snapshot.legacyProvisioningClaims() == 0L,
                "Route resolution selected or could fall back to legacy evidence");
    }

    void requireCanonicalRepositoryId(String repositoryId) {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The scenario expected another RepositoryId");
        require(repositoryId.equals(admittedRepositoryId),
                "Admission did not emit exactly the canonical RepositoryId");
    }

    void requireFreshDirectReadAuthorization(String principalId, String permission) {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "principal ID"))
                        && "REPOSITORY_READ".equals(permission),
                "The authorization assertion selected unexpected direct facts");
        require(postAdmissionQueries.readPermissionQueries()
                                - preAdmissionQueries.readPermissionQueries()
                        == 1L,
                "Admission did not perform exactly one fresh direct READ query");
        List<QueryObservation> newObservations = newObservations();
        require(newObservations.size() == 2
                        && newObservations.get(0).kind() == QueryKind.PATH_RESOLUTION
                        && newObservations.get(1).kind() == QueryKind.DIRECT_READ,
                "Direct READ authorization did not follow unique route resolution");
        QueryObservation authorization = newObservations.get(1);
        require(principalId.equals(authorization.principalId())
                        && REPOSITORY_ID.toString().equals(authorization.repositoryId())
                        && permission.equals(authorization.permission())
                        && authorization.canonicalPath() == null,
                "The fresh direct grant query did not use principal and stable RepositoryId");
    }

    void requirePermissionQueryReadsOnlyCurrentGrant() {
        QueryObservation authorization = uniqueNewObservation(QueryKind.DIRECT_READ);
        require(authorization.queriedTables()
                        .equals(Set.of("current_repository_permission_grant")),
                "The fresh direct permission query touched a table outside its current grant");
    }

    void requireUploadPackAdmissionRepositoryId() {
        require(validatedRequest != null
                        && validatedRequest.command() == SshGitCommand.UPLOAD_PACK
                        && REPOSITORY_ID.toString().equals(admittedRepositoryId),
                "The upload-pack admission result does not carry the canonical RepositoryId");
    }

    void requireQueryOnlyNoGovernanceOrWrite() throws Exception {
        require(postAdmissionQueries.governanceQueries()
                                - preAdmissionQueries.governanceQueries()
                        == 0L,
                "Admission queried governance state");
        require(newObservations().stream().noneMatch(QueryObservation::touchesGovernance),
                "A route or authorization query touched governance SQL");
        require(preAdmissionSnapshot.equals(readDurableSnapshot()),
                "A supposedly query-only admission changed durable SQLite state");
    }

    void requireStableIdentityOnlyAuthorizationAndStorage() {
        QueryObservation authorization = uniqueNewObservation(QueryKind.DIRECT_READ);
        require(authorization.canonicalPath() == null
                        && REPOSITORY_ID.toString().equals(authorization.repositoryId()),
                "Authorization used route/path evidence instead of the stable RepositoryId");
        require(hostedReadinessInvocations == hostedReadinessInvocationsBeforeAdmission,
                "SSH admission invoked hosted storage after route resolution");
    }

    void requireNoStorageOrListenerAndUnchangedState() throws Exception {
        require(hostedReadinessInvocations == hostedReadinessInvocationsBeforeAdmission,
                "The hosted-Git readiness adapter was invoked during SSH admission");
        require(realListenerInvocations == 0,
                "The bounded admission scenario started a real SSH listener");
        require(preAdmissionSnapshot.equals(readDurableSnapshot()),
                "The complete durable SQLite snapshot changed during admission");
    }

    void requireLegacyRegressionBoundaryPreserved() throws Exception {
        require(tableExists("catalog_repository")
                        && tableExists("vanilla_repository_provisioning"),
                "The retained stopped-service legacy schema was removed");
        require(preAdmissionSnapshot.equals(readDurableSnapshot()),
                "Authoritative admission changed the retained legacy boundary");
    }

    void requireSeparateNegativeAndEndToEndBoundaries() throws Exception {
        require(count("""
                        SELECT COUNT(*) FROM namespace_repository_catalog
                        WHERE repository_state = 'RECOVERY_REQUIRED'
                           OR repository_kind = 'GOVERNED'
                        """) == 0,
                "This success fixture accidentally includes recovery or governed behavior");
        require(legacyCatalogClaimCount(REPOSITORY_ID.toString(), CANONICAL_ROUTE) == 0,
                "This success fixture accidentally includes overlap behavior");
        require(exactCompletedWalCount() == 1
                        && validatedRequest.command() == SshGitCommand.UPLOAD_PACK
                        && realListenerInvocations == 0,
                "This bounded success fixture crossed a separate failure or listener boundary");
    }

    private void insertMigratedParent() throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacy = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement stable = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement reservation = connection.prepareStatement("""
                            INSERT INTO namespace_stable_sibling_reservation(
                                parent_group_id, admitted_name, owner_type, owner_id)
                            VALUES (?, ?, 'GROUP', ?)
                            """)) {
                legacy.setString(1, "engineering");
                legacy.setNull(2, Types.VARCHAR);
                require(legacy.executeUpdate() == 1, "Cannot insert the legacy root group");
                legacy.setString(1, PARENT_ROUTE);
                legacy.setString(2, "engineering");
                require(legacy.executeUpdate() == 1, "Cannot insert the legacy parent group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1, "Cannot insert the stable root group");
                stable.setString(1, PARENT_GROUP_ID.toString());
                stable.setString(2, "platform");
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, PARENT_ROUTE);
                require(stable.executeUpdate() == 1, "Cannot insert the stable parent group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, "platform");
                reservation.setString(3, PARENT_GROUP_ID.toString());
                require(reservation.executeUpdate() == 1,
                        "Cannot insert the stable parent reservation");
            }
            connection.commit();
        }
    }

    private int authoritativeReadyCount() throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM namespace_repository_catalog repository
                        JOIN namespace_group_catalog parent
                          ON parent.group_id = repository.parent_group_id
                        WHERE repository.repository_id = ?
                          AND repository.parent_group_id = ?
                          AND repository.repository_name = ?
                          AND repository.repository_kind = 'VANILLA'
                          AND repository.repository_state = 'READY'
                          AND parent.canonical_route = ?
                          AND parent.canonical_route || '/' || repository.repository_name = ?
                        """)) {
            statement.setString(1, REPOSITORY_ID.toString());
            statement.setString(2, PARENT_GROUP_ID.toString());
            statement.setString(3, REPOSITORY_NAME);
            statement.setString(4, PARENT_ROUTE);
            statement.setString(5, CANONICAL_ROUTE);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : -1;
            }
        }
    }

    private int exactCompletedWalCount() throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM vanilla_repository_creation_wal
                        WHERE idempotency_key = ?
                          AND contract_version = 1
                          AND request_fingerprint = ?
                          AND principal_id = ?
                          AND parent_group_id = ?
                          AND repository_name = ?
                          AND repository_kind = 'VANILLA'
                          AND repository_id = ?
                          AND canonical_route = ?
                          AND status = 'COMPLETED'
                          AND result_repository_state = 'READY'
                          AND revision = 2
                          AND blocked_reason IS NULL
                        """)) {
            statement.setString(1, IDEMPOTENCY_KEY.toString());
            statement.setString(2, REQUEST_FINGERPRINT);
            statement.setString(3, PRINCIPAL_ID.toString());
            statement.setString(4, PARENT_GROUP_ID.toString());
            statement.setString(5, REPOSITORY_NAME);
            statement.setString(6, REPOSITORY_ID.toString());
            statement.setString(7, CANONICAL_ROUTE);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : -1;
            }
        }
    }

    private int legacyCatalogClaimCount(String repositoryId, String canonicalRoute)
            throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM catalog_repository
                        WHERE repository_id = ? OR canonical_path = ?
                        """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, canonicalRoute);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : -1;
            }
        }
    }

    private long count(String sql) throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            require(result.next(), "Count query emitted no row");
            long value = result.getLong(1);
            require(!result.wasNull() && !result.next(), "Count query emitted no unique value");
            return value;
        }
    }

    private boolean tableExists(String tableName) throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*) FROM sqlite_schema
                        WHERE type = 'table' AND name = ?
                        """)) {
            statement.setString(1, tableName);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) == 1;
            }
        }
    }

    private SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence
            routeSnapshotEvidence() {
        QueryObservation resolution = uniqueNewObservation(QueryKind.PATH_RESOLUTION);
        SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence snapshot =
                resolution.routeSnapshotEvidence();
        require(snapshot != null, "The route query emitted no snapshot evidence");
        return snapshot;
    }

    private QueryObservation uniqueNewObservation(QueryKind kind) {
        List<QueryObservation> matching = newObservations().stream()
                .filter(observation -> observation.kind() == kind)
                .toList();
        require(matching.size() == 1,
                "Expected exactly one new " + kind + " observation but found " + matching.size());
        return matching.getFirst();
    }

    private List<QueryObservation> newObservations() {
        require(preAdmissionQueries != null && postAdmissionQueries != null,
                "Query evidence was not captured around admission");
        List<QueryObservation> before = preAdmissionQueries.observations();
        List<QueryObservation> after = postAdmissionQueries.observations();
        require(after.size() >= before.size(), "Query observation retention moved backwards");
        return List.copyOf(after.subList(before.size(), after.size()));
    }

    private DurableSnapshot readDurableSnapshot() throws SQLException {
        try (Connection connection = open();
                PreparedStatement tables = connection.prepareStatement("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table' AND name NOT LIKE 'sqlite_%'
                        ORDER BY name
                        """)) {
            List<TableSnapshot> snapshots = new ArrayList<>();
            try (ResultSet result = tables.executeQuery()) {
                while (result.next()) {
                    snapshots.add(readTableSnapshot(connection, result.getString("name")));
                }
            }
            return new DurableSnapshot(snapshots);
        }
    }

    private static TableSnapshot readTableSnapshot(Connection connection, String tableName)
            throws SQLException {
        List<RowSnapshot> rows = new ArrayList<>();
        String sql = "SELECT * FROM " + quoteIdentifier(tableName);
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            ResultSetMetaData metadata = result.getMetaData();
            int columns = metadata.getColumnCount();
            while (result.next()) {
                List<CellSnapshot> cells = new ArrayList<>(columns);
                for (int column = 1; column <= columns; column++) {
                    String value = result.getString(column);
                    cells.add(new CellSnapshot(value == null, value));
                }
                rows.add(new RowSnapshot(cells));
            }
        }
        rows.sort(Comparator.comparing(RowSnapshot::sortKey));
        return new TableSnapshot(tableName, rows);
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static String quoteIdentifier(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private static Map<String, String> oneRow(DataTable table, String subject) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1, "Expected exactly one " + subject + " row");
        return rows.getFirst();
    }

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID value = UUID.fromString(raw);
            require(value.toString().equals(raw), subject + " is not canonical UUID text");
            return value;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
        }
    }

    private static String failureMessage(RuntimeException failure) {
        if (failure == null) {
            return "none";
        }
        return failure.getClass().getSimpleName() + ": " + failure.getMessage();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws Exception {
        Exception closeFailure = null;
        closeFailure = close(completionTransaction, closeFailure);
        closeFailure = close(beginTransaction, closeFailure);
        closeFailure = close(hostedRepositories, closeFailure);
        closeFailure = close(catalogSchema, closeFailure);
        if (scenarioRoot != null) {
            try {
                deleteRecursively(scenarioRoot);
            } catch (IOException failure) {
                if (closeFailure == null) {
                    closeFailure = failure;
                } else {
                    closeFailure.addSuppressed(failure);
                }
            }
        }
        if (closeFailure != null) {
            throw closeFailure;
        }
    }

    private static Exception close(AutoCloseable closeable, Exception retained) {
        if (closeable == null) {
            return retained;
        }
        try {
            closeable.close();
        } catch (Exception failure) {
            if (retained == null) {
                return failure;
            }
            retained.addSuppressed(failure);
        }
        return retained;
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private record CellSnapshot(boolean nullValue, String value) {
        private String sortKey() {
            return nullValue ? "0" : "1" + value;
        }
    }

    private record RowSnapshot(List<CellSnapshot> cells) {
        private RowSnapshot {
            cells = List.copyOf(cells);
        }

        private String sortKey() {
            return cells.stream().map(CellSnapshot::sortKey).reduce("", (left, right) ->
                    left + '\u0000' + right);
        }
    }

    private record TableSnapshot(String tableName, List<RowSnapshot> rows) {
        private TableSnapshot {
            rows = List.copyOf(rows);
        }
    }

    private record DurableSnapshot(List<TableSnapshot> tables) {
        private DurableSnapshot {
            tables = List.copyOf(tables);
        }
    }
}
