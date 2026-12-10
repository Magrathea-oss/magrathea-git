package works.magrathea.git.repository.governance.domain;

public record CanonicalExplanationSidecarMetadataKind(String value) {
    private static final String INVALID_KIND_MESSAGE =
            "Canonical explanation sidecar metadata kind must be one of 'WALL_CLOCK', 'CORRELATION_ID', "
                    + "'TRACE_ID', 'HOST', 'PROCESS', or 'TRANSPORT'.";

    public CanonicalExplanationSidecarMetadataKind {
        if (!isRegistered(value)) {
            throw new InvalidSidecarMetadataKind();
        }
    }

    private static boolean isRegistered(String candidate) {
        return "WALL_CLOCK".equals(candidate)
                || "CORRELATION_ID".equals(candidate)
                || "TRACE_ID".equals(candidate)
                || "HOST".equals(candidate)
                || "PROCESS".equals(candidate)
                || "TRANSPORT".equals(candidate);
    }

    public static final class InvalidSidecarMetadataKind extends IllegalArgumentException {
        public InvalidSidecarMetadataKind() {
            super(INVALID_KIND_MESSAGE);
        }
    }
}
