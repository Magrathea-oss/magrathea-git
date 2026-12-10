package spec.works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationRef;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;

public final class CanonicalExplanationRefSpec extends CanonicalExplanationRefSpecSupport {
    public void it_preserves_exact_full_ref_names_without_normalizing_unicode() {
        shouldBeARecord();
        beConstructedWith("refs/heads/main");
        value().shouldReturn("refs/heads/main");

        for (String exactRef : new String[] {
                "refs/heads/main",
                "refs/heads/feature/navigation",
                "refs/tags/v1.0.0",
                "refs/heads/caf\u00e9",
                "refs/heads/cafe\u0301",
                "refs/heads/emoji-\ud83d\ude00"
        }) {
            CanonicalExplanationRef ref = new CanonicalExplanationRef(exactRef);
            shouldEqual(ref.value(), exactRef);
        }

        shouldNotEqual(
                new CanonicalExplanationRef("refs/heads/caf\u00e9").value(),
                new CanonicalExplanationRef("refs/heads/cafe\u0301").value());
    }

    public void it_rejects_ref_names_outside_the_exact_full_ref_grammar() {
        for (String rejectedRef : new String[] {
                null,
                "",
                " ",
                "heads/main",
                "refs",
                "refs/heads/",
                "refs//main",
                "refs/heads//main",
                "/refs/heads/main",
                "refs/heads/main/",
                "refs/heads/.hidden",
                "refs/heads/trailing.",
                "refs/heads/name.lock",
                "refs/heads/double..dot",
                "refs/heads/marker@{name}",
                "refs/heads/with space",
                "refs/heads/with\ttab",
                "refs/heads/control\u0001char",
                "refs/heads/delete\u007fchar",
                "refs/heads/tilde~name",
                "refs/heads/caret^name",
                "refs/heads/colon:name",
                "refs/heads/question?name",
                "refs/heads/star*name",
                "refs/heads/bracket[name",
                "refs/heads/back\\slash"
        }) {
            RuntimeException failure = constructionFailure(rejectedRef);
            shouldEqual(failure.getClass(), CanonicalExplanationRef.InvalidRef.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation ref must be an exact full ref within 16384 unescaped UTF-8 bytes.");
        }
    }

    public void it_enforces_the_registered_unescaped_utf_8_scalar_bound() {
        int maximum = Math.toIntExact(GovernanceLimitSet.v1()
                .maximum(GovernanceLimitSet.Bound.SCALAR_UTF8_BYTES));
        String prefix = "refs/heads/";
        String refAtLimit = prefix + "a".repeat(maximum - prefix.getBytes(StandardCharsets.UTF_8).length);
        shouldEqual(refAtLimit.getBytes(StandardCharsets.UTF_8).length, maximum);
        shouldEqual(new CanonicalExplanationRef(refAtLimit).value(), refAtLimit);

        String refOverLimit = refAtLimit + "a";
        shouldEqual(refOverLimit.getBytes(StandardCharsets.UTF_8).length, maximum + 1);
        RuntimeException failure = constructionFailure(refOverLimit);
        shouldEqual(failure.getClass(), CanonicalExplanationRef.InvalidRef.class);
        shouldEqual(
                failure.getMessage(),
                "Canonical explanation ref must be an exact full ref within 16384 unescaped UTF-8 bytes.");
    }

    private RuntimeException constructionFailure(String ref) {
        try {
            new CanonicalExplanationRef(ref);
            throw new AssertionError("Expected an invalid canonical explanation ref error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
