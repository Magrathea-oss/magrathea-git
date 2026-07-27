package works.magrathea.git.repository.governance.domain.rules;

import java.util.Objects;

public record Rule(ExactMatcher matcher, RuleEffect effect) {
    public Rule {
        Objects.requireNonNull(matcher, "matcher");
        Objects.requireNonNull(effect, "effect");
    }
}
