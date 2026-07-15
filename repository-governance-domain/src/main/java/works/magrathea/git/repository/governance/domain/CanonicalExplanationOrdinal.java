package works.magrathea.git.repository.governance.domain;

public record CanonicalExplanationOrdinal(String value) {
    public CanonicalExplanationOrdinal {
        if (value == null || !value.matches("0|[1-9][0-9]*")) {
            throw new InvalidOrdinal();
        }
    }

    public static final class InvalidOrdinal extends IllegalArgumentException {
        public InvalidOrdinal() {
            super("Canonical explanation ordinal must be 0 or a positive ASCII decimal string without a sign or leading zero.");
        }
    }
}
