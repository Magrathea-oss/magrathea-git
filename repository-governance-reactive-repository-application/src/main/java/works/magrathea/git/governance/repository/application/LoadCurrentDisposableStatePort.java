package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Loads the current durable disposable ref lifecycle state for a repository.
 * Returns null/Mono.empty when no disposable lifecycle exists for that repository.
 */
@FunctionalInterface
public interface LoadCurrentDisposableStatePort {

    Mono<Snapshot> load(String repositoryId);

    record Snapshot(
            String repositoryId,
            String disposableRef,
            String disposableTip,
            String baseRef,
            String baseTip,
            String reviewEvidence) {
        public Snapshot {
            requireText(repositoryId, "repositoryId");
            requireText(disposableRef, "disposableRef");
            requireText(disposableTip, "disposableTip");
            requireText(baseRef, "baseRef");
            requireText(baseTip, "baseTip");
            requireText(reviewEvidence, "reviewEvidence");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
