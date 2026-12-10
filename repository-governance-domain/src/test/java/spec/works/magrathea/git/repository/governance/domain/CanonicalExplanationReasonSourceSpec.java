package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.TreeSet;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationReasonSource;

public final class CanonicalExplanationReasonSourceSpec extends CanonicalExplanationReasonSourceSpecSupport {
    public void it_admits_only_exact_registered_reason_source_codes() {
        shouldBeARecord();
        beConstructedWith("PLATFORM");
        value().shouldReturn("PLATFORM");
        shouldEqual(new CanonicalExplanationReasonSource("PROFILE").value(), "PROFILE");

        for (String rejectedSource : new String[] {
                null, "", "platform", "Platform", "PROFILE ", " PLATFORM", "PROFILE\n", "LOCAL", "PROFILES"
        }) {
            RuntimeException failure = constructionFailure(rejectedSource);
            shouldEqual(failure.getClass(), CanonicalExplanationReasonSource.InvalidReasonSource.class);
            shouldEqual(failure.getMessage(), "Canonical explanation reason source must be exactly 'PLATFORM' or 'PROFILE'.");
        }
    }

    public void it_orders_platform_before_profile_independent_of_input_order() {
        shouldEqual(
                naturalOrder("PROFILE", "PLATFORM", "PROFILE"),
                List.of("PLATFORM", "PROFILE"));
    }

    private List<String> naturalOrder(String... values) {
        TreeSet<CanonicalExplanationReasonSource> ordered = new TreeSet<>();
        try {
            for (String value : values) {
                ordered.add(new CanonicalExplanationReasonSource(value));
            }
        } catch (ClassCastException failure) {
            return List.of(failure.getClass().getSimpleName());
        }
        return ordered.stream().map(CanonicalExplanationReasonSource::value).toList();
    }

    private RuntimeException constructionFailure(String value) {
        try {
            new CanonicalExplanationReasonSource(value);
            throw new AssertionError("Expected an invalid canonical explanation reason source error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
