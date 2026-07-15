package spec.works.magrathea.git.repository.governance.domain;

import works.magrathea.git.repository.governance.domain.CanonicalExplanationHash;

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

    private RuntimeException constructionFailure(byte[] canonicalBytes) {
        try {
            new CanonicalExplanationHash(canonicalBytes);
            throw new AssertionError("Expected an invalid canonical explanation bytes error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
