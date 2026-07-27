package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;

public record LifecycleAbandonExplanation(List<ExplanationFact> facts) {
    public LifecycleAbandonExplanation {
        List<ExplanationFact> suppliedFacts = Objects.requireNonNull(facts, "facts");
        if (suppliedFacts.size() > 16) {
            throw new IllegalArgumentException("facts must contain at most sixteen explanation facts");
        }
        facts = suppliedFacts.stream()
                .map(fact -> Objects.requireNonNull(fact, "fact"))
                .sorted()
                .distinct()
                .toList();
    }
}
