package works.magrathea.git.git.repository.application;

import java.time.Instant;
import java.util.Objects;

/** File lengths observed under the hosted repository identified by the enclosing statistics projection. */
public sealed interface HostedRepositoryStorage {
    record Measured(long bytes, Instant observedAt) implements HostedRepositoryStorage {
        public Measured {
            if (bytes < 0) throw new IllegalArgumentException("Negative hosted file bytes");
            Objects.requireNonNull(observedAt);
        }
    }

    enum Unmeasured implements HostedRepositoryStorage { LIMIT_REACHED, UNAVAILABLE }
}
