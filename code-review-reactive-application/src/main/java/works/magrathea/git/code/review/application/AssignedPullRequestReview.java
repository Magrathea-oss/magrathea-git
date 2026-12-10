package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.ReviewedRevision;

/** Uses the assigned review and current catalog admission for the complete read or approval. */
public final class AssignedPullRequestReview {
    public record Inspection(String title, String sourceRef, String targetRef, ReviewEvidence.Revision current, ReviewFiles.Diff diff) {}

    public interface Admission {
        <T> Mono<T> whileAssigned(ReviewEvidence.Scope scope, Work<T> work);
    }

    @FunctionalInterface
    public interface Work<T> { T apply(PullRequest review, Recorder approvals) throws Exception; }

    @FunctionalInterface
    public interface Recorder { void record(ReviewedRevision revision) throws Exception; }

    private final Admission admission;
    private final ReviewEvidence.CurrentBranches branches;
    private final ReviewFiles.Source changes;

    public AssignedPullRequestReview(Admission admission, ReviewEvidence.CurrentBranches branches, ReviewFiles.Source changes) {
        this.admission = Objects.requireNonNull(admission);
        this.branches = Objects.requireNonNull(branches);
        this.changes = Objects.requireNonNull(changes);
    }

    public Mono<Inspection> inspect(ReviewEvidence.Scope scope) {
        return admission.whileAssigned(scope, (review, approvals) -> {
            ReviewEvidence.requireWritable(review, true);
            var current = branches.forReview(review);
            if (current == null) throw new ReviewFiles.Unavailable();
            var diff = changes.compare(scope.repository(), current.target(), current.source());
            if (!scope.repository().equals(diff.repositoryId()) || !current.source().equals(diff.head())
                    || !current.target().equals(diff.target())) throw new ReviewFiles.Unavailable();
            return new Inspection(review.title(), review.sourceRef(), review.targetRef(), current, diff);
        });
    }

    public Mono<ReviewEvidence.Approval> approve(ReviewEvidence.Scope scope, ReviewEvidence.Revision observed) {
        return admission.whileAssigned(scope, (review, approvals) -> {
            ReviewEvidence.requireWritable(review, true);
            ReviewEvidence.requireApproval(observed, branches.forReview(review));
            approvals.record(observed.asReviewed());
            return new ReviewEvidence.Approval(scope, observed);
        });
    }
}
