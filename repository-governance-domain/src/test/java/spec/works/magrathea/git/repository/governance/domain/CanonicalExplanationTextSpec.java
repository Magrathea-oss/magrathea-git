package spec.works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;

public class CanonicalExplanationTextSpec extends CanonicalExplanationTextSpecSupport {
    public void it_preserves_well_formed_utf_16_without_normalization_and_rejects_every_other_input() {
        shouldBeARecord();

        String composed = "\u00e9";
        String decomposed = "e\u0301";
        for (String validText : new String[] {"", "plain text", "\ud83d\ude00", composed, decomposed}) {
            CanonicalExplanationText text = new CanonicalExplanationText(validText);
            shouldEqual(text.value(), validText);
        }
        shouldNotEqual(new CanonicalExplanationText(composed).value(),
                new CanonicalExplanationText(decomposed).value());

        for (String rejectedText : new String[] {
                null, "\ud800", "\udc00", "\ud800A", "A\udc00", "\udc00\ud800", "\ud800\ud800\udc00"
        }) {
            RuntimeException failure = constructionFailure(rejectedText);
            shouldEqual(failure.getClass(), CanonicalExplanationText.InvalidText.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation text must be non-null, well-formed UTF-16, and within the registered scalar UTF-8 byte limit.");
        }
    }

    public void it_enforces_the_registered_unescaped_utf_8_scalar_bound() {
        int maximum = Math.toIntExact(GovernanceLimitSet.v1()
                .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES));
        String asciiAtLimit = "a".repeat(maximum);
        shouldEqual(new CanonicalExplanationText(asciiAtLimit).value(), asciiAtLimit);

        String multiByteAtLimit = "\u20ac".repeat(maximum / 3) + "a";
        shouldEqual(multiByteAtLimit.getBytes(StandardCharsets.UTF_8).length, maximum);
        shouldEqual(new CanonicalExplanationText(multiByteAtLimit).value(), multiByteAtLimit);

        String multiByteOverLimit = "\u20ac".repeat(maximum / 3 + 1);
        shouldEqual(multiByteOverLimit.getBytes(StandardCharsets.UTF_8).length > maximum, true);
        RuntimeException failure = constructionFailure(multiByteOverLimit);
        shouldEqual(failure.getClass(), CanonicalExplanationText.InvalidText.class);
        shouldEqual(
                failure.getMessage(),
                "Canonical explanation text must be non-null, well-formed UTF-16, and within the registered scalar UTF-8 byte limit.");

        String escapedAtLimit = "\\".repeat(maximum);
        CanonicalExplanationText escapedText = new CanonicalExplanationText(escapedAtLimit);
        shouldEqual(escapedText.value(), escapedAtLimit);
        shouldEqual(escapedText.canonicalJsonBytes().length > maximum, true);
    }

    public void it_exposes_the_canonical_json_string_as_defensive_utf_8_bytes() {
        StringBuilder controls = new StringBuilder(32);
        for (int control = 0; control <= 0x1f; control++) {
            controls.append((char) control);
        }
        String value = "before\"\\" + controls + "\u2028\u2029\ud83d\ude00\u00e9e\u0301after";
        String expected = "\"before\\\"\\\\"
                + "\\u0000\\u0001\\u0002\\u0003\\u0004\\u0005\\u0006\\u0007"
                + "\\b\\t\\n\\u000b\\f\\r\\u000e\\u000f"
                + "\\u0010\\u0011\\u0012\\u0013\\u0014\\u0015\\u0016\\u0017"
                + "\\u0018\\u0019\\u001a\\u001b\\u001c\\u001d\\u001e\\u001f"
                + "\u2028\u2029\ud83d\ude00\u00e9e\u0301after\"";
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);

        CanonicalExplanationText text = new CanonicalExplanationText(value);
        byte[] exposedBytes = text.canonicalJsonBytes();
        shouldEqual(Arrays.equals(exposedBytes, expectedBytes), true);

        exposedBytes[0] = '!';
        shouldEqual(Arrays.equals(text.canonicalJsonBytes(), expectedBytes), true);
    }

    public void it_orders_values_by_unsigned_lexicographic_utf_16_code_units() {
        CanonicalExplanationText value = new CanonicalExplanationText("same");
        Comparable<CanonicalExplanationText> naturalOrder = value;

        shouldEqual(naturalOrder.compareTo(new CanonicalExplanationText("same")), 0);
        shouldEqual(new CanonicalExplanationText("a").compareTo(new CanonicalExplanationText("aa")) < 0, true);
        shouldEqual(new CanonicalExplanationText("Z").compareTo(new CanonicalExplanationText("a")) < 0, true);
        shouldEqual(new CanonicalExplanationText("e\u0301").compareTo(new CanonicalExplanationText("\u00e9")) < 0, true);
        shouldEqual(new CanonicalExplanationText("\ud800\udc00").compareTo(new CanonicalExplanationText("\ue000")) < 0, true);
        shouldEqual(new CanonicalExplanationText("\uffff").compareTo(new CanonicalExplanationText("\u0001")) > 0, true);
    }

    private RuntimeException constructionFailure(String value) {
        try {
            new CanonicalExplanationText(value);
            throw new AssertionError("Expected an invalid canonical explanation text error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
