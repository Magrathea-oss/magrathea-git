package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Applies one already-authorized expected-zero destination-ref creation. */
@FunctionalInterface
public interface ExecuteValidatedLifecycleStartPort {

    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String originRef,
            String expectedOriginObjectId,
            String destinationRef) { }

    record Result(
            String originObjectId,
            String destinationObjectId,
            Map<String, String> refsBefore,
            Map<String, String> refsAfter,
            Set<String> objectsBefore,
            Set<String> objectsAfter,
            boolean expectedZeroCas,
            boolean verified) {
        public Result {
            refsBefore = Map.copyOf(refsBefore);
            refsAfter = Map.copyOf(refsAfter);
            objectsBefore = Set.copyOf(objectsBefore);
            objectsAfter = Set.copyOf(objectsAfter);
        }
    }
}
