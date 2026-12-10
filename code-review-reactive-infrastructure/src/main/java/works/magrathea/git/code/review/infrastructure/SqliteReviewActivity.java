package works.magrathea.git.code.review.infrastructure;

import static works.magrathea.git.code.review.application.ReviewActivity.PAGE_SIZE;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.sqlite.ProgressHandler;
import org.sqlite.SQLiteErrorCode;
import works.magrathea.git.code.review.application.ReviewActivity.Entry;
import works.magrathea.git.code.review.application.ReviewActivity.Key;
import works.magrathea.git.code.review.application.ReviewActivity.Kind;
import works.magrathea.git.code.review.application.ReviewActivity.Page;
import works.magrathea.git.code.review.application.ReviewActivity.Status;

/** Projects durable review and comment facts using current view grants in one read snapshot. */
final class SqliteReviewActivity {
    private static final String VISIBLE_REVIEWS = "FROM pull_request AS pr\n" + SqliteViewableReviewPages.VIEW_GRANTS
            + "WHERE pr.repository_id=?1 AND view_grant.principal_id=?2\n";
    private static final String COMMENTS = """
            FROM pull_request_comment AS c
            JOIN pull_request AS pr ON c.repository_id=pr.repository_id AND c.pull_request_id=pr.pull_request_id
            """ + SqliteViewableReviewPages.VIEW_GRANTS
            + "WHERE c.repository_id=?1 AND view_grant.principal_id=?2\n";
    private static final long MAX_QUERY_NANOS = 1_000_000_000L;
    private static final int INSTRUCTIONS_PER_CHECK = 1_000;
    private static final int MAX_CHECKS = 1_000;
    private static final String PAGE = """
            WITH openings AS (
                SELECT 'OPENED' AS kind, pr.pull_request_id AS event_id, pr.pull_request_id AS review_id, pr.title,
                       pr.created_at AS occurred_at, 0 AS conversation_after, pr.pull_request_id AS event_sort, 0 AS kind_sort
                %s
                AND pr.created_at <= coalesce(?3, 9223372036854775807)
                AND (?3 IS NULL OR (pr.created_at, 0, pr.pull_request_id COLLATE BINARY) < (?3, ?4, ?5))
                ORDER BY pr.created_at DESC, pr.pull_request_id COLLATE BINARY DESC LIMIT ?6
            ), comments AS (
                SELECT 'COMMENTED', CAST(c.comment_id AS TEXT), pr.pull_request_id, pr.title, c.created_at,
                       coalesce((SELECT previous.comment_id FROM pull_request_comment previous
                         WHERE previous.repository_id=c.repository_id AND previous.pull_request_id=c.pull_request_id
                           AND previous.comment_id<c.comment_id ORDER BY previous.comment_id DESC LIMIT 1), 0),
                       printf('%%019d', c.comment_id), 1
                %s
                AND c.created_at <= coalesce(?3, 9223372036854775807)
                AND (?3 IS NULL OR (c.created_at, 1, printf('%%019d', c.comment_id) COLLATE BINARY) < (?3, ?4, ?5))
                ORDER BY c.created_at DESC, c.comment_id DESC LIMIT ?6
            ), terminals AS (
                SELECT pr.status, pr.pull_request_id, pr.pull_request_id, pr.title,
                       pr.terminal_at, 0, pr.pull_request_id, 2
                %s
                AND pr.terminal_at IS NOT NULL AND pr.status IN ('CLOSED', 'MERGED')
                AND pr.terminal_at <= coalesce(?3, 9223372036854775807)
                AND (?3 IS NULL OR (pr.terminal_at, 2, pr.pull_request_id COLLATE BINARY) < (?3, ?4, ?5))
                ORDER BY pr.terminal_at DESC, pr.pull_request_id COLLATE BINARY DESC LIMIT ?6
            )
            SELECT * FROM (SELECT * FROM openings UNION ALL SELECT * FROM comments UNION ALL SELECT * FROM terminals)
            ORDER BY occurred_at DESC, kind_sort DESC, event_sort COLLATE BINARY DESC LIMIT ?6
            """.formatted(VISIBLE_REVIEWS, COMMENTS, VISIBLE_REVIEWS);

    private SqliteReviewActivity() {}

