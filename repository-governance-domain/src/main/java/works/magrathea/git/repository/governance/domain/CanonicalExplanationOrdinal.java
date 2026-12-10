package works.magrathea.git.repository.governance.domain;

import java.util.Objects;

public record CanonicalExplanationOrdinal(String value) implements Comparable<CanonicalExplanationOrdinal> {
    private static final long MAXIMUM_UTF_8_BYTES = GovernanceLimitSet.v1()
            .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES);

    public CanonicalExplanationOrdinal {
        if (value == null || value.length() > MAXIMUM_UTF_8_BYTES || !value.matches("0|[1-9][0-9]*")) {
            throw new InvalidOrdinal();
        }
    }

    @Override
    public int compareTo(CanonicalExplanationOrdinal other) {
        CanonicalExplanationOrdinal checkedOther = Objects.requireNonNull(other, "other");
        int digitCountOrder = Integer.compare(value.length(), checkedOther.value.length());
        return digitCountOrder != 0 ? digitCountOrder : value.compareTo(checkedOther.value);
    }

    public static final class InvalidOrdinal extends IllegalArgumentException {
        public InvalidOrdinal() {
            super("Canonical explanation ordinal must be 0 or a positive ASCII decimal string without a sign or leading zero.");
        }
    }
}
