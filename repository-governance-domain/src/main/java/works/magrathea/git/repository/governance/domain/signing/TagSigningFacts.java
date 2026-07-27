package works.magrathea.git.repository.governance.domain.signing;

import java.util.Objects;

public record TagSigningFacts(
        TagSigningMode chosenMode,
        boolean providerAvailable) {
    public TagSigningFacts {
        Objects.requireNonNull(chosenMode, "chosenMode");
    }
}
