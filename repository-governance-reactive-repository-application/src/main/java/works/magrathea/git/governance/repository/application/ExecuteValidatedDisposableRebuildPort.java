package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Executes one validated disposable ref rebuild: single-ref compare-and-swap
 * that resets a disposable ref to a pre-existing reviewed replacement tip.
 * No commit synthesis, no BatchRefUpdate.
 */
@FunctionalInterface
public interface ExecuteValidatedDisposableRebuildPort {

    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String disposableRef,
            String expectedOldObjectId,
            String replacementTip,
            String exactBaseRef,
            String expectedBaseObjectId) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(principalId, "principalId");
            requireText(disposableRef, "disposableRef");
            requireText(expectedOldObjectId, "expectedOldObjectId");
            requireText(replacementTip, "replacementTip");
            requireText(exactBaseRef, "exactBaseRef");
            requireText(expectedBaseObjectId, "expectedBaseObjectId");
        }
    }

    record Result(
            String disposableRef,
            String oldObjectId,
            String newObjectId,
            boolean atomicRefUpdate,
            boolean replacementReachable) {
        public Result {
            requireText(disposableRef, "disposableRef");
            requireText(oldObjectId, "oldObjectId");
            requireText(newObjectId, "newObjectId");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
