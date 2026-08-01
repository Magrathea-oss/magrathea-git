package works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;

public record Evidence(String name, String value) {
    public Evidence {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this evidence pair.
     */
    public byte[] canonicalJsonBytes() {
        CanonicalExplanationValue nameValue = CanonicalExplanationValue.text(new CanonicalExplanationText(name));
        CanonicalExplanationValue valueValue = CanonicalExplanationValue.text(new CanonicalExplanationText(value));
        return CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("name"), nameValue),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("value"), valueValue)))
                .canonicalJsonBytes();
    }
}
