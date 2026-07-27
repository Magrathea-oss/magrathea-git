package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;

public record LifecycleCompletionExplanation(List<ExplanationFact> facts) {
    public LifecycleCompletionExplanation {
        facts = Objects.requireNonNull(facts, "facts").stream()
                .map(fact -> Objects.requireNonNull(fact, "fact"))
                .sorted()
                .distinct()
                .toList();
    }
}
