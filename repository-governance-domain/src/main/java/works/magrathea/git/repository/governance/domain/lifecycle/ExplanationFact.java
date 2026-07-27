package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record ExplanationFact(String name, String value) implements Comparable<ExplanationFact> {
    public ExplanationFact {
        CompiledPolicyValidators.requireText(name, "name");
        CompiledPolicyValidators.requireText(value, "value");
    }

    @Override
    public int compareTo(ExplanationFact other) {
        int nameComparison = name.compareTo(Objects.requireNonNull(other, "other").name);
        return nameComparison != 0 ? nameComparison : value.compareTo(other.value);
    }
}
