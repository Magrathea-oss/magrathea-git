package works.magrathea.git.repository.governance.domain;

import java.util.Objects;

public record CanonicalExplanationRevision(String value) implements Comparable<CanonicalExplanationRevision> {
    private static final String INVALID_REVISION_MESSAGE =
            "Canonical explanation revision must be a positive unsigned ASCII decimal string without a leading zero and within 16384 unescaped UTF-8 bytes.";

    public CanonicalExplanationRevision {
        try {
            CanonicalExplanationOrdinal ordinal = new CanonicalExplanationOrdinal(value);
            if (ordinal.value().equals("0")) {
                throw new InvalidRevision();
            }
        } catch (CanonicalExplanationOrdinal.InvalidOrdinal invalid) {
            throw new InvalidRevision();
        }
    }

    @Override
    public int compareTo(CanonicalExplanationRevision other) {
        CanonicalExplanationRevision checkedOther = Objects.requireNonNull(other, "other");
        return new CanonicalExplanationOrdinal(value)
                .compareTo(new CanonicalExplanationOrdinal(checkedOther.value));
    }

    public static final class InvalidRevision extends IllegalArgumentException {
        public InvalidRevision() {
            super(INVALID_REVISION_MESSAGE);
        }
    }
}
