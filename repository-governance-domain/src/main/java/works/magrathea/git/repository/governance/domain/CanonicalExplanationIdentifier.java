package works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;

public record CanonicalExplanationIdentifier(CanonicalExplanationText text) {
    private static final int MAXIMUM_UTF_8_BYTES = 16384;

    public CanonicalExplanationIdentifier {
        if (text == null
                || text.value().isEmpty()
                || text.value().getBytes(StandardCharsets.UTF_8).length > MAXIMUM_UTF_8_BYTES) {
            throw new InvalidIdentifier();
        }
    }

    public CanonicalExplanationValue canonicalValue() {
        return CanonicalExplanationValue.text(text);
    }

    public static final class InvalidIdentifier extends IllegalArgumentException {
        public InvalidIdentifier() {
            super("Canonical explanation identifier text must be non-null and contain 1 to 16384 unescaped UTF-8 bytes.");
        }
    }
}
