package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Deterministic evidence returned after a complete projection generation is installed. */
public record ProjectionRebuildReceipt(
        int profileCount,
        int bindingRevisionCount,
        String manifestHash) {

    public ProjectionRebuildReceipt {
        Objects.requireNonNull(manifestHash, "manifestHash");
    }
}
