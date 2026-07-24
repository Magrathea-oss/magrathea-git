package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Reads current hosted-Git disposable ref and base ref without mutating them.
 */
@FunctionalInterface
public interface InspectCurrentDisposableGitStatePort {

    Mono<Snapshot> inspect(
            String repositoryId,
            String disposableRef,
            String expectedDisposableObjectId,
            String baseRef,
            String expectedBaseObjectId);

    record Snapshot(
            String disposableRef,
            String disposableObjectId,
            String baseRef,
            String baseObjectId,
            boolean atomicRefUpdatesSupported) {
        public Snapshot {
            requireText(disposableRef, "disposableRef");
            requireText(disposableObjectId, "disposableObjectId");
            requireText(baseRef, "baseRef");
            requireText(baseObjectId, "baseObjectId");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
