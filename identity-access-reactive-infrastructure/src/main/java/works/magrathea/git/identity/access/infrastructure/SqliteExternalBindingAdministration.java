package works.magrathea.git.identity.access.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.application.ManageExternalPrincipalBinding;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

/** Current binding state written by the installation owner, read by the OIDC resource server. */
public final class SqliteExternalBindingAdministration implements ManageExternalPrincipalBinding.Bindings, AutoCloseable {
    private final OwnerOnlyInstallationLock lock;
    private final Path database;
    private final Scheduler scheduler = Schedulers.newBoundedElastic(1, 8, "oidc-binding-owner");

    public SqliteExternalBindingAdministration(OwnerOnlyInstallationLock lock) {
        this.lock = lock;
        database = lock.dataDirectory().resolve("oidc-bindings.sqlite");
    }

    @Override
    public Mono<UUID> enable(ExternalSubjectKey key, UUID candidate) {
        return Mono.fromCallable(() -> {
            if (!checkFiles()) {
                Files.createFile(database, PosixFilePermissions.asFileAttribute(
                        SqliteExternalPrincipalBindingRepository.OWNER_FILE_PERMISSIONS));
            }
            try (var connection = open()) {
                connection.setAutoCommit(false);
                try (var schema = connection.createStatement()) {
                    schema.execute("""
                            CREATE TABLE IF NOT EXISTS oidc_principal_binding (
                                issuer TEXT NOT NULL, subject TEXT NOT NULL, principal_id TEXT,
                                active INTEGER NOT NULL CHECK (active IN (0,1)),
                                PRIMARY KEY (issuer, subject), CHECK (active = 0 OR principal_id IS NOT NULL))
                            """);
                    schema.executeUpdate("""
                            CREATE INDEX IF NOT EXISTS oidc_active_by_subject ON oidc_principal_binding(subject COLLATE BINARY,issuer COLLATE BINARY) WHERE active=1
                            """);
                    schema.executeUpdate("""
                            CREATE INDEX IF NOT EXISTS oidc_by_principal ON oidc_principal_binding(lower(principal_id), active DESC, issuer, subject)
                            """);
                }
                UUID principal;
                try (var statement = connection.prepareStatement("""
                        INSERT INTO oidc_principal_binding(issuer, subject, principal_id, active)
                        VALUES (?, ?, ?, 1)
                        ON CONFLICT(issuer, subject) DO UPDATE SET
                            active = 1, principal_id = coalesce(oidc_principal_binding.principal_id, excluded.principal_id)
                        WHERE oidc_principal_binding.issuer COLLATE BINARY = excluded.issuer
                          AND oidc_principal_binding.subject COLLATE BINARY = excluded.subject
                        RETURNING principal_id
                        """)) {
                    statement.setString(1, key.issuer());
                    statement.setString(2, key.subject());
                    statement.setString(3, candidate.toString());
                    try (var rows = statement.executeQuery()) {
                        if (!rows.next()) throw new SQLException("Conflicting external binding");
                        principal = SqliteExternalPrincipalBindingRepository.storedPrincipal(rows.getString(1));
                    }
                }
                connection.commit();
                return principal;
            }
        }).subscribeOn(scheduler);
    }

    @Override
    public Mono<Void> disable(ExternalSubjectKey key) {
        return Mono.fromCallable(() -> {
            if (checkFiles()) {
                try (var connection = open();
                        var statement = connection.prepareStatement("""
                                UPDATE oidc_principal_binding SET active = 0
                                WHERE issuer COLLATE BINARY = ? AND subject COLLATE BINARY = ? AND active = 1
                                """)) {
                    statement.setString(1, key.issuer());
                    statement.setString(2, key.subject());
                    statement.executeUpdate();
                }
            }
            return true;
        }).subscribeOn(scheduler).then();
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw");
    }

    private boolean checkFiles() throws IOException {
        if (!lock.isHeld()) throw new IOException("Installation lock required");
        return checkFiles(database);
    }

    static boolean checkFiles(Path database) throws IOException {
        boolean present = !Files.notExists(database, LinkOption.NOFOLLOW_LINKS);
        if (present) checkFile(database);
        for (String suffix : List.of("-journal", "-wal", "-shm")) {
            Path sidecar = database.resolveSibling(database.getFileName() + suffix);
            if (Files.notExists(sidecar, LinkOption.NOFOLLOW_LINKS)) continue;
            if (!present) throw new IOException("Orphaned binding store sidecar");
            checkFile(sidecar);
        }
        return present;
    }

    private static void checkFile(Path file) throws IOException {
        SqliteExternalPrincipalBindingRepository.requireOwnerOnlyFile(file);
        if (!Integer.valueOf(1).equals(Files.getAttribute(file, "unix:nlink", LinkOption.NOFOLLOW_LINKS))) {
            throw new IOException("Binding store file has multiple links");
        }
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
