package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Deletes one already-authorized source ref by expected-object-ID compare-and-swap. */
@FunctionalInterface
public interface ExecuteValidatedLifecycleAbandonPort {

    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String sourceRef,
            String expectedSourceObjectId) { }

    record Result(
            String sourceObjectId,
            Map<String, String> refsBefore,
            Map<String, String> refsAfter,
            Set<String> objectsBefore,
            Set<String> objectsAfter,
            boolean expectedIdCas,
            boolean verified,
            boolean sourceObjectReadable) {
        public Result {
            refsBefore = Map.copyOf(refsBefore);
            refsAfter = Map.copyOf(refsAfter);
            objectsBefore = Set.copyOf(objectsBefore);
            objectsAfter = Set.copyOf(objectsAfter);
        }
    }
}
