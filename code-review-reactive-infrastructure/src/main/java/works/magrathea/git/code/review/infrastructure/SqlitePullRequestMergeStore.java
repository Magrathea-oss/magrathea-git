package works.magrathea.git.code.review.infrastructure;

import works.magrathea.git.code.review.application.ConfirmReviewMerge;
import java.util.UUID;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort.Rejected;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.ReviewedRevision;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.application.ReviewEvidence;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.code.review.repository.application.CompletePullRequestMergePort;
import works.magrathea.git.code.review.repository.application.LoadCurrentPullRequestMergeStatePort;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;
import works.magrathea.git.code.review.repository.application.PullRequestMergeState;
import works.magrathea.git.code.review.repository.application.ResolveCurrentPullRequestMergeAuthorizationPort;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/**
 * Durable SQLite adapter for current pull-request merge facts, merge permissions, completion, and audit.
 * Blocking JDBC work is isolated on a bounded scheduler.
 */
public final class SqlitePullRequestMergeStore implements
        LoadCurrentPullRequestMergeStatePort,
        ResolveCurrentPullRequestMergeAuthorizationPort,
        CompletePullRequestMergePort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqlitePullRequestMergeStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "code-review-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.execute("BEGIN IMMEDIATE");
                SqlitePullRequestSchema.review(statement);
                SqlitePullRequestSchema.individualAccess(statement);
                boolean importStandalone;
                try (var table = statement.executeQuery("""
                        SELECT 1 FROM sqlite_schema WHERE type='table' AND name='pull_request_merge_proposal'
                        """)) {
                    importStandalone = !table.next();
                }
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_proposal (
                            repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL,
                            source_tip TEXT NOT NULL, target_tip TEXT NOT NULL, merge_strategy TEXT NOT NULL,
                            PRIMARY KEY(repository_id, pull_request_id),
                            FOREIGN KEY(repository_id, pull_request_id) REFERENCES pull_request(repository_id, pull_request_id)
                        )
                        """);
                if (importStandalone && hasLegacyMergeStrategy(statement)) {
                    statement.executeUpdate("""
                            INSERT INTO pull_request_merge_proposal(repository_id,pull_request_id,source_tip,target_tip,merge_strategy)
                            SELECT repository_id,pull_request_id,source_tip,target_tip,merge_strategy FROM pull_request
                            """);
                }
                SqliteReviewEvidence.schema(connection);
                SqliteMergePublication.schema(statement);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            target_ref TEXT NOT NULL,
                            source_tip TEXT NOT NULL,
                            old_target_object_id TEXT NOT NULL,
                            new_target_object_id TEXT NOT NULL,
                            current_approvals INTEGER NOT NULL,
                            merge_strategy TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS pull_request_merge_audit_source
                        ON pull_request_merge_audit(repository_id, source_tip, pull_request_id)
                        """);
                statement.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS pull_request_merge_audit_result
                        ON pull_request_merge_audit(repository_id, new_target_object_id, pull_request_id)
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit_check (
                            audit_id INTEGER NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(audit_id, check_name),
                            FOREIGN KEY(audit_id) REFERENCES pull_request_merge_audit(audit_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit_parent (
                            audit_id INTEGER NOT NULL,
                            parent_position INTEGER NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(audit_id, parent_position),
                            FOREIGN KEY(audit_id) REFERENCES pull_request_merge_audit(audit_id)
                        )
                        """);
                statement.execute("COMMIT");
            }
            return null;
        }).then();
    }

    private static boolean hasLegacyMergeStrategy(Statement statement) throws SQLException {
        try (var columns = statement.executeQuery("PRAGMA table_info(pull_request)")) {
            while (columns.next()) if ("merge_strategy".equals(columns.getString("name"))) return true;
            return false;
        }
    }

    /** Compatibility setup for callers that persist a specific revision and strategy before execution. */
    public Mono<Void> createOpenPullRequest(String repositoryId, String pullRequestId, String sourceRef,
            String targetRef, String sourceTip, String targetTip, MergeStrategy strategy) {
        return blocking(() -> {
            try (var db = open(); var tx = db.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                boolean legacy = hasLegacyMergeStrategy(tx);
                String openingField = legacy ? "merge_strategy" : "created_at";
                try (var row = db.prepareStatement("""
                        INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,status,
                        """ + openingField + ") VALUES(?,?,?,?,?,?,'OPEN',?)");
                        var proposal = db.prepareStatement("""
                        INSERT INTO pull_request_merge_proposal(repository_id,pull_request_id,source_tip,target_tip,merge_strategy)
                        VALUES (?,?,?,?,?)
                        """)) {
                    row.setString(1,repositoryId);
                    row.setString(2,pullRequestId);
                    row.setString(3,sourceRef);
                    row.setString(4,targetRef);
                    row.setString(5,sourceTip);
                    row.setString(6,targetTip);
                    if (legacy) row.setString(7,strategy.name());
                    else row.setLong(7,System.currentTimeMillis());
                    row.executeUpdate();
                    proposal.setString(1,repositoryId);
                    proposal.setString(2,pullRequestId);
                    proposal.setString(3,sourceTip);
                    proposal.setString(4,targetTip);
                    proposal.setString(5,strategy.name());
                    proposal.executeUpdate();
                }
                tx.execute("COMMIT");
            }
            return null;
        }).then();
    }

    /** Compatibility input without a reviewed revision. A legacy row cannot authorize a merge. */
    @Deprecated
    public Mono<Void> recordApproval(String repository, String review, String reviewer) {
        return unbound("""
                INSERT INTO pull_request_approval(repository_id,pull_request_id,reviewer_id) VALUES(?,?,?)
                ON CONFLICT(repository_id,pull_request_id,reviewer_id) DO NOTHING
                """, repository, review, reviewer);
    }

    /** Compatibility input without a tested commit. Leaves newer attributed evidence intact. */
    @Deprecated
    public Mono<Void> recordSuccessfulCheck(String repository, String review, String name) {
        return unbound("""
                INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,status) VALUES(?,?,?,'SUCCESS')
                ON CONFLICT(repository_id,pull_request_id,check_name) DO NOTHING
                """, repository, review, name);
    }

    private Mono<Void> unbound(String sql, String repository, String review, String subject) {
        return blocking(() -> {
            try (var db = open(); var query = db.prepareStatement(sql)) {
                query.setString(1, repository);
                query.setString(2, review);
                query.setString(3, subject);
                query.executeUpdate();
            }
            return null;
        }).then();
    }

    public Mono<Void> recordApproval(String repository, String review, String reviewer, String source, String target) {
        var observed = new ReviewedRevision(source, target);
        return recordForProposal(repository, review, (db, current) -> {
            if (!observed.equals(current)) throw new ReviewEvidence.Changed();
            SqliteReviewEvidence.approve(db, repository, review, reviewer, observed);
        });
    }

    public Mono<Void> recordSuccessfulCheck(String repository, String review, String name, String testedSource) {
        var report = new ReviewEvidence.CheckReport(testedSource, name, ReviewEvidence.CheckStatus.SUCCESS);
        return recordForProposal(repository, review, (db, current) -> {
            if (!current.source().equals(testedSource)) throw new ReviewEvidence.Changed();
            SqliteReviewEvidence.report(db, repository, review, null, report);
        });
    }

    /** Persists the explicit decision supplied by existing application/setup callers. */
    public Mono<Void> setMergePermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> writeMergePermission(repositoryId, principalId, allowed)).then();
    }

    /** Called on the catalog's bounded worker while the governed repository is still admitted. */
    public boolean grantMergePermission(UUID operator, UUID repository) throws SQLException {
        return writeMergePermission(repository.toString(), operator.toString(), true);
    }

    private boolean writeMergePermission(String repository, String operator, boolean allowed) throws SQLException {
        try (var db = open()) {
            SqliteReviewEvidence.mergePermissionSchema(db);
            try (var write = db.prepareStatement("""
                    INSERT INTO pull_request_merge_permission(repository_id, principal_id, allowed)
                    VALUES (?, ?, ?)
                    ON CONFLICT(repository_id, principal_id) DO UPDATE SET allowed = excluded.allowed
                    WHERE pull_request_merge_permission.allowed <> excluded.allowed
                    """)) {
                write.setString(1, repository);
                write.setString(2, operator);
                write.setInt(3, allowed ? 1 : 0);
                return write.executeUpdate() == 1;
            }
        }
    }

    public Mono<Boolean> revokeMergePermission(UUID operator, UUID repository) {
        return blocking(() -> {
            try (var db = open()) {
                SqliteReviewEvidence.mergePermissionSchema(db);
                try (var write = db.prepareStatement("""
                        UPDATE pull_request_merge_permission SET allowed=0
                        WHERE repository_id=? AND principal_id=? AND allowed=1
                        """)) {
                    write.setString(1, repository.toString());
                    write.setString(2, operator.toString());
                    return write.executeUpdate() == 1;
                }
            }
        });
    }

    @Override
    public Mono<PullRequestMergeState> load(String repositoryId, String pullRequestId) {
        return blocking(() -> loadSynchronously(repositoryId, pullRequestId, null, null, null));
    }

    @Override
    public Mono<PullRequestMergeState> loadSubmitted(String repositoryId, String pullRequestId, String actor,
            ReviewedRevision submitted, MergeStrategy strategy) {
        return blocking(() -> loadSynchronously(repositoryId, pullRequestId, actor, submitted, strategy));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (var connection = open()) {
                return SqliteReviewEvidence.mayMerge(connection, repositoryId, principalId);
            }
        });
    }

    @Override
    public Mono<Publication> find(String repository, String review) {
        return blocking(() -> {
            try (var db = open()) {
                return SqliteMergePublication.find(db, repository, review);
            }
        });
    }

    @Override
    public Mono<Publication> reserve(Publication requested) {
        return blocking(() -> {
            var facts = requested.evidence();
            try (var db = open(); var tx = db.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                var existing = SqliteMergePublication.find(db, facts.repositoryId(), facts.pullRequestId());
                if (existing == null) {
                    requireCurrentAdmission(db, facts);
                    SqliteMergePublication.insert(db, requested);
                }
                tx.execute("COMMIT");
                return existing == null ? requested : existing;
            }
        });
    }

    private static void requireCurrentAdmission(Connection db, PullRequestMergeAudit facts) throws SQLException {
        var state = readState(db, facts.repositoryId(), facts.pullRequestId(), facts.principalId(),
                new ReviewedRevision(facts.sourceTip(), facts.oldTargetObjectId()), facts.strategy());
        if (state == null || state.status() != PullRequestStatus.OPEN || state.chosenStrategy() != facts.strategy()
                || !state.sourceRef().equals(facts.sourceRef()) || !state.targetRef().equals(facts.targetRef())
                || !state.sourceTip().equals(facts.sourceTip()) || !state.targetTip().equals(facts.oldTargetObjectId())
                || state.currentApprovals() != facts.currentApprovals() || !state.successfulChecks().equals(facts.successfulChecks())
                || !SqliteReviewEvidence.mayMerge(db, facts.repositoryId(), facts.principalId())) {
            throw new Rejected("Current pull-request admission changed before merge publication");
        }
    }

    @FunctionalInterface
    public interface AdmittedUpdate<T> { T apply(PullRequestMergeAudit facts) throws Exception; }

    /** Holds individual access, merge permission and admitted evidence through the final ref update. */
    public <T> T publishUnderAdmission(String repository, String review, String actor, UUID attempt,
            AdmittedUpdate<T> update) throws Exception {
        try (var db = open(); var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            requireWebAccess(db, repository, review, actor);
            var saved = SqliteMergePublication.find(db, repository, review);
            if (saved == null || saved.completed() || !saved.id().equals(attempt) || !saved.evidence().principalId().equals(actor)) {
                throw new IllegalStateException("Protected merge reservation is unavailable");
            }
            requireCurrentAdmission(db, saved.evidence());
            return update.apply(saved.evidence());
        }
    }

    public boolean webAccessUnderAdmission(String repository, String review, String actor) throws SQLException {
        try (var db = open(); var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            requireWebAccess(db, repository, review, actor);
            return true;
        }
    }

    private static void requireWebAccess(Connection db, String repository, String review, String actor) throws SQLException {
        if (!SqlitePullRequestRepositoryAdapter.individualView(db, repository, review, actor)
                || !SqliteReviewEvidence.mayMerge(db, repository, actor)) throw new ConfirmReviewMerge.Denied();
    }

    @Override
    public Mono<Void> discardRejected(Publication rejected) {
        return blocking(() -> {
            try (var db = open()) {
                SqliteMergePublication.discardRejected(db, rejected);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> complete(Publication publication) {
        return blocking(() -> {
            completeSynchronously(publication);
            return null;
        }).then();
    }

    /** Acceptance-visible durable audits ordered by insertion. */
    public Mono<List<PullRequestMergeAudit>> findAudits(String repositoryId, String pullRequestId) {
        return blocking(() -> {
            List<PullRequestMergeAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM pull_request_merge_audit
                    WHERE repository_id = ? AND pull_request_id = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        long auditId = result.getLong("audit_id");
                        audits.add(new PullRequestMergeAudit(
                                result.getString("repository_id"), result.getString("pull_request_id"),
                                result.getString("principal_id"), result.getLong("binding_revision"),
                                result.getString("profile_family"), result.getString("profile_version"),
                                result.getString("semantic_hash"), result.getString("source_ref"),
                                result.getString("target_ref"), result.getString("source_tip"),
                                result.getString("old_target_object_id"),
                                result.getString("new_target_object_id"),
                                result.getInt("current_approvals"), loadChecks(connection, auditId),
                                MergeStrategy.valueOf(result.getString("merge_strategy")),
                                loadParents(connection, auditId)));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    private PullRequestMergeState loadSynchronously(String repositoryId, String pullRequestId, String actor,
            ReviewedRevision submitted, MergeStrategy strategy)
            throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            var state = readState(connection, repositoryId, pullRequestId, actor, submitted, strategy);
            connection.commit();
            return state;
        }
    }

    private static PullRequestMergeState readState(Connection connection, String repositoryId, String pullRequestId,
            String actor, ReviewedRevision submitted, MergeStrategy strategy) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT pr.repository_id,pr.pull_request_id,pr.source_ref,pr.target_ref,pr.status,
                       p.source_tip,p.target_tip,p.merge_strategy
                FROM pull_request pr LEFT JOIN pull_request_merge_proposal p USING(repository_id,pull_request_id)
                WHERE pr.repository_id=? AND pr.pull_request_id=? AND (p.merge_strategy IS NOT NULL OR EXISTS (
                      SELECT 1 FROM pull_request_view_permission v WHERE v.repository_id=pr.repository_id
                      AND v.pull_request_id=pr.pull_request_id AND v.principal_id=? AND v.allowed=1))
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, pullRequestId);
            statement.setString(3, actor);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                String source = result.getString("source_tip");
                String target = result.getString("target_tip");
                String storedStrategy = result.getString("merge_strategy");
                if (storedStrategy == null) {
                    source = submitted.source();
                    target = submitted.target();
                } else {
                    strategy = MergeStrategy.valueOf(storedStrategy);
                }
                var revision = PullRequest.isRecordedCommit(source) && PullRequest.isRecordedCommit(target)
                        ? new ReviewedRevision(source, target) : null;
                var eligible = SqliteReviewEvidence.eligible(connection, repositoryId, pullRequestId, revision);
                return new PullRequestMergeState(
                        result.getString("repository_id"), result.getString("pull_request_id"),
                        result.getString("source_ref"), result.getString("target_ref"),
                        source, target, eligible.approvals(), eligible.checks(),
                        strategy, PullRequestStatus.valueOf(result.getString("status")));
            }
        }
    }

    private void completeSynchronously(Publication publication) throws SQLException {
        var audit = publication.evidence();
        try (var connection = open(); var tx = connection.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            var saved = SqliteMergePublication.find(connection, audit.repositoryId(), audit.pullRequestId());
            if (saved == null || !saved.id().equals(publication.id()) || !saved.evidence().equals(audit)) {
                throw new SQLException("Merge publication does not match the admitted facts");
            }
            if (!saved.completed()) {
                SqliteMergePublication.complete(connection, saved);
                try (var update = connection.prepareStatement("""
                        UPDATE pull_request SET status='MERGED',terminal_at=? WHERE repository_id=? AND pull_request_id=?
                          AND status='OPEN' AND source_ref=? AND target_ref=?
                        """)) {
                    update.setLong(1, System.currentTimeMillis());
                    update.setString(2, audit.repositoryId());
                    update.setString(3, audit.pullRequestId());
                    update.setString(4, audit.sourceRef());
                    update.setString(5, audit.targetRef());
                    if (update.executeUpdate() != 1) throw new SQLException("Current pull request changed before durable completion");
                }
                long auditId = insertAudit(connection, audit);
                insertAuditChecks(connection, auditId, audit.successfulChecks());
                insertAuditParents(connection, auditId, audit.resultParentObjectIds());
            }
            tx.execute("COMMIT");
        }
    }

    private static long insertAudit(Connection connection, PullRequestMergeAudit audit) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit(
                    repository_id, pull_request_id, principal_id, binding_revision,
                    profile_family, profile_version, semantic_hash, source_ref, target_ref,
                    source_tip, old_target_object_id, new_target_object_id,
                    current_approvals, merge_strategy)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, audit.repositoryId());
            statement.setString(2, audit.pullRequestId());
            statement.setString(3, audit.principalId());
            statement.setLong(4, audit.bindingRevision());
            statement.setString(5, audit.profileFamily());
            statement.setString(6, audit.profileVersion());
            statement.setString(7, audit.semanticHash());
            statement.setString(8, audit.sourceRef());
            statement.setString(9, audit.targetRef());
            statement.setString(10, audit.sourceTip());
            statement.setString(11, audit.oldTargetObjectId());
            statement.setString(12, audit.newTargetObjectId());
            statement.setInt(13, audit.currentApprovals());
            statement.setString(14, audit.strategy().name());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Pull-request merge audit was not inserted");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Pull-request merge audit ID is unavailable");
                }
                return keys.getLong(1);
            }
        }
    }

    private static void insertAuditChecks(Connection connection, long auditId, List<String> checks)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit_check(audit_id, check_name) VALUES (?, ?)
                """)) {
            for (String check : checks) {
                statement.setLong(1, auditId);
                statement.setString(2, check);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertAuditParents(Connection connection, long auditId, List<String> parents)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit_parent(audit_id, parent_position, object_id)
                VALUES (?, ?, ?)
                """)) {
            for (int index = 0; index < parents.size(); index++) {
                statement.setLong(1, auditId);
                statement.setInt(2, index);
                statement.setString(3, parents.get(index));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static List<String> loadChecks(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM pull_request_merge_audit_check
                WHERE audit_id = ? ORDER BY check_name
                """)) {
            statement.setLong(1, auditId);
            try (ResultSet result = statement.executeQuery()) {
                List<String> checks = new ArrayList<>();
                while (result.next()) checks.add(result.getString(1));
                return List.copyOf(checks);
            }
        }
    }

    private static List<String> loadParents(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT object_id FROM pull_request_merge_audit_parent
                WHERE audit_id = ? ORDER BY parent_position
                """)) {
            statement.setLong(1, auditId);
            try (ResultSet result = statement.executeQuery()) {
                List<String> parents = new ArrayList<>();
                while (result.next()) parents.add(result.getString(1));
                return List.copyOf(parents);
            }
        }
    }

    @FunctionalInterface
    private interface EvidenceWrite {
        void record(Connection db, ReviewedRevision revision) throws SQLException;
    }

    private Mono<Void> recordForProposal(String repository, String review, EvidenceWrite write) {
        return blocking(() -> {
            try (var db = open(); var tx = db.createStatement()) {
                tx.execute("BEGIN IMMEDIATE");
                ReviewedRevision revision;
                try (var query = db.prepareStatement("""
                        SELECT p.source_tip,p.target_tip FROM pull_request_merge_proposal p
                        JOIN pull_request pr USING(repository_id,pull_request_id)
                        WHERE repository_id=? AND pull_request_id=? AND pr.status='OPEN'
                        """)) {
                    query.setString(1, repository);
                    query.setString(2, review);
                    try (var row = query.executeQuery()) {
                        if (!row.next()) throw new IllegalStateException("Missing open merge proposal");
                        revision = new ReviewedRevision(row.getString(1), row.getString(2));
                    }
                }
                write.record(db, revision);
                tx.execute("COMMIT");
            }
            return null;
        }).then();
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
