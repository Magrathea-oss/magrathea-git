package works.magrathea.git.repository.governance.domain.parity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;

public record Reason(
        String source,
        String id,
        String catalogOrdinal,
        String affectedFactKind,
        String canonicalFactId) {
    public Reason {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(catalogOrdinal, "catalogOrdinal");
        Objects.requireNonNull(affectedFactKind, "affectedFactKind");
        Objects.requireNonNull(canonicalFactId, "canonicalFactId");
    }

    /**
     * Returns a CanonicalExplanationValue tree for this reason,
     * suitable for embedding in a larger canonical JSON structure.
     */
    public CanonicalExplanationValue toCanonicalValue() {
        CanonicalExplanationText sourceText = new CanonicalExplanationText(source);
        CanonicalExplanationText idText = new CanonicalExplanationText(id);
        CanonicalExplanationText ordinalText = new CanonicalExplanationText(catalogOrdinal);
        CanonicalExplanationText kindText = new CanonicalExplanationText(affectedFactKind);
        CanonicalExplanationText factIdText = new CanonicalExplanationText(canonicalFactId);

        return CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(sourceText, CanonicalExplanationValue.text(sourceText)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("id"),
                        CanonicalExplanationValue.text(idText)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("catalogOrdinal"),
                        CanonicalExplanationValue.text(ordinalText)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("affectedFactKind"),
                        CanonicalExplanationValue.text(kindText)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("canonicalFactId"),
                        CanonicalExplanationValue.text(factIdText))));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this reason.
     */
    public byte[] canonicalJsonBytes() {
        return toCanonicalValue().canonicalJsonBytes();
    }
}
