package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public record LifecycleTransitionDeclaration(
        LifecycleOperation operation,
        LifecycleSourceClass sourceClass,
        String permittedOriginRef,
        String targetRef,
        MergeStrategy mergeStrategy,
        int minimumApprovals,
        List<String> requiredChecks,
        SourceDisposition sourceDisposition) {
    public LifecycleTransitionDeclaration {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(sourceClass, "sourceClass");
        CompiledPolicyValidators.requireText(permittedOriginRef, "permittedOriginRef");
        CompiledPolicyValidators.requireText(targetRef, "targetRef");
        Objects.requireNonNull(mergeStrategy, "mergeStrategy");
        if (minimumApprovals < 0) {
            throw new IllegalArgumentException("minimumApprovals must not be negative");
        }
        requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "requiredCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
    }
}
