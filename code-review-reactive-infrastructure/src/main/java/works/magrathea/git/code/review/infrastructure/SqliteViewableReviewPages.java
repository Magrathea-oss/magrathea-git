package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.sqlite.Function;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.repository.application.ClosedPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.ReviewCollection;
import works.magrathea.git.code.review.repository.application.ReviewTitlePagePort;

/** Reads current, individually visible review rows and their anchors in one SQLite snapshot. */
final class SqliteViewableReviewPages {
    static final String VIEW_GRANTS = """
            JOIN pull_request_view_permission AS view_grant ON view_grant.repository_id=pr.repository_id
                  AND view_grant.pull_request_id=pr.pull_request_id AND view_grant.allowed=1
            JOIN pull_request_read_permission AS list_grant ON list_grant.repository_id=pr.repository_id
                  AND list_grant.principal_id=view_grant.principal_id AND list_grant.allowed=1
            """;
    private static final String SCOPE = "FROM pull_request AS pr\n" + VIEW_GRANTS
            + "WHERE pr.repository_id=? AND view_grant.principal_id=?\n";
    private static final String CLOSED_SCOPE = SCOPE + " AND pr.status IN ('CLOSED', 'MERGED')";
    private static final String OPEN_SCOPE = SCOPE + " AND pr.status='OPEN'";
    private static final String MERGED_SCOPE = SCOPE + " AND pr.status='MERGED'";

    private SqliteViewableReviewPages() {}

    static ClosedPullRequestPagePort.Page terminal(Connection db, UUID repositoryId, String principalId,
            ReviewCollection collection, Optional<String> after, int limit) throws SQLException {
        var window = read(db, repositoryId, principalId, after, limit, scope(collection));
        if (window == null) return null;
        var entries = window.entries().stream().map(entry -> new ClosedPullRequestPagePort.Entry(
                entry.pullRequestId(), entry.title(), entry.status())).toList();
        return new ClosedPullRequestPagePort.Page(repositoryId, after, entries, window.hasMore());
    }

    static ReviewTitlePagePort.Page search(Connection db, UUID repositoryId, String principalId,
            ReviewTitlePagePort.Criteria criteria, Optional<String> after, int limit) throws SQLException {
        String title = ReviewTitlePagePort.Criteria.fold(criteria.title());
        Function.create(db, "review_title_matches", new Function() {
            @Override
            protected void xFunc() throws SQLException {
                result(ReviewTitlePagePort.Criteria.fold(value_text(0)).contains(title) ? 1 : 0);
            }
        }, 1, Function.FLAG_DETERMINISTIC);
        String scope = scope(criteria.collection()) + " AND review_title_matches(pr.title) = 1";
        var window = read(db, repositoryId, principalId, after, limit, scope);
        return window == null ? null : new ReviewTitlePagePort.Page(repositoryId, criteria, after, window.entries(), window.hasMore());
    }

    private static String scope(ReviewCollection collection) {
        return switch (collection) {
            case OPEN -> OPEN_SCOPE;
            case CLOSED -> CLOSED_SCOPE;
            case MERGED -> MERGED_SCOPE;
        };
    }

    private static Window read(Connection db, UUID repositoryId, String principalId, Optional<String> after,
            int limit, String scope) throws SQLException {
        db.setAutoCommit(false);
        Long createdAt = null;
        if (after.isPresent()) {
            try (var anchor = db.prepareStatement("SELECT pr.created_at " + scope + " AND pr.pull_request_id=?")) {
                anchor.setString(bind(anchor, repositoryId, principalId), after.orElseThrow());
                try (var row = anchor.executeQuery()) {
                    if (!row.next()) return null;
                    createdAt = row.getLong(1);
                }
            }
        }
        String seek = createdAt != null ? " AND (pr.created_at, pr.pull_request_id) > (?, ?)" : "";
        try (var query = db.prepareStatement("SELECT pr.pull_request_id, pr.title, pr.status " + scope + seek
                + " ORDER BY pr.created_at, pr.pull_request_id LIMIT ?")) {
            int index = bind(query, repositoryId, principalId);
            if (createdAt != null) {
                query.setLong(index++, createdAt);
                query.setString(index++, after.orElseThrow());
            }
            query.setInt(index, limit + 1);
            var entries = new ArrayList<ReviewTitlePagePort.Entry>();
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    if (entries.size() == limit) return new Window(entries, true);
                    entries.add(new ReviewTitlePagePort.Entry(rows.getString(1), rows.getString(2),
                            PullRequestStatus.valueOf(rows.getString(3))));
                }
            }
            return new Window(entries, false);
        }
    }

    private static int bind(PreparedStatement statement, UUID repositoryId, String principalId) throws SQLException {
        statement.setString(1, repositoryId.toString());
        statement.setString(2, principalId);
        return 3;
    }

    private record Window(List<ReviewTitlePagePort.Entry> entries, boolean hasMore) {}
}
