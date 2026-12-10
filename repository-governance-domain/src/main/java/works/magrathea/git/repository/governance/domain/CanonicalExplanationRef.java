package works.magrathea.git.repository.governance.domain;

public record CanonicalExplanationRef(String value) {
    private static final String INVALID_REF_MESSAGE =
            "Canonical explanation ref must be an exact full ref within 16384 unescaped UTF-8 bytes.";

    public CanonicalExplanationRef {
        try {
            new CanonicalExplanationText(value);
            CompiledPolicyValidators.requireExactRef(value, "canonicalRef");
        } catch (IllegalArgumentException invalid) {
            throw new InvalidRef();
        }
    }

    public static final class InvalidRef extends IllegalArgumentException {
        public InvalidRef() {
            super(INVALID_REF_MESSAGE);
        }
    }
}
