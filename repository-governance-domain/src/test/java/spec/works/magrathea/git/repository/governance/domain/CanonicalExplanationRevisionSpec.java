package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.TreeSet;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationOrdinal;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationRevision;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;

public final class CanonicalExplanationRevisionSpec extends CanonicalExplanationRevisionSpecSupport {
    public void it_represents_only_positive_canonical_unsigned_decimal_revisions() {
        shouldBeARecord();
        beConstructedWith("1");
        value().shouldReturn("1");

        for (String exactRevision : new String[] {"2", "42", "999999999999999999999999999999"}) {
            CanonicalExplanationRevision revision = new CanonicalExplanationRevision(exactRevision);
            shouldEqual(revision.value(), exactRevision);
        }

        for (String rejectedRevision : new String[] {
                null, "", " ", "0", "00", "01", "+1", "-1", "1.0", "1a", "١"
        }) {
            RuntimeException failure = constructionFailure(rejectedRevision);
            shouldEqual(failure.getClass(), CanonicalExplanationRevision.InvalidRevision.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation revision must be a positive unsigned ASCII decimal string without a leading zero and within 16384 unescaped UTF-8 bytes.");
        }
    }

    public void it_enforces_the_registered_unescaped_utf_8_scalar_bound() {
        int maximum = Math.toIntExact(GovernanceLimitSet.v1()
                .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES));
        String revisionAtLimit = "1" + "0".repeat(maximum - 1);
        shouldEqual(revisionAtLimit.length(), maximum);
        shouldEqual(new CanonicalExplanationRevision(revisionAtLimit).value(), revisionAtLimit);

        String revisionOverLimit = revisionAtLimit + "0";
        shouldEqual(revisionOverLimit.length(), maximum + 1);
        RuntimeException failure = constructionFailure(revisionOverLimit);
        shouldEqual(failure.getClass(), CanonicalExplanationRevision.InvalidRevision.class);
        shouldEqual(
                failure.getMessage(),
                "Canonical explanation revision must be a positive unsigned ASCII decimal string without a leading zero and within 16384 unescaped UTF-8 bytes.");
    }

    public void it_orders_revisions_by_digit_count_then_ascii_without_integer_parsing() {
        String longLowerValue = "1" + "0".repeat(31);
        String longHigherValue = "9".repeat(32);

        shouldEqual(
                naturalOrder("10", longHigherValue, "2", longLowerValue, "1", "19", "11", "9"),
                List.of("1", "2", "9", "10", "11", "19", longLowerValue, longHigherValue));
    }

    private List<String> naturalOrder(String... values) {
        TreeSet<CanonicalExplanationRevision> ordered = new TreeSet<>();
        try {
            for (String value : values) {
                ordered.add(new CanonicalExplanationRevision(value));
            }
        } catch (ClassCastException failure) {
            return List.of(failure.getClass().getSimpleName());
        }
        return ordered.stream().map(CanonicalExplanationRevision::value).toList();
    }

    private RuntimeException constructionFailure(String value) {
        try {
            new CanonicalExplanationRevision(value);
            throw new AssertionError("Expected an invalid canonical explanation revision error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
