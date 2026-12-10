package works.magrathea.git.git.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Read the feasibility of a two-parent merge commit on an immutable hosted commit pair. */
@FunctionalInterface
public interface HostedMergePreview {
    enum Outcome { CLEAN, CONFLICT, ALREADY_INCLUDED, UNRELATED, LIMIT_EXCEEDED, UNAVAILABLE }
    record Findings(Outcome outcome, List<String> conflictPaths, boolean conflictsTruncated) {
        public Findings(Outcome outcome) { this(outcome, List.of(), false); }

        public Findings {
            Objects.requireNonNull(outcome);
            conflictPaths = List.copyOf(conflictPaths);
            if ((outcome == Outcome.CONFLICT) != (!conflictPaths.isEmpty() || conflictsTruncated)) {
                throw new IllegalArgumentException("Conflict paths must describe a conflict result");
            }
        }
    }

    record Result(UUID repository, String source, String target, Findings findings) {
        public Result(UUID repository, String source, String target, Outcome outcome) {
            this(repository, source, target, new Findings(outcome));
        }

        public Outcome outcome() { return findings.outcome(); }
    }
    Mono<Result> previewMergeCommit(UUID repository, String source, String target);
}
