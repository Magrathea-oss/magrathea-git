package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewConversationPort;
import works.magrathea.git.code.review.application.ReviewThreads;
import works.magrathea.git.code.review.application.SubmitReviewComment;
import works.magrathea.git.code.review.domain.DiscussionProgress;
import works.magrathea.git.code.review.domain.PullRequest;

final class SqliteReviewThreads {
    private SqliteReviewThreads() {}

    static void schema(Statement db) throws SQLException {
        db.executeUpdate("""
                CREATE TABLE IF NOT EXISTS review_thread_progress(
                    root_id INTEGER PRIMARY KEY REFERENCES pull_request_line_anchor(comment_id),
                    version INTEGER NOT NULL CHECK(version>0), resolved INTEGER NOT NULL CHECK(resolved IN (0,1)))
                """);
        db.executeUpdate("""
                CREATE TABLE IF NOT EXISTS review_thread_reply(
                    comment_id INTEGER PRIMARY KEY REFERENCES pull_request_comment(comment_id),
                    root_id INTEGER NOT NULL REFERENCES pull_request_line_anchor(comment_id))
                """);
        db.executeUpdate("CREATE INDEX IF NOT EXISTS review_thread_reply_page ON review_thread_reply(root_id,comment_id)");
        db.executeUpdate("""
                CREATE TABLE IF NOT EXISTS review_thread_result(
                    root_id INTEGER NOT NULL REFERENCES pull_request_line_anchor(comment_id),
                    actor TEXT NOT NULL, submission_key TEXT NOT NULL, operation TEXT NOT NULL,
                    expected_version INTEGER NOT NULL, result_version INTEGER NOT NULL, resolved INTEGER NOT NULL,
                    reply_id INTEGER REFERENCES review_thread_reply(comment_id), previous_reply INTEGER NOT NULL,
                    PRIMARY KEY(root_id,actor,submission_key))
                """);
    }

    private record Root(ReviewConversationPort.Comment comment, DiscussionProgress progress) {}

