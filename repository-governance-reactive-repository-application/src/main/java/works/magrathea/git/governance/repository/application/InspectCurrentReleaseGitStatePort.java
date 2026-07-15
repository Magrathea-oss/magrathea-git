package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;

/** Reads current hosted-Git release refs and ancestry without mutating them. */
@FunctionalInterface
public interface InspectCurrentReleaseGitStatePort {

    Mono<Snapshot> inspect(
            String repositoryId,
            String sourceRef,
            String recordedOriginObjectId,
            List<Target> targets,
            String tagRef);

    record Target(String id, String ref) {
        public Target {
            requireText(id, "id");
            requireText(ref, "ref");
        }
    }

    record CurrentTarget(String id, String ref, String objectId) {
        public CurrentTarget {
            requireText(id, "id");
            requireText(ref, "ref");
            requireText(objectId, "objectId");
        }
    }

    record Snapshot(
            String sourceRef,
            String sourceObjectId,
            boolean originIsAncestorOfSource,
            List<CurrentTarget> targets,
            String tagRef,
            boolean tagAbsent,
            boolean atomicRefUpdatesSupported) {
        public Snapshot {
            requireText(sourceRef, "sourceRef");
            requireText(sourceObjectId, "sourceObjectId");
            targets = List.copyOf(Objects.requireNonNull(targets, "targets"));
            targets.forEach(target -> Objects.requireNonNull(target, "target"));
            requireText(tagRef, "tagRef");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
