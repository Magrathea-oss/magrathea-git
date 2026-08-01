package works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;

public record TransactionEffect(
        String id,
        List<String> dependencyIds,
        String kind,
        String canonicalRef,
        List<Evidence> evidence) {
    public TransactionEffect {
        Objects.requireNonNull(id, "id");
        dependencyIds = List.copyOf(Objects.requireNonNull(dependencyIds, "dependencyIds"));
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(canonicalRef, "canonicalRef");
        evidence = List.copyOf(Objects.requireNonNull(evidence, "evidence"));
        evidence.forEach(e -> Objects.requireNonNull(e, "evidence element"));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this transaction effect.
     */
    /**
     * Returns a CanonicalExplanationValue tree for this transaction effect,
     * suitable for embedding in a larger canonical JSON structure.
     */
    public CanonicalExplanationValue toCanonicalValue() {
        // @TODO: replace with proper JSON parser/encoder
        List<CanonicalExplanationValue> depValues = dependencyIds.stream()
                .map(d -> CanonicalExplanationValue.text(new CanonicalExplanationText(d)))
                .toList();
        List<CanonicalExplanationValue> evidenceValues = evidence.stream()
                .map(e -> CanonicalExplanationValue.object(List.of(
                        new CanonicalExplanationValue.Member(
                                new CanonicalExplanationText("name"),
                                CanonicalExplanationValue.text(new CanonicalExplanationText(e.name()))),
                        new CanonicalExplanationValue.Member(
                                new CanonicalExplanationText("value"),
                                CanonicalExplanationValue.text(new CanonicalExplanationText(e.value()))))))
                .toList();
        return CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("id"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(id))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("dependencyIds"),
                        CanonicalExplanationValue.array(depValues)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("kind"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(kind))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("canonicalRef"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(canonicalRef))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("evidence"),
                        CanonicalExplanationValue.array(evidenceValues))));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this transaction effect.
     */
    public byte[] canonicalJsonBytes() {
        return toCanonicalValue().canonicalJsonBytes();
    }
}
