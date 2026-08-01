package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;

@FunctionalInterface
public interface ExecuteObjectTransferPort {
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
            List<String> quarantineObjectIds,
            long packSizeBytes,
            int objectCount,
            int deltaDepth,
            boolean success) {
        public Result {
            requireText(targetRef, "targetRef");
            Objects.requireNonNull(quarantineObjectIds, "quarantineObjectIds");
            quarantineObjectIds.forEach(id -> requireText(id, "quarantineObjectId"));
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
