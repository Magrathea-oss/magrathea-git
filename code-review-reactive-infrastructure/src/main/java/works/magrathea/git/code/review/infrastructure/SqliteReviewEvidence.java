package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.domain.ReviewedRevision;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.application.ReviewRequirements;

/** Shared current-state tables for Code Review approval/check observations and merge eligibility. */
final class SqliteReviewEvidence {
    private SqliteReviewEvidence() {}

    static void mergePermissionSchema(Connection db) throws SQLException {
        try (var statement = db.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_merge_permission (
                        repository_id TEXT NOT NULL,
                        principal_id TEXT NOT NULL,
                        allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                        PRIMARY KEY(repository_id, principal_id)
                    )
                    """);
        }
    }

    static void schema(Connection db) throws SQLException {
        mergePermissionSchema(db);
        try (var statement = db.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_approval(
                      repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL, reviewer_id TEXT NOT NULL,
                      observed_source TEXT, observed_target TEXT, PRIMARY KEY(repository_id,pull_request_id,reviewer_id),
                      FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id))
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_check(
                      repository_id TEXT NOT NULL,pull_request_id TEXT NOT NULL,check_name TEXT NOT NULL,
                      status TEXT NOT NULL CHECK(status IN ('SUCCESS','FAILURE','PENDING')),observed_source TEXT,reporter_id TEXT,
                      PRIMARY KEY(repository_id,pull_request_id,check_name),
                      FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id))
                    """);
        }
        addMissingColumns(db, "pull_request_approval", List.of("observed_source","observed_target"));
        addMissingColumns(db, "pull_request_check", List.of("observed_source","reporter_id"));
    }

    static boolean mayMerge(Connection db, String repositoryId, String principalId) throws SQLException {
        try (var statement = db.prepareStatement("""
                SELECT allowed FROM pull_request_merge_permission WHERE repository_id=? AND principal_id=?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, principalId);
            try (var result = statement.executeQuery()) { return result.next() && result.getInt("allowed") == 1; }
        }
    }

    private static void addMissingColumns(Connection db, String table, List<String> columns) throws SQLException {
        try (var statement = db.createStatement()) {
            var missing = new ArrayList<>(columns);
            try (var rows = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
                while (rows.next()) missing.remove(rows.getString("name"));
            }
            for (String column : missing) statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " TEXT");
        }
    }

    static void approve(Connection db, String repository, String review, String actor, ReviewedRevision revision) throws SQLException {
        try (var query = db.prepareStatement("""
                INSERT INTO pull_request_approval(repository_id,pull_request_id,reviewer_id,observed_source,observed_target)
                VALUES(?,?,?,?,?) ON CONFLICT(repository_id,pull_request_id,reviewer_id) DO UPDATE SET
                observed_source=excluded.observed_source,observed_target=excluded.observed_target
                WHERE observed_source IS NOT excluded.observed_source OR observed_target IS NOT excluded.observed_target
                """)) {
            query.setString(1,repository);
            query.setString(2,review);
            query.setString(3,actor);
            query.setString(4,revision.source());
            query.setString(5,revision.target());
            query.executeUpdate();
        }
    }

    static void report(Connection db, String repository, String review, String actor, ReviewEvidence.CheckReport check) throws SQLException {
        try (var query = db.prepareStatement("""
                INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,status,observed_source,reporter_id)
                VALUES(?,?,?,?,?,?) ON CONFLICT(repository_id,pull_request_id,check_name) DO UPDATE SET
                status=excluded.status,observed_source=excluded.observed_source,reporter_id=excluded.reporter_id
                WHERE status IS NOT excluded.status OR observed_source IS NOT excluded.observed_source OR reporter_id IS NOT excluded.reporter_id
                """)) {
            query.setString(1,repository);
            query.setString(2,review);
            query.setString(3,check.name());
            query.setString(4,check.status().name());
            query.setString(5,check.source());
            query.setString(6,actor);
            query.executeUpdate();
        }
    }

    static ReviewEvidence.Page page(Connection db, ReviewEvidence.Scope scope, ReviewEvidence.Revision current,
            boolean writable, ReviewEvidence.Cursor after, ReviewRequirements requirements, ReviewEvidence.Selection selection) throws SQLException {
        boolean checksOnly = selection == ReviewEvidence.Selection.CHECKS;
        if (after != null) verifyCursor(db, scope, after, checksOnly);
        var rows = new ArrayList<ReviewEvidence.Item>();
        var revision = current == null ? null : current.asReviewed();
        for (var kind : ReviewEvidence.Kind.values()) {
            if (checksOnly && kind != ReviewEvidence.Kind.CHECK) continue;
            if (after != null && kind.compareTo(after.kind()) < 0) continue;
            boolean approvals = kind == ReviewEvidence.Kind.APPROVAL;
            String key = approvals ? "reviewer_id" : "check_name";
            String sql = approvals ? "SELECT reviewer_id,'APPROVED',observed_source,observed_target,reviewer_id FROM pull_request_approval"
                    : "SELECT check_name,status,observed_source,NULL,reporter_id FROM pull_request_check";
            boolean continued = after != null && after.kind() == kind;
            try (var query = db.prepareStatement(sql + " WHERE repository_id=? AND pull_request_id=?"
                    + (continued ? " AND " + key + ">?" : "") + " ORDER BY " + key + " LIMIT ?")) {
                query.setString(1,scope.repository().toString());
                query.setString(2,scope.review());
                int param = 3;
                if (continued) query.setString(param++,after.name());
                query.setInt(param, ReviewEvidence.PAGE_SIZE + 1 - rows.size());
                try (var results = query.executeQuery()) {
                    while (results.next()) {
                        var source = results.getString(3);
                        var target = results.getString(4);
                        var validity = approvals ? ReviewedRevision.approvalValidity(source, target, revision)
                                : ReviewedRevision.checkValidity(source, revision);
                        rows.add(new ReviewEvidence.Item(kind, results.getString(1), results.getString(2),
                                source, target, results.getString(5), validity.name()));
                    }
                }
            }
            if (rows.size() > ReviewEvidence.PAGE_SIZE) break;
        }
        boolean more = rows.size() > ReviewEvidence.PAGE_SIZE;
        if (more) rows.removeLast();
        var viewerApproval = checksOnly || current == null ? null : viewerApproval(db, scope);
        return new ReviewEvidence.Page(scope, current, writable && current != null, viewerApproval,
                after, rows, more, requirements, null, null);
    }

    private static ReviewEvidence.Revision viewerApproval(Connection db, ReviewEvidence.Scope scope)
            throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT observed_source, observed_target FROM pull_request_approval
                WHERE repository_id=? AND pull_request_id=? AND reviewer_id=?
                """)) {
            scope(query, scope.repository().toString(), scope.review());
            query.setString(3, scope.actor());
            try (var row = query.executeQuery()) {
                if (!row.next()) return null;
                var source = row.getString("observed_source");
                var target = row.getString("observed_target");
                return PullRequest.isRecordedCommit(source) && PullRequest.isRecordedCommit(target)
                        ? new ReviewEvidence.Revision(source, target) : null;
            }
        }
    }

    private static void verifyCursor(Connection db, ReviewEvidence.Scope scope, ReviewEvidence.Cursor after, boolean checksOnly) throws SQLException {
        String from = after.kind() == ReviewEvidence.Kind.APPROVAL ? "pull_request_approval WHERE reviewer_id=?"
                : "pull_request_check WHERE check_name=?";
        try (var query = db.prepareStatement("SELECT 1 FROM " + from + " AND repository_id=? AND pull_request_id=?")) {
            query.setString(1,after.name());
            query.setString(2,scope.repository().toString());
            query.setString(3,scope.review());
            try (var row = query.executeQuery()) {
                if (row.next()) return;
                if (checksOnly) throw new ReviewEvidence.CheckCursorUnavailable();
                throw new PullRequestReadService.NotFound();
            }
        }
    }

    static ReviewRequirements requirements(Connection db, ReviewEvidence.Scope scope, PullRequest review,
            ReviewEvidence.Revision current, ReviewRequirements.Policy policy) throws SQLException {
        var applicable = ReviewRequirements.forReview(review, policy, current != null);
        if (applicable instanceof ReviewRequirements.NoRequirements notice) {
            return ReviewRequirements.notice(notice.reason(), notice.profile());
        }
        var required = (ReviewRequirements.RequiredEvidence) applicable;
        var revision = current.asReviewed();
        var repository = scope.repository().toString();
        int approvals = countApprovals(db, repository, scope.review(), revision);
        var checks = new ArrayList<ReviewRequirements.Check>();
        try (var query = db.prepareStatement("""
                SELECT status, observed_source FROM pull_request_check
                WHERE repository_id=? AND pull_request_id=? AND check_name=?
                """)) {
            scope(query, repository, scope.review());
            for (String name : required.names()) {
                query.setString(3, name);
                String status = "MISSING";
                try (var row = query.executeQuery()) {
                    if (row.next()) {
                        var validity = ReviewedRevision.checkValidity(row.getString("observed_source"), revision);
                        status = validity == ReviewedRevision.Validity.CURRENT ? row.getString("status") : validity.name();
                    }
                }
                checks.add(new ReviewRequirements.Check(name, status));
            }
        }
        return required.summarize(approvals, checks);
    }

    private static int countApprovals(Connection db, String repository, String review, ReviewedRevision revision) throws SQLException {
        try (var query = db.prepareStatement("""
                SELECT count(*) FROM pull_request_approval
                WHERE repository_id=? AND pull_request_id=? AND observed_source=? AND observed_target=?
                """)) {
            scope(query, repository, review);
            query.setString(3, revision.source());
            query.setString(4, revision.target());
            try (var row = query.executeQuery()) {
                row.next();
                return Math.toIntExact(row.getLong(1));
            }
        }
    }

    record Eligible(int approvals, List<String> checks) {}

    static Eligible eligible(Connection db, String repository, String review, ReviewedRevision revision) throws SQLException {
        int approvals = countApprovals(db, repository, review, revision);
        var checks = new ArrayList<String>();
        try (var query = db.prepareStatement("""
                SELECT check_name,observed_source FROM pull_request_check WHERE repository_id=? AND pull_request_id=?
                AND status='SUCCESS' ORDER BY check_name
                """)) {
            scope(query, repository, review);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    if (ReviewedRevision.checkValidity(rows.getString(2),revision) == ReviewedRevision.Validity.CURRENT) {
                        checks.add(rows.getString(1));
                    }
                }
            }
        }
        return new Eligible(approvals, List.copyOf(checks));
    }

    private static void scope(PreparedStatement query, String repository, String review) throws SQLException {
        query.setString(1, repository);
        query.setString(2, review);
    }
}
