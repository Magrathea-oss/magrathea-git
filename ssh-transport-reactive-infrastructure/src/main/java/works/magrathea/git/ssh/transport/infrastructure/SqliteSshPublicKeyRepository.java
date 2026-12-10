package works.magrathea.git.ssh.transport.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;
import works.magrathea.git.identity.access.repository.application.SshPublicKeyRepository;
import works.magrathea.git.ssh.transport.application.AcceptedSshPublicKey;
import works.magrathea.git.ssh.transport.application.VanillaWriterKeyPort;

public final class SqliteSshPublicKeyRepository
        implements SshPublicKeyRepository, VanillaWriterKeyPort, AutoCloseable {

    private static final int SQLITE_BUSY = 5;
    private static final int SQLITE_LOCKED = 6;

    private final String jdbcUrl;
    private final Scheduler blockingScheduler;
    private final boolean ownsScheduler;

    public SqliteSshPublicKeyRepository(String jdbcUrl, int threadCap, int queueCap) {
        this(
                jdbcUrl,
                Schedulers.newBoundedElastic(
                        threadCap, queueCap, "ssh-public-key-sqlite"),
                true);
    }

    /** Uses a caller-owned bounded request scheduler. */
    public SqliteSshPublicKeyRepository(String jdbcUrl, Scheduler blockingScheduler) {
        this(jdbcUrl, blockingScheduler, false);
    }

    private SqliteSshPublicKeyRepository(
            String jdbcUrl,
            Scheduler blockingScheduler,
            boolean ownsScheduler) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        this.blockingScheduler = Objects.requireNonNull(
                blockingScheduler, "blockingScheduler");
        this.ownsScheduler = ownsScheduler;
    }

    @Override
    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open();
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS ssh_public_key (
                            fingerprint TEXT PRIMARY KEY,
                            algorithm TEXT NOT NULL,
                            key_bytes BLOB NOT NULL,
                            principal TEXT NOT NULL,
                            active INTEGER NOT NULL
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> save(
            SshPublicKey key,
            SshPublicKeyFingerprint fingerprint,
            String principal,
            boolean active) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(principal, "principal");
        if (!key.fingerprint().equals(fingerprint) || principal.isBlank()) {
            throw new IllegalArgumentException(
                    "SSH public key, fingerprint, and principal must be an exact identity");
        }
        return blocking(() -> {
            try (Connection connection = open();
                 PreparedStatement statement = connection.prepareStatement("""
                         INSERT INTO ssh_public_key
                             (fingerprint, algorithm, key_bytes, principal, active)
                         VALUES (?, ?, ?, ?, ?)
                         ON CONFLICT(fingerprint) DO UPDATE SET
                             active = excluded.active
                         WHERE ssh_public_key.algorithm = excluded.algorithm
                           AND ssh_public_key.key_bytes = excluded.key_bytes
                           AND ssh_public_key.principal = excluded.principal
                         """)) {
                statement.setString(1, fingerprint.hex());
                statement.setString(2, key.algorithm());
                statement.setBytes(3, key.keyBytes());
                statement.setString(4, principal);
                statement.setInt(5, active ? 1 : 0);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("SSH public-key fingerprint cannot be rebound");
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> enrollActive(SshPublicKey key, UUID principalId) {
        Objects.requireNonNull(key, "key");
        String principal = Objects.requireNonNull(principalId, "principalId").toString();
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO ssh_public_key (fingerprint, algorithm, key_bytes, principal, active)
                    VALUES (?, ?, ?, ?, 1)
                    ON CONFLICT(fingerprint) DO NOTHING
                    """)) {
                connection.setAutoCommit(false);
                String fingerprint = key.fingerprint().hex();
                insert.setString(1, fingerprint);
                insert.setString(2, key.algorithm());
                insert.setBytes(3, key.keyBytes());
                insert.setString(4, principal);
                boolean accepted = insert.executeUpdate() == 1 || hasExactActiveBinding(connection, key, fingerprint, principal);
                connection.commit();
                return accepted;
            }
        });
    }

    private static boolean hasExactActiveBinding(Connection connection, SshPublicKey key, String fingerprint, String principal)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT 1 FROM ssh_public_key
                WHERE fingerprint = ? AND algorithm = ? AND key_bytes = ? AND principal = ? AND active = 1
                """)) {
            statement.setString(1, fingerprint);
            statement.setString(2, key.algorithm());
            statement.setBytes(3, key.keyBytes());
            statement.setString(4, principal);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    @Override
    public Mono<AcceptedSshPublicKey> find(SshPublicKeyFingerprint fingerprint) {
        Objects.requireNonNull(fingerprint, "fingerprint");
        return blocking(() -> {
            try (Connection connection = open();
                 PreparedStatement statement = connection.prepareStatement("""
                         SELECT algorithm, key_bytes, principal, active
                         FROM ssh_public_key
                         WHERE fingerprint = ?
                         """)) {
                statement.setString(1, fingerprint.hex());
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new AcceptedSshPublicKey(
                            new SshPublicKey(
                                    result.getString("algorithm"),
                                    result.getBytes("key_bytes")),
                            fingerprint,
                            result.getString("principal"),
                            result.getBoolean("active"));
                }
            }
        });
    }

    @Override
    public Mono<AcceptedSshPublicKey> registerActive(
            SshPublicKey key,
            SshPublicKeyFingerprint fingerprint,
            String principalId) {
        return save(key, fingerprint, principalId, true)
                .then(find(fingerprint))
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Accepted SSH public key was not persisted")));
    }

    @Override
    public Mono<String> findPrincipalByFingerprint(SshPublicKeyFingerprint fingerprint) {
        Objects.requireNonNull(fingerprint, "fingerprint");
        return blocking(() -> {
            try (Connection connection = open();
                 PreparedStatement statement = connection.prepareStatement("""
                         SELECT principal FROM ssh_public_key
                         WHERE fingerprint = ? AND active = 1
                         """)) {
                statement.setString(1, fingerprint.hex());
                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {
                        return rs.getString("principal");
                    }
                    return null;
                }
            }
        });
    }

    @Override
    public Mono<Boolean> isRevoked(SshPublicKeyFingerprint fingerprint) {
        Objects.requireNonNull(fingerprint, "fingerprint");
        return blocking(() -> {
            try (Connection connection = open();
                 PreparedStatement statement = connection.prepareStatement("""
                         SELECT active FROM ssh_public_key
                         WHERE fingerprint = ?
                         """)) {
                statement.setString(1, fingerprint.hex());
                try (ResultSet rs = statement.executeQuery()) {
                    if (rs.next()) {
                        return !rs.getBoolean("active");
                    }
                    return false;
                }
            }
        });
    }

    @Override
    public void close() {
        if (ownsScheduler) {
            blockingScheduler.dispose();
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(blockingScheduler);
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T call() throws SQLException;
    }
}
