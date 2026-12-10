package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationSidecarMetadataKind;

public final class CanonicalExplanationSidecarMetadataKindSpec extends CanonicalExplanationSidecarMetadataKindSpecSupport {
    private static final List<String> REGISTERED_CODES = List.of(
            "WALL_CLOCK", "CORRELATION_ID", "TRACE_ID", "HOST", "PROCESS", "TRANSPORT");

    public void it_admits_only_exact_registered_sidecar_metadata_codes() {
        shouldBeARecord();
        beConstructedWith("WALL_CLOCK");
        match(subject().value()).shouldReturn("WALL_CLOCK");

        for (String registeredCode : REGISTERED_CODES) {
            CanonicalExplanationSidecarMetadataKind kind =
                    new CanonicalExplanationSidecarMetadataKind(registeredCode);
            shouldEqual(kind.value(), registeredCode);
        }

        for (String rejectedCode : new String[] {
                null, "", "wall_clock", "Wall_Clock", "WALL_CLOCK ", " CORRELATION_ID", "TRACE-ID", "CLOCK",
                "PROCESS\n", "TRANSPORTS", "CORRELATİON_ID"
        }) {
            shouldThrow(CanonicalExplanationSidecarMetadataKind.InvalidSidecarMetadataKind.class)
                    .during(() -> new CanonicalExplanationSidecarMetadataKind(rejectedCode));
        }
    }
}
