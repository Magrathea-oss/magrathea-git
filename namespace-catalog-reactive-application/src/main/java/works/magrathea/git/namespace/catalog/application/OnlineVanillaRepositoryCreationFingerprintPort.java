package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

/** Versioned canonical-codec and request-fingerprint port for online VANILLA creation. */
@FunctionalInterface
public interface OnlineVanillaRepositoryCreationFingerprintPort {

    Mono<Fingerprint> fingerprint(Facts facts);

    /** Exactly the six version-1 facts admitted to canonical fingerprint encoding. */
    record Facts(
            Operation operation,
            int contractVersion,
            UUID principalId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind) {

        public Facts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(repositoryName, "repositoryName");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            if (operation != Operation.CREATE_VANILLA_REPOSITORY
                    || contractVersion != 1
                    || repositoryKind != RepositoryKind.VANILLA) {
                throw new IllegalArgumentException("Unsupported fingerprint contract facts");
            }
            if (parentGroupId.value() == null) {
                throw new IllegalArgumentException("Stable parent GroupId must not be null");
            }
        }
    }

    /** Versioned lowercase SHA-256 result. */
    record Fingerprint(int contractVersion, String value) {

        public Fingerprint {
            Objects.requireNonNull(value, "value");
            if (contractVersion != 1 || !value.matches("sha256:[0-9a-f]{64}")) {
                throw new IllegalArgumentException("Invalid versioned fingerprint");
            }
        }
    }

    enum Operation {
        CREATE_VANILLA_REPOSITORY
    }
}
