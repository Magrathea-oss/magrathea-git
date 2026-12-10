package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.repository.application.FileReviewCandidates;

/** Selects an ordered candidate window using the same snapshot as the repository review grant check. */
final class SqliteFileReviewCandidates {
    private static final String SCOPE = """
            FROM pull_request AS pr
            JOIN pull_request_view_permission AS grant
              ON grant.repository_id=pr.repository_id AND grant.pull_request_id=pr.pull_request_id
            WHERE pr.repository_id=? AND pr.target_ref=? AND grant.principal_id=? AND grant.allowed=1 AND pr.status='OPEN'
            """;

    private SqliteFileReviewCandidates() {}

    static FileReviewCandidates.Window read(Connection db, UUID repository, String actor, String targetRef,
            Optional<String> after, int limit) throws SQLException {
        Long createdAt = null;
        if (after.isPresent()) {
            try (var anchor = db.prepareStatement("SELECT pr.created_at " + SCOPE + " AND pr.pull_request_id=?")) {
                anchor.setString(bind(anchor, repository, actor, targetRef), after.get());
                try (var row = anchor.executeQuery()) {
                    if (!row.next()) throw new PullRequestReadService.NotFound();
                    createdAt = row.getLong(1);
                }
            }
        }
        String seek = createdAt == null ? "" : " AND (pr.created_at, pr.pull_request_id) > (?, ?)";
        try (var query = db.prepareStatement("SELECT pr.pull_request_id,pr.title,pr.target_tip,pr.source_tip " + SCOPE
                + seek + " ORDER BY pr.created_at,pr.pull_request_id LIMIT ?")) {
            int index = bind(query, repository, actor, targetRef);
            if (createdAt != null) {
                query.setLong(index++, createdAt);
                query.setString(index++, after.orElseThrow());
            }
            query.setInt(index, limit + 1);
            var reviews = new ArrayList<FileReviewCandidates.Review>();
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    if (reviews.size() == limit) return new FileReviewCandidates.Window(reviews, true);
                    reviews.add(new FileReviewCandidates.Review(rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4)));
                }
            }
            return new FileReviewCandidates.Window(reviews, false);
        }
    }

    private static int bind(PreparedStatement statement, UUID repository, String actor, String targetRef) throws SQLException {
        statement.setString(1, repository.toString());
        statement.setString(2, targetRef);
        statement.setString(3, actor);
        return 4;
    }
}
