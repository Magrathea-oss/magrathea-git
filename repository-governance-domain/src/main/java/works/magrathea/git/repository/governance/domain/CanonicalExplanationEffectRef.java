package works.magrathea.git.repository.governance.domain;

public record CanonicalExplanationEffectRef(String canonicalRef, String refRequirement) {
    private static final String REF_FORBIDDEN = "REF_FORBIDDEN";
    private static final String REF_REQUIRED = "REF_REQUIRED";
    private static final String INVALID_EFFECT_REF_MESSAGE =
            "Canonical explanation effect ref must match its registered REF_REQUIRED or REF_FORBIDDEN mode.";

    public CanonicalExplanationEffectRef {
        if (canonicalRef == null || refRequirement == null) {
            throw new InvalidEffectRef();
        }
        if (REF_FORBIDDEN.equals(refRequirement)) {
            if (!canonicalRef.isEmpty()) {
                throw new InvalidEffectRef();
            }
        } else if (REF_REQUIRED.equals(refRequirement)) {
            if (canonicalRef.isEmpty()) {
                throw new InvalidEffectRef();
            }
            new CanonicalExplanationRef(canonicalRef);
        } else {
            throw new InvalidEffectRef();
        }
    }

    public static final class InvalidEffectRef extends IllegalArgumentException {
        public InvalidEffectRef() {
            super(INVALID_EFFECT_REF_MESSAGE);
        }
    }
}
