package spec.works.magrathea.git.repository.governance.domain;

import java.util.Arrays;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationHash;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;

public class CanonicalExplanationHashSpec extends CanonicalExplanationHashSpecSupport {
    public void it_computes_the_canonical_explanation_hash_from_canonical_utf8_bytes() {
        byte[] canonicalBytes = {0x61, 0x62, 0x63};
        byte[] equalCanonicalBytes = canonicalBytes.clone();
        byte[] changedCanonicalBytes = {0x61, 0x62, 0x64};
        String expected = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

        beConstructedWith(canonicalBytes);
        value().shouldReturn(expected);
        shouldEqual(new CanonicalExplanationHash(equalCanonicalBytes).value(), expected);
        shouldNotEqual(new CanonicalExplanationHash(changedCanonicalBytes).value(), expected);

        RuntimeException failure = constructionFailure(null);
        shouldEqual(failure.getClass(), CanonicalExplanationHash.InvalidCanonicalBytes.class);
        shouldEqual(failure.getMessage(), "Canonical explanation bytes must not be null.");
    }

    public void it_admits_only_an_exact_canonical_sha_256_text_scalar_without_rehashing_it() {
        String exactValue = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        CanonicalExplanationText exactText = new CanonicalExplanationText(exactValue);

        CanonicalExplanationHash hash = CanonicalExplanationHash.fromCanonicalText(exactText);
        shouldEqual(hash.value(), exactValue);
        shouldEqual(Arrays.equals(
                hash.canonicalValue().canonicalJsonBytes(), exactText.canonicalJsonBytes()), true);

        CanonicalExplanationText[] rejectedTexts = {
                null,
                new CanonicalExplanationText(""),
                new CanonicalExplanationText("0".repeat(64)),
                new CanonicalExplanationText("sha512:" + "0".repeat(64)),
                new CanonicalExplanationText("sha256:" + "0".repeat(63)),
                new CanonicalExplanationText("sha256:" + "0".repeat(65)),
                new CanonicalExplanationText("sha256:A" + "0".repeat(63)),
                new CanonicalExplanationText("sha256:g" + "0".repeat(63)),
                new CanonicalExplanationText("sha256:\u0660" + "0".repeat(63)),
                new CanonicalExplanationText(" sha256:" + "0".repeat(64)),
                new CanonicalExplanationText("sha256:" + "0".repeat(63) + " "),
                new CanonicalExplanationText("sha256:" + "0".repeat(32) + " " + "0".repeat(31))
        };
        for (CanonicalExplanationText rejectedText : rejectedTexts) {
            RuntimeException failure = canonicalTextFailure(rejectedText);
            shouldEqual(failure.getClass(), CanonicalExplanationHash.InvalidCanonicalHash.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation hash must be sha256: followed by exactly 64 lowercase ASCII hexadecimal digits.");
        }
    }

    private RuntimeException constructionFailure(byte[] canonicalBytes) {
        try {
            new CanonicalExplanationHash(canonicalBytes);
            throw new AssertionError("Expected an invalid canonical explanation bytes error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException canonicalTextFailure(CanonicalExplanationText text) {
        try {
            CanonicalExplanationHash.fromCanonicalText(text);
            throw new AssertionError("Expected an invalid canonical explanation hash error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
