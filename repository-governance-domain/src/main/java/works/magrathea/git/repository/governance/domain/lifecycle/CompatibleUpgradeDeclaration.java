package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record CompatibleUpgradeDeclaration(
        String sourceVersion,
        String sourceSemanticHash,
        List<RequiredRef> requiredRefs) {
    public CompatibleUpgradeDeclaration {
        CompiledPolicyValidators.requireText(sourceVersion, "sourceVersion");
        CompiledPolicyValidators.requireText(sourceSemanticHash, "sourceSemanticHash");
        requiredRefs = Objects.requireNonNull(requiredRefs, "requiredRefs").stream()
                .map(ref -> Objects.requireNonNull(ref, "requiredRef"))
                .sorted()
                .distinct()
                .toList();
    }
}
