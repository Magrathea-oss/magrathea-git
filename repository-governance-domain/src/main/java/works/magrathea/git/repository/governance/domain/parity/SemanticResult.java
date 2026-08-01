package works.magrathea.git.repository.governance.domain.parity;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;

public record SemanticResult(
        Decision decision,
        List<String> matchedPrimitiveIds,
        List<Reason> reasons,
        List<TransactionGroup> transactionGroups) {
    public SemanticResult {
        Objects.requireNonNull(decision, "decision");
        matchedPrimitiveIds = List.copyOf(Objects.requireNonNull(matchedPrimitiveIds, "matchedPrimitiveIds"));
        reasons = List.copyOf(Objects.requireNonNull(reasons, "reasons"));
        reasons.forEach(r -> Objects.requireNonNull(r, "reason"));
        transactionGroups = List.copyOf(Objects.requireNonNull(transactionGroups, "transactionGroups"));
        transactionGroups.forEach(tg -> Objects.requireNonNull(tg, "transactionGroup"));
    }

    /**
     * Produces RFC 8785-compliant canonical JSON bytes for this semantic result.
     */
    public byte[] canonicalJsonBytes() {
        // @TODO: replace with proper JSON parser/encoder
        List<CanonicalExplanationValue> matchedValues = matchedPrimitiveIds.stream()
                .map(id -> CanonicalExplanationValue.text(new CanonicalExplanationText(id)))
                .toList();
        List<CanonicalExplanationValue> reasonValues = reasons.stream()
                .map(Reason::toCanonicalValue)
                .toList();
        List<CanonicalExplanationValue> groupValues = transactionGroups.stream()
                .map(TransactionGroup::toCanonicalValue)
                .toList();
        return CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("decision"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText(decision.name()))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("matchedPrimitiveIds"),
                        CanonicalExplanationValue.array(matchedValues)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("reasons"),
                        CanonicalExplanationValue.array(reasonValues)),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("transactionGroups"),
                        CanonicalExplanationValue.array(groupValues))))
                .canonicalJsonBytes();
    }

    /**
     * Returns a semantic hash for this result: "sha256:" + hex(SHA-256(canonicalJsonBytes)).
     */
    public String semanticHash() {
        return "sha256:" + HexFormat.of().formatHex(sha256().digest(canonicalJsonBytes()));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}
