package spec.works.magrathea.git.repository.governance.domain;

import works.magrathea.git.repository.governance.domain.CanonicalExplanationEffectRef;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationRef;

public final class CanonicalExplanationEffectRefSpec extends CanonicalExplanationEffectRefSpecSupport {
    public void it_accepts_only_the_ref_value_allowed_by_its_registered_mode() {
        shouldBeARecord();
        beConstructedWith("", "REF_FORBIDDEN");
        canonicalRef().shouldReturn("");
        refRequirement().shouldReturn("REF_FORBIDDEN");
        shouldEqual(
                new CanonicalExplanationEffectRef("refs/heads/main", "REF_REQUIRED").canonicalRef(),
                "refs/heads/main");

        for (String[] invalid : new String[][] {
                {"", "REF_REQUIRED"},
                {"refs/heads/main", "REF_FORBIDDEN"},
                {"", "ref_forbidden"},
                {"", "REF_OPTIONAL"},
                {"", null},
                {null, "REF_FORBIDDEN"}
        }) {
            RuntimeException failure = constructionFailure(invalid[0], invalid[1]);
            shouldEqual(failure.getClass(), CanonicalExplanationEffectRef.InvalidEffectRef.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation effect ref must match its registered REF_REQUIRED or REF_FORBIDDEN mode.");
        }
    }

    public void it_requires_an_exact_full_git_ref_for_required_mode() {
        shouldEqual(
                new CanonicalExplanationEffectRef("refs/heads/main", "REF_REQUIRED").canonicalRef(),
                "refs/heads/main");
        for (String invalidRef : new String[] {"main", "refs/heads/", "refs/heads/topic.lock"}) {
            RuntimeException failure = constructionFailure(invalidRef, "REF_REQUIRED");
            shouldEqual(failure.getClass(), CanonicalExplanationRef.InvalidRef.class);
        }
    }

    private RuntimeException constructionFailure(String canonicalRef, String refRequirement) {
        try {
            new CanonicalExplanationEffectRef(canonicalRef, refRequirement);
            throw new AssertionError("Expected an invalid canonical explanation effect ref error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
