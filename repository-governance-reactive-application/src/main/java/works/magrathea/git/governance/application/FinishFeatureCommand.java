package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/** Accepted typed command facts that must still match execution-time authorities and Git tips. */
public record FinishFeatureCommand(
        String repositoryId,
        String sourceRef,
        String principalId,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String acceptedSourceTip,
        String acceptedTargetTip,
        MergeStrategy acceptedStrategy) {

    public FinishFeatureCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        sourceRef = requireText(sourceRef, "sourceRef");
        principalId = requireText(principalId, "principalId");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        acceptedSemanticHash = requireText(acceptedSemanticHash, "acceptedSemanticHash");
        acceptedSourceTip = requireText(acceptedSourceTip, "acceptedSourceTip");
        acceptedTargetTip = requireText(acceptedTargetTip, "acceptedTargetTip");
        Objects.requireNonNull(acceptedStrategy, "acceptedStrategy");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
