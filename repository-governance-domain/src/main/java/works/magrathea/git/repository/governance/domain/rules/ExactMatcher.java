package works.magrathea.git.repository.governance.domain.rules;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record ExactMatcher(String branch, Optional<String> path) {
    public ExactMatcher {
        CompiledPolicyValidators.requireText(branch, "branch");
        path = Objects.requireNonNull(path, "path");
        path.ifPresent(value -> CompiledPolicyValidators.requireText(value, "path"));
    }

    public boolean matches(InputFacts facts) {
        return branch.equals(facts.branch())
                && path.map(expected -> facts.path().map(expected::equals).orElse(false)).orElse(true);
    }
}
