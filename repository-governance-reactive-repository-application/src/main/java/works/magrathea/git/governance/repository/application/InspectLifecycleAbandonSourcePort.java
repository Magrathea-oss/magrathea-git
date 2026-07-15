package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Reloads the exact source ref and complete hosted-Git evidence through a stable identity. */
@FunctionalInterface
public interface InspectLifecycleAbandonSourcePort {

    Mono<Snapshot> inspect(String repositoryId, String sourceRef);

    record Snapshot(
            Optional<String> sourceObjectId,
            Map<String, String> refs,
            Set<String> objects) {
        public Snapshot {
            sourceObjectId = Optional.ofNullable(sourceObjectId).orElseGet(Optional::empty);
            refs = Map.copyOf(refs);
            objects = Set.copyOf(objects);
        }
    }
}
