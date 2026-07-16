package spec.works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationIdentifier;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;

public class CanonicalExplanationIdentifierSpec extends CanonicalExplanationIdentifierSpecSupport {
    public void it_represents_one_exact_bounded_opaque_identifier_as_a_canonical_text_value() {
        shouldBeARecord();

        String exactValue = " A/e\u0301/\ud83d\ude00" + "a".repeat(16372) + " ";
        CanonicalExplanationText exactText = new CanonicalExplanationText(exactValue);
        shouldEqual(exactValue.getBytes(StandardCharsets.UTF_8).length, 16384);

        beConstructedWith(exactText);
        text().shouldReturn(exactText);

        CanonicalExplanationIdentifier identifier = new CanonicalExplanationIdentifier(exactText);
        shouldEqual(identifier.text().value(), exactValue);
        shouldNotEqual(identifier.text().value(), exactValue.replace("e\u0301", "\u00e9"));
        shouldEqual(Arrays.equals(
                identifier.canonicalValue().canonicalJsonBytes(), exactText.canonicalJsonBytes()), true);

        for (CanonicalExplanationText rejectedText : new CanonicalExplanationText[] {
                null, new CanonicalExplanationText(""), new CanonicalExplanationText(exactValue + "a")
        }) {
            RuntimeException failure = constructionFailure(rejectedText);
            shouldEqual(failure.getClass(), CanonicalExplanationIdentifier.InvalidIdentifier.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation identifier text must be non-null and contain 1 to 16384 unescaped UTF-8 bytes.");
        }
    }

    private RuntimeException constructionFailure(CanonicalExplanationText text) {
        try {
            new CanonicalExplanationIdentifier(text);
            throw new AssertionError("Expected an invalid canonical explanation identifier error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
