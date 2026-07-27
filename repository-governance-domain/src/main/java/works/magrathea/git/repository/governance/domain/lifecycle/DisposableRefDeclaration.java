package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record DisposableRefDeclaration(
        String operation,
        String exactDisposablePrefix,
        String exactBaseRef,
        int reachabilityLimit,
        boolean reviewRequired) {
    public DisposableRefDeclaration {
        CompiledPolicyValidators.requireText(operation, "operation");
        CompiledPolicyValidators.requireRefMappingPrefix(exactDisposablePrefix, "exactDisposablePrefix", "refs/", false);
        CompiledPolicyValidators.requireExactRef(exactBaseRef, "exactBaseRef");
        if (reachabilityLimit < 0) {
            throw new IllegalArgumentException("reachabilityLimit must not be negative");
        }
    }
}
