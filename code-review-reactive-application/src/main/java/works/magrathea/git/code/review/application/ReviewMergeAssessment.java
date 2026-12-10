package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Advisory projection for a viewable open review, one principal, pinned target rule and observed pair. */
public record ReviewMergeAssessment(boolean actorMayMerge, List<Strategy> strategies, Feasibility feasibility) {
    public enum Strategy { MERGE_COMMIT, SQUASH, REBASE, FAST_FORWARD_ONLY }
    public enum Git { NOT_CHECKED, CLEAN, CONFLICT, ALREADY_INCLUDED, UNRELATED, LIMIT_EXCEEDED, UNAVAILABLE }

    public record Feasibility(Git git, List<String> conflictPaths, boolean conflictsTruncated) {
        public Feasibility(Git git) { this(git, List.of(), false); }

        public Feasibility {
            Objects.requireNonNull(git);
            conflictPaths = List.copyOf(conflictPaths);
            if ((git == Git.CONFLICT) != (!conflictPaths.isEmpty() || conflictsTruncated)) {
                throw new IllegalArgumentException("Conflict paths must describe a conflict result");
            }
        }
    }

    @FunctionalInterface
    public interface Preview { Mono<Feasibility> inspect(UUID repository, ReviewEvidence.Revision revision); }

    public ReviewMergeAssessment {
        strategies = List.copyOf(strategies);
        Objects.requireNonNull(feasibility);
    }

    public Git git() { return feasibility.git(); }

    static Mono<ReviewMergeAssessment> inspect(List<Strategy> strategies, boolean mayMerge, Preview preview,
            UUID repository, ReviewEvidence.Revision revision) {
        if (!mayMerge || !strategies.contains(Strategy.MERGE_COMMIT)) {
            return Mono.just(new ReviewMergeAssessment(mayMerge, strategies, new Feasibility(Git.NOT_CHECKED)));
        }
        var unavailable = new Feasibility(Git.UNAVAILABLE);
        if (revision == null) return Mono.just(new ReviewMergeAssessment(true, strategies, unavailable));
        return preview.inspect(repository, revision).defaultIfEmpty(unavailable)
                .map(result -> new ReviewMergeAssessment(true, strategies, result));
    }
}
