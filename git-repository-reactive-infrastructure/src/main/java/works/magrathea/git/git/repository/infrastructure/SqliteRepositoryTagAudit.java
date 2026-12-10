package works.magrathea.git.git.repository.infrastructure;

import static works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.PAGE_SIZE;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.CursorUnavailable;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.Evidence;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.Observation;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.Page;
import works.magrathea.git.git.repository.application.RepositoryTagAudit;

/** Each intent and terminal observation is independently committed on the admitted write worker. */
public final class SqliteRepositoryTagAudit implements RepositoryTagAudit, ReadRepositoryTagAudit.Reader {
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS tag_mutation_audit (
                sequence INTEGER PRIMARY KEY,
                attempt_id TEXT NOT NULL UNIQUE,
                principal_id TEXT NOT NULL,
                repository_id TEXT NOT NULL,
                operation TEXT NOT NULL CHECK (operation IN ('CREATE_LIGHTWEIGHT','CREATE_ANNOTATED','DELETE')),
                full_ref TEXT NOT NULL CHECK (substr(full_ref,1,10)='refs/tags/' AND length(full_ref)>10),
                expected_oid TEXT NOT NULL CHECK (length(expected_oid)=40 AND expected_oid NOT GLOB '*[^0-9a-f]*'),
                replacement_oid TEXT NOT NULL CHECK (length(replacement_oid)=40 AND replacement_oid NOT GLOB '*[^0-9a-f]*'),
                requested_at INTEGER NOT NULL,
                status TEXT NOT NULL,
                finished_at INTEGER,
                rejection TEXT,
                CHECK (
                    (status='PENDING' AND finished_at IS NULL AND rejection IS NULL)
                    OR (status='APPLIED' AND finished_at IS NOT NULL AND rejection IS NULL AND expected_oid<>replacement_oid)
                    OR (status='REJECTED' AND finished_at IS NOT NULL AND rejection IS NOT NULL
                        AND rejection IN ('CONFLICT','TARGET_UNAVAILABLE'))
                )
            ) STRICT
            """;

    private final OwnerOnlySqliteAuditFile file;

    public SqliteRepositoryTagAudit(Path database) {
        file = new OwnerOnlySqliteAuditFile(database, "Tag");
    }

    @Override
    public void begin(Attempt attempt, Optional<PolicyBinding> binding) throws IOException {
        file.createIfAbsent();
        try (var connection = file.open(false)) {
            try (var schema = connection.createStatement()) {
                schema.executeUpdate(CREATE_TABLE);
                schema.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS tag_mutation_audit_repository_sequence
                        ON tag_mutation_audit(repository_id, sequence DESC)
                        """);
            }
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("""
                    INSERT INTO tag_mutation_audit (attempt_id, principal_id, repository_id, operation, full_ref,
                            expected_oid, replacement_oid, requested_at, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                    """)) {
                insert.setString(1, attempt.id().toString());
                insert.setString(2, attempt.principalId().toString());
                insert.setString(3, attempt.repositoryId().toString());
                insert.setString(4, attempt.operation().name());
                insert.setString(5, attempt.exactRef());
                insert.setString(6, attempt.expectedObjectId());
                insert.setString(7, attempt.replacementObjectId());
                insert.setLong(8, attempt.requestedAt().toEpochMilli());
                if (insert.executeUpdate() != 1) throw new IOException("Tag audit intent could not be committed");
            }
            if (binding.isPresent()) insertBinding(connection, attempt.id(), binding.orElseThrow());
            connection.commit();
        } catch (SQLException failure) {
            throw new IOException("Tag audit intent could not be committed", failure);
        }
    }

    private static void insertBinding(Connection connection, UUID attempt, PolicyBinding binding) throws SQLException {
        try (var schema = connection.createStatement()) {
            schema.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS tag_mutation_policy (
                        attempt_id TEXT PRIMARY KEY NOT NULL REFERENCES tag_mutation_audit(attempt_id),
                        profile_family TEXT NOT NULL,
                        profile_version TEXT NOT NULL,
                        binding_revision INTEGER NOT NULL CHECK (binding_revision>0),
                        semantic_hash TEXT NOT NULL
                    ) STRICT
                    """);
        }
        try (var insert = connection.prepareStatement("""
                INSERT INTO tag_mutation_policy (attempt_id, profile_family, profile_version, binding_revision, semantic_hash)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            insert.setString(1, attempt.toString());
            insert.setString(2, binding.family());
            insert.setString(3, binding.version());
            insert.setLong(4, binding.revision());
            insert.setString(5, binding.semanticHash());
            if (insert.executeUpdate() != 1) throw new SQLException("Tag policy witness was not stored");
        }
    }

    @Override
    public void finish(UUID attemptId, Outcome outcome, Instant observedAt) throws IOException {
        try (var connection = file.open(false); var update = connection.prepareStatement("""
                UPDATE tag_mutation_audit SET status=?, finished_at=?, rejection=?
                WHERE attempt_id=? AND status='PENDING'
                """)) {
            boolean applied = outcome == Outcome.APPLIED;
            update.setString(1, applied ? "APPLIED" : "REJECTED");
            update.setLong(2, observedAt.toEpochMilli());
            update.setString(3, applied ? null : outcome.name());
            update.setString(4, attemptId.toString());
            if (update.executeUpdate() != 1) throw new IOException("Tag audit outcome could not be committed");
        } catch (SQLException failure) {
            throw new IOException("Tag audit outcome could not be committed", failure);
        }
    }

    @Override
    public Page page(UUID repository, Optional<UUID> before) throws IOException {
        if (file.missing()) {
            if (before.isPresent()) throw new CursorUnavailable();
            return new Page(repository, before, List.of(), Optional.empty());
        }
        try (var connection = file.open(true)) {
            connection.setAutoCommit(false);
            var entries = select(connection, repository, before);
            connection.commit();
            Optional<UUID> next = Optional.empty();
            if (entries.size() > PAGE_SIZE) {
                entries.removeLast();
                next = Optional.of(entries.getLast().attempt().id());
            }
            return new Page(repository, before, entries, next);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException("Tag audit evidence could not be read", failure);
        }
    }

    private static ArrayList<Evidence> select(Connection connection, UUID repository, Optional<UUID> before) throws SQLException {
        String sql = """
                SELECT attempt_id, principal_id, operation, full_ref, expected_oid, replacement_oid,
                       requested_at, status, finished_at, rejection
                FROM tag_mutation_audit WHERE repository_id=?
                """;
        if (before.isPresent()) sql += " AND sequence<?";
        sql += " ORDER BY sequence DESC LIMIT ?";
        try (var query = connection.prepareStatement(sql)) {
            query.setString(1, repository.toString());
            if (before.isPresent()) query.setLong(2, sequence(connection, repository, before.orElseThrow()));
            query.setInt(before.isPresent() ? 3 : 2, PAGE_SIZE + 1);
            var entries = new ArrayList<Evidence>(PAGE_SIZE + 1);
            try (var rows = query.executeQuery()) {
                while (rows.next()) entries.add(evidence(rows, repository));
            }
            return entries;
        }
    }

    private static long sequence(Connection connection, UUID repository, UUID before) throws SQLException {
        try (var query = connection.prepareStatement("SELECT sequence FROM tag_mutation_audit WHERE repository_id=? AND attempt_id=?")) {
            query.setString(1, repository.toString());
            query.setString(2, before.toString());
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new CursorUnavailable();
                return rows.getLong(1);
            }
        }
    }

    private static Evidence evidence(ResultSet row, UUID repository) throws SQLException {
        var attempt = new Attempt(UUID.fromString(row.getString("attempt_id")), UUID.fromString(row.getString("principal_id")),
                repository, Operation.valueOf(row.getString("operation")), row.getString("full_ref"),
                row.getString("expected_oid"), row.getString("replacement_oid"), Instant.ofEpochMilli(row.getLong("requested_at")));
        Optional<Observation> observation = switch (row.getString("status")) {
            case "PENDING" -> Optional.empty();
            case "APPLIED" -> Optional.of(new Observation(Outcome.APPLIED, Instant.ofEpochMilli(row.getLong("finished_at"))));
            case "REJECTED" -> Optional.of(new Observation(
                    Outcome.valueOf(row.getString("rejection")), Instant.ofEpochMilli(row.getLong("finished_at"))));
            default -> throw new SQLException("Unknown tag audit status");
        };
        return new Evidence(attempt, observation);
    }
}
