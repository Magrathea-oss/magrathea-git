package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

/** Purpose-specific exact-INTENT load port for {@code REQ-REPO-005}. */
@FunctionalInterface
public interface OnlineVanillaRepositoryCompletionIntentPort {

    /** Loads only a revision-1 INTENT and its frozen recovery result by canonical key. */
    Mono<Intent> loadExactIntent(UUID idempotencyKey);

    /** Immutable request and frozen-result facts admitted to online completion. */
    record Intent(
            UUID idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            UUID principalId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind,
            RepositoryId repositoryId,
            String canonicalRoute,
            Status status,
            RepositoryState resultRepositoryState,
            long revision) {

        public Intent {
            Objects.requireNonNull(idempotencyKey, "idempotencyKey");
            Objects.requireNonNull(requestFingerprint, "requestFingerprint");
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(repositoryName, "repositoryName");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(canonicalRoute, "canonicalRoute");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(resultRepositoryState, "resultRepositoryState");
            if (contractVersion != 1
                    || !requestFingerprint.matches("sha256:[0-9a-f]{64}")
                    || parentGroupId.value() == null
                    || repositoryKind != RepositoryKind.VANILLA
                    || canonicalRoute.isBlank()
                    || status != Status.INTENT
                    || resultRepositoryState != RepositoryState.RECOVERY_REQUIRED
                    || revision != 1L) {
                throw new IllegalArgumentException(
                        "Only an exact revision-1 VANILLA creation INTENT is completable");
            }
        }
    }

    enum Status {
        INTENT
    }
}
