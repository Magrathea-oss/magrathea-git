package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.ReviewedRevision;

/** Query current review evidence and approve an explicitly observed revision under the current grants. */
public interface ReviewEvidence {
    int PAGE_SIZE = 25;
    Mono<Page> read(Scope scope, Cursor after, Selection selection);
    default Mono<Page> read(Scope scope, Cursor after) { return read(scope, after, Selection.ALL); }
    Mono<Approval> approve(Scope scope, Revision observed);

    record Scope(UUID repository, String review, String actor) {
        public Scope {
            Objects.requireNonNull(repository);
            if (review == null || review.isBlank() || actor == null || actor.isBlank()) throw new IllegalArgumentException("Invalid scope");
        }
    }
    record Revision(String source, String target) {
        public Revision { new ReviewedRevision(source, target); }
        public ReviewedRevision asReviewed() { return new ReviewedRevision(source, target); }
    }
    enum Kind { APPROVAL, CHECK }
    enum Selection { ALL, CHECKS }
    enum CheckStatus { SUCCESS, FAILURE, PENDING }
    record Cursor(Kind kind, String name) {
        public Cursor {
            Objects.requireNonNull(kind);
            if (name == null || name.isEmpty()) throw new IllegalArgumentException("Missing evidence cursor");
        }
    }
    record Item(Kind kind, String name, String status, String source, String target, String reporter, String validity) {}
    record Page(Scope scope, Revision current, boolean mayRecordEvidence, Revision viewerApproval,
            Cursor after, List<Item> items, boolean hasMore,
            ReviewRequirements requirements, ReviewMergeAssessment mergeAssessment, ConfirmReviewMerge.Submission pending) {
        public Page(Scope scope, Revision current, boolean mayApprove, Cursor after, List<Item> items, boolean hasMore,
                ReviewRequirements requirements, ReviewMergeAssessment mergeAssessment) {
            this(scope, current, mayApprove, null, after, items, hasMore, requirements, mergeAssessment, null);
        }

        public Page(Scope scope, Revision current, boolean mayApprove, Cursor after, List<Item> items, boolean hasMore,
                ReviewRequirements requirements, ReviewMergeAssessment mergeAssessment, ConfirmReviewMerge.Submission pending) {
            this(scope, current, mayApprove, null, after, items, hasMore, requirements, mergeAssessment, pending);
        }

        public Page withPendingMerge(ConfirmReviewMerge.Submission submission) {
            return new Page(scope, current, mayRecordEvidence, viewerApproval, after, items, hasMore,
                    requirements, mergeAssessment, submission);
        }

        public Page { items = List.copyOf(items); }

        public boolean mayApprove() { return mayRecordEvidence; }

        public boolean viewerApprovedCurrentRevision() { return current != null && current.equals(viewerApproval); }

        public Revision previousApproval() {
            return current != null && !viewerApprovedCurrentRevision() ? viewerApproval : null;
        }

        public List<String> reportableRequiredChecks() {
            if (!mayRecordEvidence || current == null || requirements == null) return List.of();
            return requirements.checks().stream().map(ReviewRequirements.Check::name).filter(CheckReport::acceptsName).toList();
        }

        public boolean offersMerge() {
            return pending == null && current != null && requirements != null && requirements.state() == ReviewRequirements.State.MET && mergeAssessment != null
                    && mergeAssessment.actorMayMerge() && mergeAssessment.git() == ReviewMergeAssessment.Git.CLEAN
                    && mergeAssessment.strategies().contains(ReviewMergeAssessment.Strategy.MERGE_COMMIT);
        }

        Page withMergeAssessment(ReviewMergeAssessment result) {
            return new Page(scope, current, mayRecordEvidence, viewerApproval, after, items, hasMore,
                    requirements, result, pending);
        }
    }
    record Approval(Scope scope, Revision revision) {}

    /** OS-local operator attestation of the result obtained for one specific source commit. */
    record CheckReport(String source, String name, CheckStatus status) {
        private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[A-Za-z0-9][A-Za-z0-9._/-]{0,99}");

        static boolean acceptsName(String name) { return name != null && NAME.matcher(name).matches(); }

        public CheckReport {
            if (!PullRequest.isRecordedCommit(source) || !acceptsName(name)) {
                throw new IllegalArgumentException("Expected a tested commit and a check name");
            }
            Objects.requireNonNull(status);
        }
    }

    @FunctionalInterface
    interface CurrentBranches {
        Revision read(UUID repository, String sourceRef, String targetRef);
        default Revision forReview(PullRequest review) {
            return read(UUID.fromString(review.repositoryId()), review.sourceRef(), review.targetRef());
        }
    }

    static boolean writable(PullRequest review, boolean reviewAccess) {
        return reviewAccess && review.status() == works.magrathea.git.code.review.domain.PullRequestStatus.OPEN;
    }

    static void requireWritable(PullRequest review, boolean reviewAccess) {
        if (!reviewAccess) throw new PullRequestReadService.Denied();
        if (!writable(review, reviewAccess)) throw new Closed();
    }

    static void requireApproval(Revision observed, Revision current) {
        if (current == null || !current.equals(observed)) throw new Changed();
    }

    static void requireCheck(CheckReport report, Revision current) {
        if (current == null || !current.source().equals(report.source())) throw new Changed();
    }

    final class Changed extends RuntimeException {}
    final class Closed extends RuntimeException {}
    final class CheckCursorUnavailable extends RuntimeException {}
}
