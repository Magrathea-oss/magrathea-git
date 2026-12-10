package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Current authorized catalog context consumed by Code Review. The path is for display. */
@FunctionalInterface
public interface ReviewRepositoryContextPort {
    Mono<Context> resolve(String principal, UUID repositoryId);

    enum PolicyMode { VANILLA, GOVERNED, UNCLASSIFIED }

    record Context(UUID repositoryId, String canonicalPath, PolicyMode policyMode) {
        public Context(UUID repositoryId, String canonicalPath) { this(repositoryId, canonicalPath, PolicyMode.UNCLASSIFIED); }
        public Context {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(policyMode);
            Objects.requireNonNull(canonicalPath);
        }
    }
}
