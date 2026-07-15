package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Reads current exact hosted-Git facts through a stable repository identity. */
@FunctionalInterface
public interface InspectLifecycleStartStatePort {

    Mono<Snapshot> inspect(String repositoryId, String originRef, String destinationRef);

    record Snapshot(
            String originObjectId,
            boolean destinationAbsent,
            Map<String, String> refs,
            Set<String> objects) {
        public Snapshot {
            refs = Map.copyOf(refs);
            objects = Set.copyOf(objects);
        }
    }
}
