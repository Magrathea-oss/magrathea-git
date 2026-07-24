package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapConformance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapViolation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;

final class BootstrapPolicy {
    private BootstrapPolicy() {}

    static BootstrapConformance checkBootstrap(
            Optional<BootstrapDeclaration> declaration, CandidateBootstrapRefSnapshot candidate) {
        Objects.requireNonNull(candidate, "candidate");
        if (declaration.isEmpty()) {
            return new BootstrapConformance(false, List.of(BootstrapViolation.BOOTSTRAP_NOT_DECLARED));
        }

        BootstrapDeclaration bootstrapDeclaration = declaration.orElseThrow();
        List<BootstrapViolation> violations = new ArrayList<>();
        if (candidate.operation() != bootstrapDeclaration.operation()) {
            violations.add(BootstrapViolation.OPERATION_MISMATCH);
        }
        if (!candidate.refs().keySet().containsAll(bootstrapDeclaration.exactRefs())) {
            violations.add(BootstrapViolation.MISSING_DECLARED_REF);
        }
        if (!bootstrapDeclaration.exactRefs().containsAll(candidate.refs().keySet())) {
            violations.add(BootstrapViolation.EXTRA_UNDECLARED_REF);
        }
        boolean conflictingRef = bootstrapDeclaration.exactRefs().stream()
                .filter(candidate.refs()::containsKey)
                .map(candidate.refs()::get)
                .anyMatch(transition -> transition.expectedObjectId().isPresent()
                        || !candidate.seedObjectId().equals(transition.resultingObjectId()));
        if (conflictingRef) {
            violations.add(BootstrapViolation.CONFLICTING_REF);
        }
        if (bootstrapDeclaration.atomicity() == AtomicityRequirement.REQUIRED
                && !candidate.executedAtomically()) {
            violations.add(BootstrapViolation.ATOMICITY_REQUIRED);
        }
        return new BootstrapConformance(violations.isEmpty(), violations);
    }
}
