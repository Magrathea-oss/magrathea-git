package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

@FunctionalInterface
public interface ExecuteCrossRepositoryIntegrationPort {
    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String sourceRepositoryId,
            String sourceTip,
            String targetRef,
            String expectedTargetObjectId) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(sourceRepositoryId, "sourceRepositoryId");
            requireText(sourceTip, "sourceTip");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
        }
    }

    record Result(
            String targetRef,
            String expectedTargetObjectId,
            String newTargetObjectId,
            boolean atomicRefUpdate) {
        public Result {
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            requireText(newTargetObjectId, "newTargetObjectId");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
