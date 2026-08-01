package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;

@FunctionalInterface
public interface ExecuteObjectPromotionPort {
    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String targetRef,
            String expectedTargetObjectId,
            List<String> quarantineObjectIds) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            Objects.requireNonNull(quarantineObjectIds, "quarantineObjectIds");
            quarantineObjectIds.forEach(id -> requireText(id, "quarantineObjectId"));
        }
    }

    record Result(
            String targetRef,
            String expectedTargetObjectId,
            String newTargetObjectId,
            boolean atomicRefUpdate,
            boolean sourceUnchanged) {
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
