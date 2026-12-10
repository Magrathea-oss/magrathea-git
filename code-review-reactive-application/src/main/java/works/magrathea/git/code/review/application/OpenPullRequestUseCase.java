package works.magrathea.git.code.review.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Opens one review from two observed branch commits under current repository and review grants. */
public final class OpenPullRequestUseCase {
    @FunctionalInterface
    public interface BranchObservation {
        Observed observe(UUID repositoryId, String source, String target);
    }

    /** Executes creation only for an admitted new intent, or returns its original opening state on replay. */
    @FunctionalInterface
    public interface OpeningStore {
        Mono<PullRequest> open(OpenPullRequestCommand command, UUID key, Supplier<PullRequest> create);
    }

    public record Observed(UUID repositoryId, String source, String sourceCommit, String target, String targetCommit) {
        public Observed {
            if (!PullRequest.isRecordedCommit(sourceCommit) || !PullRequest.isRecordedCommit(targetCommit)) {
                throw new IllegalStateException("Missing observed review commit");
            }
        }
    }

    private final BranchObservation branches;
    private final OpeningStore store;
    private final Clock clock;

    public OpenPullRequestUseCase(BranchObservation branches, OpeningStore store, Clock clock) {
        this.branches = Objects.requireNonNull(branches);
        this.store = Objects.requireNonNull(store);
        this.clock = Objects.requireNonNull(clock);
    }

    public Mono<OpenPullRequestReceipt> execute(OpenPullRequestCommand command) {
        return Mono.defer(() -> execute(command, UUID.randomUUID()));
    }

    public Mono<OpenPullRequestReceipt> execute(OpenPullRequestCommand command, UUID key) {
        return Mono.defer(() -> {
            Objects.requireNonNull(key);
            UUID repository = UUID.fromString(command.repositoryId());
            if (!repository.toString().equals(command.repositoryId()) || command.sourceRef().equals(command.targetRef())
                    || command.title().isBlank()) throw new IllegalArgumentException("Invalid review opening");
            return store.open(command, key, () -> create(command, repository))
                    .switchIfEmpty(Mono.error(new IllegalStateException("Opening produced no review")))
                    .map(review -> {
                        if (!review.repositoryId().equals(command.repositoryId()) || !review.sourceRef().equals(command.sourceRef())
                                || !review.targetRef().equals(command.targetRef()) || !review.title().equals(command.title())
                                || !review.description().equals(command.description())
                                || review.status() != PullRequestStatus.OPEN || !PullRequest.isRecordedCommit(review.sourceTip())
                                || !PullRequest.isRecordedCommit(review.targetTip())) {
                            throw new IllegalStateException("Unexpected review opening result");
                        }
                        return new OpenPullRequestReceipt(review.id().toString(), review.repositoryId(), review.sourceRef(),
                                review.targetRef(), review.status().name(), review.createdAt(), review.description().value());
                    });
        });
    }

    private PullRequest create(OpenPullRequestCommand command, UUID repository) {
        var pair = branches.observe(repository, command.sourceRef(), command.targetRef());
        if (!repository.equals(pair.repositoryId()) || !command.sourceRef().equals(pair.source()) || !command.targetRef().equals(pair.target())) {
            throw new IllegalStateException("Unexpected branch observation identity");
        }
        return PullRequest.open(PullRequestId.random(), command.repositoryId(), pair.source(), pair.target(),
                pair.sourceCommit(), pair.targetCommit(), command.title(), command.description(), Instant.ofEpochMilli(clock.millis()));
    }

    public static final class Denied extends RuntimeException {}
    public static final class Conflict extends RuntimeException {}
    public static final class UnavailableBranch extends RuntimeException {}
}
