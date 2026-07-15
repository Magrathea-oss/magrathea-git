package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;

/** Inspects current hotfix refs, origin ancestry, tag absence, and atomic capability. */
@FunctionalInterface
public interface InspectCurrentHotfixGitStatePort {
    Mono<Snapshot> inspect(
            String repositoryId, String sourceRef, String recordedOriginObjectId,
            String mainRef, String developRef, Optional<String> declaredActiveReleaseRef,
            String tagRef);

    record Snapshot(
            String sourceRef, String sourceObjectId, boolean originIsAncestorOfSource,
            Map<String, String> presentTargetObjectIds, String tagRef, boolean tagAbsent,
            boolean atomicRefUpdatesSupported) {
        public Snapshot {
            text(sourceRef, "sourceRef");
            text(sourceObjectId, "sourceObjectId");
            presentTargetObjectIds = Map.copyOf(Objects.requireNonNull(
                    presentTargetObjectIds, "presentTargetObjectIds"));
            presentTargetObjectIds.forEach((ref, id) -> {
                text(ref, "targetRef");
                text(id, "targetObjectId");
            });
            text(tagRef, "tagRef");
        }
    }

    private static void text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
