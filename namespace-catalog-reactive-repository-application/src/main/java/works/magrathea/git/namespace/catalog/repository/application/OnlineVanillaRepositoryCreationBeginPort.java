package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

/** Purpose-specific atomic begin/replay port for online VANILLA Repository creation. */
public interface OnlineVanillaRepositoryCreationBeginPort {

    /**
     * Begins one creation or validates and returns its exact durable recovery or completed result.
     *
     * <p>The fresh branch emits only after aggregate state, stable reservation, creator grants,
     * and the WAL INTENT commit together. INTENT replay validates those same current records.
     * COMPLETED replay validates the READY aggregate and stable reservation but deliberately does
     * not compare mutable current Repository grants. Both replay branches use one snapshot and
     * perform no insert, update, delete, or identity allocation.</p>
     */
    Mono<Result> begin(Request request);

    /** Immutable request facts crossing the purpose-specific SQLite boundary. */
    record Request(
            UUID idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            UUID principalId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind) {

        public Request {
            Objects.requireNonNull(idempotencyKey, "idempotencyKey");
            Objects.requireNonNull(requestFingerprint, "requestFingerprint");
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(repositoryName, "repositoryName");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            if (contractVersion != 1) {
                throw new IllegalArgumentException("Unsupported creation contract version");
            }
            if (!requestFingerprint.matches("sha256:[0-9a-f]{64}")) {
                throw new IllegalArgumentException("Invalid creation request fingerprint");
            }
            if (parentGroupId.value() == null) {
                throw new IllegalArgumentException("Stable parent GroupId must not be null");
            }
            if (repositoryKind != RepositoryKind.VANILLA) {
                throw new IllegalArgumentException("Online begin accepts only VANILLA");
            }
        }
    }

    /** Singular post-commit exact result, either recovery-required or READY. */
    record Result(
            Repository repository,
            String canonicalRoute,
            long revision,
            Effect effect) {

        public Result {
            Objects.requireNonNull(repository, "repository");
            Objects.requireNonNull(canonicalRoute, "canonicalRoute");
            Objects.requireNonNull(effect, "effect");
            if (canonicalRoute.isBlank()) {
                throw new IllegalArgumentException("Canonical route must not be blank");
            }
            if (revision < 1) {
                throw new IllegalArgumentException("WAL revision must be positive");
            }
        }
    }

    /** Distinguishes the first atomic effect from an exact no-DML replay. */
    enum Effect {
        STARTED,
        REPLAYED
    }
}
