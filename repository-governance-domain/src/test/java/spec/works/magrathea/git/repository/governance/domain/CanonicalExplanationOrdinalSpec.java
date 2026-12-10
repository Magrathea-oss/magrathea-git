package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.TreeSet;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationOrdinal;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;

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

    public void it_enforces_the_registered_scalar_utf_8_byte_bound() {
        int maximum = Math.toIntExact(GovernanceLimitSet.v1()
                .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES));
        String ordinalAtLimit = "1" + "0".repeat(maximum - 1);
        shouldEqual(ordinalAtLimit.length(), maximum);
        shouldEqual(new CanonicalExplanationOrdinal(ordinalAtLimit).value(), ordinalAtLimit);

        String ordinalOverLimit = ordinalAtLimit + "0";
        shouldEqual(ordinalOverLimit.length(), maximum + 1);
        RuntimeException failure = constructionFailure(ordinalOverLimit);
        shouldEqual(failure.getClass(), CanonicalExplanationOrdinal.InvalidOrdinal.class);
        shouldEqual(
                failure.getMessage(),
                "Canonical explanation ordinal must be 0 or a positive ASCII decimal string without a sign or leading zero.");
    }

    public void it_orders_ordinals_by_digit_count_then_ascii_without_integer_parsing() {
        String longLowerValue = "1" + "0".repeat(31);
        String longHigherValue = "9".repeat(32);

        shouldEqual(
                naturalOrder("10", longHigherValue, "2", longLowerValue, "0", "19", "11", "9"),
                List.of("0", "2", "9", "10", "11", "19", longLowerValue, longHigherValue));
    }

    private List<String> naturalOrder(String... values) {
        TreeSet<CanonicalExplanationOrdinal> ordered = new TreeSet<>();
        try {
            for (String value : values) {
                ordered.add(new CanonicalExplanationOrdinal(value));
            }
        } catch (ClassCastException failure) {
            return List.of(failure.getClass().getSimpleName());
        }
        return ordered.stream().map(CanonicalExplanationOrdinal::value).toList();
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
