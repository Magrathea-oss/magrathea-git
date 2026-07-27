package works.magrathea.git.repository.governance.domain.rules;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record InputFacts(String branch, Optional<String> path) {
    public InputFacts {
        CompiledPolicyValidators.requireText(branch, "branch");
        path = Objects.requireNonNull(path, "path");
        path.ifPresent(value -> CompiledPolicyValidators.requireText(value, "path"));
    }
}
