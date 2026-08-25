package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.Verification;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;

/** Purpose-specific conditional completion transaction port for {@code REQ-REPO-005}. */
@FunctionalInterface
public interface OnlineVanillaRepositoryCompletionPort {

    /** Atomically advances one exact recovery aggregate and WAL INTENT to READY/completed. */
    Mono<Result> complete(Request request);

    /** Frozen INTENT plus the trusted Git verification admitted to the writer transaction. */
    record Request(Intent intent, Verification storageVerification) {

        public Request {
            Objects.requireNonNull(intent, "intent");
            Objects.requireNonNull(storageVerification, "storageVerification");
            if (!intent.repositoryId().equals(storageVerification.repositoryId())) {
                throw new IllegalArgumentException(
                        "Storage verification RepositoryId does not match the creation INTENT");
            }
        }
    }

    /** Singular post-commit READY result and the exact domain verification used to derive it. */
    record Result(
            Repository repository,
            RepositoryReadinessVerification readinessVerification,
            String canonicalRoute,
            long revision) {

        public Result {
            Objects.requireNonNull(repository, "repository");
            Objects.requireNonNull(readinessVerification, "readinessVerification");
            Objects.requireNonNull(canonicalRoute, "canonicalRoute");
            if (repository.state() != RepositoryState.READY
                    || !repository.id().equals(readinessVerification.repositoryId())
                    || !repository.parentId().equals(readinessVerification.parentId())
                    || !repository.name().equals(readinessVerification.name())
                    || repository.kind() != readinessVerification.kind()
                    || canonicalRoute.isBlank()
                    || revision != 2L) {
                throw new IllegalArgumentException("Incomplete post-commit READY result");
            }
        }
    }
}
