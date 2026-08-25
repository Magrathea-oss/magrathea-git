package works.magrathea.git.ssh.transport.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.LongAdder;
import reactor.core.publisher.Mono;
import works.magrathea.git.ssh.transport.application.SshGitServicesAuthorizationPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.application.SshRepositoryPath;
import works.magrathea.git.ssh.transport.application.SshRepositoryResolverPort;

/**
 * Downstream SSH ACL over the provisioned Namespace Catalog current-state SQLite store.
 *
 * <p>Canonical route lookup is a bounded dual-read ACL: one query-only snapshot collects complete
 * authoritative current-state, creation-WAL corroboration, and retained positive legacy claims
 * before resolving zero or one stable repository identity. The WAL never supplies route authority.
 * Separate fresh queries perform exact current direct read/push checks. The adapter deliberately
 * has no query for governance profiles, bindings, metadata, or governance state. Reactive
 * service-admission calls execute when subscribed on the bounded request scheduler; synchronous
 * pre-receive checks execute on the separately bounded receive-pack scheduler.
 */
public final class SqliteUngovernedSshGitCatalogAdapter
        implements SshRepositoryResolverPort,
                SshGitServicesAuthorizationPort,
                SshReceivePackPolicyPort {

    private static final String SQLITE_SCHEMA_TABLE = "sqlite_schema";
    private static final String LEGACY_TABLE = "catalog_repository";
    private static final String LEGACY_PROVISIONING_TABLE =
            "vanilla_repository_provisioning";
    private static final String AUTHORITATIVE_TABLE = "namespace_repository_catalog";
    private static final String PARENT_TABLE = "namespace_group_catalog";
    private static final String CREATION_WAL_TABLE = "vanilla_repository_creation_wal";
    private static final String CURRENT_PERMISSION_GRANT_TABLE =
            "current_repository_permission_grant";

    private static final String DIRECT_PERMISSION_LOOKUP = """
            SELECT 1
            FROM %s
            WHERE principal_id = ?
              AND repository_id = ?
              AND permission = ?
            """.formatted(CURRENT_PERMISSION_GRANT_TABLE);

    private static final int MAX_RETAINED_OBSERVATIONS = 1_024;

    private final String jdbcUrl;
    private final SqliteSshRepositoryRouteResolver routeResolver;
    private final ArrayDeque<QueryObservation> observations = new ArrayDeque<>();
    private final LongAdder pathResolutionQueries = new LongAdder();
    private final LongAdder readPermissionQueries = new LongAdder();
    private final LongAdder pushAdmissionQueries = new LongAdder();
    private final LongAdder pushPreReceiveQueries = new LongAdder();
    private final LongAdder governanceQueries = new LongAdder();

    public SqliteUngovernedSshGitCatalogAdapter(String jdbcUrl) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        this.routeResolver = new SqliteSshRepositoryRouteResolver(this.jdbcUrl);
    }

    /** Fails startup when the provisioned current-state tables cannot be queried. */
    public void validateProvisionedSchema() {
        try (Connection connection = open();
                Statement statement = connection.createStatement()) {
            statement.executeQuery("SELECT repository_id FROM catalog_repository LIMIT 0").close();
            statement.executeQuery("""
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    LIMIT 0
                    """).close();
        } catch (SQLException failure) {
            throw unavailable(failure);
        }
    }

    @Override
    public Mono<String> resolve(SshRepositoryPath repositoryPath) {
        Objects.requireNonNull(repositoryPath, "repositoryPath");
        return Mono.defer(() -> {
            RouteResolution resolution = resolveCurrentPath(repositoryPath.value());
            return Mono.justOrEmpty(resolution.repositoryId());
        });
    }

    @Override
    public Mono<Boolean> mayRead(String principalId, String repositoryId) {
        return Mono.fromCallable(() -> hasDirectPermission(
                QueryKind.DIRECT_READ,
                principalId,
                repositoryId,
                "REPOSITORY_READ"));
    }

    @Override
    public Mono<Boolean> mayWrite(String principalId, String repositoryId) {
        return Mono.fromCallable(() -> hasDirectPermission(
                QueryKind.DIRECT_PUSH_ADMISSION,
                principalId,
                repositoryId,
                "REPOSITORY_PUSH"));
    }

    @Override
    public Admission evaluate(Request request) {
        Objects.requireNonNull(request, "request");
        if (request.commands().size() != 1) {
            return Admission.deny();
        }
        boolean allowed = hasDirectPermission(
                QueryKind.DIRECT_PUSH_PRE_RECEIVE,
                request.principalId(),
                request.repositoryId(),
                "REPOSITORY_PUSH");
        return allowed ? Admission.allow(UUID.randomUUID().toString()) : Admission.deny();
    }

    /** The ungoverned one-command MVP has no durable accepted-attempt lifecycle. */
    @Override
    public void complete(Completion completion) {
        Objects.requireNonNull(completion, "completion");
        // Safe no-op: JGit remains the sole ref mutation owner for this ungoverned MVP.
    }

    /** The ungoverned one-command MVP has no durable stale-attempt lifecycle. */
    @Override
    public void rejectStaleExpectedOld(StaleExpectedOldRejection rejection) {
        Objects.requireNonNull(rejection, "rejection");
        // Safe no-op: no exact-result record exists for the generated ephemeral attempt ID.
    }

    public synchronized QueryEvidence queryEvidence() {
        return new QueryEvidence(
                pathResolutionQueries.sum(),
                readPermissionQueries.sum(),
                pushAdmissionQueries.sum(),
                pushPreReceiveQueries.sum(),
                governanceQueries.sum(),
                List.copyOf(observations));
    }

    private RouteResolution resolveCurrentPath(String canonicalPath) {
        RouteResolution resolution = RouteResolution.empty();
        try {
            resolution = RouteResolution.from(routeResolver.resolve(canonicalPath));
            return resolution;
        } finally {
            record(new QueryObservation(
                    QueryKind.PATH_RESOLUTION,
                    null,
                    resolution.repositoryId(),
                    canonicalPath,
                    null,
                    false,
                    routeSnapshotQueriedTables(resolution.evidence()),
                    resolution.evidence()));
        }
    }

    private boolean hasDirectPermission(
            QueryKind kind,
            String principalId,
            String repositoryId,
            String permission) {
        requireText(principalId, "principalId");
        UUID stableRepositoryId = UUID.fromString(requireText(repositoryId, "repositoryId"));
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement(
                        DIRECT_PERMISSION_LOOKUP)) {
            statement.setString(1, principalId);
            statement.setString(2, stableRepositoryId.toString());
            statement.setString(3, permission);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException failure) {
            throw unavailable(failure);
        } finally {
            record(new QueryObservation(
                    kind,
                    principalId,
                    stableRepositoryId.toString(),
                    null,
                    permission,
                    touchesGovernance(DIRECT_PERMISSION_LOOKUP),
                    Set.of(CURRENT_PERMISSION_GRANT_TABLE),
                    null));
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA query_only = ON");
            }
            return connection;
        } catch (SQLException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private synchronized void record(QueryObservation observation) {
        switch (observation.kind()) {
            case PATH_RESOLUTION -> pathResolutionQueries.increment();
            case DIRECT_READ -> readPermissionQueries.increment();
            case DIRECT_PUSH_ADMISSION -> pushAdmissionQueries.increment();
            case DIRECT_PUSH_PRE_RECEIVE -> pushPreReceiveQueries.increment();
        }
        if (observation.touchesGovernance()) {
            governanceQueries.increment();
        }
        if (observations.size() == MAX_RETAINED_OBSERVATIONS) {
            observations.removeFirst();
        }
        observations.addLast(observation);
    }

    private static Set<String> routeSnapshotQueriedTables(
            RouteSnapshotEvidence evidence) {
        if (evidence.overlapProbeClaimBound() == 0) {
            return Set.of();
        }
        Set<String> tables = new LinkedHashSet<>();
        tables.add(SQLITE_SCHEMA_TABLE);
        if (evidence.authoritativeSchemaPresent()) {
            tables.add(AUTHORITATIVE_TABLE);
            tables.add(PARENT_TABLE);
        }
        if (evidence.creationWalSchemaPresent()) {
            tables.add(CREATION_WAL_TABLE);
        }
        if (evidence.legacyRouteProbePerformed()) {
            tables.add(LEGACY_TABLE);
        }
        if (evidence.legacyProvisioningRouteProbePerformed()) {
            tables.add(LEGACY_PROVISIONING_TABLE);
        }
        return Set.copyOf(tables);
    }

    private static boolean touchesGovernance(String sql) {
        String normalized = sql.toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("governance")
                || normalized.contains("profile")
                || normalized.contains("binding");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static IllegalStateException unavailable(Exception failure) {
        return new IllegalStateException("Provisioned SSH Git catalog is unavailable", failure);
    }

    public enum QueryKind {
        PATH_RESOLUTION,
        DIRECT_READ,
        DIRECT_PUSH_ADMISSION,
        DIRECT_PUSH_PRE_RECEIVE
    }

    public record QueryObservation(
            QueryKind kind,
            String principalId,
            String repositoryId,
            String canonicalPath,
            String permission,
            boolean touchesGovernance,
            Set<String> queriedTables,
            RouteSnapshotEvidence routeSnapshotEvidence) {

        public QueryObservation {
            Objects.requireNonNull(kind, "kind");
            queriedTables = Set.copyOf(queriedTables);
        }

        public QueryObservation(
                QueryKind kind,
                String principalId,
                String repositoryId,
                String canonicalPath,
                String permission,
                boolean touchesGovernance) {
            this(
                    kind,
                    principalId,
                    repositoryId,
                    canonicalPath,
                    permission,
                    touchesGovernance,
                    Set.of(),
                    null);
        }

        public QueryObservation(
                QueryKind kind,
                String principalId,
                String repositoryId,
                String canonicalPath,
                String permission,
                boolean touchesGovernance,
                RouteSnapshotEvidence routeSnapshotEvidence) {
            this(
                    kind,
                    principalId,
                    repositoryId,
                    canonicalPath,
                    permission,
                    touchesGovernance,
                    Set.of(),
                    routeSnapshotEvidence);
        }
    }

    public enum ResolutionSource {
        AUTHORITATIVE,
        LEGACY,
        NONE
    }

    public record RouteSnapshotEvidence(
            boolean authoritativeSchemaPresent,
            boolean creationWalSchemaPresent,
            boolean legacySchemaPresent,
            boolean legacyProvisioningSchemaPresent,
            boolean legacyRouteProbePerformed,
            long legacyIdentityProbeCount,
            boolean legacyProvisioningRouteProbePerformed,
            long legacyProvisioningIdentityProbeCount,
            int overlapProbeClaimBound,
            long authoritativeClaims,
            long creationWalClaims,
            long legacyClaims,
            long legacyProvisioningClaims,
            ResolutionSource selectedSource) {

        public RouteSnapshotEvidence {
            Objects.requireNonNull(selectedSource, "selectedSource");
            if (overlapProbeClaimBound < 0
                    || authoritativeClaims < 0L
                    || creationWalClaims < 0L
                    || legacyClaims < 0L
                    || legacyProvisioningClaims < 0L
                    || legacyIdentityProbeCount < 0L
                    || legacyProvisioningIdentityProbeCount < 0L
                    || (overlapProbeClaimBound == 0
                            && (legacyRouteProbePerformed
                                    || legacyProvisioningRouteProbePerformed
                                    || authoritativeClaims != 0L
                                    || creationWalClaims != 0L
                                    || legacyClaims != 0L
                                    || legacyProvisioningClaims != 0L
                                    || legacyIdentityProbeCount != 0L
                                    || legacyProvisioningIdentityProbeCount != 0L))
                    || (overlapProbeClaimBound > 0
                            && (authoritativeClaims > overlapProbeClaimBound
                                    || creationWalClaims > overlapProbeClaimBound
                                    || legacyClaims > overlapProbeClaimBound
                                    || legacyProvisioningClaims > overlapProbeClaimBound
                                    || legacyIdentityProbeCount > overlapProbeClaimBound
                                    || legacyProvisioningIdentityProbeCount
                                            > overlapProbeClaimBound))) {
                throw new IllegalArgumentException(
                        "Route claims and overlap probes must preserve their bound");
            }
            if (legacySchemaPresent != legacyRouteProbePerformed
                    || legacyProvisioningSchemaPresent
                            != legacyProvisioningRouteProbePerformed
                    || (!legacySchemaPresent
                            && (legacyIdentityProbeCount != 0L || legacyClaims != 0L))
                    || (!legacyProvisioningSchemaPresent
                            && (legacyProvisioningIdentityProbeCount != 0L
                                    || legacyProvisioningClaims != 0L))) {
                throw new IllegalArgumentException(
                        "Retained-table observations must match available schemas");
            }
        }

        private static RouteSnapshotEvidence unavailable() {
            return new RouteSnapshotEvidence(
                    false,
                    false,
                    false,
                    false,
                    false,
                    0L,
                    false,
                    0L,
                    0,
                    0L,
                    0L,
                    0L,
                    0L,
                    ResolutionSource.NONE);
        }
    }

    private record RouteResolution(
            String repositoryId,
            RouteSnapshotEvidence evidence) {

        private RouteResolution {
            Objects.requireNonNull(evidence, "evidence");
        }

        private static RouteResolution from(
                SqliteSshRepositoryRouteResolver.Resolution resolution) {
            Objects.requireNonNull(resolution, "resolution");
            SqliteSshRepositoryRouteResolver.Snapshot snapshot = resolution.snapshot();
            ResolutionSource selectedSource = switch (snapshot.selectedSource()) {
                case AUTHORITATIVE -> ResolutionSource.AUTHORITATIVE;
                case LEGACY -> ResolutionSource.LEGACY;
                case NONE -> ResolutionSource.NONE;
            };
            return new RouteResolution(
                    resolution.repositoryId(),
                    new RouteSnapshotEvidence(
                            snapshot.authoritativeSchemaPresent(),
                            snapshot.creationWalSchemaPresent(),
                            snapshot.legacySchemaPresent(),
                            snapshot.legacyProvisioningSchemaPresent(),
                            snapshot.legacyRouteProbePerformed(),
                            snapshot.legacyIdentityProbeCount(),
                            snapshot.legacyProvisioningRouteProbePerformed(),
                            snapshot.legacyProvisioningIdentityProbeCount(),
                            snapshot.overlapProbeClaimBound(),
                            snapshot.authoritativeClaims(),
                            snapshot.creationWalClaims(),
                            snapshot.legacyClaims(),
                            snapshot.legacyProvisioningClaims(),
                            selectedSource));
        }

        private static RouteResolution empty() {
            return new RouteResolution(null, RouteSnapshotEvidence.unavailable());
        }
    }

    public record QueryEvidence(
            long pathResolutionQueries,
            long readPermissionQueries,
            long pushAdmissionQueries,
            long pushPreReceiveQueries,
            long governanceQueries,
            List<QueryObservation> observations) {

        public QueryEvidence {
            observations = List.copyOf(observations);
        }
    }
}
