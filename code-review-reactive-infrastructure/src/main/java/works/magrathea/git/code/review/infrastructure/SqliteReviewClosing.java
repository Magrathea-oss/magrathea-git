package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.SQLException;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;

/** Current review lifecycle and operation-specific grant on the same SQLite writer. */
final class SqliteReviewClosing {
    private SqliteReviewClosing() {}

    static void grantOpener(Connection db, String repository, String review, String actor) throws SQLException {
        try (var insert = db.prepareStatement("""
                INSERT INTO pull_request_close_permission(repository_id,pull_request_id,principal_id,allowed)
                VALUES(?,?,?,1)
                """)) {
            insert.setString(1, repository);
            insert.setString(2, review);
            insert.setString(3, actor);
            insert.executeUpdate();
        }
    }

    static boolean available(Connection db, String repository, String review, String actor) throws SQLException {
        db.setAutoCommit(false);
        var current = visibleReview(db, repository, review, actor);
        return current != null && current.status() == PullRequestStatus.OPEN
                && hasGrant(db, repository, review, actor) && !SqliteMergePublication.hasPending(db, repository, review);
    }

    static PullRequest close(Connection db, String repository, String review, String actor) throws SQLException {
        try (var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            var current = visibleReview(db, repository, review, actor);
            if (current == null) return null;
            if (!hasGrant(db, repository, review, actor)) throw new ClosePullRequestPort.Denied();
            if (current.status() == PullRequestStatus.MERGED || SqliteMergePublication.hasPending(db, repository, review)) {
                throw new ClosePullRequestPort.Conflict();
            }
            if (current.status() == PullRequestStatus.CLOSED) {
                tx.execute("COMMIT");
                return current;
            }
            var closed = current.close();
            try (var update = db.prepareStatement("""
                    UPDATE pull_request SET status=?,terminal_at=? WHERE repository_id=? AND pull_request_id=? AND status=?
                    """)) {
                update.setString(1, closed.status().name());
                update.setLong(2, System.currentTimeMillis());
                update.setString(3, repository);
                update.setString(4, review);
                update.setString(5, current.status().name());
                if (update.executeUpdate() != 1) throw new SQLException("The admitted review changed");
            }
            tx.execute("COMMIT");
            return closed;
        }
    }

    private static PullRequest visibleReview(Connection db, String repository, String review, String actor) throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT pr.* FROM pull_request pr JOIN pull_request_view_permission view_grant USING(repository_id,pull_request_id)
                WHERE pr.repository_id=? AND pr.pull_request_id=? AND view_grant.principal_id=? AND view_grant.allowed=1
                """)) {
            query.setString(1, repository);
            query.setString(2, review);
            query.setString(3, actor);
            try (var rows = query.executeQuery()) {
                return rows.next() ? SqlitePullRequestRepositoryAdapter.restoreReview(rows) : null;
            }
        }
    }

    private static boolean hasGrant(Connection db, String repository, String review, String actor) throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT 1 FROM pull_request_close_permission
                WHERE repository_id=? AND pull_request_id=? AND principal_id=? AND allowed=1
                """)) {
            query.setString(1, repository);
            query.setString(2, review);
            query.setString(3, actor);
            try (var rows = query.executeQuery()) { return rows.next(); }
        }
    }
}
