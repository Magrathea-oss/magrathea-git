package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleAbandonDeclaration(
        LifecycleOperation operation,
        LifecycleSourceClass lifecycleClass,
        LifecycleInstanceMapping instanceMapping,
        SourceDisposition sourceDisposition) {
    public LifecycleAbandonDeclaration {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(lifecycleClass, "lifecycleClass");
        CompiledPolicyValidators.requireRefMappingPrefix(lifecycleClass.refPrefix(), "lifecycleClass.refPrefix", "refs/heads/", true);
        Objects.requireNonNull(instanceMapping, "instanceMapping");
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        if (sourceDisposition != SourceDisposition.DELETE) {
            throw new IllegalArgumentException("sourceDisposition must be DELETE");
        }
    }

    public LifecycleAbandonAncestry ancestry() {
        return LifecycleAbandonAncestry.NONE;
    }

    public LifecycleAbandonPrecondition precondition() {
        return LifecycleAbandonPrecondition.NONE;
    }

    public LifecycleAbandonRefScope refScope() {
        return LifecycleAbandonRefScope.SOURCE_ONLY;
    }

    public LifecycleAbandonCommitDisposition commitDisposition() {
        return LifecycleAbandonCommitDisposition.RETAIN;
    }

    public LifecycleAbandonPullRequestDisposition pullRequestDisposition() {
        return LifecycleAbandonPullRequestDisposition.SEPARATE_DECISION;
    }

    private String sourceRef(String instance) {
        return CompiledPolicyValidators.requireExactRef(lifecycleClass.refPrefix() + instance, "sourceRef");
    }
}
