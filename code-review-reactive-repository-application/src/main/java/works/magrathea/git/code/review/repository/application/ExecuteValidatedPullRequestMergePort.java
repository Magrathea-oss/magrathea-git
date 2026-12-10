package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Executes a fully validated merge commit and target-ref compare-and-set in hosted Git storage. */
@FunctionalInterface
public interface ExecuteValidatedPullRequestMergePort {

    /** Writes immutable candidate objects. Neither branch moves during preparation. */
    Mono<Prepared> prepare(Command command);

    /** Only the Git adapter that prepared the candidate can publish it against both expected refs. */
    interface Prepared {
        Result candidate();
        Mono<Result> publish(UUID publication);
    }

    default Mono<Result> execute(Command command) {
        return prepare(command).flatMap(prepared -> prepared.publish(UUID.randomUUID()));
    }

    /** A missing historical witness leaves recovery pending. */
    default Mono<Boolean> witnessed(CompletePullRequestMergePort.Publication publication) {
        return Mono.just(false);
    }

    @FunctionalInterface
    interface PublicationGuard {
        Mono<Result> publish(Command command, UUID publication, java.util.concurrent.Callable<Result> update);
    }

    class Rejected extends IllegalStateException {
        public Rejected(String reason) { super(reason); }
    }

    record Command(
            String repositoryId,
            String pullRequestId,
            String principalId,
            String sourceRef,
            String targetRef,
            String expectedSourceTip,
            String expectedTargetTip,
            MergeStrategy strategy) {
        public Command {
            repositoryId = requireText(repositoryId, "repositoryId");
            pullRequestId = requireText(pullRequestId, "pullRequestId");
            principalId = requireText(principalId, "principalId");
            sourceRef = requireText(sourceRef, "sourceRef");
            targetRef = requireText(targetRef, "targetRef");
            expectedSourceTip = requireText(expectedSourceTip, "expectedSourceTip");
            expectedTargetTip = requireText(expectedTargetTip, "expectedTargetTip");
            Objects.requireNonNull(strategy, "strategy");
        }
    }

    record Result(
            String targetRef,
            String oldObjectId,
            String newObjectId,
            List<String> parentObjectIds) {
        public Result {
            targetRef = requireText(targetRef, "targetRef");
            oldObjectId = requireText(oldObjectId, "oldObjectId");
            newObjectId = requireText(newObjectId, "newObjectId");
            parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
            parentObjectIds.forEach(parent -> requireText(parent, "parentObjectId"));
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
