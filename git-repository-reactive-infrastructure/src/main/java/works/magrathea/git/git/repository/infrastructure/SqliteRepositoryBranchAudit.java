package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.Candidate;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.PendingAttempts;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion;

/** Stores the exact branch evidence before publication and the observed outcome afterward. */
public final class SqliteRepositoryBranchAudit implements RepositoryBranchAudit, PendingAttempts {
    private static final String ABSENT = "0".repeat(40);
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS branch_mutation_audit (
                sequence INTEGER PRIMARY KEY,
                attempt_id TEXT NOT NULL UNIQUE,
                principal_id TEXT NOT NULL,
                repository_id TEXT NOT NULL,
                operation TEXT NOT NULL,
                full_ref TEXT NOT NULL CHECK (substr(full_ref,1,11)='refs/heads/' AND length(full_ref)>11),
                expected_oid TEXT NOT NULL CHECK (length(expected_oid)=40 AND expected_oid NOT GLOB '*[^0-9a-f]*'),
                replacement_oid TEXT NOT NULL CHECK (length(replacement_oid)=40 AND replacement_oid NOT GLOB '*[^0-9a-f]*'),
                start_point TEXT,
                default_ref TEXT,
                default_oid TEXT,
                profile_family TEXT,
                profile_version TEXT,
                binding_revision INTEGER,
                semantic_hash TEXT,
                requested_at INTEGER NOT NULL,
                status TEXT NOT NULL,
                finished_at INTEGER,
                rejection TEXT,
                CHECK (expected_oid <> replacement_oid),
                CHECK (
                    (operation='CREATE' AND expected_oid='0000000000000000000000000000000000000000'
                        AND start_point IS NOT NULL AND default_ref IS NULL AND default_oid IS NULL)
                    OR (operation='DELETE_MERGED' AND replacement_oid='0000000000000000000000000000000000000000'
                        AND start_point IS NULL AND default_ref IS NOT NULL
                        AND substr(default_ref,1,11)='refs/heads/' AND length(default_ref)>11
                        AND default_oid IS NOT NULL AND length(default_oid)=40
                        AND default_oid NOT GLOB '*[^0-9a-f]*'
                        AND default_oid<>'0000000000000000000000000000000000000000')
                ),
                CHECK (
                    (profile_family IS NULL AND profile_version IS NULL AND binding_revision IS NULL AND semantic_hash IS NULL)
                    OR (profile_family IS NOT NULL AND profile_version IS NOT NULL AND binding_revision IS NOT NULL
                        AND binding_revision>0 AND semantic_hash IS NOT NULL)
                ),
                CHECK (
                    (status='PENDING' AND finished_at IS NULL AND rejection IS NULL)
                    OR (status='APPLIED' AND finished_at IS NOT NULL AND rejection IS NULL)
                    OR (status='REJECTED' AND finished_at IS NOT NULL AND rejection IS NOT NULL
                        AND (rejection='CONFLICT' OR (operation='CREATE' AND rejection='START_UNAVAILABLE')
                            OR (operation='DELETE_MERGED' AND rejection='NOT_INTEGRATED')))
                )
            ) STRICT
            """;

    private final OwnerOnlySqliteAuditFile file;

    public SqliteRepositoryBranchAudit(Path database) {
        file = new OwnerOnlySqliteAuditFile(database, "Branch");
    }

    @Override
    public void begin(Attempt attempt) throws IOException {
        file.createIfAbsent();
        try (var connection = file.open(false)) {
            try (var schema = connection.createStatement()) {
                schema.executeUpdate(CREATE_TABLE);
                schema.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS branch_mutation_audit_repository_sequence
                        ON branch_mutation_audit(repository_id, sequence DESC)
                        """);
            }
            try (var insert = connection.prepareStatement("""
                    INSERT INTO branch_mutation_audit (attempt_id,principal_id,repository_id,operation,full_ref,
                        expected_oid,replacement_oid,start_point,default_ref,default_oid,
                        profile_family,profile_version,binding_revision,semantic_hash,requested_at,status)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PENDING')
                    """)) {
                insert.setString(1, attempt.id().toString());
                insert.setString(2, attempt.principalId().toString());
                insert.setString(3, attempt.repositoryId().toString());
                insert.setString(5, attempt.change().ref());
                setChange(insert, attempt.change());
                setPolicy(insert, attempt.binding().orElse(null));
                insert.setLong(15, attempt.requestedAt().toEpochMilli());
                if (insert.executeUpdate() != 1) throw new IOException("Branch audit attempt could not be committed");
            }
        } catch (SQLException failure) {
            throw new IOException("Branch audit attempt could not be committed", failure);
        }
    }

    private static void setChange(PreparedStatement insert, Change change) throws SQLException {
        switch (change) {
            case Creation creation -> {
                insert.setString(4, "CREATE");
                insert.setString(6, ABSENT);
                insert.setString(7, creation.commitId());
                insert.setString(8, creation.startPoint());
                insert.setNull(9, Types.VARCHAR);
                insert.setNull(10, Types.VARCHAR);
            }
            case RepositoryBranchDeletion.Selection deletion -> {
                insert.setString(4, "DELETE_MERGED");
                insert.setString(6, deletion.expectedObjectId());
                insert.setString(7, ABSENT);
                insert.setNull(8, Types.VARCHAR);
                insert.setString(9, deletion.defaultRef());
                insert.setString(10, deletion.expectedDefaultObjectId());
            }
        }
    }

    private static void setPolicy(PreparedStatement insert, PolicyBinding binding) throws SQLException {
        if (binding == null) {
            insert.setNull(11, Types.VARCHAR);
            insert.setNull(12, Types.VARCHAR);
            insert.setNull(13, Types.BIGINT);
            insert.setNull(14, Types.VARCHAR);
            return;
        }
        insert.setString(11, binding.family());
        insert.setString(12, binding.version());
        insert.setLong(13, binding.revision());
        insert.setString(14, binding.semanticHash());
    }

    @Override
    public void finish(UUID attempt, Outcome outcome, Instant observedAt) throws IOException {
        try (var connection = file.open(false); var update = connection.prepareStatement("""
                UPDATE branch_mutation_audit SET status=?,finished_at=?,rejection=?
                WHERE attempt_id=? AND status='PENDING'
                """)) {
            boolean applied = outcome == Outcome.APPLIED;
            update.setString(1, applied ? "APPLIED" : "REJECTED");
            update.setLong(2, observedAt.toEpochMilli());
            update.setString(3, applied ? null : outcome.name());
            update.setString(4, attempt.toString());
            if (update.executeUpdate() != 1 && !(applied && alreadyApplied(connection, attempt))) {
                throw new IOException("Branch audit outcome could not be committed");
            }
        } catch (SQLException failure) {
            throw new IOException("Branch audit outcome could not be committed", failure);
        }
    }

    private static boolean alreadyApplied(Connection connection, UUID attempt) throws SQLException {
        try (var query = connection.prepareStatement("SELECT 1 FROM branch_mutation_audit WHERE attempt_id=? AND status='APPLIED'")) {
            query.setString(1, attempt.toString());
            try (var rows = query.executeQuery()) {
                return rows.next();
            }
        }
    }

    @Override
    public List<Candidate> after(long sequence, int limit) throws IOException {
        if (file.missing()) return List.of();
        try (var connection = file.open(false)) {
            try (var schema = connection.createStatement()) {
                schema.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS branch_mutation_audit_pending
                        ON branch_mutation_audit(sequence) WHERE status='PENDING'
                        """);
            }
            try (var query = connection.prepareStatement("""
                    SELECT sequence,attempt_id,repository_id,full_ref,expected_oid,replacement_oid
                    FROM branch_mutation_audit INDEXED BY branch_mutation_audit_pending
                    WHERE status='PENDING' AND sequence>? ORDER BY sequence LIMIT ?
                    """)) {
                query.setLong(1, sequence);
                query.setInt(2, limit);
                var candidates = new ArrayList<Candidate>(limit);
                try (var rows = query.executeQuery()) {
                    while (rows.next()) {
                        candidates.add(new Candidate(rows.getLong("sequence"), UUID.fromString(rows.getString("attempt_id")),
                                UUID.fromString(rows.getString("repository_id")), rows.getString("full_ref"),
                                rows.getString("expected_oid"), rows.getString("replacement_oid")));
                    }
                }
                return List.copyOf(candidates);
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException("Pending branch evidence could not be read", failure);
        }
    }

    @Override
    public boolean confirm(Candidate candidate, Instant observedAt) throws IOException {
        try (var connection = file.open(false); var update = connection.prepareStatement("""
                UPDATE branch_mutation_audit SET status='APPLIED',finished_at=?
                WHERE sequence=? AND attempt_id=? AND repository_id=? AND full_ref=?
                    AND expected_oid=? AND replacement_oid=? AND status='PENDING'
                """)) {
            update.setLong(1, observedAt.toEpochMilli());
            update.setLong(2, candidate.sequence());
            update.setString(3, candidate.attemptId().toString());
            update.setString(4, candidate.repositoryId().toString());
            update.setString(5, candidate.ref());
            update.setString(6, candidate.expectedObjectId());
            update.setString(7, candidate.replacementObjectId());
            return update.executeUpdate() == 1;
        } catch (SQLException failure) {
            throw new IOException("Recovered branch outcome could not be committed", failure);
        }
    }
}
