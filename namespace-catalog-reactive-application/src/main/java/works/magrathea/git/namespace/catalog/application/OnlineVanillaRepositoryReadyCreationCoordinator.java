package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase.Outcome;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationPort.Result;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

/**
 * Reactive READY-creation coordinator for {@code REQ-WEB-022}.
 *
 * <p>It composes the existing begin/replay process manager with the existing
 * hosted-readiness completion process manager. A fresh STARTED result and an
 * exact replayed RECOVERY_REQUIRED result both continue through completion. An
 * exact REPLAYED READY result is the {@code REQ-REPO-007} read-only completed
 * replay and returns without completion or hosted Git work.</p>
 */
public final class OnlineVanillaRepositoryReadyCreationCoordinator
        implements OnlineVanillaRepositoryReadyCreationPort {

    private final OnlineVanillaRepositoryCreationUseCase creation;
    private final OnlineVanillaRepositoryCompletionUseCase completion;

    public OnlineVanillaRepositoryReadyCreationCoordinator(
            OnlineVanillaRepositoryCreationUseCase creation,
            OnlineVanillaRepositoryCompletionUseCase completion) {
        this.creation = Objects.requireNonNull(creation, "creation");
        this.completion = Objects.requireNonNull(completion, "completion");
    }

    /**
     * Returns one READY result without blocking or internally subscribing.
     * Impossible begin/outcome/state combinations fail closed before a result is emitted.
     */
    @Override
    public Mono<Result> createReady(OnlineVanillaRepositoryCreationCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> creation.execute(command))
                .flatMap(begin -> coordinate(command, begin));
    }

    private Mono<Result> coordinate(
            OnlineVanillaRepositoryCreationCommand command,
            OnlineVanillaRepositoryCreationUseCase.Result begin) {
        requireMatchingBegin(command, begin);
        if (begin.outcome() == Outcome.STARTED) {
            if (begin.repositoryState() != RepositoryState.RECOVERY_REQUIRED) {
                return inconsistent("STARTED creation was not RECOVERY_REQUIRED");
            }
            return complete(command, begin);
        }
        if (begin.outcome() == Outcome.REPLAYED) {
            return switch (begin.repositoryState()) {
                case RECOVERY_REQUIRED -> complete(command, begin);
                case READY -> Mono.just(toReadyResult(begin));
            };
        }
        return inconsistent("Unsupported online creation outcome");
    }

    private Mono<Result> complete(
            OnlineVanillaRepositoryCreationCommand command,
            OnlineVanillaRepositoryCreationUseCase.Result begin) {
        return Mono.defer(() -> completion.execute(
                        new OnlineVanillaRepositoryCompletionCommand(
                                command.idempotencyKey())))
                .map(completed -> {
                    requireMatchingCompletion(begin, completed);
                    return new Result(
                            completed.repositoryId(),
                            completed.parentGroupId(),
                            completed.repositoryName(),
                            completed.repositoryKind(),
                            completed.repositoryState(),
                            completed.canonicalRoute());
                });
    }

    private static Result toReadyResult(
            OnlineVanillaRepositoryCreationUseCase.Result replayed) {
        return new Result(
                replayed.repositoryId(),
                replayed.parentGroupId(),
                replayed.repositoryName(),
                replayed.repositoryKind(),
                replayed.repositoryState(),
                replayed.canonicalRoute());
    }

    private static void requireMatchingBegin(
            OnlineVanillaRepositoryCreationCommand command,
            OnlineVanillaRepositoryCreationUseCase.Result begin) {
        Objects.requireNonNull(begin, "begin");
        boolean exact = command.parentGroupId().equals(begin.parentGroupId())
                && command.repositoryName().equals(begin.repositoryName())
                && begin.repositoryKind() == RepositoryKind.VANILLA
                && !begin.canonicalRoute().isBlank();
        if (!exact) {
            throw new IllegalStateException(
                    "Online creation returned facts inconsistent with its command");
        }
    }

    private static void requireMatchingCompletion(
            OnlineVanillaRepositoryCreationUseCase.Result begin,
            OnlineVanillaRepositoryCompletionUseCase.Result completed) {
        boolean exact = begin.repositoryId().equals(completed.repositoryId())
                && begin.parentGroupId().equals(completed.parentGroupId())
                && begin.repositoryName().equals(completed.repositoryName())
                && begin.repositoryKind() == completed.repositoryKind()
                && begin.canonicalRoute().equals(completed.canonicalRoute())
                && completed.repositoryKind() == RepositoryKind.VANILLA
                && completed.repositoryState() == RepositoryState.READY;
        if (!exact) {
            throw new IllegalStateException(
                    "Online completion returned facts inconsistent with its begin result");
        }
    }

    private static <T> Mono<T> inconsistent(String message) {
        return Mono.error(new IllegalStateException(message));
    }
}
