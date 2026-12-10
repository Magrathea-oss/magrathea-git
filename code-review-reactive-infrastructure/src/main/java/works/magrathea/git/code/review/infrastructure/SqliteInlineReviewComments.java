package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewConversationPort;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.ReviewLineAnchor;

final class SqliteInlineReviewComments {
    private SqliteInlineReviewComments() {}

    static void schema(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pull_request_line_anchor (
                    comment_id INTEGER PRIMARY KEY REFERENCES pull_request_comment(comment_id),
                    repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL,
                    target TEXT NOT NULL, base TEXT NOT NULL, head TEXT NOT NULL,
                    path TEXT NOT NULL, side TEXT NOT NULL CHECK(side IN ('LEFT','RIGHT')),
                    line INTEGER NOT NULL CHECK(line>0),
                    FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id)
                )
                """);
        statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS pull_request_line_page
                ON pull_request_line_anchor(repository_id,pull_request_id,comment_id)
                """);
    }

    static void save(Connection db, PullRequest review, long comment, ReviewLineAnchor anchor) throws SQLException {
        try (var insert = db.prepareStatement("""
                INSERT INTO pull_request_line_anchor(comment_id,repository_id,pull_request_id,target,base,head,path,side,line)
                VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            insert.setLong(1, comment);
            insert.setString(2, review.repositoryId());
            insert.setString(3, review.id().toString());
            insert.setString(4, anchor.target());
            insert.setString(5, anchor.base());
            insert.setString(6, anchor.head());
            insert.setString(7, anchor.path());
            insert.setString(8, anchor.side());
            insert.setInt(9, anchor.line());
            insert.executeUpdate();
        }
    }

    static ReviewConversationPort.Comment comment(ResultSet row) throws SQLException {
        return comment(row, null, null);
    }

    static ReviewConversationPort.Comment comment(ResultSet row, Long root, String status) throws SQLException {
        var side = row.getString("side");
        var anchor = side == null ? null : new ReviewLineAnchor(row.getString("target"), row.getString("base"),
                row.getString("head"), row.getString("path"), side, row.getInt("line"));
        return new ReviewConversationPort.Comment(row.getLong("comment_id"), row.getString("author_id"),
                row.getString("body"), Instant.ofEpochMilli(row.getLong("created_at")), anchor, root, status);
    }

    static ReviewFiles.Page page(Connection db, PullRequest review, ReviewFiles.Diff diff, long after) throws SQLException {
        String id = review.id().toString();
        var paths = diff.files().stream().filter(file -> "TEXT".equals(file.status()) && !file.lines().isEmpty())
                .map(ReviewFiles.File::path).distinct().toList();
        if (paths.isEmpty()) {
            if (after != 0) throw new PullRequestReadService.NotFound();
            return new ReviewFiles.Page(id, diff, 0, List.of(), false);
        }
        String scope = """
                WHERE a.repository_id=? AND a.pull_request_id=? AND a.target=? AND a.base=? AND a.head=?
                  AND a.path IN (
                """ + String.join(",", Collections.nCopies(paths.size(), "?")) + ")";
        if (after != 0) {
            try (var cursor = db.prepareStatement("SELECT 1 FROM pull_request_line_anchor a " + scope + " AND a.comment_id=?")) {
                cursor.setLong(bindScope(cursor, review, diff, paths), after);
                try (var row = cursor.executeQuery()) {
                    if (!row.next()) throw new PullRequestReadService.NotFound();
                }
            }
        }
        try (var query = db.prepareStatement("""
                SELECT c.comment_id,c.author_id,c.body,c.created_at,a.target,a.base,a.head,a.path,a.side,a.line,
                       CASE WHEN p.resolved=1 THEN 'RESOLVED' ELSE 'OPEN' END AS thread_status
                FROM pull_request_line_anchor a JOIN pull_request_comment c USING(comment_id,repository_id,pull_request_id)
                LEFT JOIN review_thread_progress p ON p.root_id=a.comment_id
                """ + scope + " AND a.comment_id>? ORDER BY a.comment_id LIMIT ?")) {
            int index = bindScope(query, review, diff, paths);
            query.setLong(index++, after);
            query.setInt(index, ReviewConversationPort.PAGE_SIZE + 1);
            var items = new ArrayList<ReviewConversationPort.Comment>();
            try (var rows = query.executeQuery()) {
                while (items.size() < ReviewConversationPort.PAGE_SIZE && rows.next()) items.add(comment(rows, null, rows.getString("thread_status")));
                return new ReviewFiles.Page(id, diff, after, items, items.size() == ReviewConversationPort.PAGE_SIZE && rows.next());
            }
        }
    }

    private static int bindScope(PreparedStatement query, PullRequest review, ReviewFiles.Diff diff, List<String> paths)
            throws SQLException {
        query.setString(1, review.repositoryId());
        query.setString(2, review.id().toString());
        query.setString(3, diff.target());
        query.setString(4, diff.base());
        query.setString(5, diff.head());
        int index = 6;
        for (String path : paths) query.setString(index++, path);
        return index;
    }
}
