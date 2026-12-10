package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort.Association;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort.Entry;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort.Page;

/** Reads related reviews and their individual VIEW grants within one SQLite read snapshot. */
final class SqliteCommitReviewPages {
    private static final String MERGE_MATCHES = """
            UNION ALL
            SELECT audit.pull_request_id, 0, 1, 0
            FROM selected JOIN pull_request_merge_audit AS audit
              ON audit.repository_id = selected.repository_id AND audit.source_tip = selected.commit_id
            UNION ALL
            SELECT audit.pull_request_id, 0, 0, 1
            FROM selected JOIN pull_request_merge_audit AS audit
              ON audit.repository_id = selected.repository_id AND audit.new_target_object_id = selected.commit_id
            """;
    private static final String MATCHING = " FROM candidates WHERE (recorded_source OR integrated_source OR merge_result)";

    private SqliteCommitReviewPages() {}

    static Page read(Connection db, UUID repositoryId, String principal, String commitId,
            Optional<String> after, int limit) throws SQLException {
        db.setAutoCommit(false);
        // Review-only installations may have recorded sources before merge audit storage exists.
        String candidates = """
                WITH selected(repository_id, principal_id, commit_id) AS (VALUES (?, ?, ?)),
                matches(pull_request_id, recorded_source, integrated_source, merge_result) AS (
                    SELECT pr.pull_request_id, 1, 0, 0
                    FROM selected JOIN pull_request AS pr
                      ON pr.repository_id = selected.repository_id AND pr.source_tip = selected.commit_id
                    %s
                ), roles AS (
                    SELECT pull_request_id, MAX(recorded_source) AS recorded_source,
                        MAX(integrated_source) AS integrated_source, MAX(merge_result) AS merge_result
                    FROM matches GROUP BY pull_request_id
                ), candidates AS (
                    SELECT pr.pull_request_id, pr.title, pr.status, pr.created_at,
                        roles.recorded_source,
                        (pr.status = 'MERGED' AND roles.integrated_source) AS integrated_source,
                        (pr.status = 'MERGED' AND roles.merge_result) AS merge_result
                    FROM selected JOIN pull_request AS pr ON pr.repository_id = selected.repository_id
                    JOIN roles ON roles.pull_request_id = pr.pull_request_id
                    JOIN pull_request_view_permission AS view
                      ON view.repository_id = pr.repository_id AND view.pull_request_id = pr.pull_request_id
                      AND view.principal_id = selected.principal_id AND view.allowed = 1)
                """.formatted(hasMergeAudit(db) ? MERGE_MATCHES : "");
        Long anchor = null;
        if (after.isPresent()) {
            try (var query = scopedQuery(db, candidates + "SELECT created_at" + MATCHING + " AND pull_request_id = ?",
                    repositoryId, principal, commitId)) {
                query.setString(4, after.orElseThrow());
                try (var row = query.executeQuery()) {
                    if (!row.next()) return null;
                    anchor = row.getLong(1);
                }
            }
        }
        String seek = anchor == null ? "" : " AND (created_at, pull_request_id) > (?, ?)";
        try (var query = scopedQuery(db, candidates + "SELECT *" + MATCHING + seek
                + " ORDER BY created_at, pull_request_id LIMIT ?", repositoryId, principal, commitId)) {
            int index = 4;
            if (anchor != null) {
                query.setLong(index++, anchor);
                query.setString(index++, after.orElseThrow());
            }
            query.setInt(index, limit + 1);
            List<Entry> entries = new ArrayList<>(limit);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    if (entries.size() == limit) return new Page(repositoryId, commitId, after, entries, true);
                    entries.add(entry(rows));
                }
            }
            return new Page(repositoryId, commitId, after, entries, false);
        }
    }

    private static boolean hasMergeAudit(Connection db) throws SQLException {
        try (var query = db.prepareStatement("SELECT 1 FROM sqlite_schema WHERE type='table' AND name='pull_request_merge_audit'");
                var rows = query.executeQuery()) {
            return rows.next();
        }
    }

    private static PreparedStatement scopedQuery(Connection db, String sql, UUID id, String principal, String commitId)
            throws SQLException {
        var query = db.prepareStatement(sql);
        query.setString(1, id.toString());
        query.setString(2, principal);
        query.setString(3, commitId);
        return query;
    }

    private static Entry entry(ResultSet row) throws SQLException {
        var associations = new ArrayList<Association>(3);
        if (row.getBoolean("recorded_source")) associations.add(Association.RECORDED_SOURCE);
        if (row.getBoolean("integrated_source")) associations.add(Association.INTEGRATED_SOURCE);
        if (row.getBoolean("merge_result")) associations.add(Association.MERGE_RESULT);
        return new Entry(row.getString("pull_request_id"), row.getString("title"),
                PullRequestStatus.valueOf(row.getString("status")), associations);
    }
}
