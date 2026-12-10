package works.magrathea.git.code.review.infrastructure;

import works.magrathea.git.code.review.application.ConfirmReviewMerge;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.repository.application.CompletePullRequestMergePort.Publication;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;

/** SQLite write-ahead records. Each version-one payload freezes the admitted Git and governance facts. */
final class SqliteMergePublication {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    static void schema(Statement ddl) throws SQLException {
        ddl.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pull_request_merge_publication (
                    repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL, attempt TEXT NOT NULL UNIQUE,
                    payload_version INTEGER NOT NULL, evidence TEXT NOT NULL, completed INTEGER NOT NULL CHECK(completed IN (0,1)),
                    PRIMARY KEY(repository_id,pull_request_id),
                    FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id))
                """);
        ddl.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS preserve_pending_merge_review
                BEFORE UPDATE OF status,source_ref,target_ref ON pull_request
                WHEN EXISTS (SELECT 1 FROM pull_request_merge_publication
                    WHERE repository_id=OLD.repository_id AND pull_request_id=OLD.pull_request_id AND completed=0)
                    AND (NEW.status IS NOT OLD.status OR NEW.source_ref IS NOT OLD.source_ref OR NEW.target_ref IS NOT OLD.target_ref)
                BEGIN SELECT RAISE(ABORT,'Protected merge publication is pending'); END
                """);
    }

    static Publication find(Connection db, String repository, String review) throws SQLException {
        try (var q = db.prepareStatement("""
                SELECT attempt,payload_version,evidence,completed FROM pull_request_merge_publication
                WHERE repository_id=? AND pull_request_id=?
                """)) {
            q.setString(1, repository);
            q.setString(2, review);
            try (var row = q.executeQuery()) {
                if (!row.next()) return null;
                if (row.getInt(2) != 1) throw new SQLException("Unsupported merge publication format");
                var facts = JSON.readValue(row.getString(3), PullRequestMergeAudit.class);
                if (!repository.equals(facts.repositoryId()) || !review.equals(facts.pullRequestId())) {
                    throw new SQLException("Merge publication scope mismatch");
                }
                return new Publication(UUID.fromString(row.getString(1)), facts, row.getBoolean(4));
            }
        }
    }

    static ConfirmReviewMerge.Submission pendingFor(
            Connection db, String repository, String review, String actor) throws SQLException {
        if (!journalExists(db)) return null;
        var saved = find(db, repository, review);
        if (saved == null || saved.completed() || !actor.equals(saved.evidence().principalId())) return null;
        var facts = saved.evidence();
        return new ConfirmReviewMerge.Submission(facts.sourceTip(),
                facts.oldTargetObjectId(), facts.bindingRevision(), facts.semanticHash(), facts.strategy());
    }

    static boolean hasPending(Connection db, String repository, String review) throws SQLException {
        if (!journalExists(db)) return false;
        try (var query = db.prepareStatement("""
                SELECT 1 FROM pull_request_merge_publication
                WHERE repository_id=? AND pull_request_id=? AND completed=0
                """)) {
            query.setString(1, repository);
            query.setString(2, review);
            try (var rows = query.executeQuery()) { return rows.next(); }
        }
    }

    private static boolean journalExists(Connection db) throws SQLException {
        // Review-only and pre-journal installations can work before a first protected command.
        try (var q = db.prepareStatement("SELECT 1 FROM sqlite_schema WHERE type='table' AND name='pull_request_merge_publication'");
                var row = q.executeQuery()) {
            return row.next();
        }
    }

    static void insert(Connection db, Publication entry) throws SQLException {
        if (entry.completed()) throw new IllegalArgumentException("Expected a pending publication");
        try (var q = db.prepareStatement("""
                INSERT INTO pull_request_merge_publication(repository_id,pull_request_id,attempt,payload_version,evidence,completed)
                VALUES (?,?,?,1,?,0)
                """)) {
            q.setString(1, entry.evidence().repositoryId());
            q.setString(2, entry.evidence().pullRequestId());
            q.setString(3, entry.id().toString());
            q.setString(4, JSON.writeValueAsString(entry.evidence()));
            q.executeUpdate();
        }
    }

    static void complete(Connection db, Publication entry) throws SQLException {
        try (var q = db.prepareStatement("""
                UPDATE pull_request_merge_publication SET completed=1
                WHERE repository_id=? AND pull_request_id=? AND attempt=? AND completed=0
                """)) {
            q.setString(1, entry.evidence().repositoryId());
            q.setString(2, entry.evidence().pullRequestId());
            q.setString(3, entry.id().toString());
            if (q.executeUpdate() != 1) throw new SQLException("Missing pending merge publication");
        }
    }

    static void discardRejected(Connection db, Publication entry) throws SQLException {
        try (var q = db.prepareStatement("""
                DELETE FROM pull_request_merge_publication WHERE repository_id=? AND pull_request_id=? AND attempt=? AND completed=0
                """)) {
            q.setString(1, entry.evidence().repositoryId());
            q.setString(2, entry.evidence().pullRequestId());
            q.setString(3, entry.id().toString());
            q.executeUpdate();
        }
    }

    private SqliteMergePublication() { }
}
