package works.magrathea.git.repository.governance.domain;

import java.util.Objects;

public record CanonicalExplanationReasonSource(String value) implements Comparable<CanonicalExplanationReasonSource> {
    private static final String INVALID_SOURCE_MESSAGE =
            "Canonical explanation reason source must be exactly 'PLATFORM' or 'PROFILE'.";

    public CanonicalExplanationReasonSource {
        if (!"PLATFORM".equals(value) && !"PROFILE".equals(value)) {
            throw new InvalidReasonSource();
        }
    }

    @Override
    public int compareTo(CanonicalExplanationReasonSource other) {
        CanonicalExplanationReasonSource checkedOther = Objects.requireNonNull(other, "other");
        return Integer.compare(order(value), order(checkedOther.value));
    }

    private static int order(String source) {
        return source.equals("PLATFORM") ? 0 : 1;
    }

    public static final class InvalidReasonSource extends IllegalArgumentException {
        public InvalidReasonSource() {
            super(INVALID_SOURCE_MESSAGE);
        }
    }
}
