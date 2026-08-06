package works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

/**
 * Stable immutable identity for a {@link Group} aggregate, carried as a UUID value.
 * Identity values are supplied by callers; the domain does not generate randomness.
 */
public record GroupId(UUID value) {

    public static GroupId of(UUID value) {
        return new GroupId(value);
    }
}
