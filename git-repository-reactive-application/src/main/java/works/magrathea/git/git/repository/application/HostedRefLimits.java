package works.magrathea.git.git.repository.application;

/**
 * Immutable hosted-reference resource configuration for {@code REQ-REPO-006}.
 *
 * <p>The v0.1 admitted values are safety ceilings. Runtime configuration may lower any value but
 * cannot raise it without a later capacity decision.</p>
 */
public record HostedRefLimits(
        int maximumTotalRefs,
        int maximumAnnotatedTagPeelDepth,
        int maximumTagObjectBytes,
        int maximumBranchWindow,
        int maximumTagWindow) {

    public static final String HOSTED_REF_LIMITS_V1 = "hosted-ref-limits-v1";

    private static final int ADMITTED_TOTAL_REFS = 1024;
    private static final int ADMITTED_TAG_PEEL_DEPTH = 8;
    private static final int ADMITTED_TAG_OBJECT_BYTES = 16384;
    private static final int ADMITTED_BRANCH_WINDOW = 64;
    private static final int ADMITTED_TAG_WINDOW = 64;

    public HostedRefLimits {
        requireAdmitted(maximumTotalRefs, ADMITTED_TOTAL_REFS, "maximumTotalRefs");
        requireAdmitted(
                maximumAnnotatedTagPeelDepth,
                ADMITTED_TAG_PEEL_DEPTH,
                "maximumAnnotatedTagPeelDepth");
        requireAdmitted(
                maximumTagObjectBytes,
                ADMITTED_TAG_OBJECT_BYTES,
                "maximumTagObjectBytes");
        requireAdmitted(maximumBranchWindow, ADMITTED_BRANCH_WINDOW, "maximumBranchWindow");
        requireAdmitted(maximumTagWindow, ADMITTED_TAG_WINDOW, "maximumTagWindow");
    }

    public static HostedRefLimits hostedRefLimitsV1() {
        return new HostedRefLimits(
                ADMITTED_TOTAL_REFS,
                ADMITTED_TAG_PEEL_DEPTH,
                ADMITTED_TAG_OBJECT_BYTES,
                ADMITTED_BRANCH_WINDOW,
                ADMITTED_TAG_WINDOW);
    }

    private static void requireAdmitted(int configured, int admitted, String name) {
        if (configured < 1 || configured > admitted) {
            throw new IllegalArgumentException(
                    name + " must be positive and no greater than its admitted v0.1 ceiling");
        }
    }
}
