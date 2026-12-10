package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.Candidate;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.PendingAttempts;
import works.magrathea.git.git.repository.application.RepositoryFileAudit;

/** Stores exact file publication evidence and its independently observed outcome. */
public final class SqliteRepositoryFileAudit implements RepositoryFileAudit, PendingAttempts {
    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS file_mutation_audit (
                sequence INTEGER PRIMARY KEY,
                attempt_id TEXT NOT NULL UNIQUE,
                principal_id TEXT NOT NULL,
                repository_id TEXT NOT NULL,
                operation TEXT NOT NULL,
                path TEXT NOT NULL CHECK (length(path)>0),
                source_ref TEXT NOT NULL CHECK (substr(source_ref,1,11)='refs/heads/' AND length(source_ref)>11),
                full_ref TEXT NOT NULL CHECK (substr(full_ref,1,11)='refs/heads/' AND length(full_ref)>11),
                base_oid TEXT CHECK (length(base_oid)=40 AND base_oid NOT GLOB '*[^0-9a-f]*'
                    AND base_oid<>'0000000000000000000000000000000000000000'),
                expected_oid TEXT NOT NULL CHECK (length(expected_oid)=40 AND expected_oid NOT GLOB '*[^0-9a-f]*'),
                replacement_oid TEXT NOT NULL CHECK (length(replacement_oid)=40 AND replacement_oid NOT GLOB '*[^0-9a-f]*'
                    AND replacement_oid<>'0000000000000000000000000000000000000000'),
                profile_family TEXT,
                profile_version TEXT,
                binding_revision INTEGER,
                semantic_hash TEXT,
                requested_at INTEGER NOT NULL,
                status TEXT NOT NULL,
                finished_at INTEGER,
                target_path TEXT CHECK (length(target_path)>0),
                CHECK (expected_oid<>replacement_oid),
                CHECK (
                    (operation IN ('MOVE_FILE','COPY_FILE') AND target_path IS NOT NULL AND target_path<>path)
                    OR (operation NOT IN ('MOVE_FILE','COPY_FILE') AND target_path IS NULL)
                ),
                CHECK (
                    (operation IN ('INITIALIZE_TEXT','INITIALIZE_BINARY') AND base_oid IS NULL
                        AND full_ref=source_ref AND expected_oid='0000000000000000000000000000000000000000')
                    OR (operation IN ('CREATE_TEXT','EDIT_TEXT','DELETE_FILE','UPLOAD_BINARY','REPLACE_BINARY','MOVE_FILE','COPY_FILE','UPLOAD_FILES')
                        AND base_oid IS NOT NULL AND (expected_oid=base_oid
                            OR (full_ref<>source_ref AND expected_oid='0000000000000000000000000000000000000000')))
                ),
                CHECK (
                    (profile_family IS NULL AND profile_version IS NULL AND binding_revision IS NULL AND semantic_hash IS NULL)
                    OR (profile_family IS NOT NULL AND profile_version IS NOT NULL AND binding_revision IS NOT NULL
                        AND binding_revision>0 AND semantic_hash IS NOT NULL)
                ),
                CHECK (
                    (status='PENDING' AND finished_at IS NULL)
                    OR (status IN ('APPLIED','CONFLICT') AND finished_at IS NOT NULL AND finished_at>=requested_at)
                )
            ) STRICT
            """;
    private static final String CREATE_PENDING_INDEX = """
            CREATE INDEX IF NOT EXISTS file_mutation_audit_pending
            ON file_mutation_audit(sequence) WHERE status='PENDING'
            """;
    private static final String CREATE_UPLOAD_PATHS = """
            CREATE TABLE IF NOT EXISTS file_upload_audit_path (
                attempt_id TEXT NOT NULL REFERENCES file_mutation_audit(attempt_id),
                position INTEGER NOT NULL CHECK (position>=0 AND position<16),
                path TEXT NOT NULL CHECK (length(path)>0),
                PRIMARY KEY (attempt_id, position),
                UNIQUE (attempt_id, path)
            ) STRICT
            """;
    private static final String LEGACY_COLUMNS = """
            sequence, attempt_id, principal_id, repository_id, operation, path, source_ref, full_ref,
            base_oid, expected_oid, replacement_oid, profile_family, profile_version, binding_revision,
            semantic_hash, requested_at, status, finished_at
            """;
    private final OwnerOnlySqliteAuditFile file;

    public SqliteRepositoryFileAudit(Path database) {
        file = new OwnerOnlySqliteAuditFile(database, "File");
    }

    @Override
    public void begin(Attempt attempt) throws IOException {
        file.createIfAbsent();
        try (var connection = file.open(false)) {
            ensureSchema(connection);
            connection.setAutoCommit(false);
            try {
                insertAttempt(connection, attempt);
                insertUploadPaths(connection, attempt);
                connection.commit();
            } catch (SQLException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("File audit attempt could not be committed", failure);
        }
    }

    private static void insertAttempt(Connection connection, Attempt attempt) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO file_mutation_audit (attempt_id, principal_id, repository_id, operation, path, source_ref,
                    full_ref, base_oid, expected_oid, replacement_oid, profile_family, profile_version,
                    binding_revision, semantic_hash, requested_at, target_path, status)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PENDING')
                """)) {
            var change = attempt.change();
            var binding = attempt.binding().orElse(null);
            insert.setString(1, attempt.id().toString());
            insert.setString(2, attempt.principalId().toString());
            insert.setString(3, attempt.repositoryId().toString());
            insert.setString(4, change.operation().name());
            insert.setString(5, change.path());
            insert.setString(6, change.sourceRef());
            insert.setString(7, change.targetRef());
            insert.setString(8, change.baseObjectId());
            insert.setString(9, attempt.expectedObjectId());
            insert.setString(10, attempt.replacementObjectId());
            insert.setString(11, binding == null ? null : binding.family());
            insert.setString(12, binding == null ? null : binding.version());
            insert.setObject(13, binding == null ? null : binding.revision());
            insert.setString(14, binding == null ? null : binding.semanticHash());
            insert.setLong(15, attempt.requestedAt().toEpochMilli());
            insert.setString(16, change.targetPath());
            if (insert.executeUpdate() != 1) throw new SQLException("Could not write file audit attempt");
        }
    }

    private static void insertUploadPaths(Connection connection, Attempt attempt) throws SQLException {
        var paths = attempt.change().uploadedPaths();
        if (paths.isEmpty()) return;
        try (var insert = connection.prepareStatement("""
                INSERT INTO file_upload_audit_path (attempt_id, position, path) VALUES (?,?,?)
                """)) {
            for (int position = 0; position < paths.size(); position++) {
                insert.setString(1, attempt.id().toString());
                insert.setInt(2, position);
                insert.setString(3, paths.get(position));
                if (insert.executeUpdate() != 1) throw new SQLException("Could not write file upload audit path");
            }
        }
    }

    private static void ensureSchema(Connection connection) throws SQLException {
        try (var schema = connection.createStatement()) {
            if (supportsUploadManifest(schema)) return;
            schema.execute("BEGIN IMMEDIATE");
            try {
                if (!supportsUploadManifest(schema)) {
                    upgradeSchema(schema);
                }
                schema.execute("COMMIT");
            } catch (SQLException failure) {
                try {
                    schema.execute("ROLLBACK");
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private static void upgradeSchema(Statement schema) throws SQLException {
        String columns = hasDestinationPath(schema) ? LEGACY_COLUMNS + ", target_path" : LEGACY_COLUMNS;
        boolean legacyExists;
        try (var table = schema.executeQuery("PRAGMA table_info(file_mutation_audit)")) {
            legacyExists = table.next();
        }
        if (legacyExists) schema.executeUpdate("ALTER TABLE file_mutation_audit RENAME TO file_mutation_audit_previous");
        schema.executeUpdate(CREATE_TABLE);
        if (legacyExists) {
            schema.executeUpdate(("INSERT INTO file_mutation_audit (%s) SELECT %s FROM file_mutation_audit_previous")
                    .formatted(columns, columns));
            schema.executeUpdate("DROP TABLE file_mutation_audit_previous");
        }
        schema.executeUpdate(CREATE_PENDING_INDEX);
        schema.executeUpdate(CREATE_UPLOAD_PATHS);
    }

    private static boolean supportsUploadManifest(Statement schema) throws SQLException {
        try (var table = schema.executeQuery("""
                SELECT sql FROM sqlite_schema WHERE type='table' AND name='file_mutation_audit'
                """)) {
            return table.next() && table.getString(1).contains("'UPLOAD_FILES'");
        }
    }

    private static boolean hasDestinationPath(Statement schema) throws SQLException {
        try (var columns = schema.executeQuery("PRAGMA table_info(file_mutation_audit)")) {
            while (columns.next()) {
                if (columns.getString("name").equals("target_path")) return true;
            }
            return false;
        }
    }

    @Override
    public void finish(UUID attemptId, Outcome outcome, Instant observedAt) throws IOException {
        try (var connection = file.open(false); var update = connection.prepareStatement("""
                UPDATE file_mutation_audit SET status=?,finished_at=max(requested_at,?)
                WHERE attempt_id=? AND status='PENDING'
                """)) {
            update.setString(1, outcome.name());
            update.setLong(2, observedAt.toEpochMilli());
            update.setString(3, attemptId.toString());
            if (update.executeUpdate() != 1 && !(outcome == Outcome.APPLIED && alreadyApplied(connection, attemptId))) {
                throw new IOException("File audit outcome could not be committed");
            }
        } catch (SQLException failure) {
            throw new IOException("File audit outcome could not be committed", failure);
        }
    }

    private static boolean alreadyApplied(Connection connection, UUID attemptId) throws SQLException {
        try (var query = connection.prepareStatement("SELECT 1 FROM file_mutation_audit WHERE attempt_id=? AND status='APPLIED'")) {
            query.setString(1, attemptId.toString());
            try (var rows = query.executeQuery()) {
                return rows.next();
            }
        }
    }

    @Override
    public List<Candidate> after(long sequence, int limit) throws IOException {
        if (file.missing()) return List.of();
        try (var connection = file.open(true); var query = connection.prepareStatement("""
                SELECT sequence,attempt_id,repository_id,full_ref,expected_oid,replacement_oid
                FROM file_mutation_audit INDEXED BY file_mutation_audit_pending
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
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException("Pending file audit evidence could not be read", failure);
        }
    }

    @Override
    public boolean confirm(Candidate candidate, Instant observedAt) throws IOException {
        try (var connection = file.open(false); var update = connection.prepareStatement("""
                UPDATE file_mutation_audit SET status='APPLIED',finished_at=max(requested_at,?)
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
            throw new IOException("Recovered file audit outcome could not be committed", failure);
        }
    }
}
