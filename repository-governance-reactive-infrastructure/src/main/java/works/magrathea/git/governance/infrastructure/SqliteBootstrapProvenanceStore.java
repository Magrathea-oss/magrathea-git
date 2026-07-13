package works.magrathea.git.governance.infrastructure;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.BootstrapProvenance;
import works.magrathea.git.governance.repository.application.BootstrapProvenance.Outcome;
import works.magrathea.git.governance.repository.application.BootstrapProvenancePort;

/** Durable SQLite bootstrap provenance and transactional writability adapter. */
public final class SqliteBootstrapProvenanceStore implements BootstrapProvenancePort, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteBootstrapProvenanceStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "governance-bootstrap-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS repository_bootstrap_provenance (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            seed_commit_id TEXT NOT NULL,
                            resulting_refs TEXT NOT NULL,
                            outcome TEXT NOT NULL CHECK (outcome IN ('VERIFIED_WRITABLE', 'FAILED_CLOSED')),
                            PRIMARY KEY (repository_id, idempotency_key),
                            FOREIGN KEY (repository_id)
                                REFERENCES repository_governance_metadata(repository_id)
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<BootstrapProvenance> find(String repositoryId, String idempotencyKey) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM repository_bootstrap_provenance
                    WHERE repository_id = ? AND idempotency_key = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, idempotencyKey);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? decode(result) : null;
                }
            }
        });
    }

    @Override
    public Mono<Void> requirePending(String repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "SELECT write_state FROM repository_governance_metadata WHERE repository_id = ?")) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()
                            || !"GOVERNANCE_BOOTSTRAP_PENDING".equals(result.getString("write_state"))) {
                        throw new SQLException("Repository is not bootstrap-pending");
                    }
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<BootstrapProvenance> recordVerifiedAndActivate(BootstrapProvenance provenance) {
        if (provenance.outcome() != Outcome.VERIFIED_WRITABLE) {
            return Mono.error(new IllegalArgumentException("Verified activation requires success outcome"));
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    upsert(connection, provenance, false);
                    try (PreparedStatement activate = connection.prepareStatement("""
                            UPDATE repository_governance_metadata
                            SET write_state = 'GOVERNANCE_WRITABLE'
                            WHERE repository_id = ?
                              AND write_state IN ('GOVERNANCE_BOOTSTRAP_PENDING', 'GOVERNANCE_WRITABLE')
                            """)) {
                        activate.setString(1, provenance.repositoryId());
                        if (activate.executeUpdate() != 1) {
                            throw new SQLException("Repository cannot be activated from its current state");
                        }
                    }
                    connection.commit();
                    return provenance;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<BootstrapProvenance> recordFailure(BootstrapProvenance provenance) {
        if (provenance.outcome() != Outcome.FAILED_CLOSED) {
            return Mono.error(new IllegalArgumentException("Failure recording requires failed outcome"));
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                upsert(connection, provenance, true);
                return provenance;
            }
        });
    }

    /** Acceptance-visible current write state from durable application storage. */
    public Mono<String> writeState(String repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "SELECT write_state FROM repository_governance_metadata WHERE repository_id = ?")) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) throw new SQLException("Repository governance metadata not found");
                    return result.getString(1);
                }
            }
        });
    }

    private void upsert(Connection connection, BootstrapProvenance value, boolean preserveSuccess)
            throws SQLException {
        String identityGuard = """
                 WHERE repository_bootstrap_provenance.actor_id = excluded.actor_id
                   AND repository_bootstrap_provenance.binding_revision = excluded.binding_revision
                   AND repository_bootstrap_provenance.profile_family = excluded.profile_family
                   AND repository_bootstrap_provenance.profile_version = excluded.profile_version
                   AND repository_bootstrap_provenance.semantic_hash = excluded.semantic_hash
                   AND repository_bootstrap_provenance.seed_commit_id = excluded.seed_commit_id
                """;
        String successGuard = identityGuard + (preserveSuccess
                ? " AND repository_bootstrap_provenance.outcome <> 'VERIFIED_WRITABLE'"
                : "");
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO repository_bootstrap_provenance(
                    repository_id, idempotency_key, actor_id, binding_revision,
                    profile_family, profile_version, semantic_hash, seed_commit_id,
                    resulting_refs, outcome)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(repository_id, idempotency_key) DO UPDATE SET
                    actor_id = excluded.actor_id,
                    binding_revision = excluded.binding_revision,
                    profile_family = excluded.profile_family,
                    profile_version = excluded.profile_version,
                    semantic_hash = excluded.semantic_hash,
                    seed_commit_id = excluded.seed_commit_id,
                    resulting_refs = excluded.resulting_refs,
                    outcome = excluded.outcome
                """ + successGuard)) {
            statement.setString(1, value.repositoryId());
            statement.setString(2, value.idempotencyKey());
            statement.setString(3, value.actorId());
            statement.setLong(4, value.bindingRevision());
            statement.setString(5, value.profileFamily());
            statement.setString(6, value.profileVersion());
            statement.setString(7, value.semanticHash());
            statement.setString(8, value.seedCommitId());
            statement.setString(9, encodeRefs(value.resultingRefs()));
            statement.setString(10, value.outcome().name());
            int changed = statement.executeUpdate();
            if (changed != 1 && !preserveSuccess) {
                throw new SQLException("Idempotency key belongs to another bootstrap request");
            }
        }
    }

    private BootstrapProvenance decode(ResultSet result) throws SQLException {
        return new BootstrapProvenance(
                result.getString("repository_id"), result.getString("actor_id"),
                result.getLong("binding_revision"), result.getString("profile_family"),
                result.getString("profile_version"), result.getString("semantic_hash"),
                result.getString("seed_commit_id"), decodeRefs(result.getString("resulting_refs")),
                result.getString("idempotency_key"), Outcome.valueOf(result.getString("outcome")));
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    private static String encodeRefs(Map<String, String> refs) {
        return refs.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> encoded(entry.getKey()) + ":" + encoded(entry.getValue()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static Map<String, String> decodeRefs(String encodedRefs) {
        Map<String, String> refs = new LinkedHashMap<>();
        encodedRefs.lines().filter(line -> !line.isBlank()).forEach(line -> {
            int separator = line.indexOf(':');
            refs.put(decoded(line.substring(0, separator)), decoded(line.substring(separator + 1)));
        });
        return Map.copyOf(refs);
    }

    private static String encoded(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decoded(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }

    @Override
    public void close() { scheduler.dispose(); }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