    private static Root root(Connection db, ReviewThreads.Scope scope) throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT coalesce(p.resolved,0),coalesce(p.version,0),c.comment_id,c.author_id,c.body,c.created_at,
                       a.target,a.base,a.head,a.path,a.side,a.line FROM pull_request_line_anchor a
                JOIN pull_request_comment c USING(comment_id,repository_id,pull_request_id)
                LEFT JOIN review_thread_progress p ON p.root_id=a.comment_id
                WHERE a.comment_id=? AND a.repository_id=? AND a.pull_request_id=?
                """)) {
            query.setLong(1, scope.root());
            query.setString(2, scope.repository().toString());
            query.setString(3, scope.review());
            try (var row = query.executeQuery()) {
                if (!row.next()) throw new PullRequestReadService.NotFound();
                return new Root(SqliteInlineReviewComments.comment(row), new DiscussionProgress(row.getBoolean(1), row.getLong(2)));
            }
        }
    }

    static ReviewConversationPort.Comment openingAt(Connection db, ReviewThreads.Scope scope) throws SQLException {
        var found = root(db, scope);
        var comment = found.comment();
        return new ReviewConversationPort.Comment(comment.id(), comment.authorId(), comment.body(), comment.createdAt(),
                comment.anchor(), null, ReviewThreads.status(found.progress()));
    }

    static ReviewThreads.Page page(Connection db, ReviewThreads.Scope scope, PullRequest review, long after) throws SQLException {
        var root = root(db, scope);
        var progress = root.progress();
        if (after != 0) {
            try (var cursor = db.prepareStatement("SELECT 1 FROM review_thread_reply WHERE root_id=? AND comment_id=?")) {
                cursor.setLong(1, scope.root());
                cursor.setLong(2, after);
                try (var row = cursor.executeQuery()) {
                    if (!row.next()) throw new PullRequestReadService.NotFound();
                }
            }
        }
        try (var query = db.prepareStatement("""
                SELECT c.comment_id,c.author_id,c.body,c.created_at FROM review_thread_reply r
                JOIN pull_request_comment c USING(comment_id)
                WHERE r.root_id=? AND r.comment_id>? AND c.repository_id=? AND c.pull_request_id=?
                ORDER BY r.comment_id LIMIT ?
                """)) {
            query.setLong(1, scope.root());
            query.setLong(2, after);
            query.setString(3, scope.repository().toString());
            query.setString(4, scope.review());
            query.setInt(5, ReviewConversationPort.PAGE_SIZE + 1);
            var replies = new ArrayList<ReviewConversationPort.Comment>();
            try (var rows = query.executeQuery()) {
                while (replies.size() < ReviewConversationPort.PAGE_SIZE && rows.next()) {
                    replies.add(new ReviewConversationPort.Comment(rows.getLong(1), rows.getString(2), rows.getString(3),
                            Instant.ofEpochMilli(rows.getLong(4)), null, scope.root()));
                }
                boolean more = replies.size() == ReviewConversationPort.PAGE_SIZE && rows.next();
                return new ReviewThreads.Page(scope, ReviewThreads.status(progress), progress.version(), review.acceptsComments(),
                        after, root.comment(), replies, more);
            }
        }
    }

    static ReviewThreads.Result change(Connection db, ReviewThreads.Scope scope, PullRequest review, UUID key,
            ReviewThreads.Command command) throws SQLException {
        var current = root(db, scope).progress();
        var replay = previousResult(db, scope, key, command);
        if (replay != null) return replay;
        var next = command.apply(review, current);
        Long reply = null;
        long previous = 0;
        if (command.operation() == ReviewThreads.Operation.REPLY) {
            try (var query = db.prepareStatement("SELECT coalesce(max(comment_id),0) FROM review_thread_reply WHERE root_id=?")) {
                query.setLong(1, scope.root());
                try (var row = query.executeQuery()) { row.next(); previous = row.getLong(1); }
            }
            reply = addReply(db, scope, command.body());
        }
        try (var update = db.prepareStatement("""
                INSERT INTO review_thread_progress(root_id,version,resolved) VALUES(?,?,?)
                ON CONFLICT(root_id) DO UPDATE SET version=excluded.version,resolved=excluded.resolved
                """)) {
            update.setLong(1, scope.root());
            update.setLong(2, next.version());
            update.setBoolean(3, next.resolved());
            update.executeUpdate();
        }
        try (var insert = db.prepareStatement("""
                INSERT INTO review_thread_result(root_id,actor,submission_key,operation,expected_version,result_version,
                    resolved,reply_id,previous_reply) VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            insert.setLong(1, scope.root());
            insert.setString(2, scope.actor());
            insert.setString(3, key.toString());
            insert.setString(4, command.operation().name());
            insert.setLong(5, command.expectedVersion());
            insert.setLong(6, next.version());
            insert.setBoolean(7, next.resolved());
            insert.setObject(8, reply);
            insert.setLong(9, previous);
            insert.executeUpdate();
        }
        return new ReviewThreads.Result(scope, command, ReviewThreads.status(next), next.version(), reply, previous);
    }

    private static ReviewThreads.Result previousResult(Connection db, ReviewThreads.Scope scope, UUID key,
            ReviewThreads.Command command) throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT r.operation,r.expected_version,c.body,r.resolved,r.result_version,r.reply_id,r.previous_reply
                FROM review_thread_result r LEFT JOIN pull_request_comment c ON c.comment_id=r.reply_id
                WHERE r.root_id=? AND r.actor=? AND r.submission_key=?
                """)) {
            query.setLong(1, scope.root());
            query.setString(2, scope.actor());
            query.setString(3, key.toString());
            try (var row = query.executeQuery()) {
                if (!row.next()) return null;
                var stored = new ReviewThreads.Command(ReviewThreads.Operation.valueOf(row.getString(1)), row.getLong(2), row.getString(3));
                if (!command.equals(stored)) throw new SubmitReviewComment.KeyConflict();
                var progress = new DiscussionProgress(row.getBoolean(4), row.getLong(5));
                long id = row.getLong(6);
                Long reply = row.wasNull() ? null : id;
                return new ReviewThreads.Result(scope, stored, ReviewThreads.status(progress), progress.version(), reply, row.getLong(7));
            }
        }
    }

    private static long addReply(Connection db, ReviewThreads.Scope scope, String body) throws SQLException {
        long id;
        try (var insert = db.prepareStatement("""
                INSERT INTO pull_request_comment(repository_id,pull_request_id,author_id,body,created_at)
                VALUES(?,?,?,?,?) RETURNING comment_id
                """)) {
            insert.setString(1, scope.repository().toString());
            insert.setString(2, scope.review());
            insert.setString(3, scope.actor());
            insert.setString(4, body);
            insert.setLong(5, System.currentTimeMillis());
            try (var row = insert.executeQuery()) {
                if (!row.next()) throw new SQLException("Missing stored reply");
                id = row.getLong(1);
            }
        }
        try (var link = db.prepareStatement("INSERT INTO review_thread_reply(comment_id,root_id) VALUES(?,?)")) {
            link.setLong(1, id);
            link.setLong(2, scope.root());
            link.executeUpdate();
        }
        return id;
    }
}
