package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort.Rejected;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** The browser submits the exact revision and governance snapshot the operator chose to merge. */
public final class ConfirmReviewMerge {
    @FunctionalInterface
    public interface Access {
        Mono<Boolean> authorize(ExecutePullRequestMergeCommand command);
    }

    public static final class Denied extends Rejected {
        public Denied() { super("No current merge or individual review permission"); }
    }

    public static final class AuthorityUnavailable extends Rejected {
        public AuthorityUnavailable(Throwable cause) {
            super("Merge authority could not be read before publication");
            initCause(cause);
        }
    }

    public static final class Unavailable extends Rejected {
        public Unavailable() { super("Governed repository is unavailable"); }
    }

    /** Original accepted coordinates for a pending merge, disclosed only to its authorized submitter. */
    public record Submission(String source, String target, long bindingRevision, String semanticHash, MergeStrategy strategy) { }

    private final Access access;
    private final ExecutePullRequestMergeUseCase merges;

    public ConfirmReviewMerge(Access access, ExecutePullRequestMergeUseCase merges) {
        this.access = Objects.requireNonNull(access);
        this.merges = Objects.requireNonNull(merges);
    }

    public Mono<PullRequestMergeReceipt> execute(ExecutePullRequestMergeCommand command) {
        if (!PullRequest.isRecordedCommit(command.acceptedSourceTip()) || !PullRequest.isRecordedCommit(command.acceptedTargetTip())
                || !command.acceptedSemanticHash().matches("sha256:[0-9a-f]{64}") || command.acceptedStrategy() != MergeStrategy.MERGE_COMMIT) {
            return Mono.error(new IllegalArgumentException("Invalid protected merge submission"));
        }
        return authorize(command).then(Mono.defer(() -> merges.execute(command)))
                .flatMap(receipt -> authorize(command).thenReturn(receipt));
    }

    private Mono<Boolean> authorize(ExecutePullRequestMergeCommand command) {
        return access.authorize(command).filter(Boolean::booleanValue).switchIfEmpty(Mono.error(new Denied()));
    }
}
