package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.Optional;

/** Durable publication intent and, after completion, its immutable semantic hash. */
public record ProfileCustomizationPublication(
        String idempotencyKey,
        String family,
        String version,
        Optional<String> semanticHash) {

    public ProfileCustomizationPublication {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        semanticHash = Objects.requireNonNull(semanticHash, "semanticHash");
    }

    public ProfileCustomizationPublication publishedWith(String hash) {
        return new ProfileCustomizationPublication(
                idempotencyKey, family, version, Optional.of(hash));
    }
}
