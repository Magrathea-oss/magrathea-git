package works.magrathea.git.repository.governance.domain.merge;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record PullRequestMergeDeclaration(
        List<String> exactTargetRefs,
        List<MergeStrategy> allowedStrategies,
        int minimumApprovals,
        List<String> requiredChecks) {
    public PullRequestMergeDeclaration {
        exactTargetRefs = Objects.requireNonNull(exactTargetRefs, "exactTargetRefs").stream()
                .map(ref -> CompiledPolicyValidators.requireText(ref, "exactTargetRef"))
                .sorted()
                .distinct()
                .toList();
        if (exactTargetRefs.isEmpty()) {
            throw new IllegalArgumentException("exactTargetRefs must not be empty");
        }
        allowedStrategies = Objects.requireNonNull(allowedStrategies, "allowedStrategies").stream()
                .map(strategy -> Objects.requireNonNull(strategy, "allowedStrategy"))
                .sorted(Comparator.comparing(Enum::name))
                .distinct()
                .toList();
        if (allowedStrategies.isEmpty()) {
            throw new IllegalArgumentException("allowedStrategies must not be empty");
        }
        if (minimumApprovals < 0) {
            throw new IllegalArgumentException("minimumApprovals must not be negative");
        }
        requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "requiredCheck"))
                .sorted()
                .distinct()
                .toList();
    }
}
