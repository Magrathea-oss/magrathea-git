package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.parity.Diff;

/**
 * Receipt produced by {@link VerifySemanticParityUseCase} conveying
 * the parity verdict and any diffs between bundled and custom profiles.
 */
public record VerifySemanticParityReceipt(
        boolean passed,
        List<Diff> diffs,
        String bundledSemanticHash,
        String customSemanticHash) {
    public VerifySemanticParityReceipt {
        diffs = List.copyOf(Objects.requireNonNull(diffs, "diffs"));
        Objects.requireNonNull(bundledSemanticHash, "bundledSemanticHash");
        Objects.requireNonNull(customSemanticHash, "customSemanticHash");
    }
}
