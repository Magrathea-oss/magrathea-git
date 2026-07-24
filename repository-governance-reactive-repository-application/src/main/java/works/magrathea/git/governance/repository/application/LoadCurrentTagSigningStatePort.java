package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/**
 * Loads the current durable tag signing mode state for a repository.
 * Returns null/Mono.empty when no tag signing state exists for that repository.
 */
@FunctionalInterface
public interface LoadCurrentTagSigningStatePort {

    Mono<Snapshot> load(String repositoryId);

    record Snapshot(
            String repositoryId,
            TagSigningMode tagSigningMode) {
        public Snapshot {
            requireText(repositoryId, "repositoryId");
            Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
