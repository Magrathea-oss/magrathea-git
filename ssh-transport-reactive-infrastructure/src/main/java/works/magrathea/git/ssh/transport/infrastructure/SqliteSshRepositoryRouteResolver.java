package works.magrathea.git.ssh.transport.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

/** Bounded query-only dual-read ACL for one canonical SSH repository route. */
final class SqliteSshRepositoryRouteResolver {

    private static final int MAX_ROUTE_CLAIMS = 16;
    private static final int CLAIM_QUERY_LIMIT = MAX_ROUTE_CLAIMS + 1;

    private static final String LEGACY_TABLE = "catalog_repository";
    private static final String LEGACY_PROVISIONING_TABLE =
            "vanilla_repository_provisioning";
    private static final String AUTHORITATIVE_TABLE = "namespace_repository_catalog";
    private static final String PARENT_TABLE = "namespace_group_catalog";
    private static final String CREATION_WAL_TABLE = "vanilla_repository_creation_wal";

    private final String jdbcUrl;

    SqliteSshRepositoryRouteResolver(String jdbcUrl) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
    }

    Resolution resolve(String canonicalPath) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                SchemaAvailability schema = discoverSchema(connection);
                RouteClaims claims = collectClaims(connection, schema, canonicalPath);
                Snapshot snapshot = new Snapshot(
                        schema.authoritative(),
                        schema.creationWal(),
                        schema.legacy(),
                        schema.legacyProvisioning(),
                        claims.overlapProbe().legacyRouteProbePerformed(),
                        claims.overlapProbe().legacyIdentityProbeCount(),
                        claims.overlapProbe().legacyProvisioningRouteProbePerformed(),
                        claims.overlapProbe().legacyProvisioningIdentityProbeCount(),
                        MAX_ROUTE_CLAIMS,
                        claims.authoritative().size(),
                        claims.creationWal().size(),
                        claims.legacy().size(),
                        claims.legacyProvisioning().size(),
                        Source.NONE);
                String repositoryId = selectRepositoryId(connection, canonicalPath, claims);
                Source selectedSource = repositoryId == null
                        ? Source.NONE
                        : claims.authoritative().isEmpty()
                                ? Source.LEGACY
                                : Source.AUTHORITATIVE;
                connection.commit();
                return new Resolution(
                        repositoryId, snapshot.withSelectedSource(selectedSource));
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw unavailable(failure);
        }
    }

    private static SchemaAvailability discoverSchema(Connection connection)
            throws SQLException {
        Set<String> tables = new LinkedHashSet<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name
                FROM sqlite_schema
                WHERE type = 'table'
                  AND name IN (
                      'catalog_repository',
                      'vanilla_repository_provisioning',
                      'namespace_repository_catalog',
                      'namespace_group_catalog',
                      'vanilla_repository_creation_wal')
                """);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                tables.add(result.getString("name"));
            }
        }
        boolean authoritativeTable = tables.contains(AUTHORITATIVE_TABLE);
        boolean parentTable = tables.contains(PARENT_TABLE);
        if (authoritativeTable && !parentTable) {
            throw integrity();
        }
        return new SchemaAvailability(
                tables.contains(LEGACY_TABLE),
                tables.contains(LEGACY_PROVISIONING_TABLE),
                authoritativeTable && parentTable,
                tables.contains(CREATION_WAL_TABLE));
    }

    private static RouteClaims collectClaims(
            Connection connection,
            SchemaAvailability schema,
            String canonicalPath) throws SQLException {
        Set<AuthoritativeClaim> authoritative = new LinkedHashSet<>();
        Set<LegacyClaim> legacy = new LinkedHashSet<>();
        Set<CreationWalClaim> creationWal = new LinkedHashSet<>();
        Set<LegacyProvisioningClaim> legacyProvisioning = new LinkedHashSet<>();

        boolean legacyRouteProbePerformed = false;
        boolean legacyProvisioningRouteProbePerformed = false;
        if (schema.authoritative()) {
            loadAuthoritativeByRoute(connection, canonicalPath, authoritative);
        }
        if (schema.legacy()) {
            loadLegacyByRoute(connection, canonicalPath, legacy);
            legacyRouteProbePerformed = true;
        }
        if (schema.creationWal()) {
            loadCreationWalByRoute(connection, canonicalPath, creationWal);
        }
        if (schema.legacyProvisioning()) {
            loadLegacyProvisioningByRoute(
                    connection, canonicalPath, legacyProvisioning);
            legacyProvisioningRouteProbePerformed = true;
        }

        Set<String> claimedRepositoryIds = new LinkedHashSet<>();
        authoritative.forEach(claim -> addClaimedId(
                claimedRepositoryIds, claim.repositoryId()));
        legacy.forEach(claim -> addClaimedId(claimedRepositoryIds, claim.repositoryId()));
        creationWal.forEach(claim -> addClaimedId(
                claimedRepositoryIds, claim.repositoryId()));
        legacyProvisioning.forEach(claim -> addClaimedId(
                claimedRepositoryIds, claim.repositoryId()));
        requireClaimBound(claimedRepositoryIds.size());

        long legacyIdentityProbeCount = 0L;
        long legacyProvisioningIdentityProbeCount = 0L;
        for (String repositoryId : claimedRepositoryIds) {
            if (schema.authoritative()) {
                loadAuthoritativeById(connection, repositoryId, authoritative);
            }
            if (schema.legacy()) {
                loadLegacyById(connection, repositoryId, legacy);
                legacyIdentityProbeCount++;
            }
            if (schema.creationWal()) {
                loadCreationWalById(connection, repositoryId, creationWal);
            }
            if (schema.legacyProvisioning()) {
                loadLegacyProvisioningById(
                        connection, repositoryId, legacyProvisioning);
                legacyProvisioningIdentityProbeCount++;
            }
        }
        requireClaimBound(authoritative.size());
        requireClaimBound(legacy.size());
        requireClaimBound(creationWal.size());
        requireClaimBound(legacyProvisioning.size());
        return new RouteClaims(
                authoritative,
                legacy,
                creationWal,
                legacyProvisioning,
                new OverlapProbeEvidence(
                        legacyRouteProbePerformed,
                        legacyIdentityProbeCount,
                        legacyProvisioningRouteProbePerformed,
                        legacyProvisioningIdentityProbeCount));
    }

    private static void loadAuthoritativeByRoute(
            Connection connection,
            String canonicalPath,
            Set<AuthoritativeClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository.rowid AS claim_rowid,
                       repository.repository_id,
                       repository.parent_group_id,
                       repository.repository_name,
                       repository.repository_kind,
                       repository.repository_state,
                       parent.canonical_route AS parent_route
                FROM namespace_repository_catalog repository
                LEFT JOIN namespace_group_catalog parent
                  ON parent.group_id = repository.parent_group_id
                WHERE parent.canonical_route || '/' || repository.repository_name = ?
                LIMIT ?
                """)) {
            statement.setString(1, canonicalPath);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readAuthoritativeClaims(statement, claims);
        }
    }

    private static void loadAuthoritativeById(
            Connection connection,
            String repositoryId,
            Set<AuthoritativeClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT repository.rowid AS claim_rowid,
                       repository.repository_id,
                       repository.parent_group_id,
                       repository.repository_name,
                       repository.repository_kind,
                       repository.repository_state,
                       parent.canonical_route AS parent_route
                FROM namespace_repository_catalog repository
                LEFT JOIN namespace_group_catalog parent
                  ON parent.group_id = repository.parent_group_id
                WHERE repository.repository_id = ?
                LIMIT ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readAuthoritativeClaims(statement, claims);
        }
    }

    private static void readAuthoritativeClaims(
            PreparedStatement statement,
            Set<AuthoritativeClaim> claims) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                claims.add(new AuthoritativeClaim(
                        result.getLong("claim_rowid"),
                        result.getString("repository_id"),
                        result.getString("parent_group_id"),
                        result.getString("repository_name"),
                        result.getString("repository_kind"),
                        result.getString("repository_state"),
                        result.getString("parent_route")));
                requireClaimBound(claims.size());
            }
        }
    }

    private static void loadLegacyByRoute(
            Connection connection,
            String canonicalPath,
            Set<LegacyClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       repository_id, group_path, name, canonical_path
                FROM catalog_repository
                WHERE canonical_path = ? OR group_path || '/' || name = ?
                LIMIT ?
                """)) {
            statement.setString(1, canonicalPath);
            statement.setString(2, canonicalPath);
            statement.setInt(3, CLAIM_QUERY_LIMIT);
            readLegacyClaims(statement, claims);
        }
    }

    private static void loadLegacyById(
            Connection connection,
            String repositoryId,
            Set<LegacyClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       repository_id, group_path, name, canonical_path
                FROM catalog_repository
                WHERE repository_id = ?
                LIMIT ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readLegacyClaims(statement, claims);
        }
    }

    private static void readLegacyClaims(
            PreparedStatement statement,
            Set<LegacyClaim> claims) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                claims.add(new LegacyClaim(
                        result.getLong("claim_rowid"),
                        result.getString("repository_id"),
                        result.getString("group_path"),
                        result.getString("name"),
                        result.getString("canonical_path")));
                requireClaimBound(claims.size());
            }
        }
    }

    private static void loadCreationWalByRoute(
            Connection connection,
            String canonicalPath,
            Set<CreationWalClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       idempotency_key, contract_version, request_fingerprint,
                       principal_id, parent_group_id, repository_name,
                       repository_kind, repository_id, canonical_route,
                       status, result_repository_state, revision, blocked_reason
                FROM vanilla_repository_creation_wal
                WHERE canonical_route = ?
                LIMIT ?
                """)) {
            statement.setString(1, canonicalPath);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readCreationWalClaims(statement, claims);
        }
    }

    private static void loadCreationWalById(
            Connection connection,
            String repositoryId,
            Set<CreationWalClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       idempotency_key, contract_version, request_fingerprint,
                       principal_id, parent_group_id, repository_name,
                       repository_kind, repository_id, canonical_route,
                       status, result_repository_state, revision, blocked_reason
                FROM vanilla_repository_creation_wal
                WHERE repository_id = ?
                LIMIT ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readCreationWalClaims(statement, claims);
        }
    }

    private static void readCreationWalClaims(
            PreparedStatement statement,
            Set<CreationWalClaim> claims) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                claims.add(new CreationWalClaim(
                        result.getLong("claim_rowid"),
                        result.getString("idempotency_key"),
                        result.getInt("contract_version"),
                        result.getString("request_fingerprint"),
                        result.getString("principal_id"),
                        result.getString("parent_group_id"),
                        result.getString("repository_name"),
                        result.getString("repository_kind"),
                        result.getString("repository_id"),
                        result.getString("canonical_route"),
                        result.getString("status"),
                        result.getString("result_repository_state"),
                        result.getLong("revision"),
                        result.getString("blocked_reason")));
                requireClaimBound(claims.size());
            }
        }
    }

    private static void loadLegacyProvisioningByRoute(
            Connection connection,
            String canonicalPath,
            Set<LegacyProvisioningClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       repository_id, canonical_path, principal_id, key_fingerprint
                FROM vanilla_repository_provisioning
                WHERE canonical_path = ?
                LIMIT ?
                """)) {
            statement.setString(1, canonicalPath);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readLegacyProvisioningClaims(statement, claims);
        }
    }

    private static void loadLegacyProvisioningById(
            Connection connection,
            String repositoryId,
            Set<LegacyProvisioningClaim> claims) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT rowid AS claim_rowid,
                       repository_id, canonical_path, principal_id, key_fingerprint
                FROM vanilla_repository_provisioning
                WHERE repository_id = ?
                LIMIT ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setInt(2, CLAIM_QUERY_LIMIT);
            readLegacyProvisioningClaims(statement, claims);
        }
    }

    private static void readLegacyProvisioningClaims(
            PreparedStatement statement,
            Set<LegacyProvisioningClaim> claims) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                claims.add(new LegacyProvisioningClaim(
                        result.getLong("claim_rowid"),
                        result.getString("repository_id"),
                        result.getString("canonical_path"),
                        result.getString("principal_id"),
                        result.getString("key_fingerprint")));
                requireClaimBound(claims.size());
            }
        }
    }

    private static String selectRepositoryId(
            Connection connection,
            String canonicalPath,
            RouteClaims claims) throws SQLException {
        claims.authoritative().forEach(claim -> validateAuthoritativeClaim(
                canonicalPath, claim));
        claims.legacy().forEach(claim -> validateLegacyClaim(canonicalPath, claim));
        claims.creationWal().forEach(claim -> validateCreationWalClaim(
                canonicalPath, claim));
        claims.legacyProvisioning().forEach(claim ->
                validateLegacyProvisioningClaim(canonicalPath, claim));

        AuthoritativeClaim authoritative = singleOrNull(claims.authoritative());
        LegacyClaim legacy = singleOrNull(claims.legacy());
        CreationWalClaim creationWal = singleOrNull(claims.creationWal());
        LegacyProvisioningClaim legacyProvisioning =
                singleOrNull(claims.legacyProvisioning());

        if (authoritative != null && legacy != null) {
            requireExactOverlap(canonicalPath, authoritative, legacy);
        }
        if (creationWal != null && (authoritative == null
                || !canonicalRepositoryId(creationWal.repositoryId())
                        .equals(canonicalRepositoryId(authoritative.repositoryId())))) {
            throw integrity();
        }
        if (legacyProvisioning != null && (legacy == null
                || !canonicalRepositoryId(legacyProvisioning.repositoryId())
                        .equals(canonicalRepositoryId(legacy.repositoryId())))) {
            throw integrity();
        }

        if (authoritative == null) {
            if (creationWal != null) {
                throw integrity();
            }
            if (legacy == null) {
                if (legacyProvisioning != null) {
                    throw integrity();
                }
                return null;
            }
            if (legacyProvisioning == null) {
                return null;
            }
            return canonicalRepositoryId(legacy.repositoryId()).value().toString();
        }

        if (legacyProvisioning != null && legacy == null) {
            throw integrity();
        }
        return switch (authoritative.repositoryKind()) {
            case "GOVERNED" -> {
                if (creationWal != null) {
                    throw integrity();
                }
                yield null;
            }
            case "VANILLA" -> switch (authoritative.repositoryState()) {
                case "RECOVERY_REQUIRED" -> {
                    if (creationWal != null) {
                        requireWalIdentityMatch(authoritative, creationWal);
                        requireRecoveryWal(creationWal);
                    }
                    yield null;
                }
                case "READY" -> {
                    boolean historical = legacyProvisioning != null && hasHistoricalReadiness(connection, authoritative);
                    if (creationWal == null) {
                        if (!historical) throw integrity();
                    } else {
                        if (historical) throw integrity();
                        requireWalIdentityMatch(authoritative, creationWal);
                        requireCompletedReadyWal(creationWal);
                    }
                    yield canonicalRepositoryId(authoritative.repositoryId())
                            .value()
                            .toString();
                }
                default -> throw integrity();
            };
            default -> throw integrity();
        };
    }

    private static boolean hasHistoricalReadiness(Connection connection, AuthoritativeClaim authoritative) throws SQLException {
        try (var schema = connection.prepareStatement("SELECT type FROM sqlite_schema WHERE name='legacy_repository_readiness'");
                var row = schema.executeQuery()) {
            if (!row.next()) return false;
            if (!"table".equals(row.getString(1))) throw integrity();
        }
        try (var query = connection.prepareStatement("""
                SELECT 1 FROM legacy_repository_readiness admission
                JOIN namespace_stable_sibling_reservation claim ON claim.parent_group_id=admission.parent_group_id
                    AND claim.admitted_name=admission.repository_name
                    AND claim.owner_type='REPOSITORY' AND claim.owner_id=admission.repository_id
                WHERE admission.repository_id=? AND admission.parent_group_id=?
                    AND admission.repository_name=? AND admission.repository_kind='VANILLA'
                LIMIT 2
                """)) {
            query.setString(1, authoritative.repositoryId());
            query.setString(2, authoritative.parentGroupId());
            query.setString(3, authoritative.repositoryName());
            try (var rows = query.executeQuery()) { return rows.next() && !rows.next(); }
        }
    }

    private static void requireExactOverlap(
            String canonicalPath,
            AuthoritativeClaim authoritative,
            LegacyClaim legacy) {
        RepositoryId authoritativeId = canonicalRepositoryId(
                authoritative.repositoryId());
        RepositoryId legacyId = canonicalRepositoryId(legacy.repositoryId());
        RepositoryName authoritativeName = repositoryName(
                authoritative.repositoryName());
        RepositoryName legacyName = repositoryName(legacy.repositoryName());
        boolean exact = authoritativeId.equals(legacyId)
                && authoritative.parentRoute().equals(legacy.groupPath())
                && authoritativeName.equals(legacyName)
                && canonicalPath.equals(authoritative.derivedRoute())
                && canonicalPath.equals(legacy.derivedRoute())
                && canonicalPath.equals(legacy.canonicalPath());
        if (!exact) {
            throw integrity();
        }
    }

    private static void validateAuthoritativeClaim(
            String canonicalPath,
            AuthoritativeClaim claim) {
        canonicalRepositoryId(claim.repositoryId());
        requireCanonicalUuid(claim.parentGroupId());
        repositoryName(claim.repositoryName());
        requireText(claim.parentRoute(), "parentRoute");
        if (!canonicalPath.equals(claim.derivedRoute())) {
            throw integrity();
        }
    }

    private static void validateLegacyClaim(String canonicalPath, LegacyClaim claim) {
        canonicalRepositoryId(claim.repositoryId());
        requireText(claim.groupPath(), "groupPath");
        repositoryName(claim.repositoryName());
        if (!canonicalPath.equals(claim.derivedRoute())
                || !canonicalPath.equals(claim.canonicalPath())) {
            throw integrity();
        }
    }

    private static void validateCreationWalClaim(
            String canonicalPath,
            CreationWalClaim claim) {
        requireCanonicalUuid(claim.idempotencyKey());
        requireCanonicalUuid(claim.principalId());
        requireCanonicalUuid(claim.parentGroupId());
        canonicalRepositoryId(claim.repositoryId());
        if (claim.contractVersion() != 1
                || claim.requestFingerprint() == null
                || !claim.requestFingerprint().matches("sha256:[0-9a-f]{64}")
                || !canonicalPath.equals(claim.canonicalRoute())) {
            throw integrity();
        }
    }

    private static void validateLegacyProvisioningClaim(
            String canonicalPath,
            LegacyProvisioningClaim claim) {
        canonicalRepositoryId(claim.repositoryId());
        requireText(claim.principalId(), "legacyPrincipalId");
        if (!canonicalPath.equals(claim.canonicalPath())
                || claim.keyFingerprint() == null
                || !claim.keyFingerprint().matches("[0-9a-f]{64}")) {
            throw integrity();
        }
    }

    private static void requireWalIdentityMatch(
            AuthoritativeClaim authoritative,
            CreationWalClaim creationWal) {
        if (!canonicalRepositoryId(authoritative.repositoryId())
                        .equals(canonicalRepositoryId(creationWal.repositoryId()))
                || !authoritative.parentGroupId().equals(creationWal.parentGroupId())
                || !repositoryName(authoritative.repositoryName())
                        .equals(repositoryName(creationWal.repositoryName()))
                || !authoritative.repositoryKind().equals(creationWal.repositoryKind())
                || !authoritative.derivedRoute().equals(creationWal.canonicalRoute())) {
            throw integrity();
        }
    }

    private static void requireRecoveryWal(CreationWalClaim creationWal) {
        boolean intent = "INTENT".equals(creationWal.status())
                && "RECOVERY_REQUIRED".equals(creationWal.resultRepositoryState())
                && creationWal.revision() == 1L
                && creationWal.blockedReason() == null;
        boolean blocked = "BLOCKED".equals(creationWal.status())
                && "RECOVERY_REQUIRED".equals(creationWal.resultRepositoryState())
                && creationWal.revision() >= 2L
                && creationWal.blockedReason() != null
                && !creationWal.blockedReason().isBlank();
        if (!intent && !blocked) {
            throw integrity();
        }
    }

    private static void requireCompletedReadyWal(CreationWalClaim creationWal) {
        if (!"COMPLETED".equals(creationWal.status())
                || !"READY".equals(creationWal.resultRepositoryState())
                || creationWal.revision() != 2L
                || creationWal.blockedReason() != null) {
            throw integrity();
        }
    }

    private static <T> T singleOrNull(Set<T> claims) {
        if (claims.size() > 1) {
            throw integrity();
        }
        return claims.isEmpty() ? null : claims.iterator().next();
    }

    private static void addClaimedId(Set<String> repositoryIds, String repositoryId) {
        if (repositoryId == null) {
            throw integrity();
        }
        repositoryIds.add(repositoryId);
    }

    private static void requireClaimBound(int claimCount) {
        if (claimCount > MAX_ROUTE_CLAIMS) {
            throw integrity();
        }
    }

    private static RepositoryId canonicalRepositoryId(String value) {
        try {
            UUID parsed = UUID.fromString(value);
            if (!parsed.toString().equals(value)) {
                throw integrity();
            }
            return new RepositoryId(parsed);
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw integrity(failure);
        }
    }

    private static void requireCanonicalUuid(String value) {
        try {
            UUID parsed = UUID.fromString(value);
            if (!parsed.toString().equals(value)) {
                throw integrity();
            }
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw integrity(failure);
        }
    }

    private static RepositoryName repositoryName(String value) {
        try {
            return new RepositoryName(value);
        } catch (IllegalArgumentException failure) {
            throw integrity(failure);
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

    private static void rollbackPreservingOriginalFailure(
            Connection connection,
            Throwable originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    private static IllegalStateException integrity() {
        return new IllegalStateException(
                "Provisioned SSH Git catalog integrity check failed");
    }

    private static IllegalStateException integrity(Exception failure) {
        return new IllegalStateException(
                "Provisioned SSH Git catalog integrity check failed", failure);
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

    enum Source {
        AUTHORITATIVE,
        LEGACY,
        NONE
    }

    record Snapshot(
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
            Source selectedSource) {

        Snapshot {
            Objects.requireNonNull(selectedSource, "selectedSource");
            if (overlapProbeClaimBound <= 0
                    || authoritativeClaims < 0L
                    || creationWalClaims < 0L
                    || legacyClaims < 0L
                    || legacyProvisioningClaims < 0L
                    || legacyIdentityProbeCount < 0L
                    || legacyProvisioningIdentityProbeCount < 0L
                    || authoritativeClaims > overlapProbeClaimBound
                    || creationWalClaims > overlapProbeClaimBound
                    || legacyClaims > overlapProbeClaimBound
                    || legacyProvisioningClaims > overlapProbeClaimBound
                    || legacyIdentityProbeCount > overlapProbeClaimBound
                    || legacyProvisioningIdentityProbeCount > overlapProbeClaimBound) {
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

        private Snapshot withSelectedSource(Source source) {
            return new Snapshot(
                    authoritativeSchemaPresent,
                    creationWalSchemaPresent,
                    legacySchemaPresent,
                    legacyProvisioningSchemaPresent,
                    legacyRouteProbePerformed,
                    legacyIdentityProbeCount,
                    legacyProvisioningRouteProbePerformed,
                    legacyProvisioningIdentityProbeCount,
                    overlapProbeClaimBound,
                    authoritativeClaims,
                    creationWalClaims,
                    legacyClaims,
                    legacyProvisioningClaims,
                    source);
        }
    }

    record Resolution(String repositoryId, Snapshot snapshot) {
        Resolution {
            Objects.requireNonNull(snapshot, "snapshot");
        }
    }

    private record SchemaAvailability(
            boolean legacy,
            boolean legacyProvisioning,
            boolean authoritative,
            boolean creationWal) {
    }

    private record RouteClaims(
            Set<AuthoritativeClaim> authoritative,
            Set<LegacyClaim> legacy,
            Set<CreationWalClaim> creationWal,
            Set<LegacyProvisioningClaim> legacyProvisioning,
            OverlapProbeEvidence overlapProbe) {
    }

    private record OverlapProbeEvidence(
            boolean legacyRouteProbePerformed,
            long legacyIdentityProbeCount,
            boolean legacyProvisioningRouteProbePerformed,
            long legacyProvisioningIdentityProbeCount) {
    }

    private record AuthoritativeClaim(
            long rowId,
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState,
            String parentRoute) {

        private String derivedRoute() {
            return parentRoute + "/" + repositoryName;
        }
    }

    private record LegacyClaim(
            long rowId,
            String repositoryId,
            String groupPath,
            String repositoryName,
            String canonicalPath) {

        private String derivedRoute() {
            return groupPath + "/" + repositoryName;
        }
    }

    private record CreationWalClaim(
            long rowId,
            String idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            String principalId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryId,
            String canonicalRoute,
            String status,
            String resultRepositoryState,
            long revision,
            String blockedReason) {
    }

    private record LegacyProvisioningClaim(
            long rowId,
            String repositoryId,
            String canonicalPath,
            String principalId,
            String keyFingerprint) {
    }
}
