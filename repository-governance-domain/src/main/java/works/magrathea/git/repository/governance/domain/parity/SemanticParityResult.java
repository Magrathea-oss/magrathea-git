package works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import java.util.Objects;

public record SemanticParityResult(boolean passed, List<Diff> diffs) {
    public SemanticParityResult {
        diffs = List.copyOf(Objects.requireNonNull(diffs, "diffs"));
        diffs.forEach(d -> Objects.requireNonNull(d, "diff"));
    }
}
