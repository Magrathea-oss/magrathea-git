package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.DriverManager;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;
import works.magrathea.git.identity.access.repository.application.ExternalPrincipalBindingRepository;

/** Read-only owner-bound SQLite adapter for exact REQ-AUTH-004 subject bindings. */
public final class SqliteExternalPrincipalBindingRepository
        implements ExternalPrincipalBindingRepository, AutoCloseable {

    static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path databasePath;
    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteExternalPrincipalBindingRepository(
            Path databasePath, int threadCap, int queueCap) {
        if (databasePath == null || threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("OIDC binding-store configuration is invalid");
        }
        Path candidate = databasePath.toAbsolutePath().normalize();
        OwnerOnlyInstallationLock.validateDirectory(candidate.getParent());
        this.databasePath = candidate;
        requireOwnerOnlyFile(candidate);
        jdbcUrl = "jdbc:sqlite:" + candidate.toUri().toASCIIString() + "?mode=ro";
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "oidc-binding-sqlite");
    }

    @Override
    public Mono<Optional<UUID>> findActivePrincipal(ExternalSubjectKey externalSubjectKey) {
        Objects.requireNonNull(externalSubjectKey, "externalSubjectKey");
        Objects.requireNonNull(externalSubjectKey.issuer(), "issuer");
        Objects.requireNonNull(externalSubjectKey.subject(), "subject");
        return Mono.fromCallable(() -> findExactActiveBinding(externalSubjectKey))
                .subscribeOn(scheduler);
    }

    /** Confirms an operator-supplied immutable ID has a current external binding. */
    public Mono<Boolean> hasActiveBinding(UUID principal) {
        return Mono.fromCallable(() -> {
            requireOwnerOnlyFile(databasePath);
            try (var connection = DriverManager.getConnection(jdbcUrl)) { return hasActiveBinding(connection, principal); }
        }).subscribeOn(scheduler);
    }

    static boolean hasActiveBinding(java.sql.Connection db, UUID principal) throws java.sql.SQLException {
        try (var query = db.prepareStatement(
                "SELECT 1 FROM oidc_principal_binding WHERE lower(principal_id)=? AND active=1 LIMIT 1")) {
            query.setString(1, principal.toString());
            try (var rows = query.executeQuery()) { return rows.next(); }
        }
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private Optional<UUID> findExactActiveBinding(ExternalSubjectKey key) {
        requireOwnerOnlyFile(databasePath);
        try (var connection = DriverManager.getConnection(jdbcUrl);
                var statement = connection.prepareStatement("""
                        SELECT principal_id
                        FROM oidc_principal_binding
                        WHERE CAST(issuer AS BLOB) = CAST(? AS BLOB)
                          AND CAST(subject AS BLOB) = CAST(? AS BLOB)
                          AND active = 1
                          AND principal_id IS NOT NULL
                        """)) {
            statement.setString(1, key.issuer());
            statement.setString(2, key.subject());
            try (var rows = statement.executeQuery()) {
                return rows.next()
                        ? Optional.of(storedPrincipal(rows.getString("principal_id")))
                        : Optional.empty();
            }
        } catch (Exception failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    static UUID storedPrincipal(String stored) {
        UUID principal = UUID.fromString(stored);
        if (!principal.toString().equalsIgnoreCase(stored)) {
            throw new IllegalArgumentException("Invalid stored principal UUID");
        }
        return principal;
    }

    static void requireOwnerOnlyFile(Path databasePath) {
        try {
            PosixFileAttributes attributes = Files.readAttributes(
                    databasePath, PosixFileAttributes.class, NOFOLLOW_LINKS);
            PosixFileAttributes directoryAttributes = Files.readAttributes(
                    databasePath.getParent(), PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.permissions().equals(OWNER_FILE_PERMISSIONS)
                    || !attributes.owner().equals(directoryAttributes.owner())) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (java.io.IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }
}
