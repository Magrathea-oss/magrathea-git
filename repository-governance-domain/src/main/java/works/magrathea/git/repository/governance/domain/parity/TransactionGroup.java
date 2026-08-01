package works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;

public record TransactionGroup(String id, String ordinal, List<TransactionEffect> effects) {
    public TransactionGroup {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ordinal, "ordinal");
        effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
        effects.forEach(e -> Objects.requireNonNull(e, "effects element"));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this transaction group.
     */
    /**
     * Returns a CanonicalExplanationValue tree for this transaction group,
     * suitable for embedding in a larger canonical JSON structure.
     */
    public CanonicalExplanationValue toCanonicalValue() {
        // @TODO: replace with proper JSON parser/encoder
        List<CanonicalExplanationValue> effectValues = effects.stream()
                .map(TransactionEffect::toCanonicalValue)
                .toList();
        return CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("id"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(id))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("ordinal"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(ordinal))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("effects"),
                        CanonicalExplanationValue.array(effectValues))));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this transaction group.
     */
    public byte[] canonicalJsonBytes() {
        return toCanonicalValue().canonicalJsonBytes();
    }
}
