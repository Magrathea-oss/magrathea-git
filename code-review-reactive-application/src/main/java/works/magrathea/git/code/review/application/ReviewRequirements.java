package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.code.review.domain.PullRequest;

/** Read projection of the evidence required for this review target at a pinned profile revision. */
public record ReviewRequirements(State state, Profile policy, Integer minimumApprovals, Integer currentApprovals,
        List<Check> checks) {
    public enum State { NO_POLICY, UNAVAILABLE, NO_RULE, UNDECLARED_TARGET, CLOSED, MERGED, REVISION_UNAVAILABLE, OUTSTANDING, MET }
    public record Profile(String family, String version, long bindingRevision, String commit, String semanticHash) {}
    public record Check(String name, String status) {}

    public ReviewRequirements { checks = List.copyOf(checks); }

    public static ReviewRequirements notice(State state, Profile profile) {
        return new ReviewRequirements(state, profile, null, null, List.of());
    }

    /** Code Review input supplied by the catalog mode or by verified Repository Governance authority. */
    public sealed interface Policy permits NoRequirements, RequiredEvidence {}
    /** Selects the evidence that still applies to the review read in this snapshot. */
    public static Policy forReview(PullRequest review, Policy configured, boolean branchesAvailable) {
        return switch (review.status()) {
            case MERGED -> new NoRequirements(State.MERGED, null);
            case CLOSED -> new NoRequirements(State.CLOSED, null);
            case OPEN -> {
                if (!(configured instanceof RequiredEvidence rule)) yield configured;
                if (!rule.targetRef().equals(review.targetRef())) yield new NoRequirements(State.UNAVAILABLE, null);
                yield branchesAvailable ? rule : new NoRequirements(State.REVISION_UNAVAILABLE, rule.profile());
            }
        };
    }

    public record NoRequirements(State reason, Profile profile) implements Policy {}
    public record RequiredEvidence(Profile profile, String targetRef, int minimum, List<String> names,
            List<ReviewMergeAssessment.Strategy> strategies) implements Policy {
        public RequiredEvidence {
            Objects.requireNonNull(profile);
            names = List.copyOf(names);
            strategies = List.copyOf(strategies);
        }

        public ReviewRequirements summarize(int approvals, List<Check> checks) {
            var met = approvals >= minimum && checks.stream().allMatch(check -> check.status().equals("SUCCESS"));
            return new ReviewRequirements(met ? State.MET : State.OUTSTANDING, profile, minimum, approvals, checks);
        }
    }
}
