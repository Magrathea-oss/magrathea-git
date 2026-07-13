package works.magrathea.git.repository.governance.domain;

public record ProfileFamilyContinuity(String lifetimeFamily, ProfileSelection candidate) {
    private static final String CONTINUITY_CODE = "GOV-FAMILY-CONTINUITY";
    private static final String SWITCH_UNSUPPORTED_CODE = "GOV-FAMILY-SWITCH-UNSUPPORTED";
    private static final String CONTINUITY_EXPLANATION =
            "The candidate profile remains in the repository's lifetime family.";
    private static final String SWITCH_UNSUPPORTED_EXPLANATION =
            "R1 requires a new repository and a separately conformant import to use a different profile family.";

    public ProfileFamilyContinuity {
        if (lifetimeFamily == null || lifetimeFamily.isBlank()) {
            throw new IllegalArgumentException("Lifetime profile family must not be blank.");
        }
        if (candidate == null || candidate.family() == null || candidate.family().isBlank()) {
            throw new IllegalArgumentException("Candidate profile family must not be blank.");
        }
    }

    public boolean authorized() {
        return lifetimeFamily.equals(candidate.family());
    }

    public String decisionCode() {
        return authorized() ? CONTINUITY_CODE : SWITCH_UNSUPPORTED_CODE;
    }

    public String explanation() {
        return authorized() ? CONTINUITY_EXPLANATION : SWITCH_UNSUPPORTED_EXPLANATION;
    }
}