    static void indexes(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS pull_request_activity ON pull_request(repository_id, created_at DESC, pull_request_id DESC)
                """);
        statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS pull_request_comment_activity
                ON pull_request_comment(repository_id, created_at DESC, comment_id DESC)
                """);
        statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS pull_request_terminal_activity
                ON pull_request(repository_id, terminal_at DESC, pull_request_id DESC)
                WHERE terminal_at IS NOT NULL AND status IN ('CLOSED', 'MERGED')
                """);
    }

    static Page read(Connection db, UUID repository, String actor, Optional<Key> before) throws SQLException {
        db.setAutoCommit(false);
        long deadline = System.nanoTime() + MAX_QUERY_NANOS;
        ProgressHandler.setHandler(db, INSTRUCTIONS_PER_CHECK, new ProgressHandler() {
            private int remaining = MAX_CHECKS;
            @Override protected int progress() { return --remaining == 0 || deadline - System.nanoTime() <= 0 ? 1 : 0; }
        });
        try {
            Long at = before.isEmpty() ? null : anchor(db, repository, actor, before.orElseThrow());
            if (before.isPresent() && at == null) return empty(repository, before, Status.EXPIRED);
            return select(db, repository, actor, before, at);
        } catch (SQLException problem) {
            if (problem.getErrorCode() == SQLiteErrorCode.SQLITE_INTERRUPT.code) {
                return empty(repository, before, Status.LIMIT_REACHED);
            }
            throw problem;
        } finally {
            ProgressHandler.clearHandler(db);
        }
    }

    private static Long anchor(Connection db, UUID repository, String actor, Key key) throws SQLException {
        String sql = switch (key.kind()) {
            case OPENED -> "SELECT pr.created_at " + VISIBLE_REVIEWS + "AND pr.pull_request_id=?3";
            case COMMENTED -> "SELECT c.created_at " + COMMENTS + "AND c.comment_id=?3";
            case CLOSED, MERGED -> "SELECT pr.terminal_at " + VISIBLE_REVIEWS
                    + "AND pr.pull_request_id=?3 AND pr.status=?4 AND pr.terminal_at IS NOT NULL";
        };
        try (var query = db.prepareStatement(sql)) {
            bind(query, repository, actor);
            switch (key.kind()) {
                case OPENED -> query.setString(3, key.id());
                case COMMENTED -> query.setLong(3, Long.parseLong(key.id()));
                case CLOSED, MERGED -> {
                    query.setString(3, key.id());
                    query.setString(4, key.kind().name());
                }
            }
            try (var row = query.executeQuery()) {
                return row.next() ? row.getLong(1) : null;
            }
        }
    }

    private static Page select(Connection db, UUID repository, String actor, Optional<Key> before, Long at) throws SQLException {
        try (var query = db.prepareStatement(PAGE)) {
            bind(query, repository, actor);
            if (at == null) query.setNull(3, Types.BIGINT);
            else query.setLong(3, at);
            var kind = before.map(Key::kind).orElse(Kind.OPENED);
            int rank = switch (kind) {
                case OPENED -> 0;
                case COMMENTED -> 1;
                case CLOSED, MERGED -> 2;
            };
            query.setInt(4, rank);
            var id = before.map(Key::id).orElse("");
            query.setString(5, kind == Kind.COMMENTED ? String.format(Locale.ROOT, "%019d", Long.parseLong(id)) : id);
            query.setInt(6, PAGE_SIZE + 1);
            var entries = new ArrayList<Entry>(PAGE_SIZE);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    if (entries.size() == PAGE_SIZE) {
                        return new Page(repository, before, Status.READY, entries, Optional.of(entries.getLast().key()));
                    }
                    var eventKind = Kind.valueOf(rows.getString(1));
                    long after = rows.getLong(6);
                    entries.add(new Entry(new Key(eventKind, rows.getString(2)), rows.getString(3), rows.getString(4),
                            Instant.ofEpochMilli(rows.getLong(5)), after == 0 ? OptionalLong.empty() : OptionalLong.of(after)));
                }
            }
            return new Page(repository, before, Status.READY, entries, Optional.empty());
        }
    }

    private static void bind(PreparedStatement query, UUID repository, String actor) throws SQLException {
        query.setString(1, repository.toString());
        query.setString(2, actor);
    }

    private static Page empty(UUID repository, Optional<Key> before, Status status) {
        return new Page(repository, before, status, List.of(), Optional.empty());
    }
}
