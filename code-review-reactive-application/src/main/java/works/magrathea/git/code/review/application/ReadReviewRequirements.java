package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ReviewRequirements.NoRequirements;
import works.magrathea.git.code.review.application.ReviewRequirements.Policy;
import works.magrathea.git.code.review.application.ReviewRequirements.State;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;

/** Resolves policy only for an individually viewable review of an explicitly governed repository. */
public final class ReadReviewRequirements {
    @FunctionalInterface
    public interface GovernedPolicy { Mono<Policy> forTarget(UUID repository, String targetRef); }
    public record Snapshot(ReviewEvidence.Page page, boolean actorMayMerge) {}
    @FunctionalInterface
    public interface EvidenceSnapshot {
        Mono<Snapshot> read(ReviewEvidence.Scope scope, ReviewEvidence.Cursor after, Policy policy,
                ReviewRepositoryContextPort.PolicyMode mode, ReviewEvidence.Selection selection);
    }

    private final PullRequestReadService reviews;
    private final GovernedPolicy governance;
    private final EvidenceSnapshot snapshots;
    private final ReviewMergeAssessment.Preview preview;

    public ReadReviewRequirements(PullRequestReadService reviews, GovernedPolicy governance, EvidenceSnapshot snapshots,
            ReviewMergeAssessment.Preview preview) {
        this.reviews = reviews;
        this.governance = governance;
        this.snapshots = snapshots;
        this.preview = preview;
    }

    public Mono<ReviewEvidence.Page> read(ReviewEvidence.Scope scope, ReviewEvidence.Cursor after) {
        return read(scope, after, ReviewEvidence.Selection.ALL);
    }

    public Mono<ReviewEvidence.Page> read(ReviewEvidence.Scope scope, ReviewEvidence.Cursor after, ReviewEvidence.Selection selection) {
        Objects.requireNonNull(selection);
        if (selection == ReviewEvidence.Selection.CHECKS && after != null && after.kind() != ReviewEvidence.Kind.CHECK) {
            return Mono.error(new IllegalArgumentException("Expected a check cursor"));
        }
        return reviews.detail(scope.actor(), scope.repository(), scope.review()).flatMap(detail -> {
            var mode = detail.repository().policyMode();
            Mono<Policy> policy = switch (mode) {
                case VANILLA -> Mono.just(new NoRequirements(State.NO_POLICY, null));
                case UNCLASSIFIED -> Mono.just(new NoRequirements(State.UNAVAILABLE, null));
                case GOVERNED -> governance.forTarget(scope.repository(), detail.targetRef());
            };
            return policy.flatMap(selected -> snapshots.read(scope, after, selected, mode, selection)
                    .flatMap(snapshot -> assess(scope, after, selected, snapshot, selection)));
        }).onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new);
    }

    private Mono<ReviewEvidence.Page> assess(ReviewEvidence.Scope scope, ReviewEvidence.Cursor after, Policy policy, Snapshot snapshot,
            ReviewEvidence.Selection selection) {
        var page = snapshot.page();
        if (!scope.equals(page.scope()) || !Objects.equals(after, page.after())) {
            return Mono.error(new IllegalStateException("Review snapshot does not match the request"));
        }
        if (selection == ReviewEvidence.Selection.CHECKS) {
            if (page.items().stream().anyMatch(item -> item.kind() != ReviewEvidence.Kind.CHECK)) {
                return Mono.error(new IllegalStateException("Check snapshot contains another evidence type"));
            }
            return Mono.just(page);
        }
        if (!(policy instanceof ReviewRequirements.RequiredEvidence rule)
                || !rule.profile().equals(page.requirements().policy())) return Mono.just(page);
        if (page.requirements().state() != State.REVISION_UNAVAILABLE && page.requirements().minimumApprovals() == null) {
            return Mono.just(page);
        }
        return ReviewMergeAssessment.inspect(rule.strategies(), snapshot.actorMayMerge(), preview, scope.repository(), page.current())
                .map(page::withMergeAssessment);
    }
}
