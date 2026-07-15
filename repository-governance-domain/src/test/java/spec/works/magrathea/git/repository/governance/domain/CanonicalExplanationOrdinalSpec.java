package spec.works.magrathea.git.repository.governance.domain;

import works.magrathea.git.repository.governance.domain.CanonicalExplanationOrdinal;

public class CanonicalExplanationOrdinalSpec extends CanonicalExplanationOrdinalSpecSupport {
    public void it_represents_only_canonical_unsigned_decimal_ordinals() {
        shouldBeARecord();

        for (String canonicalOrdinal : new String[] {"0", "1", "42", "999999999999999999999999999999"}) {
            CanonicalExplanationOrdinal ordinal = new CanonicalExplanationOrdinal(canonicalOrdinal);
            shouldEqual(ordinal.value(), canonicalOrdinal);
        }

        for (String rejectedOrdinal : new String[] {
                null, "", " ", "\t", "+1", "-1", "00", "01", "1.0", "1a", "١"
        }) {
            RuntimeException failure = constructionFailure(rejectedOrdinal);
            shouldEqual(failure.getClass(), CanonicalExplanationOrdinal.InvalidOrdinal.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation ordinal must be 0 or a positive ASCII decimal string without a sign or leading zero.");
        }
    }

    private RuntimeException constructionFailure(String value) {
        try {
            new CanonicalExplanationOrdinal(value);
            throw new AssertionError("Expected an invalid canonical explanation ordinal error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
