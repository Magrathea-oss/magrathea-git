package works.magrathea.git.repository.governance.domain;

public record CanonicalExplanationView(String id) {
    private static final String REGISTERED_V1_ID = "audit-v1";

    public CanonicalExplanationView {
        if (!REGISTERED_V1_ID.equals(id)) {
            throw new InvalidViewId();
        }
    }

    public static final class InvalidViewId extends IllegalArgumentException {
        public InvalidViewId() {
            super("Canonical explanation view ID must be audit-v1.");
        }
    }
}
