package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.Repository;

/** Singular committed outcome of exact legacy VANILLA Repository admission. */
public record LegacyVanillaAdmissionResult(Repository repository, Effect effect) {

    public LegacyVanillaAdmissionResult {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(effect, "effect");
    }

    /** Distinguishes the first durable effect from an exact no-DML replay. */
    public enum Effect {
        ADMITTED,
        REPLAYED
    }
}
