package works.magrathea.git.repository.governance.domain.parity;

import java.util.Objects;

/**
 * A sealed interface representing the public governance primitives that a bundled
 * or custom profile may declare. Each case corresponds to a specific primitive
 * type from the governance policy model.
 */
public sealed interface PublicPrimitive {

    /**
     * Represents a lifecycle-start primitive: the policy declares when a new
     * lifecycle instance may be created.
     */
    record LIFECYCLE_START(String family, String version) implements PublicPrimitive {
        public LIFECYCLE_START {
            Objects.requireNonNull(family, "family");
            Objects.requireNonNull(version, "version");
        }
    }

    /**
     * Represents a fixed-delete-abandonment primitive: the policy declares how
     * abandoned lifecycle instances are deleted.
     */
    record FIXED_DELETE_ABANDONMENT(String family, String version) implements PublicPrimitive {
        public FIXED_DELETE_ABANDONMENT {
            Objects.requireNonNull(family, "family");
            Objects.requireNonNull(version, "version");
        }
    }

    /**
     * Represents a cross-repository-integration primitive: the policy declares
     * cross-repository merge rules.
     */
    record CROSS_REPOSITORY_INTEGRATION(String family, String version) implements PublicPrimitive {
        public CROSS_REPOSITORY_INTEGRATION {
            Objects.requireNonNull(family, "family");
            Objects.requireNonNull(version, "version");
        }
    }
}
